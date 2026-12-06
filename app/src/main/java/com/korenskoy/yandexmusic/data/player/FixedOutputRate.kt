package com.korenskoy.yandexmusic.data.player

import android.content.Context
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Resamples each player's PCM output to the device mixer's native sample rate (e.g. 48 kHz on head units).
 * Both ExoPlayers then emit the exact same format to the Android mixer, avoiding system-side resampling
 * artifacts and format switches across tracks and crossfades.
 */
@OptIn(UnstableApi::class)
class FixedOutputRate(val mixerRateHz: Int) {

    val targetRateHz: Int get() = mixerRateHz

    fun newResampler(): AudioProcessor = Resampler(this)

    private class Resampler(private val owner: FixedOutputRate) : AudioProcessor {
        private val sonic = SonicAudioProcessor()

        override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            sonic.setOutputSampleRateHz(owner.targetRateHz)
            return sonic.configure(inputAudioFormat)
        }

        override fun isActive(): Boolean = sonic.isActive
        override fun queueInput(inputBuffer: ByteBuffer) = sonic.queueInput(inputBuffer)
        override fun queueEndOfStream() = sonic.queueEndOfStream()
        override fun getOutput(): ByteBuffer = sonic.output
        override fun isEnded(): Boolean = sonic.isEnded
        override fun getDurationAfterProcessorApplied(durationUs: Long): Long =
            sonic.getDurationAfterProcessorApplied(durationUs)

        @Deprecated("Media3 keeps both flush variants")
        @Suppress("OVERRIDE_DEPRECATION")
        override fun flush() = sonic.flush(AudioProcessor.StreamMetadata.DEFAULT)

        override fun flush(streamMetadata: AudioProcessor.StreamMetadata) = sonic.flush(streamMetadata)
        override fun reset() = sonic.reset()
    }

    companion object {
        const val OUTPUT_BUFFER_US = 300_000
        const val FALLBACK_RATE_HZ = 48_000

        /** Device mixer's native sample rate, falling back to 48 kHz when unreported. */
        fun mixerRate(context: Context): Int {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            return am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
                ?.takeIf { it > 0 } ?: FALLBACK_RATE_HZ
        }
    }
}
