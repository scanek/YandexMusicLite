package com.korenskoy.yandexmusic.data.network

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * How often the internet itself is checked and when the link stops being trusted. Pure: no Android, no coroutines,
 * so the whole decision can be unit-tested. A single timed-out check must never turn the music off: on a busy head
 * unit one HEAD request can fail while the music plays fine.
 */
internal object ProbePolicy {
    /** A link known alive is checked this often. */
    const val INTERVAL_MS = 60_000L

    /** A failed check is repeated this soon: a dead link is found in seconds, not in a minute. */
    const val RETRY_MS = 5_000L

    /** One check gives up after this many milliseconds: the difference between a slow link and a gone one. */
    const val TIMEOUT_MS = 3_000

    /** Checks in a row that have to fail before the link counts as dead. */
    const val FAILURES_TO_DEAD = 2

    /** How often the watch looks at the clock: the smallest step between two checks. */
    const val TICK_MS = 1_000L

    /**
     * Whether the next check is due. [alive] is the last known verdict: a link known alive waits the long
     * [INTERVAL_MS]; one that is not (it has just failed, or is already dead) is checked again after [RETRY_MS].
     */
    fun isDue(lastProbeAtMs: Long, nowMs: Long, alive: Boolean): Boolean {
        // Never checked yet (or the clock has no usable origin): check at once
        if (lastProbeAtMs <= 0L) return true
        val since = nowMs - lastProbeAtMs
        // The clock went backwards (a reboot's elapsedRealtime, a device waking up): check again rather than wait
        // for a moment that may never come
        if (since < 0L) return true
        val interval = if (alive) INTERVAL_MS else RETRY_MS
        return since >= interval
    }

    /**
     * The verdict and the number of failed checks after one more check: a success makes the link alive and clears
     * the count, a failure only counts — [FAILURES_TO_DEAD] in a row are needed to call the link dead. A dead link
     * stays dead while checks fail and comes back on the first success (a DHCP lease renewed, a hotspot regained).
     */
    fun afterProbe(alive: Boolean, failures: Int, probeOk: Boolean): Pair<Boolean, Int> {
        if (probeOk) return true to 0
        val failed = failures + 1
        return (alive && failed < FAILURES_TO_DEAD) to failed
    }
}

/**
 * The internet itself, not the link: a head unit's Wi-Fi or LTE can be up with nothing behind it (a wrong APN, a
 * captive portal, a SIM with no traffic left), and then the app believes it is online and the music waits in
 * buffering instead of going the offline way. The watch probes [probe] and keeps [alive] — but only while
 * [probeAllowed] says the app is in front or the player runs, so nothing is spent in the background.
 */
internal class ConnectionWatch(
    private val nowMs: () -> Long,
    private val probe: suspend () -> Boolean,
    private val scope: CoroutineScope,
    private val probeAllowed: () -> Boolean
) {
    // True from the start: the music is never held back while the first check is still on its way
    private val _alive = MutableStateFlow(true)
    val alive: StateFlow<Boolean> = _alive.asStateFlow()

    private val failures = AtomicInteger(0)

    @Volatile
    private var lastProbeAtMs = 0L

    @Volatile
    private var job: Job? = null

    /** Starts the checks: one loop for the life of the process. Idempotent. */
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch { loop() }
    }

    /**
     * The system's link came up or went down. Up: the link is trusted at once and checked within a tick (a link
     * that only claims the internet is not trusted for long). Down: dead at once, without spending a check on an
     * address that is gone.
     */
    fun onNetworkChanged(osConnected: Boolean) {
        failures.set(0)
        lastProbeAtMs = 0L
        _alive.value = osConnected
    }

    private suspend fun loop() {
        while (true) {
            delay(ProbePolicy.TICK_MS)
            if (!probeAllowed()) continue
            // A check that has just failed makes the link "not known alive": it is repeated after RETRY_MS, not
            // after the minute that a confirmed link waits
            val knownAlive = _alive.value && failures.get() == 0
            if (!ProbePolicy.isDue(lastProbeAtMs, nowMs(), knownAlive)) continue
            lastProbeAtMs = nowMs()
            val ok = probeSafely()
            val (alive, failed) = ProbePolicy.afterProbe(_alive.value, failures.get(), ok)
            failures.set(failed)
            _alive.value = alive
        }
    }

    /** A check that throws is just a failed check; a cancelled coroutine still has to cancel. */
    private suspend fun probeSafely(): Boolean {
        val answer = runCatching { probe() }
        val error = answer.exceptionOrNull()
        if (error is CancellationException) throw error
        return answer.getOrDefault(false)
    }
}
