package com.korenskoy.yandexmusic.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.korenskoy.yandexmusic.data.dto.YandexRadioCardInfoDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioGenreDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioListenersDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStationDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStreamDto
import com.korenskoy.yandexmusic.data.repository.RadioRepository
import com.korenskoy.yandexmusic.domain.model.RadioCategory
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RadioLogosTest {

    @Test
    fun curatedYandexRadioStationsHaveValidSlugsAndHttpsLogos() {
        val curated = RadioRepository.curatedStations()
        assertTrue("expected >= 20 curated stations", curated.size >= 20)
        assertEquals("station ids must be unique", curated.size, curated.map { it.id }.toSet().size)
        for (station in curated) {
            assertTrue("id must not be blank", station.id.isNotBlank())
            assertTrue("streamSlug must not be blank for ${station.id}", station.streamSlug.isNotBlank())
            assertTrue("logo must be https for ${station.id}", station.logoUrl.startsWith("https://avatars.mds.yandex.net/"))
            assertTrue("name must not be blank", station.name.isNotBlank())
        }
    }

    @Test
    fun mapsYandexRadioStationDtoWithNormalizedLogoAndBrandColors() {
        val repo = RadioRepository(ApplicationProvider.getApplicationContext())
        val dto = YandexRadioStationDto(
            slug = "avtoradio",
            name = "Авторадио",
            cardInfo = YandexRadioCardInfoDto(
                logo = "avatars.mds.yandex.net/get-music-misc/28052/img.6a0629419125a3736bf500f5/%%",
                logoBackgroundColor = "#4B80C1"
            ),
            genres = listOf(YandexRadioGenreDto(slug = "pop", name = "Поп")),
            streams = listOf(
                YandexRadioStreamDto(
                    slug = "avtoradio-moscow-and-moscow-oblast",
                    shortSlug = "moscow-and-moscow-oblast",
                    frequency = JsonPrimitive(90.3),
                    availableFeatures = listOf("recently-played")
                )
            ),
            listeners = YandexRadioListenersDto(count = 547),
            userDefaultStreamSlug = "avtoradio-moscow-and-moscow-oblast"
        )
        val mapped = repo.mapDto(dto)
        assertNotNull(mapped)
        assertEquals("avtoradio", mapped!!.id)
        assertEquals("avtoradio-moscow-and-moscow-oblast", mapped.streamSlug)
        assertEquals("moscow-and-moscow-oblast", mapped.streamShortSlug)
        assertEquals("90.3 FM", mapped.frequency)
        assertEquals(RadioCategory.POPULAR, mapped.category)
        assertEquals("https://avatars.mds.yandex.net/get-music-misc/28052/img.6a0629419125a3736bf500f5/400x400", mapped.logoUrl)
        assertEquals(0xFF4B80C1L, mapped.brandColorStart)
        assertTrue(mapped.supportsRecentlyPlayed)
    }
}
