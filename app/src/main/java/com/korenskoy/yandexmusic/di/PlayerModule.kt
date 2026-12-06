package com.korenskoy.yandexmusic.di

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.DefaultAudioTrackBufferSizeProvider
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.korenskoy.yandexmusic.data.download.CardAwareDataSourceFactory
import com.korenskoy.yandexmusic.data.download.CardStorage
import com.korenskoy.yandexmusic.data.network.TrackDownloadManager
import com.korenskoy.yandexmusic.data.network.TrackPreloadManager
import com.korenskoy.yandexmusic.data.player.AppEqualizer
import com.korenskoy.yandexmusic.data.player.AudioFlow
import com.korenskoy.yandexmusic.data.player.AudioOutputs
import com.korenskoy.yandexmusic.data.player.BoostConfig
import com.korenskoy.yandexmusic.data.player.EncrawDataSourceFactory
import com.korenskoy.yandexmusic.data.player.FixedOutputRate
import com.korenskoy.yandexmusic.data.player.LinkRenewal
import com.korenskoy.yandexmusic.data.player.LoudnessBoostProcessor
import com.korenskoy.yandexmusic.data.player.PlaybackBuffering
import com.korenskoy.yandexmusic.data.player.PlaybackJournal
import com.korenskoy.yandexmusic.data.player.PlaybackWakeLockHelper
import com.korenskoy.yandexmusic.data.player.SystemEqualizer
import com.korenskoy.yandexmusic.data.player.eq.EqSettings
import com.korenskoy.yandexmusic.data.player.eq.EqualizerProcessor
import com.korenskoy.yandexmusic.data.repository.PlayerRepositoryImpl
import com.korenskoy.yandexmusic.domain.repository.PlayerRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {

    /**
     * Picks the highest supported stream variant for HLS streams.
     * A new one for each player: a selector belongs to one player.
     */
    internal fun bestVariantSelector(context: Context) = DefaultTrackSelector(
        context,
        DefaultTrackSelector.Parameters.Builder(context).setForceHighestSupportedBitrate(true).build()
    )

    private fun createConfiguredExoPlayer(
        context: Context,
        audioSessionId: Int,
        card: CardStorage,
        renewal: Renewal,
        eq: () -> EqSettings,
        flow: AudioFlow,
        boostRef: AtomicReference<BoostConfig>
    ): ExoPlayer =
        createConfiguredExoPlayer(context, card, renewal, eq, flow, boostRef).apply { if (audioSessionId > 0) setAudioSessionId(audioSessionId) }

    /** How a link that ran out mid-track is renewed, and who is told. */
    private class Renewal(val renew: (String) -> Uri?, val onRenewed: (String) -> Unit)

    private fun createConfiguredExoPlayer(
        context: Context,
        card: CardStorage,
        renewal: Renewal,
        eq: () -> EqSettings,
        flow: AudioFlow,
        boostRef: AtomicReference<BoostConfig>
    ): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val audioSoftwareCodecSelector = MediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
            val decoders = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType, requiresSecureDecoder, requiresTunnelingDecoder
            )
            if (mimeType.startsWith("audio/")) {
                decoders.sortedByDescending {
                    it.name.startsWith("c2.android.") || it.name.startsWith("OMX.google.")
                }
            } else {
                decoders
            }
        }

        val outputRate = FixedOutputRate(FixedOutputRate.mixerRate(context))
        // Resampler normalizes output to the mixer rate ahead of loudness boost and EQ on both players.
        val renderersFactory = object : DefaultRenderersFactory(context) {
            @Suppress("DEPRECATION")
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                    .setAudioTrackBufferSizeProvider(audioTrackBufferSizeProvider())
                    .setAudioProcessors(
                        arrayOf(
                            outputRate.newResampler(),
                            LoudnessBoostProcessor(boostRef),
                            EqualizerProcessor(eq) { flow.fed(SystemClock.elapsedRealtime()) }
                        )
                    )
                    .build()
        }
            .setMediaCodecSelector(audioSoftwareCodecSelector)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

        val encrawDataSourceFactory = EncrawDataSourceFactory(context)
        val cardAware = CardAwareDataSourceFactory(encrawDataSourceFactory, card)
        val mediaSourceFactory = DefaultMediaSourceFactory(LinkRenewal(cardAware, renewal.renew, renewal.onRenewed))
            .setLoadErrorHandlingPolicy(PlaybackBuffering.PatientLoadErrors())

        return try {
            ExoPlayer.Builder(context, renderersFactory)
                .setTrackSelector(bestVariantSelector(context))
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(PlaybackBuffering.loadControl())
                .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ false)
                .setHandleAudioBecomingNoisy(true)
                .setWakeMode(C.WAKE_MODE_NETWORK)
                .build()
        } catch (e: Exception) {
            ExoPlayer.Builder(context, renderersFactory)
                .setTrackSelector(bestVariantSelector(context))
                .setMediaSourceFactory(mediaSourceFactory)
                .setLoadControl(PlaybackBuffering.loadControl())
                .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ false)
                .setHandleAudioBecomingNoisy(true)
                .build()
        }
    }

    private fun renewedLink(preloadManager: TrackPreloadManager, trackId: String): Uri? {
        if (trackId.startsWith("radio_") || trackId.startsWith("local_")) return null
        if (preloadManager.qualityOf(trackId)?.isLossless == true) return null
        return runBlocking {
            withTimeoutOrNull(RENEW_TIMEOUT_MS) {
                preloadManager.evictUrl(trackId)
                preloadManager.getOrFetchUrl(trackId)
            }
        }?.toUri()
    }

    internal const val AUDIO_TRACK_TARGET_PCM_BUFFER_US = FixedOutputRate.OUTPUT_BUFFER_US

    /** Fixed 300 ms AudioTrack PCM buffer keeps fades responsive and avoids excessive audio tail latency on head units. */
    @OptIn(UnstableApi::class)
    internal fun audioTrackBufferSizeProvider(): DefaultAudioTrackBufferSizeProvider =
        DefaultAudioTrackBufferSizeProvider.Builder()
            .setTargetPcmBufferDurationUs(AUDIO_TRACK_TARGET_PCM_BUFFER_US)
            .build()

    private const val RENEW_TIMEOUT_MS = 15_000L

    @Provides
    @Singleton
    fun providePlayerRepository(
        @ApplicationContext context: Context,
        downloadManager: TrackDownloadManager,
        preloadManager: TrackPreloadManager,
        wakeLockHelper: PlaybackWakeLockHelper,
        equalizer: SystemEqualizer,
        appEqualizer: AppEqualizer,
        card: CardStorage,
        journal: PlaybackJournal,
        @UpdateClient artworkClient: OkHttpClient
    ): PlayerRepository {
        val renewal = Renewal(
            renew = { trackId -> renewedLink(preloadManager, trackId) },
            onRenewed = { journal.record(PlaybackJournal.Kind.LINK_RENEWED) }
        )
        val eq = { appEqualizer.current }
        val flows = listOf(AudioFlow(), AudioFlow())
        val boostRefs = listOf(AtomicReference(BoostConfig()), AtomicReference(BoostConfig()))
        val playerA = createConfiguredExoPlayer(context, equalizer.audioSessionId, card, renewal, eq, flows[0], boostRefs[0])
        val playerB = createConfiguredExoPlayer(context, equalizer.audioSessionId, card, renewal, eq, flows[1], boostRefs[1])
        equalizer.announce()
        return PlayerRepositoryImpl(
            playerA, playerB, downloadManager, preloadManager, wakeLockHelper, journal,
            readArtwork = { uri -> context.contentResolver.openInputStream(uri.toUri())?.use { it.readBytes() } },
            flows = flows,
            outputRoute = { AudioOutputs.current(context) },
            fetchArtwork = { coverUrl ->
                runCatching {
                    val req = Request.Builder().url(coverUrl).build()
                    artworkClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val len = resp.body.contentLength()
                        if (len > 512 * 1024) return@use null
                        val bytes = resp.body.bytes()
                        bytes.takeIf { it.isNotEmpty() && it.size <= 512 * 1024 }
                    }
                }.getOrNull()
            },
            boostRefs = boostRefs
        )
    }
}
