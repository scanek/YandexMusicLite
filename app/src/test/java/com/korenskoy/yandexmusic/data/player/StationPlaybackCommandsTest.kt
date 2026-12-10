package com.korenskoy.yandexmusic.data.player

import android.app.Application
import android.os.Bundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The station a radio widget's press asks for travels in the command's args. It was once put into the command itself
 * and read from the args: every press silently played "the last station" (the one already playing) instead of the
 * pressed one — the preset buttons did nothing.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StationPlaybackCommandsTest {

    @Test
    fun theStationTravelsInTheCommandsArgs() {
        val args = StationPlaybackCommands.stationArgs("europa-plus")
        assertEquals("europa-plus", StationPlaybackCommands.stationIdOf(args))
        assertTrue("the command itself carries no station", StationPlaybackCommands.PLAY_STATION.customExtras.isEmpty())
        assertEquals(StationPlaybackCommands.FOR_PLAY_STATION, StationPlaybackCommands.PLAY_STATION.customAction)
    }

    @Test
    fun noStationMeansTheLastOne() {
        assertEquals("", StationPlaybackCommands.stationIdOf(StationPlaybackCommands.stationArgs(null)))
        assertEquals("", StationPlaybackCommands.stationIdOf(StationPlaybackCommands.stationArgs("")))
        // A command that arrived without args must not be read as "station 0" or crash
        assertEquals("", StationPlaybackCommands.stationIdOf(Bundle.EMPTY))
    }

    @Test
    fun theArgsAreIndependentOfTheCommand() {
        val europe = StationPlaybackCommands.stationArgs("europa-plus")
        val autoradio = StationPlaybackCommands.stationArgs("avtoradio")
        assertEquals("europa-plus", StationPlaybackCommands.stationIdOf(europe))
        assertEquals("avtoradio", StationPlaybackCommands.stationIdOf(autoradio))
    }
}
