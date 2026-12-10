package com.korenskoy.yandexmusic.data.player

import android.os.Bundle
import androidx.media3.session.SessionCommand

/**
 * A station asked for from outside the app: the radio widget's presets. A media item cannot carry a live station,
 * so the station travels as a custom session command from the widget to [MusicService], which starts it.
 *
 * The station id travels in the command's **args** (see [stationArgs]), never in the command itself: the command is
 * also what the session offers to its controllers, and a command is matched by its action only. Reading the id from
 * the wrong bundle was a real bug: every press silently played "the last station" instead of the one pressed.
 */
object StationPlaybackCommands {
    /** The action of "play this station"; the id is in the args ([EXTRA_STATION_ID]), empty means "the last station". */
    const val FOR_PLAY_STATION = "com.korenskoy.yandexmusic.PLAY_STATION"

    const val EXTRA_STATION_ID = "station_id"

    /** The command to offer a controller and to send: it carries no station, the args do. */
    val PLAY_STATION: SessionCommand = SessionCommand(FOR_PLAY_STATION, Bundle.EMPTY)

    /** The args of a press on [stationId]; a null id asks for the last station. */
    fun stationArgs(stationId: String?): Bundle =
        Bundle().apply { putString(EXTRA_STATION_ID, stationId.orEmpty()) }

    /** The station a received [PLAY_STATION] asks for; blank means "the last station". */
    fun stationIdOf(args: Bundle): String = args.getString(EXTRA_STATION_ID).orEmpty()
}
