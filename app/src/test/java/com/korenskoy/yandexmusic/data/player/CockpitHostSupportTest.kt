package com.korenskoy.yandexmusic.data.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(UnstableApi::class)
class CockpitHostSupportTest {

    @Test
    fun gdCockpitIsTrustedCarHost() {
        assertTrue(MusicService.isTrustedCarHost("ru.gdprojects.cockpit"))
        assertTrue(MusicService.isTrustedCarHost("com.google.android.projection.gearhead"))
        assertTrue(MusicService.isTrustedCarHost("com.android.car.media"))
        assertFalse(MusicService.isTrustedCarHost("com.example.unknown"))
        assertFalse(MusicService.isTrustedCarHost(null))
    }

    @Test
    fun shuffleCommandAndExtraKeysRemainStable() {
        assertEquals("com.korenskoy.yandexmusic.TOGGLE_SHUFFLE", SessionButtons.TOGGLE_SHUFFLE_ACTION)
        assertEquals(SessionButtons.TOGGLE_SHUFFLE_ACTION, SessionButtons.TOGGLE_SHUFFLE.customAction)
        assertEquals("com.korenskoy.yandexmusic.SHUFFLE_ENABLED", SessionButtons.EXTRA_SHUFFLE_ENABLED)
    }
}
