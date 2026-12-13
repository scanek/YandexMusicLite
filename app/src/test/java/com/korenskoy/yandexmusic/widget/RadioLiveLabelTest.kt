package com.korenskoy.yandexmusic.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The live line of a station and the calm cut of a line the widget does not scroll: the radio sends one string for
 * the song, its artist or a show's name, and the widget has to show it whole rather than tear it with a ticker.
 */
class RadioLiveLabelTest {

    @Test
    fun aSongIsSplitIntoItsArtistAndTitle() {
        val live = parseRadioLive("Daft Punk — Get Lucky")
        assertEquals("Get Lucky", live.title)
        assertEquals("Daft Punk", live.artist)
        assertNull(live.frequency)

        val hyphen = parseRadioLive("Bi-2 - Полковнику никто не пишет")
        assertEquals("Полковнику никто не пишет", hyphen.title)
        assertEquals("Bi-2", hyphen.artist)

        val enDash = parseRadioLive("Кино – Звезда по имени Солнце")
        assertEquals("Звезда по имени Солнце", enDash.title)
        assertEquals("Кино", enDash.artist)
    }

    @Test
    fun lineSubtitleKeepsWholeArtistWhenTight() {
        assertEquals(
            "Daft Punk · Европа Плюс",
            radioLineSubtitle("Daft Punk", "Европа Плюс", "Прямой эфир", maxChars = 30)
        )
        assertEquals(
            "Daft Punk",
            radioLineSubtitle("Daft Punk", "Европа Плюс", "Прямой эфир", maxChars = 14)
        )
        assertEquals(
            "Европа Плюс",
            radioLineSubtitle(null, "Европа Плюс", "Прямой эфир", maxChars = 20)
        )
    }

    @Test
    fun aDashInTheTitleStaysInTheTitle() {
        val live = parseRadioLive("Кино — Группа крови — ремикс")
        assertEquals("Группа крови — ремикс", live.title)
        assertEquals("Кино", live.artist)
    }

    @Test
    fun aShowNameIsTheWholeLine() {
        val live = parseRadioLive("Утреннее шоу")
        assertEquals("Утреннее шоу", live.title)
        assertNull(live.artist)
    }

    @Test
    fun theStationsOwnLineIsItsFrequencyNotASong() {
        val live = parseRadioLive("106.2 FM • HLS AAC")
        assertNull(live.title)
        assertNull(live.artist)
        assertEquals("106.2 FM", live.frequency)
    }

    @Test
    fun nothingToSay() {
        assertEquals(RadioLive(null, null, null), parseRadioLive(null))
        assertEquals(RadioLive(null, null, null), parseRadioLive("   "))
    }

    @Test
    fun onlyAStationGetsLiveWords() {
        val station = com.korenskoy.yandexmusic.data.dto.TrackDetailsDto(
            id = kotlinx.serialization.json.JsonPrimitive("radio_europa-plus"),
            title = "Европа Плюс",
            artists = listOf(com.korenskoy.yandexmusic.data.dto.ArtistDto(name = "Daft Punk — Get Lucky")),
            isRadio = true
        )
        assertEquals("Get Lucky", widgetLive(station).title)
        assertNull("a track has no live words", widgetLive(station.copy(isRadio = false)).title)
        assertNull(widgetLive(null).title)
    }

    @Test
    fun aCalmCutEndsWithAnEllipsisAndKeepsWholeWords() {
        assertEquals("Get Lucky", fitWords("Get Lucky", maxChars = 20))
        val cut = fitWords("Daft Punk — Get Lucky (Radio Edit)", maxChars = 12)
        assertTrue("$cut is cut", cut.endsWith("…"))
        assertTrue("$cut is short enough", cut.length <= 12)
        assertTrue("$cut keeps whole words", !cut.removeSuffix("…").endsWith(" "))

        // A line with no spaces is cut where it has to be
        val longWord = fitWords("Supercalifragilisticexpialidocious", maxChars = 10)
        assertEquals(10, longWord.length)
        assertTrue(longWord.endsWith("…"))

        // Two lines get two lines' worth of room
        val twoLines = fitWords("Daft Punk — Get Lucky (Radio Edit)", maxChars = 12, lines = 2)
        assertTrue(twoLines.length > 12 && twoLines.length <= 24)
    }
}
