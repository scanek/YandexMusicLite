package com.korenskoy.yandexmusic.presentation

import androidx.compose.ui.unit.dp
import com.korenskoy.yandexmusic.data.player.PlaylistSource
import com.korenskoy.yandexmusic.domain.model.AppStyle
import com.korenskoy.yandexmusic.domain.model.CarLayout
import com.korenskoy.yandexmusic.presentation.car.CarSource
import com.korenskoy.yandexmusic.presentation.car.CarWide
import com.korenskoy.yandexmusic.presentation.car.carDriverWidth
import com.korenskoy.yandexmusic.presentation.car.carLyingShape
import com.korenskoy.yandexmusic.presentation.car.carScaleOf
import com.korenskoy.yandexmusic.presentation.car.carSourceOf
import com.korenskoy.yandexmusic.presentation.hifi.HiFi
import com.korenskoy.yandexmusic.presentation.hifi.HiFiPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies GD Cockpit 0.4.3 style palettes and car-screen geometry across real launcher slot sizes. */
class AppStyleAndCockpitLayoutTest {

    @Test
    fun appStyleResolvesDistinctDarkPalettesAndKeepsLightCrisp() {
        val darks = AppStyle.entries.map { HiFiPalette.forStyle(it, darkTheme = true) }
        assertEquals("Each AppStyle must have a distinct ground/accent pair", 5, darks.map { it.ground to it.accent }.toSet().size)
        darks.forEach { palette ->
            assertTrue("Dark palettes must keep isDark = true", palette.isDark)
            assertEquals("Love heart stays red everywhere", HiFi.Love, palette.love)
        }
        assertEquals(HiFiPalette.Dark, HiFiPalette.forStyle(AppStyle.HIFI, darkTheme = true))
        AppStyle.entries.forEach { style ->
            assertEquals("Light mode stays monochrome crisp for $style", HiFiPalette.Light, HiFiPalette.forStyle(style, darkTheme = false))
        }
    }

    @Test
    fun fullCockpitSlotUsesThreeColumns() {
        // gd-cockpit-0.4.3 full mode: 1920x654 (SLIM=66 top bar)
        val scale = carScaleOf(1920.dp, 654.dp, isLandscape = true)
        val roomW = 1920f / scale - 88f
        val roomH = 654f / scale - 126f
        val wide = CarWide.layout(roomW, roomH, CarLayout.AUTO, wasWide = null)
        assertNotNull("Full 1920x654 should render 3 columns", wide)
        assertTrue("Middle column readable: ${wide!!.middle}", wide.middle >= CarWide.MIN_MIDDLE - 0.01f)
    }

    @Test
    fun twoCardCockpitSlotsFitCleanlyInTwoColumns() {
        // gd-cockpit-0.4.3 two-card splits: 70% (1310x596), auto 65% (1216x596), 60% (1123x596), 50% (936x596)
        listOf(1310 to 596, 1216 to 596, 1123 to 596, 936 to 596).forEach { (w, h) ->
            assertTrue("${w}x${h} should be lying 2-column", carLyingShape(true, w.dp, h.dp))
            val scale = carScaleOf(w.dp, h.dp, isLandscape = true)
            val roomW = w / scale - 88f
            val roomH = h / scale - 126f
            assertNull("${w}x${h} falls back cleanly to 2 columns", CarWide.layout(roomW, roomH, CarLayout.AUTO, wasWide = null))
            val driver = carDriverWidth(roomW, 1f)
            val far = roomW - 40f - driver
            assertTrue("${w}x${h} far column must fit cover: $far", far >= 500f - 0.1f)
        }
    }

    @Test
    fun narrowCockpitSlotsUseStandingLayout() {
        // gd-cockpit-0.4.3 auto 35% (655x596) and 3-card side slots (430x596, 516x596)
        listOf(655 to 596, 430 to 596, 516 to 596).forEach { (w, h) ->
            assertFalse("${w}x${h} should use standing layout", carLyingShape(true, w.dp, h.dp))
            val scale = carScaleOf(w.dp, h.dp, isLandscape = false)
            assertTrue("${w}x${h} scale must stay usable: $scale", scale >= 0.70f)
        }
    }

    @Test
    fun carSourceIncludesPlaylistsAndKeepsHitsMapping() {
        assertTrue("CarSource must include PLAYLISTS for the dock tile", CarSource.entries.contains(CarSource.PLAYLISTS))
        assertEquals("Trends keeps mapping to HITS for backward compatibility", CarSource.HITS, carSourceOf(PlaylistSource.TRENDS, isRadio = false))
    }
}
