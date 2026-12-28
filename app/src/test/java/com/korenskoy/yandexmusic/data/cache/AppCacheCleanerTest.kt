package com.korenskoy.yandexmusic.data.cache

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCacheCleanerTest {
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
}
