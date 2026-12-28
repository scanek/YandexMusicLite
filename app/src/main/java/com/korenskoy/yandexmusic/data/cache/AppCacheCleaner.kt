package com.korenskoy.yandexmusic.data.cache

import android.content.Context
import android.util.Log
import coil3.SingletonImageLoader
import java.io.File

/**
 * Tracks and clears auxiliary disk caches stored alongside `road_reserve` inside [Context.getCacheDir]:
 * covers (Coil), HTTP responses (OkHttp), lyrics, extracted local artwork, downloaded update APKs, and
 * temporary crash-report attachments. Downloaded tracks and `filesDir` data are never touched.
 */
object AppCacheCleaner {
    private const val TAG = "AppCacheCleaner"

    internal val AUX_CACHE_DIRS = listOf(
        "covers",
        "http_cache",
        "lyrics",
        "original_lyrics",
        "local_art",
        "updates",
        "reports"
    )

    /** Total bytes used by auxiliary caches inside [cacheDir]. Safe to call on an IO thread. */
    fun otherCacheBytes(cacheDir: File): Long = AUX_CACHE_DIRS.sumOf { name ->
        folderSize(File(cacheDir, name))
    }

    /** Total bytes used by auxiliary caches for [context]. Safe to call on an IO thread. */
    fun otherCacheBytes(context: Context): Long = otherCacheBytes(context.cacheDir)

    /** Clears Coil's cover disk cache and all auxiliary cache directories inside [context.cacheDir]. */
    fun clearOtherCaches(context: Context) {
        try {
            SingletonImageLoader.get(context).diskCache?.clear()
        } catch (e: IllegalStateException) {
            Log.w(TAG, "Coil disk cache unavailable during clear", e)
        }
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
