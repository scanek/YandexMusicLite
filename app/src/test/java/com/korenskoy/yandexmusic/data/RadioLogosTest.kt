package com.korenskoy.yandexmusic.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.korenskoy.yandexmusic.data.dto.RotorStationDataDto
import com.korenskoy.yandexmusic.data.dto.RotorStationEntryDto
import com.korenskoy.yandexmusic.data.dto.RotorStationIconDto
import com.korenskoy.yandexmusic.data.dto.RotorStationIdDto
import com.korenskoy.yandexmusic.data.dto.RotorStationMetaDto
import com.korenskoy.yandexmusic.data.repository.RadioRepository
import com.korenskoy.yandexmusic.domain.model.RadioCategory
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
    fun curatedYandexRadioStationsHaveValidRotorIdsAndUniqueNames() {
        val curated = RadioRepository.curatedStations()
        assertTrue("expected >= 20 curated stations", curated.size >= 20)
        assertEquals("station ids must be unique", curated.size, curated.map { it.id }.toSet().size)
        for (station in curated) {
            assertTrue("rotor id must be type:tag (${station.id})", station.id.contains(":"))
            assertTrue("name must not be blank", station.name.isNotBlank())
        }
    }

    @Test
    fun mapsYandexRotorStationDtoWithIconUrlAndBrandGradient() {
        val repo = RadioRepository(ApplicationProvider.getApplicationContext())
        val dto = RotorStationEntryDto(
            station = RotorStationMetaDto(
                id = RotorStationIdDto(type = "genre", tag = "rusrock"),
                name = "Русский рок",
                icon = RotorStationIconDto(
                    backgroundColor = "#FF6665",
                    imageUrl = "avatars.yandex.net/get-music-misc/34161/rotor-genre-rusrock-icon/%%"
                )
            ),
            data = RotorStationDataDto(description = "Классика русского рока")
        )
        val mapped = repo.mapDto(dto, recommended = true)
        assertNotNull(mapped)
        mapped!!
        assertEquals("genre:rusrock", mapped.id)
        assertEquals("Русский рок", mapped.name)
        assertEquals("Классика русского рока", mapped.subtitle)
        assertEquals(RadioCategory.GENRES, mapped.category)
        assertTrue(mapped.isRecommended)
        assertEquals("https://avatars.yandex.net/get-music-misc/34161/rotor-genre-rusrock-icon/400x400", mapped.logoUrl)
        assertEquals(0xFFFF6665L, mapped.brandColorStart)
    }
}
