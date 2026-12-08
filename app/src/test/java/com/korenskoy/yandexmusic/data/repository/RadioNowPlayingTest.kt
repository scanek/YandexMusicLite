package com.korenskoy.yandexmusic.data.repository

import com.korenskoy.yandexmusic.data.dto.YandexRadioRecentTrackDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioShowDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioWidgetDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioWidgetsResponseDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies extraction of live track/show metadata and reset signals from Yandex Radio widgets and recently-played. */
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

    @Test
    fun widgetPrefersMusicTrackAndPreservesPollAfterMs() {
        val response = YandexRadioWidgetsResponseDto(
            pollAfterMs = 15_000L,
            widgets = listOf(
                YandexRadioWidgetDto(
                    type = "show",
                    show = YandexRadioShowDto(name = "Morning Show", imageUrl = "avatars.mds.yandex.net/get-music-misc/1/%%")
                ),
                YandexRadioWidgetDto(
                    type = "music_track",
                    track = YandexRadioRecentTrackDto(
                        title = "Blinding Lights",
                        artist = "The Weeknd",
                        yandexCover = "avatars.yandex.net/get-music-content/9/xyz/%%"
                    )
                )
            )
        )
        val parsed = RadioRepository.parseWidgetResponse(response)
        assertEquals("The Weeknd — Blinding Lights", parsed.title)
        assertEquals("https://avatars.yandex.net/get-music-content/9/xyz/400x400", parsed.coverUri)
        assertEquals(15_000L, parsed.pollAfterMs)
        assertTrue(parsed.isAuthoritative)
    }

    @Test
    fun widgetFallsBackToShowWhenNoMusicTrack() {
        val response = YandexRadioWidgetsResponseDto(
            pollAfterMs = 60_000L,
            widgets = listOf(
                YandexRadioWidgetDto(
                    type = "show",
                    show = YandexRadioShowDto(name = "Play Box", imageUrl = "avatars.mds.yandex.net/get-music-misc/7/abc/%%")
                )
            )
        )
        val parsed = RadioRepository.parseWidgetResponse(response)
        assertEquals("Play Box", parsed.title)
        assertEquals("https://avatars.mds.yandex.net/get-music-misc/7/abc/400x400", parsed.coverUri)
        assertEquals(60_000L, parsed.pollAfterMs)
        assertTrue(parsed.isAuthoritative)
    }

    @Test
    fun emptyOrAdWidgetClearsStalePreviousTrackAuthoritatively() {
        val emptyResponse = YandexRadioWidgetsResponseDto(pollAfterMs = 3_000L, widgets = emptyList())
        val parsedEmpty = RadioRepository.parseWidgetResponse(emptyResponse)
        assertNull(parsedEmpty.title)
        assertNull(parsedEmpty.coverUri)
        assertEquals(3_000L, parsedEmpty.pollAfterMs)
        assertTrue(parsedEmpty.isAuthoritative)

        val adResponse = YandexRadioWidgetsResponseDto(
            pollAfterMs = 4_000L,
            widgets = listOf(YandexRadioWidgetDto(type = "ads"))
        )
        val parsedAd = RadioRepository.parseWidgetResponse(adResponse)
        assertNull(parsedAd.title)
        assertNull(parsedAd.coverUri)
        assertTrue(parsedAd.isAuthoritative)
    }
}
