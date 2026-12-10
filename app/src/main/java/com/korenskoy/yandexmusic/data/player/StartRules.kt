package com.korenskoy.yandexmusic.data.player

import com.korenskoy.yandexmusic.domain.model.StartMusic

/**
 * What «Музыка при запуске» starts: the app opening, and the car's Bluetooth coming. Pure; unit-tested
 * (the ViewModel and [BluetoothAutoplay] only carry the decision out).
 */
object StartRules {

    /** What the setting asks for, once the session is back and already playing music is left alone. */
    enum class Start { NOTHING, RESUME, WAVE, RADIO }

    /**
     * The app has opened.
     *
     * @param mode «Музыка при запуске»
     * @param waveActive My Wave plays (paused) and would go on from where it was
     * @param hasTrack the restored session has a track: a song, a wave track or a station
     * @param trackIsRadio the restored track is a live station
     * @param hasLastStation a station played before: «Продолжить» with nothing restored starts it
     */
    fun start(
        mode: StartMusic,
        waveActive: Boolean,
        hasTrack: Boolean,
        trackIsRadio: Boolean,
        hasLastStation: Boolean
    ): Start = when {
        mode == StartMusic.OFF -> Start.NOTHING
        mode == StartMusic.WAVE -> if (waveActive) Start.RESUME else Start.WAVE
        // «Радио» plays on when a station is what the session brought back; otherwise it switches to the radio
        mode == StartMusic.RADIO -> if (trackIsRadio) Start.RESUME else Start.RADIO
        // «Продолжить»: the session — a song, the wave or the station it was; nothing of it left: the last station, else the wave
        hasTrack -> Start.RESUME
        hasLastStation -> Start.RADIO
        else -> Start.WAVE
    }

    /**
     * The car's Bluetooth audio has just appeared: «Моя волна» and «Радио» bring their own source,
     * «Продолжить» and «Не включать» go on with what the session has (the Bluetooth autoplay switch decides
     * whether anything starts at all).
     */
    fun onBluetooth(mode: StartMusic, waveActive: Boolean, radioActive: Boolean): Start = when (mode) {
        StartMusic.WAVE -> if (waveActive) Start.RESUME else Start.WAVE
        StartMusic.RADIO -> if (radioActive) Start.RESUME else Start.RADIO
        StartMusic.OFF, StartMusic.CONTINUE -> Start.RESUME
    }
}
