package com.korenskoy.yandexmusic.data.cache

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCacheCleanerTest {
    private val mb = 1024L * 1024L

    @Test
    fun measuresAndClearsOnlyAuxiliaryCacheDirs() {
        val root = Files.createTempDirectory("cache_cleaner_test").toFile()
        try {
            val covers = File(root, "covers").apply { mkdirs() }
            val http = File(root, "http_cache").apply { mkdirs() }
            val updates = File(root, "updates").apply { mkdirs() }
            val lyrics = File(root, "lyrics").apply { mkdirs() }
            val originalLyrics = File(root, "original_lyrics").apply { mkdirs() }
            val localArt = File(root, "local_art").apply { mkdirs() }
            val reports = File(root, "reports").apply { mkdirs() }
            val reserve = File(root, "road_reserve").apply { mkdirs() }

            File(covers, "a.bin").writeBytes(ByteArray(120))
            File(http, "b.bin").writeBytes(ByteArray(80))
            File(updates, "YandexMusicLite.apk").writeBytes(ByteArray(200))
            File(lyrics, "1.lrc").writeBytes(ByteArray(10))
            File(originalLyrics, "2.lrc").writeBytes(ByteArray(10))
            File(localArt, "3.jpg").writeBytes(ByteArray(30))
            File(reports, "crash.txt").writeBytes(ByteArray(50))
            val keptReserveFile = File(reserve, "track.audio").apply { writeBytes(ByteArray(500)) }

            assertEquals(500L, AppCacheCleaner.otherCacheBytes(root))

            AppCacheCleaner.clearOtherCaches(root)

            assertEquals(0L, AppCacheCleaner.otherCacheBytes(root))
            assertTrue("road_reserve must be cleared separately by RoadReserve.clear()", keptReserveFile.exists())
            assertFalse(File(updates, "YandexMusicLite.apk").exists())
            assertFalse(File(covers, "a.bin").exists())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun cacheBudgetSplitsTotalLimitCleanly() {
        assertEquals(0L, CacheBudget.auxMaxBytes(0))
        assertEquals(0L, CacheBudget.reserveLimitBytes(0, 10L * mb, onDrive = false))

        assertEquals(20L * mb, CacheBudget.coversMaxBytes(100))
        assertEquals(10L * mb, CacheBudget.httpMaxBytes(100))
        assertEquals(35L * mb, CacheBudget.auxMaxBytes(100))
        assertEquals(72L * mb, CacheBudget.reserveLimitBytes(100, 28L * mb, onDrive = false))
        assertEquals(100L * mb, CacheBudget.reserveLimitBytes(100, 28L * mb, onDrive = true))

        assertEquals(40L * mb, CacheBudget.coversMaxBytes(200))
        assertEquals(20L * mb, CacheBudget.httpMaxBytes(200))
        assertEquals(65L * mb, CacheBudget.auxMaxBytes(200))

        assertEquals(50L * mb, CacheBudget.coversMaxBytes(1024))
        assertEquals(20L * mb, CacheBudget.httpMaxBytes(1024))
        assertEquals(75L * mb, CacheBudget.auxMaxBytes(1024))
        assertEquals(0L, CacheBudget.reserveLimitBytes(100, 120L * mb, onDrive = false))
    }

    @Test
    fun trimAuxiliaryRemovesOldestPlainFilesAndSparesActiveUpdateTmp() {
        val root = Files.createTempDirectory("cache_trim_test").toFile()
        try {
            val lyrics = File(root, "lyrics").apply { mkdirs() }
            val updates = File(root, "updates").apply { mkdirs() }
            val reserve = File(root, "road_reserve").apply { mkdirs() }

            val oldest = File(lyrics, "old.lrc").apply {
                writeBytes(ByteArray(100))
                setLastModified(1_000L)
            }
            val newest = File(lyrics, "new.lrc").apply {
                writeBytes(ByteArray(100))
                setLastModified(5_000L)
            }
            val activeTmp = File(updates, "YandexMusicLite_download.tmp").apply {
                writeBytes(ByteArray(100))
                setLastModified(500L)
            }
            val reserveFile = File(reserve, "track.audio").apply { writeBytes(ByteArray(500)) }

            AppCacheCleaner.trimAuxiliaryTo(root, maxAuxBytes = 200L)

            assertFalse("oldest plain cache file should be evicted first", oldest.exists())
            assertTrue("newer file should remain once under budget", newest.exists())
            assertTrue("active APK download temp file must be preserved", activeTmp.exists())
            assertTrue("road_reserve must remain untouched", reserveFile.exists())
            assertEquals(200L, AppCacheCleaner.otherCacheBytes(root))
        } finally {
            root.deleteRecursively()
        }
    }
}
