package com.korenskoy.yandexmusic.presentation

import android.app.Application
import com.korenskoy.yandexmusic.domain.model.StartPage
import com.korenskoy.yandexmusic.presentation.main.components.MainTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * «Открывать при запуске»: the tab the app opens on. «Последний раздел» is any tab the app was closed on —
 * the radio and the car mode included — and a remembered route that is no longer ours opens the wave.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class MainTabStartTest {

    @Test
    fun theSettingsPagePicksItsTab() {
        assertEquals(MainTab.HOME, MainTab.startOf(StartPage.WAVE, lastRoute = null))
        assertEquals(MainTab.RADIO, MainTab.startOf(StartPage.RADIO, lastRoute = null))
        assertEquals(MainTab.CAR, MainTab.startOf(StartPage.CAR, lastRoute = null))
        // The remembered tab is not what these settings ask for
        assertEquals(MainTab.RADIO, MainTab.startOf(StartPage.RADIO, lastRoute = "car"))
    }

    @Test
    fun lastRestoresEveryTab() {
        for (tab in MainTab.entries) {
            assertEquals("«Последний раздел» must restore ${tab.route}", tab, MainTab.startOf(StartPage.LAST, tab.route))
        }
    }

    @Test
    fun lastWithoutAUsableTabOpensTheWave() {
        assertEquals(MainTab.HOME, MainTab.startOf(StartPage.LAST, lastRoute = null))
        assertEquals(MainTab.HOME, MainTab.startOf(StartPage.LAST, lastRoute = ""))
        // A route of a page that is gone (an older version's tab): the wave, not a blank screen
        assertEquals(MainTab.HOME, MainTab.startOf(StartPage.LAST, lastRoute = "downloads"))
    }

    @Test
    fun routesAreTheOnlyThingRemembered() {
        assertEquals("home", MainTab.HOME.route)
        assertEquals("radio", MainTab.RADIO.route)
        assertEquals("car", MainTab.CAR.route)
        assertNull(MainTab.forRoute("downloads"))
    }
}
