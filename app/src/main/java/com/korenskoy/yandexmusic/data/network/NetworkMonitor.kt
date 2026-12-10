package com.korenskoy.yandexmusic.data.network

import java.util.concurrent.TimeUnit
import okhttp3.Request
import okhttp3.OkHttpClient
import android.util.Log
import java.io.IOException
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import com.korenskoy.yandexmusic.data.player.AppPresence
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /**
     * The internet itself, not only the link: a head unit's Wi-Fi or LTE is often up with nothing behind it (a
     * wrong APN, a captive portal, a SIM with no traffic left), and then the app believes it is online while the
     * music waits in buffering. The watch checks the service with a cheap HEAD request; one failed check changes
     * nothing, and it runs only while the app is in front or the player runs.
     */
    private val watch = ConnectionWatch(
        nowMs = SystemClock::elapsedRealtime,
        probe = { HttpProbe.reachable() },
        scope = scope,
        probeAllowed = { AppPresence.canStartPlayback }
    )

    /** What the system says about the link, before any check: the link exists and claims the internet. */
    private val osConnected: StateFlow<Boolean> = callbackFlow {
        // Capabilities change often (signal strength, bandwidth estimates); only a change of the verdict is news
        var lastVerdict: Boolean? = null
        val publish: (Boolean) -> Unit = { connected ->
            if (lastVerdict != connected) {
                lastVerdict = connected
                watch.onNetworkChanged(connected)
            }
            trySend(connected)
        }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                super.onAvailable(network)
                publish(true)
            }

            // On Android 7–16, activeNetwork may still point to the lost network inside onLost(); exclude it while keeping Wi-Fi <-> LTE handoffs.
            override fun onLost(network: Network) {
                super.onLost(network)
                publish(hasActiveInternetExcluding(network))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                super.onCapabilitiesChanged(network, networkCapabilities)
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                // NET_CAPABILITY_VALIDATED is only a hint: the system's own proof of the internet is taken as it
                // is, and the probe catches the moment it stops being true (an upstream that died, a portal)
                publish(hasInternet || hasActiveInternetExcluding(network))
            }
        }

        try {
            connectivityManager.registerDefaultNetworkCallback(callback)

            // Initial state
            val activeNetwork = connectivityManager.activeNetwork
            if (activeNetwork != null) {
                val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
                val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                trySend(hasInternet)
            } else {
                trySend(false)
            }
        } catch (e: Exception) {
            Log.e("NetworkMonitor", "Unexpected error", e)
            trySend(true) // Fallback to true if we can't check
        }

        awaitClose {
            try {
                connectivityManager.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
                Log.e("NetworkMonitor", "Unexpected error", e)
            }
        }
    }.distinctUntilChanged().stateIn(scope, SharingStarted.Eagerly, hasActiveInternetExcluding(null))

    /** The system's verdict and the probe's: the app is offline when either of them says so. */
    val isConnectedFlow: StateFlow<Boolean> = combine(osConnected, watch.alive) { os, alive -> os && alive }
        .stateIn(scope, SharingStarted.Eagerly, osConnected.value && watch.alive.value)

    init {
        // The checks live as long as this singleton does; there is nothing to stop them for
        watch.start()
    }

    private fun hasActiveInternetExcluding(lost: Network?): Boolean {
        return try {
            val activeNetwork = connectivityManager.activeNetwork ?: return false
            val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
            val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            isConnectedAfterLoss(lost, activeNetwork, hasInternet)
        } catch (e: Exception) {
            Log.e("NetworkMonitor", "Unexpected error", e)
            false
        }
    }

    /** Both the system's link and the probe's check say the internet is there; never blocks. */
    fun isCurrentlyConnected(): Boolean = osConnected.value && watch.alive.value

    /** Its own small client: no account token, no cache; the connections of the app's client are not waited for. */
    private val probeClient by lazy { OkHttpClient.Builder().followRedirects(false).retryOnConnectionFailure(false).build() }

    /**
     * Does Yandex's music server answer at all? The way the music itself goes: every address of the name (a
     * network that hands out an IPv6 address with no IPv6 route behind it is common on boxes and head units),
     * the system's proxy and DNS. A bare socket to the first address said "no server" on such networks forever.
     */
    suspend fun isYandexReachable(timeoutMs: Int = 1500): Boolean = withContext(Dispatchers.IO) {
        answers(probeClient, PROBE_URL, timeoutMs)
    }

    /** Any answer from [url] (a server of streams): with no data to speak of, nothing of the account sent. */
    suspend fun isReachable(url: String, timeoutMs: Int = 1500): Boolean = withContext(Dispatchers.IO) {
        answers(probeClient, url, timeoutMs)
    }

    companion object {
        private const val PROBE_URL = "https://api.music.yandex.net/"

        internal fun <T> isConnectedAfterLoss(lost: T?, active: T?, activeHasInternet: Boolean): Boolean =
            active != null && active != lost && activeHasInternet

        /** Any HTTP answer, even an error page, means the server is there. */
        internal fun answers(client: OkHttpClient, url: String, timeoutMs: Int): Boolean = try {
            client.newBuilder()
                .connectTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .callTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS)
                .build()
                .newCall(Request.Builder().url(url).head().build())
                .execute()
                .use { true }
        } catch (e: IOException) {
            // Unreachable, timed out or refused: all the same here
            Log.d("NetworkMonitor", "No answer from $url: ${e.message}")
            false
        }
    }
}
