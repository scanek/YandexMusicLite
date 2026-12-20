package com.korenskoy.yandexmusic.data.player

import android.app.Application
import android.content.Context
import android.os.Bundle
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.test.core.app.ApplicationProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Proxy

/**
 * Verifies legacy MediaBrowser/MediaController command handling in [MusicService.connectionResult]
 * with Media3 1.11.1's MediaSessionLegacyStub (Android Auto / Automotive / GD Cockpit).
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LegacyCarPlaybackTest {

    private class FakePlayer(looper: Looper) : SimpleBasePlayer(looper) {
        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().build())
            .setPlaybackState(Player.STATE_IDLE)
            .build()
    }

    private fun withLegacyStub(
        ctx: Context,
        id: String,
        remotePkg: String,
        onPlayAction: () -> Unit,
        onSetId: (String?) -> Unit,
        onResume: () -> Unit,
        block: (legacyStub: Any) -> Unit
    ) {
        val looper = Looper.getMainLooper()
        val base = FakePlayer(looper)
        val forwarding = object : ForwardingPlayer(base) {
            override fun getAvailableCommands(): Player.Commands =
                super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_PREPARE)
                    .add(Player.COMMAND_SET_MEDIA_ITEM)
                    .add(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                    .add(Player.COMMAND_PLAY_PAUSE)
                    .build()

            override fun isCommandAvailable(command: Int): Boolean =
                availableCommands.contains(command)

            override fun play() = onPlayAction()
            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (playWhenReady) onPlayAction()
            }

            override fun prepare() {}
            override fun setMediaItem(mediaItem: MediaItem) = Unit
            override fun setMediaItem(mediaItem: MediaItem, startPositionMs: Long) = Unit
            override fun setMediaItem(mediaItem: MediaItem, resetPosition: Boolean) = Unit
            override fun setMediaItems(mediaItems: MutableList<MediaItem>) = Unit
            override fun setMediaItems(mediaItems: MutableList<MediaItem>, resetPosition: Boolean) = Unit
            override fun setMediaItems(mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long) = Unit
        }

        val callback = object : MediaLibraryService.MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult = MusicService.connectionResult(session, controller, ctx.packageName)

            override fun onSetMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>,
                startIndex: Int,
                startPositionMs: Long
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                onSetId(mediaItems.firstOrNull()?.mediaId)
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(mediaItems, 0, startPositionMs)
                )
            }

            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                isForPlayback: Boolean
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                onResume()
                val f = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                f.set(MediaSession.MediaItemsWithStartPosition(listOf(MediaItem.Builder().setMediaId("wave").build()), 0, 0L))
                return f
            }
        }

        val session = MediaLibraryService.MediaLibrarySession.Builder(ctx, forwarding, callback).setId(id).build()
        try {
            val impl = MediaSession::class.java.getDeclaredField("impl").apply { isAccessible = true }.get(session)!!
            val legacyStub = impl.javaClass.superclass!!.getDeclaredField("sessionLegacyStub").apply { isAccessible = true }.get(impl)!!
            val sessionCompat = legacyStub.javaClass.getDeclaredField("sessionCompat").apply { isAccessible = true }.get(legacyStub)!!
            val compatImplField = sessionCompat.javaClass.getDeclaredField("impl").apply { isAccessible = true }
            val compatImpl = compatImplField.get(sessionCompat)!!
            val compatIface = compatImplField.type
            val fakeUser = Class.forName("androidx.media3.session.legacy.MediaSessionManager\$RemoteUserInfo")
                .getConstructor(String::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
                .newInstance(remotePkg, 1001, 1001)
            val proxy = Proxy.newProxyInstance(compatIface.classLoader, arrayOf(compatIface)) { _, method, args ->
                if (method.name == "getCurrentControllerInfo") {
                    fakeUser
                } else {
                    method.isAccessible = true
                    method.invoke(compatImpl, *(args ?: emptyArray()))
                }
            }
            compatImplField.set(sessionCompat, proxy)
            block(legacyStub)
        } finally {
            session.release()
        }
    }

    @Test
    fun trustedCarHostCanPlayFromMediaIdEvenWhenNotPlatformTrusted() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val looper = Looper.getMainLooper()
        var playCalls = 0
        var resumeCalls = 0
        var pendingStart: (() -> Unit)? = null
        var startedMediaId: String? = null

        withLegacyStub(
            ctx = ctx,
            id = "trusted_car",
            remotePkg = "ru.gdprojects.cockpit",
            onPlayAction = {
                playCalls++
                pendingStart?.invoke()
                pendingStart = null
            },
            onSetId = { id -> pendingStart = { startedMediaId = id } },
            onResume = { resumeCalls++ }
        ) { legacyStub ->
            val onPlayFromMediaId = legacyStub.javaClass.getMethod("onPlayFromMediaId", String::class.java, Bundle::class.java)
                .apply { isAccessible = true }
            val onPlay = legacyStub.javaClass.getMethod("onPlay").apply { isAccessible = true }

            onPlayFromMediaId.invoke(legacyStub, "wave", null)
            shadowOf(looper).idle()
            assertEquals("wave", startedMediaId)
            assertEquals(1, playCalls)

            onPlay.invoke(legacyStub)
            shadowOf(looper).idle()
            assertTrue(resumeCalls >= 1)
            assertEquals(2, playCalls)
        }
    }

    @Test
    fun untrustedExternalHostCannotReplaceQueueViaPlayFromMediaId() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val looper = Looper.getMainLooper()
        var playCalls = 0
        var pendingStart: (() -> Unit)? = null
        var startedMediaId: String? = null

        withLegacyStub(
            ctx = ctx,
            id = "untrusted",
            remotePkg = "com.example.other",
            onPlayAction = {
                playCalls++
                pendingStart?.invoke()
                pendingStart = null
            },
            onSetId = { id -> pendingStart = { startedMediaId = id } },
            onResume = {}
        ) { legacyStub ->
            val onPlayFromMediaId = legacyStub.javaClass.getMethod("onPlayFromMediaId", String::class.java, Bundle::class.java)
                .apply { isAccessible = true }

            onPlayFromMediaId.invoke(legacyStub, "wave", null)
            shadowOf(looper).idle()
            assertNull(startedMediaId)
            assertEquals(0, playCalls)
        }
    }
}
