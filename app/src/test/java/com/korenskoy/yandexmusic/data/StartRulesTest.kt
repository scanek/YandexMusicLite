package com.korenskoy.yandexmusic.data

import com.korenskoy.yandexmusic.data.player.StartRules
import com.korenskoy.yandexmusic.data.player.StartRules.Start
import com.korenskoy.yandexmusic.domain.model.StartMusic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * «Музыка при запуске» and the car's Bluetooth: what starts when the app opens. The ViewModel and
 * BluetoothAutoplay only carry these decisions out, so the matrix is checked here without a player.
 */
class StartRulesTest {

    private fun start(
        mode: StartMusic,
        waveActive: Boolean = false,
        hasTrack: Boolean = false,
        trackIsRadio: Boolean = false,
        hasLastStation: Boolean = false
    ) = StartRules.start(mode, waveActive, hasTrack, trackIsRadio, hasLastStation)

    @Test
    fun offStartsNothing() {
        assertEquals(Start.NOTHING, start(StartMusic.OFF))
        // Whatever the session brought back: "Не включать" means nothing plays
        assertEquals(Start.NOTHING, start(StartMusic.OFF, waveActive = true, hasTrack = true, hasLastStation = true))
        assertEquals(Start.NOTHING, start(StartMusic.OFF, hasTrack = true, trackIsRadio = true, hasLastStation = true))
    }

    @Test
    fun wavePlaysOnWhereItWasOrStartsAfresh() {
        // The restored session is the wave itself (or a track of it): it plays on
        assertEquals(Start.RESUME, start(StartMusic.WAVE, waveActive = true, hasTrack = true))
        // Anything else restored — a station or a collection — is replaced by the wave
        assertEquals(Start.WAVE, start(StartMusic.WAVE, hasTrack = true, trackIsRadio = true))
        assertEquals(Start.WAVE, start(StartMusic.WAVE, hasTrack = true))
        assertEquals(Start.WAVE, start(StartMusic.WAVE))
    }

    @Test
    fun radioPlaysOnTheStationOrSwitchesToIt() {
        // The session brought back a live station: it reconnects instead of jumping to another one
        assertEquals(Start.RESUME, start(StartMusic.RADIO, hasTrack = true, trackIsRadio = true))
        // An ordinary track restored: the radio replaces it
        assertEquals(Start.RADIO, start(StartMusic.RADIO, hasTrack = true))
        assertEquals(Start.RADIO, start(StartMusic.RADIO, hasLastStation = true))
        assertEquals(Start.RADIO, start(StartMusic.RADIO))
        // A wave of the session is not the radio
        assertEquals(Start.RADIO, start(StartMusic.RADIO, waveActive = true, hasTrack = true))
    }

    @Test
    fun continueResumesTheStationItWas() {
        // A restored station of any kind — a track, the wave or the radio — is what "Продолжить" continues
        assertEquals(Start.RESUME, start(StartMusic.CONTINUE, hasTrack = true))
        assertEquals(Start.RESUME, start(StartMusic.CONTINUE, hasTrack = true, trackIsRadio = true))
        assertEquals(Start.RESUME, start(StartMusic.CONTINUE, waveActive = true, hasTrack = true))
        // Nothing restored, but a station played before: that station is what goes on
        assertEquals(Start.RADIO, start(StartMusic.CONTINUE, hasLastStation = true))
        // Nothing at all: the wave, as before
        assertEquals(Start.WAVE, start(StartMusic.CONTINUE))
    }

    @Test
    fun bluetoothBringsTheConfiguredSource() {
        val wave = StartRules.onBluetooth(StartMusic.WAVE, waveActive = false, radioActive = false)
        assertEquals(Start.WAVE, wave)
        // The wave is already the one that plays (paused): it goes on, not afresh
        assertEquals(Start.RESUME, StartRules.onBluetooth(StartMusic.WAVE, waveActive = true, radioActive = false))

        assertEquals(Start.RADIO, StartRules.onBluetooth(StartMusic.RADIO, waveActive = false, radioActive = false))
        // A station is what plays (paused): the same one goes on
        assertEquals(Start.RESUME, StartRules.onBluetooth(StartMusic.RADIO, waveActive = false, radioActive = true))

        // "Продолжить" and "Не включать" never switch the source, whatever is restored
        assertEquals(Start.RESUME, StartRules.onBluetooth(StartMusic.CONTINUE, waveActive = false, radioActive = false))
        assertEquals(Start.RESUME, StartRules.onBluetooth(StartMusic.OFF, waveActive = false, radioActive = false))
        assertEquals(Start.RESUME, StartRules.onBluetooth(StartMusic.CONTINUE, waveActive = true, radioActive = true))
    }

    @Test
    fun everyEnabledModeStartsSomething() {
        for (mode in StartMusic.entries) {
            for (waveActive in listOf(false, true)) {
                for (hasTrack in listOf(false, true)) {
                    for (trackIsRadio in listOf(false, true)) {
                        for (hasLastStation in listOf(false, true)) {
                            val decision = start(mode, waveActive, hasTrack, trackIsRadio, hasLastStation)
                            if (mode == StartMusic.OFF) {
                                assertEquals("OFF must never start", Start.NOTHING, decision)
                            } else {
                                assertNotEquals("«$mode» must start something", Start.NOTHING, decision)
                            }
                        }
                    }
                }
            }
        }
    }
}
