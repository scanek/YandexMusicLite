package com.korenskoy.yandexmusic.data.cache

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import coil3.SingletonImageLoader
import com.korenskoy.yandexmusic.domain.repository.SettingsRepository
import java.io.File

/**
 * Splits a single user-selected cache budget ([limitMb]) across all cache folders inside
 * [Context.getCacheDir]: covers (Coil), HTTP responses (OkHttp), lyrics, local artwork, updates,
 * crash-report attachments, and `road_reserve`. Pure; unit-tested.
 */
object CacheBudget {
    private const val MB = 1024L * 1024L
    const val MAX_COVERS_BYTES = 50L * MB
    const val MAX_HTTP_BYTES = 20L * MB
    private const val EXTRA_AUX_ALLOWANCE_BYTES = 5L * MB

    fun totalBytes(limitMb: Int): Long = limitMb.coerceAtLeast(0) * MB

    fun coversMaxBytes(limitMb: Int): Long = when {
        limitMb <= 0 -> 0L
        else -> (totalBytes(limitMb) / 5L).coerceIn(5L * MB, MAX_COVERS_BYTES)
    }

    fun httpMaxBytes(limitMb: Int): Long = when {
        limitMb <= 0 -> 0L
        else -> (totalBytes(limitMb) / 10L).coerceIn(2L * MB, MAX_HTTP_BYTES)
    }

    /** Combined ceiling for all auxiliary caches inside `cacheDir` so tracks still keep the majority. */
    fun auxMaxBytes(limitMb: Int): Long = when {
        limitMb <= 0 -> 0L
        else -> minOf(
            coversMaxBytes(limitMb) + httpMaxBytes(limitMb) + EXTRA_AUX_ALLOWANCE_BYTES,
            (totalBytes(limitMb) * 35L) / 100L
        )
    }

    /**
     * Remaining budget available for `road_reserve` so (`road_reserve` + auxiliary caches) fits inside [limitMb].
     * When the reserve lives on a removable drive, internal auxiliary caches do not eat into the drive's quota.
     */
    fun reserveLimitBytes(limitMb: Int, auxUsedBytes: Long, onDrive: Boolean): Long {
        val total = totalBytes(limitMb)
        if (total <= 0L) return 0L
        if (onDrive) return total
        return (total - auxUsedBytes.coerceAtLeast(0L)).coerceAtLeast(0L)
    }
}

/**
 * Tracks, trims, and clears auxiliary disk caches stored alongside `road_reserve` inside [Context.getCacheDir]:
 * covers (Coil), HTTP responses (OkHttp), lyrics, extracted local artwork, downloaded update APKs, and
 * temporary crash-report attachments. Downloaded tracks and `filesDir` data are never touched.
 */
object AppCacheCleaner {
    private const val TAG = "AppCacheCleaner"
    private const val BUDGET_PREFS = "cache_budget"
    private const val KEY_LIMIT_MB = "limit_mb"
    private const val ACTIVE_UPDATE_TMP = "YandexMusicLite_download.tmp"

    internal val AUX_CACHE_DIRS = listOf(
        "covers",
        "http_cache",
        "lyrics",
        "original_lyrics",
        "local_art",
        "updates",
        "reports"
    )

    // Plain file caches that can be trimmed oldest-first without disturbing Coil/OkHttp journals.
    private val TRIMMABLE_AUX_DIRS = listOf(
        "reports",
        "updates",
        "lyrics",
        "original_lyrics",
        "local_art"
    )

    /** Mirrors the chosen total cache limit so startup factories (Coil / OkHttp) can read it synchronously. */
    fun saveLimitMb(context: Context, limitMb: Int) {
        context.getSharedPreferences(BUDGET_PREFS, Context.MODE_PRIVATE)
            .edit { putInt(KEY_LIMIT_MB, limitMb.coerceAtLeast(0)) }
    }

    fun savedLimitMb(context: Context, fallback: Int = SettingsRepository.DEFAULT_ROAD_RESERVE_MB): Int =
        context.getSharedPreferences(BUDGET_PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_LIMIT_MB, fallback)
            .coerceAtLeast(0)

    /** Total bytes used by auxiliary caches inside [cacheDir]. Safe to call on an IO thread. */
    fun otherCacheBytes(cacheDir: File): Long = AUX_CACHE_DIRS.sumOf { name ->
        folderSize(File(cacheDir, name))
    }

    /** Total bytes used by auxiliary caches for [context]. Safe to call on an IO thread. */
    fun otherCacheBytes(context: Context): Long = otherCacheBytes(context.cacheDir)

    /**
     * Trims auxiliary caches inside [context.cacheDir] down to [maxAuxBytes]:
     * oldest files in plain caches go first (never touching an active update download temp file),
     * then `http_cache`, and finally Coil's `covers` cache if still over budget.
     */
    fun trimAuxiliaryTo(context: Context, maxAuxBytes: Long) {
        if (maxAuxBytes <= 0L) {
            clearOtherCaches(context)
            return
        }
        val cacheDir = context.cacheDir
        if (otherCacheBytes(cacheDir) <= maxAuxBytes) return
        trimPlainFiles(cacheDir, maxAuxBytes)
        if (otherCacheBytes(cacheDir) <= maxAuxBytes) return
        clearContents(File(cacheDir, "http_cache"))
        if (otherCacheBytes(cacheDir) <= maxAuxBytes) return
        clearCoilDiskCache(context)
        clearContents(File(cacheDir, "covers"))
    }

    /** Pure-directory overload of [trimAuxiliaryTo] for unit tests. */
    internal fun trimAuxiliaryTo(cacheDir: File, maxAuxBytes: Long) {
        if (maxAuxBytes <= 0L) {
            clearOtherCaches(cacheDir)
            return
        }
        if (otherCacheBytes(cacheDir) <= maxAuxBytes) return
        trimPlainFiles(cacheDir, maxAuxBytes)
        if (otherCacheBytes(cacheDir) <= maxAuxBytes) return
        clearContents(File(cacheDir, "http_cache"))
        if (otherCacheBytes(cacheDir) <= maxAuxBytes) return
        clearContents(File(cacheDir, "covers"))
    }

    /** Clears Coil's cover disk cache and all auxiliary cache directories inside [context.cacheDir]. */
    fun clearOtherCaches(context: Context) {
        clearCoilDiskCache(context)
        clearOtherCaches(context.cacheDir)
    }

    /** Deletes files inside [AUX_CACHE_DIRS] under [cacheDir] without touching `road_reserve` or `filesDir`. */
    fun clearOtherCaches(cacheDir: File) {
        AUX_CACHE_DIRS.forEach { name ->
            clearContents(File(cacheDir, name))
        }
    }

    /** Removes downloaded update APKs and temp files after an app update has completed. */
    fun clearStaleUpdates(context: Context) {
        clearContents(File(context.cacheDir, "updates"))
    }

    private fun trimPlainFiles(cacheDir: File, maxAuxBytes: Long) {
        var excess = otherCacheBytes(cacheDir) - maxAuxBytes
        if (excess <= 0L) return
        val candidates = TRIMMABLE_AUX_DIRS.flatMap { name ->
            val dir = File(cacheDir, name)
            if (!dir.exists()) {
                emptyList()
            } else {
                dir.walkTopDown()
                    .filter { it.isFile && it.name != ACTIVE_UPDATE_TMP }
                    .toList()
            }
        }.sortedBy { it.lastModified() }
        for (file in candidates) {
            if (excess <= 0L) break
            val size = file.length()
            if (file.delete()) excess -= size
        }
    }

    private fun clearCoilDiskCache(context: Context) {
        try {
            SingletonImageLoader.get(context).diskCache?.clear()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Coil disk cache unavailable during clear", e)
        }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return try {
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot measure ${dir.name}", e)
            0L
        }
    }

    private fun clearContents(dir: File) {
        if (!dir.exists()) return
        try {
            dir.listFiles()?.forEach { child ->
                child.deleteRecursively()
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot clear ${dir.name}", e)
        }
    }
}
