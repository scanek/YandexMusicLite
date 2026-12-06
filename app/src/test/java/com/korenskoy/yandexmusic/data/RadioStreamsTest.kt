package com.korenskoy.yandexmusic.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.korenskoy.yandexmusic.data.dto.RotorStationEntryDto
import com.korenskoy.yandexmusic.data.dto.RotorStationIdDto
import com.korenskoy.yandexmusic.data.dto.RotorStationMetaDto
import com.korenskoy.yandexmusic.data.player.PlaybackQueue
import com.korenskoy.yandexmusic.data.player.PlaylistSource
import com.korenskoy.yandexmusic.data.repository.RadioRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RadioStreamsTest {

    @Test
    fun networkSecurityConfigAllowsNoThirdPartyCleartextDomains() {
        val security = File("src/main/res/xml/network_security_config.xml").readText()
        assertFalse("third-party cleartext domains must be removed", security.contains("cleartextTrafficPermitted=\"true\""))
        assertTrue(security.contains("cleartextTrafficPermitted=\"false\""))
    }

    @Test
    fun mergedStationsKeepDashboardRecommendationsFirstAndDeduplicate() {
        val repo = RadioRepository(ApplicationProvider.getApplicationContext())
        val dash = listOf(
            RotorStationEntryDto(station = RotorStationMetaDto(id = RotorStationIdDto("activity", "driving"), name = "В дорогу"))
        )
        val all = listOf(
            RotorStationEntryDto(station = RotorStationMetaDto(id = RotorStationIdDto("activity", "driving"), name = "В дорогу")),
            RotorStationEntryDto(station = RotorStationMetaDto(id = RotorStationIdDto("genre", "pop"), name = "Поп"))
        )
        val merged = repo.mergeStations(dash, all)
        assertTrue(merged.first().isRecommended)
        assertTrue(merged.count { it.id == "activity:driving" } == 1)
    }

    @Test
    fun yandexRadioSourceFetchesMoreTracksAtQueueEnd() {
        assertTrue(PlaylistSource.RADIO.isWaveStream)
        assertTrue(PlaybackQueue.nextAction(5, 4, PlaylistSource.RADIO) is com.korenskoy.yandexmusic.data.player.NextAction.FetchMoreWave)
    }
}
