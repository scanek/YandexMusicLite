package com.korenskoy.yandexmusic.data.reserve

import android.util.Log
import com.korenskoy.yandexmusic.data.cache.CacheBudget
import com.korenskoy.yandexmusic.data.dto.TrackDetailsDto
import com.korenskoy.yandexmusic.data.network.TrackPreloadManager.ResolvedStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Fills the road reserve along the way: one track at a time, while the music plays and the link is good.
 * Head units are on only on the road, so waiting for a night on Wi-Fi would never fill it. What comes next
 * in the queue goes first, then more of the wave.
 */
internal class ReserveKeeper(
    private val scope: CoroutineScope,
    private val reserve: RoadReserve,
    private val limitMb: Flow<Int>,
    private val mayFill: Flow<Boolean>,
    private val resolve: suspend (String) -> ResolvedStream?,
    private val streamNeedsTheLine: () -> Boolean,
    private val upcoming: () -> List<TrackDetailsDto>,
    private val moreTracks: () -> List<TrackDetailsDto>,
    private val isDownloaded: (String) -> Boolean,
    private val fetchMore: suspend () -> Boolean,
    private val onStored: (TrackDetailsDto) -> Unit,
    private val resolveTrack: (suspend (TrackDetailsDto) -> ResolvedStream?)? = null,
    private val otherCacheBytes: suspend () -> Long = { 0L },
    private val onLimitChanged: suspend (Int) -> Unit = {}
) {
    private var filling: Job? = null

    fun start() {
        scope.launch {
            limitMb.distinctUntilChanged().collectLatest { mb ->
                // A smaller total limit trims auxiliary caches first, then road_reserve strictly to fit
                onLimitChanged(mb)
                if (mb <= 0) reserve.clear() else reserve.trimTo(effectiveReserveLimit(mb), protectedIds())
            }
        }
        scope.launch {
            combine(limitMb, mayFill) { mb, may -> if (may && mb > 0) mb else 0 }
                .distinctUntilChanged()
                .collectLatest { mb ->
                    if (mb > 0) {
                        filling?.cancel()
                        filling = scope.launch { fill(mb) }
                    } else {
                        // Track changes flicker the playing state: a download in progress is worth keeping
                        delay(STOP_GRACE_MS)
                        filling?.cancel()
                    }
                }
        }
    }

    private suspend fun effectiveReserveLimit(limitMb: Int): Long =
        CacheBudget.reserveLimitBytes(limitMb, otherCacheBytes(), reserve.onDrive)

    private suspend fun fill(limitMb: Int) {
        val failed = mutableSetOf<String>()
        var askedForMore = false
        while (true) {
            val limitBytes = effectiveReserveLimit(limitMb)
            val track = nextTrack(failed)
            if (track == null) {
                if (tryFetchMoreIfIdle(limitBytes, askedForMore)) {
                    askedForMore = true
                    continue
                }
                delay(IDLE_MS)
                askedForMore = false
                continue
            }
            val minFree = if (reserve.onDrive) MIN_FREE_DRIVE_BYTES else MIN_FREE_BYTES
            val free = reserve.freeBytes()
            if ((free in 1L until minFree) ||
                !reserve.makeRoom(limitBytes, ReservePolicy.AVERAGE_TRACK_BYTES, protectedIds())
            ) {
                delay(IDLE_MS)
                continue
            }
            val stream = resolveTrack?.invoke(track) ?: resolve(track.idString)
            val stored = stream != null && reserve.store(
                track = track,
                stream = stream,
                canAcceptSize = { expected -> reserve.canFit(limitBytes, expected, protectedIds()) },
                yieldTo = streamNeedsTheLine
            )
            if (stored) {
                handleStoredTrack(track, limitMb, failed)
                delay(BETWEEN_TRACKS_MS)
            } else {
                Log.w(TAG, "No copy of ${track.idString} this time")
                failed += track.idString
                delay(AFTER_FAILURE_MS)
            }
        }
    }

    private suspend fun tryFetchMoreIfIdle(limitBytes: Long, askedForMore: Boolean): Boolean {
        if (askedForMore || reserve.usedBytes.value + ReservePolicy.AVERAGE_TRACK_BYTES > limitBytes) return false
        return runCatching { fetchMore() }.getOrDefault(false)
    }

    private fun nextTrack(failed: Set<String>): TrackDetailsDto? =
        (upcoming().asSequence() + moreTracks().asSequence()).firstOrNull { track ->
            val id = track.idString
            !track.isRadio && id.isNotEmpty() && id !in failed && !reserve.has(id) && !isDownloaded(id)
        }

    private fun protectedIds(): Set<String> = upcoming().take(PROTECTED_UPCOMING).mapTo(mutableSetOf()) { it.idString }

    private suspend fun handleStoredTrack(track: TrackDetailsDto, limitMb: Int, failed: MutableSet<String>) {
        // Re-read after download so covers/http_cache added meanwhile are counted too
        val postLimit = effectiveReserveLimit(limitMb)
        val sizeAfter = reserve.entries.value[track.idString]?.sizeBytes ?: 0L
        if (sizeAfter > postLimit) {
            reserve.remove(track.idString)
            failed += track.idString
        } else {
            reserve.trimTo(postLimit, protectedIds())
        }
        if (reserve.has(track.idString)) onStored(track)
    }

    private companion object {
        const val TAG = "ReserveKeeper"
        const val STOP_GRACE_MS = 10_000L
        const val IDLE_MS = 60_000L
        const val BETWEEN_TRACKS_MS = 1_000L
        const val AFTER_FAILURE_MS = 30_000L
        const val MIN_FREE_BYTES = 128L * 1024L * 1024L
        const val MIN_FREE_DRIVE_BYTES = 64L * 1024L * 1024L
        const val PROTECTED_UPCOMING = 3
    }
}
