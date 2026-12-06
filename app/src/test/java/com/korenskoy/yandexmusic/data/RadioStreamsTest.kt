package com.korenskoy.yandexmusic.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.korenskoy.yandexmusic.data.dto.YandexRadioGenreDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioListenersDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStationDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStreamDto
import com.korenskoy.yandexmusic.data.network.YandexRadioApi
import com.korenskoy.yandexmusic.data.player.NextAction
import com.korenskoy.yandexmusic.data.player.PlaybackQueue
import com.korenskoy.yandexmusic.data.player.PlaylistSource
import com.korenskoy.yandexmusic.data.repository.RadioRepository
import com.korenskoy.yandexmusic.domain.model.RadioCategory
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
}
