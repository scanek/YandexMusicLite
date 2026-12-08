package com.korenskoy.yandexmusic.data.repository

import com.korenskoy.yandexmusic.data.dto.YandexRadioRecentTrackDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Verifies extraction of currently playing track title and cover art from Yandex Radio recently-played items. */
class RadioNowPlayingTest {

    @Test
    fun parsesArtistTitleAndNormalizesYandexCover() {
        val dto = YandexRadioRecentTrackDto(
            trackId = "123",
            title = "Get Lucky",
            artist = "Daft Punk",
            yandexCover = "avatars.yandex.net/get-music-content/42/abc/%%",
            externalCover = "https://example.com/fallback.jpg"
        )
        val parsed = RadioRepository.parseRecentTrack(dto)
        assertEquals("Daft Punk — Get Lucky", parsed?.title)
        assertEquals("https://avatars.yandex.net/get-music-content/42/abc/400x400", parsed?.coverUri)
    }

    @Test
    fun fallsBackToExternalCoverWhenYandexCoverMissing() {
        val dto = YandexRadioRecentTrackDto(
            title = "Sunrise",
            artist = "",
            yandexCover = null,
            externalCover = "https://cdn.example.com/cover.png"
        )
        val parsed = RadioRepository.parseRecentTrack(dto)
        assertEquals("Sunrise", parsed?.title)
        assertEquals("https://cdn.example.com/cover.png", parsed?.coverUri)
    }

    @Test
    fun returnsNullWhenMetadataAndCoversAreEmpty() {
        val dto = YandexRadioRecentTrackDto(
            title = " ",
            artist = null,
            yandexCover = "",
            externalCover = null
        )
        assertNull(RadioRepository.parseRecentTrack(dto))
    }
}
