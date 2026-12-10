package com.korenskoy.yandexmusic.data.network

import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The active check of the internet: when it is due, how many failures make the link dead, and that nothing is
 * spent while the app is not in use. No Android here: the decision is pure, and the watch is driven by a fake clock.
 */
class ConnectionWatchTest {

    @Test
    fun neverCheckedOrAClockFromBeforeItIsDueAtOnce() {
        assertTrue(ProbePolicy.isDue(lastProbeAtMs = 0L, nowMs = 5_000L, alive = true))
        assertTrue(ProbePolicy.isDue(lastProbeAtMs = 0L, nowMs = 0L, alive = false))
        // A reboot's clock may sit before the last check; waiting for a moment that never comes is worse
        assertTrue(ProbePolicy.isDue(lastProbeAtMs = 9_000L, nowMs = 1_000L, alive = true))
    }

    @Test
    fun aConfirmedLinkIsCheckedOnceAMinute() {
        val last = 10_000L
        assertFalse(ProbePolicy.isDue(last, nowMs = last, alive = true))
        assertFalse(ProbePolicy.isDue(last, nowMs = last + ProbePolicy.INTERVAL_MS - 1, alive = true))
        assertTrue(ProbePolicy.isDue(last, nowMs = last + ProbePolicy.INTERVAL_MS, alive = true))
    }

    @Test
    fun aFailedCheckIsRepeatedSoonNotInAMinute() {
        val last = 10_000L
        assertFalse(ProbePolicy.isDue(last, nowMs = last + ProbePolicy.RETRY_MS - 1, alive = false))
        assertTrue(ProbePolicy.isDue(last, nowMs = last + ProbePolicy.RETRY_MS, alive = false))
    }

    @Test
    fun oneTimedOutCheckKeepsTheLinkAlive() {
        val afterOne = ProbePolicy.afterProbe(alive = true, failures = 0, probeOk = false)
        assertEquals(true to 1, afterOne)
        assertTrue("a single timeout must not turn the music off", afterOne.first)
    }

    @Test
    fun twoFailuresInARowMakeTheLinkDead() {
        val afterOne = ProbePolicy.afterProbe(alive = true, failures = 0, probeOk = false)
        val afterTwo = ProbePolicy.afterProbe(alive = afterOne.first, failures = afterOne.second, probeOk = false)
        assertEquals(false to 2, afterTwo)
    }

    @Test
    fun aDeadLinkStaysDeadWhileChecksFail() {
        assertEquals(false to 3, ProbePolicy.afterProbe(alive = false, failures = 2, probeOk = false))
    }

    @Test
    fun theFirstSuccessRevivesItAndClearsTheCount() {
        assertEquals(true to 0, ProbePolicy.afterProbe(alive = false, failures = 3, probeOk = true))
        assertEquals(true to 0, ProbePolicy.afterProbe(alive = true, failures = 1, probeOk = true))
    }

    @Test
    fun theSystemVerdictMovesTheWatchAtOnce() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val watch = ConnectionWatch(
                nowMs = { 0L },
                probe = { true },
                scope = scope,
                probeAllowed = { false }
            )
            assertTrue("the start is never held back by a check", watch.alive.value)
            watch.onNetworkChanged(false)
            assertFalse("a link that went down is dead without spending a check", watch.alive.value)
            watch.onNetworkChanged(true)
            assertTrue("a link that came up is trusted at once, the check only confirms it", watch.alive.value)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun theWatchChecksWhileTheAppIsInUseAndWaitsThen() = runBlocking {
        val checks = AtomicInteger()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val watch = ConnectionWatch(
                nowMs = { 1_000_000L },
                probe = { checks.incrementAndGet(); true },
                scope = scope,
                probeAllowed = { true }
            )
            watch.start()
            withTimeout(5_000) { while (checks.get() == 0) delay(20) }
            assertTrue(watch.alive.value)
            // The link is confirmed: the next check is a minute away, not the next tick
            val firstChecks = checks.get()
            delay(ProbePolicy.TICK_MS * 3L)
            assertEquals("a confirmed link is not checked again at once", firstChecks, checks.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun nothingIsSpentWhileTheAppIsNotInUse() = runBlocking {
        val checks = AtomicInteger()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val watch = ConnectionWatch(
                nowMs = { 1_000L },
                probe = { checks.incrementAndGet(); true },
                scope = scope,
                probeAllowed = { false }
            )
            watch.start()
            delay(ProbePolicy.TICK_MS * 2L)
            assertEquals("no traffic and no battery spent in the background", 0, checks.get())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aSuccessfulCheckRevivesADeadLink() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val watch = ConnectionWatch(
                nowMs = { 1_000L },
                probe = { true },
                scope = scope,
                probeAllowed = { true }
            )
            watch.onNetworkChanged(false)
            assertFalse(watch.alive.value)
            watch.start()
            withTimeout(5_000) { watch.alive.first { it } }
            assertTrue(watch.alive.value)
        } finally {
            scope.cancel()
        }
    }
}
