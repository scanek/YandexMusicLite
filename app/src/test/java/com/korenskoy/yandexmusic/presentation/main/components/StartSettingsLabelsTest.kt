package com.korenskoy.yandexmusic.presentation.main.components

import android.app.Application
import com.korenskoy.yandexmusic.R
import com.korenskoy.yandexmusic.domain.model.StartMusic
import com.korenskoy.yandexmusic.domain.model.StartPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The two launch settings name every mode they store: «Музыка при запуске» gets a segment and «Открывать» a row per
 * enum entry, in the enum's own order. A new entry without its word fails here instead of showing a blank segment.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StartSettingsLabelsTest {

    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun everyStartMusicModeHasItsWord() {
        val labels = StartMusic.entries.map { context.getString(it.labelRes) }
        assertTrue("every mode needs its own word, not a blank segment", labels.all { it.isNotBlank() })
        assertEquals("one segment per mode, no repeats", labels.size, labels.distinct().size)
        assertEquals("«Радио» follows «Моя волна»", "Радио", labels[StartMusic.RADIO.ordinal])
        assertEquals("Не включать", labels[StartMusic.OFF.ordinal])
    }

    @Test
    fun everyStartPageHasItsWordAndItsHint() {
        val labels = StartPage.entries.map { context.getString(it.labelRes) }
        assertTrue("every page needs its own word, not a blank row", labels.all { it.isNotBlank() })
        assertEquals("one row per page, no repeats", labels.size, labels.distinct().size)
        assertEquals("«Радио» is one of the pages", "Радио", labels[StartPage.RADIO.ordinal])

        assertEquals("the radio choice says what it starts", R.string.settings_open_radio_hint, StartPage.RADIO.hintRes)
        assertNull("«Моя волна» needs no explanation", StartPage.WAVE.hintRes)
        for (page in StartPage.entries) {
            val hint = page.hintRes ?: continue
            assertTrue("a hint must have words", context.getString(hint).isNotBlank())
        }
    }
}
