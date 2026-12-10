package com.korenskoy.yandexmusic.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Exhaustive geometry, symmetry and proportion invariants for [lineSpec], [playerSpec], [inviteSpec] and [coverSpec].
 */
class WidgetSpecTest {

    private val scales = listOf(0.85f, 1.0f, 1.15f, 1.3f)

    @Test
    fun lineSpecInvariantsAcrossAllSizesAndFontScales() {
        for (fs in scales) {
            for (w in 160..900 step 10) {
                for (h in 40..220 step 6) {
                    for (hasTrack in listOf(false, true)) {
                        for (canReact in listOf(false, true)) {
                            val sp = lineSpec(w.toFloat(), h.toFloat(), fs, hasTrack, canReact)
                            assertTrue("cardH <= 96 for $w x $h", sp.cardH <= 96f)
                            assertTrue("cardH <= h for $w x $h", sp.cardH <= h + 0.01f)
                            assertTrue("knob in 36..50 for $w x $h", sp.knob in 36f..50f)
                            if (sp.showHeart) assertTrue("heart only with canReact", canReact && hasTrack)
                            if (sp.showHeart) assertTrue("chip >= 32", sp.chip >= 32f)
                            if (sp.showPrev) assertTrue("prev chip >= 32", sp.chip >= 32f)
                            if (sp.showNext) assertTrue("next chip >= 32", sp.chip >= 32f)
                            if (hasTrack) {
                                val usedW = 2f * sp.padH +
                                    (if (sp.showCover) sp.cover + sp.coverGap else 0f) +
                                    6f +
                                    (if (sp.showHeart) sp.chip + sp.gap else 0f) +
                                    (if (sp.showPrev) sp.chip + sp.gap else 0f) +
                                    sp.knob + sp.gap + sp.chip + sp.textW
                                assertTrue("line sumWidth $usedW <= $w (h=$h fs=$fs)", usedW <= w + 0.1f)
                                if (w >= 220) {
                                    assertTrue("line textW=${sp.textW} >= 64 at w=$w h=$h", sp.textW >= 64f)
                                }
                            } else {
                                val usedW = 2f * sp.padH + sp.knob + (if (sp.showText) 8f + sp.textW else 0f)
                                assertTrue("empty line sumWidth $usedW <= $w", usedW <= w + 0.1f)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun playerSpecInvariantsAcrossAllSizesAndFontScales() {
        for (fs in scales) {
            for (w in 180..900 step 20) {
                for (h in 100..420 step 10) {
                    for (canReact in listOf(false, true)) {
                        for (isRadio in listOf(false, true)) {
                            val sp = playerSpec(w.toFloat(), h.toFloat(), fs, canReact, isRadio)
                            assertEquals("player transport row is always symmetric", sp.showDislike, sp.showLike)
                            if (isRadio) assertFalse("radio never shows dislike", sp.showDislike)
                            if (!canReact) {
                                assertFalse(sp.showLike)
                                assertFalse(sp.showDislike)
                                assertFalse(sp.headerLike)
                            }
                            assertTrue("knob >= 44", sp.knob >= 44f)
                            assertTrue("chip >= 38", sp.chip >= 38f)
                            val count = 3 + (if (sp.showDislike) 1 else 0) + (if (sp.showLike) 1 else 0)
                            val rowW = 2f * sp.pad + sp.knob + 2f * sp.chip +
                                (if (sp.showDislike) sp.react else 0f) +
                                (if (sp.showLike) sp.react else 0f) + (count - 1) * sp.rowGap
                            assertTrue("player buttons $rowW <= $w (h=$h canReact=$canReact radio=$isRadio)", rowW <= w + 0.1f)
                            val inv = inviteSpec(w.toFloat(), h.toFloat(), fs)
                            assertTrue("invite knob >= 48", inv.knob >= 48f)
                            assertTrue("invite width <= $w", 2f * inv.pad + inv.knob + inv.gap + inv.textColW <= w + 0.1f)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun coverSpecInvariantsAcrossAllSizesAndFontScales() {
        for (fs in scales) {
            for (w in 100..400 step 10) {
                for (h in 100..400 step 10) {
                    for (hasTrack in listOf(false, true)) {
                        val sp = coverSpec(w.toFloat(), h.toFloat(), fs, hasTrack)
                        if (!hasTrack) {
                            assertEquals(CoverMode.EMPTY, sp.mode)
                            assertTrue("empty cover knob >= 48", sp.knob >= 48f)
                            continue
                        }
                        assertEquals("cover controls row is always symmetric", sp.prev, sp.next, 0.01f)
                        assertTrue("knob >= 42", sp.knob >= 42f)
                        val count = (if (sp.prev > 0f) 1 else 0) + 1 + (if (sp.next > 0f) 1 else 0)
                        val rowW = sp.prev + sp.knob + sp.next + (count - 1) * sp.gap
                        when (sp.mode) {
                            CoverMode.SQUARE -> assertTrue("square rowW <= $w", 2f * sp.pad + rowW <= w + 0.1f)
                            CoverMode.TALL -> {
                                assertTrue("tall art fits innerW", sp.artSide <= w - 2f * sp.pad + 0.1f)
                                assertTrue("tall rowW <= $w", 2f * sp.pad + rowW <= w + 0.1f)
                                val textH = if (sp.showText) {
                                    widgetLineDp(sp.titleSp, fs) * sp.titleLines + widgetLineDp(sp.artistSp, fs) + sp.blockGap
                                } else {
                                    0f
                                }
                                val totalH = 2f * sp.pad + sp.artSide + sp.blockGap + textH + sp.knob
                                assertTrue("tall height $totalH <= $h", totalH <= h + 0.5f)
                            }
                            CoverMode.WIDE -> {
                                assertTrue("wide art fits height", sp.artSide <= h - 2f * sp.pad + 0.1f)
                                val totalW = 2f * sp.pad + sp.artSide + sp.artGap + rowW
                                assertTrue("wide totalW $totalW <= $w", totalW <= w + 0.1f)
                            }
                            CoverMode.EMPTY -> error("unexpected EMPTY when hasTrack=true")
                        }
                    }
                }
            }
        }
    }

    @Test
    fun regressionProfilesForPhoneHeadUnitAndSmT725() {
        // Player 320x160 & 320x180: cover + all 5 symmetric buttons
        val p160 = playerSpec(320f, 160f, 1.0f, canReact = true, isRadio = false)
        assertTrue("320x160 shows cover", p160.showCover && p160.cover >= 64f)
        assertTrue("320x160 shows 5 symmetric buttons", p160.showDislike && p160.showLike && !p160.headerLike)

        // Player radio keeps 3 symmetric transport buttons + header heart
        val pRadio = playerSpec(472f, 353f, 1.0f, canReact = true, isRadio = true)
        assertTrue("radio keeps 3 centered buttons + headerLike", !pRadio.showDislike && !pRadio.showLike && pRadio.headerLike)

        // Player 250x110: symmetric 3 bottom buttons + header heart + artist visible
        val p250 = playerSpec(250f, 110f, 1.0f, canReact = true, isRadio = false)
        assertTrue("250x110 keeps symmetric buttons and artist", !p250.showDislike && !p250.showLike && p250.headerLike && p250.showArtist)

        // Line 250x64: text gets >= 64 dp; Line 472x157 shows heart + proportioned knob
        val l250 = lineSpec(250f, 64f, 1.0f, hasTrack = true, canReact = true)
        assertTrue("250x64 textW=${l250.textW} >= 64", l250.textW >= 64f)

        val tLine = lineSpec(472f, 157f, 1.0f, hasTrack = true, canReact = true)
        assertEquals(96f, tLine.cardH, 0.1f)
        assertTrue("T725 line keeps knob <= 50, cover, heart and wide title", tLine.knob <= 50f && tLine.showCover && tLine.showHeart && tLine.textW >= 140f)

        // Measured SM-T725 player 472x353: large cover >= 185dp, larger type & buttons
        val tPlayer = playerSpec(472f, 353f, 1.0f, canReact = true, isRadio = false)
        assertTrue("T725 player scales cover >= 185dp and shows all 5 buttons", tPlayer.cover >= 185f && tPlayer.knob >= 60f && tPlayer.showTimes && tPlayer.showDislike && tPlayer.showLike)

        // Cover 110x110: SQUARE solo centered play knob (prev == 0, next == 0)
        val c110 = coverSpec(110f, 110f, 1.0f, hasTrack = true)
        assertEquals(CoverMode.SQUARE, c110.mode)
        assertTrue("110x110 uses symmetric solo centered play", c110.prev == 0f && c110.next == 0f && c110.knob >= 44f)

        // Cover 160x160 shows title; 150x150 hides title cleanly
        val c160 = coverSpec(160f, 160f, 1.0f, hasTrack = true)
        assertTrue("160x160 shows title", c160.mode == CoverMode.SQUARE && c160.showText)
        val c150 = coverSpec(150f, 150f, 1.0f, hasTrack = true)
        assertFalse("150x150 hides title", c150.showText)

        // Measured SM-T725 cover 216x353: framed concentric square art >= 185dp, 2-line title, 3 centered buttons
        val tCover = coverSpec(216f, 353f, 1.0f, hasTrack = true)
        assertEquals(CoverMode.TALL, tCover.mode)
        assertTrue("T725 cover uses 188dp framed square art and 3 buttons", tCover.artSide >= 185f && tCover.prev > 0f && tCover.next == tCover.prev && tCover.showText)

        // Phone 20:9 tall 172x228: art >= 117dp (>=68% width) + title + 3 buttons
        val phoneTall = coverSpec(172f, 228f, 1.0f, hasTrack = true)
        assertEquals(CoverMode.TALL, phoneTall.mode)
        assertTrue("172x228 keeps >= 117dp square cover with text", phoneTall.artSide >= 117f && phoneTall.showText && phoneTall.prev > 0f)

        // Resize tall 180x320 & wide 340x170
        val tall320 = coverSpec(180f, 320f, 1.0f, hasTrack = true)
        assertTrue("180x320 keeps framed square cover >= 150dp", tall320.mode == CoverMode.TALL && tall320.artSide >= 150f && tall320.showText)

        val wide340 = coverSpec(340f, 170f, 1.0f, hasTrack = true)
        assertEquals(CoverMode.WIDE, wide340.mode)
        assertTrue("340x170 uses side-by-side square art + text + 3 buttons", wide340.artSide >= 130f && wide340.showText && wide340.prev > 0f)
    }

    /** The radio widget is the line of the current track with a station in it: the same geometry, checked here. */
    @Test
    fun radioWidgetKeepsTheStationNameAndItsControls() {
        // The 4×1 grids launchers give the widget and their resizes
        val sizes = listOf(250 to 64, 320 to 72, 360 to 90, 430 to 96, 472 to 157, 540 to 120)
        for ((w, h) in sizes) {
            for (fs in scales) {
                val sp = lineSpec(w.toFloat(), h.toFloat(), fs, hasTrack = true, canReact = true)
                assertTrue("radio $w x $h fs=$fs: the station's name", sp.showText && sp.textW >= 32f)
                assertTrue("radio $w x $h fs=$fs: the one-tap knob", sp.knob >= 36f)
                assertTrue("radio $w x $h fs=$fs: the next preset", sp.showNext)
                if (w >= 320) assertTrue("radio $w x $h fs=$fs: the logo", sp.showCover && sp.cover >= 36f)
            }
        }
        // A phone-wide 4×1: the station's heart (a preset of its own) is there too
        assertTrue("430x72 shows the station's heart", lineSpec(430f, 72f, 1.0f, true, true).showHeart)
        // The narrowest resize a launcher may give: the logo gives way to the name, the tap stays a whole button
        val narrow = lineSpec(180f, 60f, 1.0f, hasTrack = true, canReact = true)
        assertTrue("180x60 keeps the name and the knob", narrow.showText && narrow.textW >= 32f && narrow.knob >= 36f)
    }

    /** A live station in the 4×2 «Плеер»: its song and artist are long, and the widget cannot scroll them. */
    @Test
    fun radioInThePlayerGetsTwoLinesForItsWords() {
        val small = playerSpec(320f, 160f, 1.0f, canReact = true, isRadio = true)
        assertTrue("320x160 keeps the artist", small.showArtist)
        assertEquals("320x160 gives the artist two lines", 2, small.artistLines)
        assertTrue("320x160 keeps the song", small.titleLines >= 1)
        // The header heart is a convenience: on a mid-size card its width goes to the words instead
        assertFalse("320x160 gives the heart's width to the words", small.headerLike)

        val big = playerSpec(472f, 353f, 1.0f, canReact = true, isRadio = true)
        assertEquals("472x353 gives the song two lines", 2, big.titleLines)
        assertEquals("472x353 gives the artist two lines", 2, big.artistLines)
        assertTrue("472x353 keeps the header heart", big.headerLike)
        // The station's logo is a badge, not the main art: it must not eat the words on a large card
        assertTrue("the radio logo is capped at 160dp", big.cover <= 160.1f)
        val textW = 472f - 2f * big.pad - big.cover - 14f - (if (big.headerLike) 46f else 0f)
        assertTrue("the radio words get the room: $textW", textW >= 180f)

        // A track keeps its single artist line and the scrollable ticker
        val track = playerSpec(320f, 160f, 1.0f, canReact = true, isRadio = false)
        assertEquals("a track keeps one artist line", 1, track.artistLines)
    }

    /** «Радио-эфир» 4×2: the station's row, the song, the artist and the controls always fit the card. */
    @Test
    fun radioNowSpecFitsTheStationTheSongAndTheControls() {
        for (fs in scales) {
            for (w in 180..600 step 10) {
                for (h in 96..440 step 10) {
                    val sp = radioNowSpec(w.toFloat(), h.toFloat(), fs, hasStation = true, hasLive = true)
                    val innerW = (w - 2f * sp.pad).coerceAtLeast(60f)
                    val innerH = (h - 2f * sp.pad).coerceAtLeast(40f)
                    val capsH = widgetLineDp(sp.capsSp, fs)
                    val titleLine = widgetLineDp(sp.titleSp, fs)
                    val artistLine = widgetLineDp(sp.artistSp, fs)
                    assertTrue("radio-now $w x $h: the one-tap knob", sp.knob >= 38f)
                    assertTrue("radio-now $w x $h: the chips", sp.chip >= 32f)
                    if (sp.vertical) {
                        val need = sp.capsRow + sp.blockGap + titleLine * sp.titleLines +
                            (if (sp.showArtist) 2f + artistLine else 0f) + sp.blockGap + sp.knob
                        assertTrue("radio-now $w x $h fs=$fs: the stack fits ($need <= $innerH)", need <= innerH + 0.5f)
                        assertTrue("radio-now $w x $h: the station's row", sp.showCaps)
                        assertTrue("radio-now $w x $h: the song keeps a line", sp.titleLines >= 1)
                        // The presets around the knob are never dropped in the stacked form
                        assertTrue("radio-now $w x $h: previous and next fit", 2f * sp.chip + sp.knob + 12f <= innerW + 0.5f)
                        assertTrue("radio-now $w x $h: the presets", sp.showPrev && sp.showNext)
                    } else {
                        val logo = if (sp.showLogo) sp.logo else 0f
                        val need = maxOf(logo, capsH + 2f + titleLine)
                        assertTrue("radio-now compact $w x $h fs=$fs fits ($need <= $innerH)", need <= innerH + 0.5f)
                        if (sp.showLogo) {
                            assertTrue(
                                "radio-now $w x $h: the words keep a readable width beside the logo",
                                innerW >= logo + 10f + sp.knob + sp.chip + 68f
                            )
                        }
                        assertTrue("radio-now compact $w x $h: next is always there", sp.showNext)
                        // The same room the widget leaves: logo, the presets around the knob, and the words
                        val controls = sp.knob + 6f +
                            (if (sp.showNext) sp.chip + 6f else 0f) +
                            (if (sp.showPrev) sp.chip + 6f else 0f)
                        assertTrue(
                            "radio-now compact $w x $h: the words keep their width beside the presets",
                            innerW >= logo + (if (sp.showLogo) 10f else 0f) + controls + 56f
                        )
                    }
                }
            }
        }
        // A 4×2 cell on a head unit stacks; the shortest resize folds into one row: both are supported
        val tall = radioNowSpec(472f, 353f, 1f, hasStation = true, hasLive = true)
        assertTrue("472x353 stacks the station over the song", tall.vertical && tall.titleLines >= 1)
        val short = radioNowSpec(320f, 110f, 1f, hasStation = true, hasLive = true)
        assertTrue("320x110 folds into one row", !short.vertical)
        // No station at all: the same tap starts the radio, so the knob is never dropped
        val empty = radioNowSpec(320f, 110f, 1f, hasStation = false, hasLive = false)
        assertTrue("the knob stays without a station", empty.showControls && empty.knob >= 38f)
        // The presets: both around the knob where there is room, the previous one gives way first
        val compactWide = radioNowSpec(320f, 110f, 1f, hasStation = true, hasLive = true)
        assertTrue("320x110 keeps both presets", compactWide.showPrev && compactWide.showNext)
        val compactNarrow = radioNowSpec(250f, 96f, 1f, hasStation = true, hasLive = true)
        assertTrue("250x96 drops the previous preset, never the next", !compactNarrow.showPrev && compactNarrow.showNext)
        assertTrue("the stacked card always keeps both presets", tall.showPrev && tall.showNext)
    }
}
