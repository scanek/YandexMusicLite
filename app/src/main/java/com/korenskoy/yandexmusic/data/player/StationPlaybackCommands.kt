package com.korenskoy.yandexmusic.data.player

import android.os.Bundle
import androidx.media3.session.SessionCommand

/**
 * A station asked for from outside the app: the radio widget's presets. A media item cannot carry a live station,
 * so the station travels as a custom session command from the widget to [MusicService], which starts it.
 */
object StationPlaybackCommands {
    /** The command of "play this station"; the id is in [EXTRA_STATION_ID], empty means "the last station". */
    const val FOR_PLAY_STATION = "com.korenskoy.yandexmusic.PLAY_STATION"

    const val EXTRA_STATION_ID = "station_id"

    /** The command to offer a controller: the same one, without a station. */
    val PLAY_STATION: SessionCommand = SessionCommand(FOR_PLAY_STATION, Bundle.EMPTY)

    /** A press of a station in the radio widget. */
    fun playStation(stationId: String): SessionCommand =
        SessionCommand(FOR_PLAY_STATION, Bundle().apply { putString(EXTRA_STATION_ID, stationId) })
}
