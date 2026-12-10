package com.korenskoy.yandexmusic.data.network

import java.net.HttpURLConnection
import java.net.URI
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The real check of the internet: one HEAD request to the music service itself. Any answer, even an error page,
 * proves the address is reached and the network carries traffic; a dead Wi-Fi, a captive portal or an APN with no
 * traffic left gives none. The probe is deliberately not the app's OkHttp client: no token, no cache, nothing of
 * the account leaves with it.
 */
internal object HttpProbe {
    private const val PROBE_URL = "https://api.music.yandex.net/"

    /** @return true when any HTTP answer came back within [timeoutMs]; never throws. */
    suspend fun reachable(timeoutMs: Int = ProbePolicy.TIMEOUT_MS): Boolean = withContext(Dispatchers.IO) {
        val answer = runCatching { ask(timeoutMs) }
        val error = answer.exceptionOrNull()
        if (error is CancellationException) throw error
        answer.getOrDefault(false)
    }

    private fun ask(timeoutMs: Int): Boolean {
        val connection = URI(PROBE_URL).toURL().openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "HEAD"
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.setRequestProperty("User-Agent", LosslessSigner.ANDROID_USER_AGENT)
            // Any code counts: 4xx and 5xx come from a working server and prove the internet is there as well
            connection.responseCode > 0
        } finally {
            connection.disconnect()
        }
    }
}
