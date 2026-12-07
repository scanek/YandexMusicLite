package com.korenskoy.yandexmusic.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.korenskoy.yandexmusic.data.dto.YandexRadioGenreDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioListenersDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioRecentlyPlayedDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStationDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStationsPageDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStreamDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStreamUrlDto
import com.korenskoy.yandexmusic.data.network.YandexRadioApi
import com.korenskoy.yandexmusic.data.player.NextAction
import com.korenskoy.yandexmusic.data.player.PlaybackQueue
import com.korenskoy.yandexmusic.data.player.PlaylistSource
import com.korenskoy.yandexmusic.data.repository.RadioRepository
import com.korenskoy.yandexmusic.domain.model.RadioCategory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RadioStreamsTest {

    @Test
    fun yandexRadioBackendUsesHttpsYandexHost() {
        assertTrue(YandexRadioApi.BASE_URL.startsWith("https://radio.api.music.yandex.net/"))
    }

    @Test
    fun mergedStationsPrioritizeForYouAndDeduplicate() {
        val repo = RadioRepository(ApplicationProvider.getApplicationContext())
        val forYou = listOf(
            YandexRadioStationDto(
                slug = "europa-plus",
                name = "Европа Плюс",
                streams = listOf(YandexRadioStreamDto(slug = "europa-plus-moscow", shortSlug = "moscow")),
                listeners = YandexRadioListenersDto(count = 1100)
            )
        )
        val all = listOf(
            YandexRadioStationDto(
                slug = "europa-plus",
                name = "Европа Плюс",
                streams = listOf(YandexRadioStreamDto(slug = "europa-plus-moscow", shortSlug = "moscow")),
                listeners = YandexRadioListenersDto(count = 1100)
            ),
            YandexRadioStationDto(
                slug = "record",
                name = "Радио Рекорд",
                genres = listOf(YandexRadioGenreDto(slug = "electronic")),
                streams = listOf(YandexRadioStreamDto(slug = "record-moscow-and-moscow-oblast", frequency = JsonPrimitive(88.9))),
                listeners = YandexRadioListenersDto(count = 737)
            )
        )
        val merged = repo.mergeStations(forYou, all)
        assertEquals(2, merged.size)
        assertEquals("europa-plus", merged.first().id)
        assertEquals(RadioCategory.DANCE, merged[1].category)
    }

    @Test
    fun genresMapIntoCarRadioCategoriesCleanly() {
        assertEquals(RadioCategory.DANCE, RadioCategory.fromGenres(listOf("electronic", "house")))
        assertEquals(RadioCategory.ROCK, RadioCategory.fromGenres(listOf("russian-rock")))
        assertEquals(RadioCategory.RETRO, RadioCategory.fromGenres(listOf("chanson")))
        assertEquals(RadioCategory.RELAX, RadioCategory.fromGenres(listOf("smooth-jazz")))
        assertEquals(RadioCategory.TALK, RadioCategory.fromGenres(listOf("news", "talk")))
        assertEquals(RadioCategory.POPULAR, RadioCategory.fromGenres(listOf("pop")))
    }

    @Test
    fun streamDtoFormatsFrequenciesAndHandlesNulls() {
        assertEquals("90.3 FM", YandexRadioStreamDto(slug = "s", frequency = JsonPrimitive(90.3)).frequencyLabel)
        assertEquals("98 FM", YandexRadioStreamDto(slug = "s", frequency = JsonPrimitive(98.0)).frequencyLabel)
        assertNull(YandexRadioStreamDto(slug = "s", frequency = null).frequencyLabel)
    }

    @Test
    fun liveRadioDoesNotUseWaveQueueOrRepeatShuffle() {
        assertFalse(PlaybackQueue.supportsRepeatAndShuffle(PlaylistSource.RADIO, isRadio = true))
        assertTrue(PlaybackQueue.nextAction(1, 0, PlaylistSource.RADIO) !is NextAction.FetchMoreWave)
    }

    @Test
    fun parsesLiveYandexRadioJsonPayloads() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }
        val pageJson = """
            {
              "stations": [
                {
                  "slug": "avtoradio",
                  "name": "Авторадио",
                  "cardInfo": {"logo": "avatars.mds.yandex.net/get-music-misc/28052/img/%%", "logoBackgroundColor": "#4B80C1"},
                  "genres": [{"slug": "pop", "name": "Поп"}],
                  "streams": [{"slug": "avtoradio-moscow-and-moscow-oblast", "shortSlug": "moscow-and-moscow-oblast", "frequency": 90.3}],
                  "listeners": {"type": "exact", "count": 547},
                  "userDefaultStreamSlug": "avtoradio-moscow-and-moscow-oblast"
                }
              ],
              "hasNext": true,
              "continueFrom": "cursor_1"
            }
        """.trimIndent()
        val page = json.decodeFromString<YandexRadioStationsPageDto>(pageJson)
        assertTrue(page.hasNext)
        assertEquals("cursor_1", page.continueFrom)
        assertEquals(1, page.stations.size)
        assertEquals("90.3 FM", page.stations.first().streams.first().frequencyLabel)

        val streamUrl = json.decodeFromString<YandexRadioStreamUrlDto>(
            """{"url":"https://strm.yandex.ru/live/1/master.m3u8","episodeId":"episode/123"}"""
        )
        assertEquals("https://strm.yandex.ru/live/1/master.m3u8", streamUrl.url)

        val recent = json.decodeFromString<YandexRadioRecentlyPlayedDto>(
            """{"tracks":[{"track":{"trackId":"t1","title":"Test My Luck","artist":"Purple Disco Machine"},"timestamp":1700000000}]}"""
        )
        assertEquals("Purple Disco Machine", recent.tracks.first().track?.artist)
        assertEquals("Test My Luck", recent.tracks.first().track?.title)
    }
}
