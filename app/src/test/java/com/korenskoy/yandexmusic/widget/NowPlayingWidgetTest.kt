package com.korenskoy.yandexmusic.widget

import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.glance.LocalSize
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import com.korenskoy.yandexmusic.data.dto.ArtistDto
import com.korenskoy.yandexmusic.data.dto.TrackDetailsDto
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class NowPlayingWidgetTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private val playing = WidgetNow(
        title = "Группа крови", artist = "Кино", isPlaying = true, isLiked = true, isRadio = false, canReact = true,
        progress = 0.4f, positionMs = 82_000, durationMs = 285_000, source = "МОЯ ВОЛНА", cover = null, glow = null
    )
    private val nothing = WidgetNow(null, null, false, false, false, false, null, 0, 0, null, null, null)

    @Test
    fun theLineShowsTheTrackAndTheControls() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(androidx.compose.ui.unit.DpSize(320.dp, 64.dp))
        provideComposable { LineWidget(playing) }
        onNode(hasText("Группа крови")).assertExists()
        onNode(hasText("Кино")).assertExists()
        onNode(hasContentDescription("Предыдущий")).assertExists()
        onNode(hasContentDescription("Воспроизведение или пауза")).assertExists()
        onNode(hasContentDescription("Следующий")).assertExists()
    }

    @Test
    fun theWideLineShowsTheHeartToo() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(androidx.compose.ui.unit.DpSize(430.dp, 64.dp))
        provideComposable { LineWidget(playing) }
        onNode(hasText("Группа крови")).assertExists()
        onNode(hasContentDescription("Нравится")).assertExists()
    }

    @Test
    fun withNothingPlayingTheWaveIsATapAway() = runGlanceAppWidgetUnitTest {
        setContext(context)
        provideComposable { LineWidget(nothing) }
        onNode(hasText("Моя волна")).assertExists()
        onNode(hasContentDescription("Слушать Мою волну")).assertExists()
    }

    @Test
    fun thePlayerShowsEverything() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(androidx.compose.ui.unit.DpSize(320.dp, 180.dp))
        provideComposable { PlayerWidgetContent(playing) }
        onNode(hasText("МОЯ ВОЛНА")).assertExists()
        onNode(hasText("Группа крови")).assertExists()
        onNode(hasText("1:22")).assertExists()
        onNode(hasText("−3:23")).assertExists()
        onNode(hasContentDescription("Не нравится")).assertExists()
        onNode(hasContentDescription("Нравится")).assertExists()
    }

    @Test
    fun thePlayerWithNothingPlayingOffersTheWaveAndThePages() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(androidx.compose.ui.unit.DpSize(320.dp, 180.dp))
        provideComposable { PlayerWidgetContent(nothing) }
        onNode(hasContentDescription("Слушать Мою волну")).assertExists()
        onNode(hasText("Мне нравится")).assertExists()
        onNode(hasText("Радио")).assertExists()
        onNode(hasText("В авто")).assertExists()
    }

    @Test
    fun theCoverShowsTheTrackAndTheControls() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(androidx.compose.ui.unit.DpSize(180.dp, 180.dp))
        provideComposable { CoverWidgetContent(playing) }
        onNode(hasText("Группа крови")).assertExists()
        onNode(hasContentDescription("Воспроизведение или пауза")).assertExists()
    }

    @Test
    fun aStationHasNoProgress() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(androidx.compose.ui.unit.DpSize(320.dp, 180.dp))
        provideComposable { PlayerWidgetContent(playing.copy(isRadio = true, progress = null, source = "РАДИО", artist = "В эфире")) }
        onNode(hasText("РАДИО")).assertExists()
        onNode(hasText("1:22")).assertDoesNotExist()
    }

    @Test
    fun compactRadioPlayerShowsStationAndLiveTrack() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(340.dp, 160.dp))
        provideComposable {
            PlayerWidgetContent(
                playing.copy(
                    title = "Европа Плюс",
                    artist = "Daft Punk — Get Lucky",
                    isRadio = true,
                    progress = null,
                    source = "РАДИО",
                    liveTitle = "Get Lucky",
                    liveArtist = "Daft Punk"
                )
            )
        }
        // The station's name above its song, the song and its artist below: the one line is split, never ticked
        onNode(hasText("ЕВРОПА ПЛЮС")).assertExists()
        onNode(hasText("Get Lucky")).assertExists()
        onNode(hasText("Daft Punk")).assertExists()
    }

    @Test
    fun widgetArtistLabelPrefersRadioArtistsAndFallsBackWhenBlank() {
        val withTrack = TrackDetailsDto(
            id = JsonPrimitive("radio_europa-plus"),
            title = "Европа Плюс",
            artists = listOf(ArtistDto(name = "Daft Punk — Get Lucky")),
            isRadio = true
        )
        assertEquals("Daft Punk — Get Lucky", widgetArtistLabel(withTrack, "Прямой эфир"))
        assertEquals("Прямой эфир", widgetArtistLabel(withTrack.copy(artists = emptyList()), "Прямой эфир"))
        assertEquals("key1|https://a", WidgetArtCache.keyFor("key1", "https://a"))
        // The radio widget's logo shares the cache without colliding with a track's art
        assertEquals("station:europa-plus|https://logo", WidgetArtCache.keyForStation("europa-plus", "https://logo"))
    }

    @Test
    fun splitTickerSlidesSplitsLongNamesAndKeepsShortOnesStatic() {
        assertEquals(listOf("\u041a\u0438\u043d\u043e"), splitTickerSlides("\u041a\u0438\u043d\u043e", maxChars = 20))

        val longArtist = "Miyagi & \u042d\u043d\u0434\u0448\u043f\u0438\u043b\u044c, \u0420\u0435\u043c \u0414\u0438\u0433\u0433\u0430 \u2014 I Got Love"
        val slides = splitTickerSlides(longArtist, maxChars = 20)
        assertTrue("Expected multiple slides, got $slides", slides.size >= 2)
        assertTrue(slides.all { it.length <= 20 })
        assertTrue(slides.first().startsWith("Miyagi"))
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun aLongArtistOfATrackStillTicks() {
        val dpSize = DpSize(320.dp, 160.dp)
        val track = playing.copy(
            title = "\u041f\u0435\u0441\u043d\u044f",
            artist = "Daft Punk, Pharrell Williams, Nile Rodgers \u2014 Get Lucky (Radio Edit)",
            isRadio = false,
            progress = 0.42f,
            source = "\u041c\u041e\u042f \u0412\u041e\u041b\u041d\u0410"
        )
        val flippers = flippersOf({ PlayerWidgetContent(track) }, dpSize)
        assertEquals(1, flippers.size)
        val flipper = flippers.single()
        assertTrue(flipper.isAutoStart)
        assertTrue(flipper.childCount >= 2)
        val slideTexts = (0 until flipper.childCount).mapNotNull { (flipper.getChildAt(it) as? TextView)?.text?.toString() }
        assertTrue(slideTexts.first().startsWith("Daft Punk"))
        assertTrue(slideTexts.any { it.contains("Get Lucky") })
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    @Test
    fun liveRadioIsNeverTicked() {
        // A live station's words change every few seconds: scrolling them reads as a torn line, so they are cut calmly
        val dpSize = DpSize(320.dp, 160.dp)
        val radio = playing.copy(
            title = "\u0415\u0432\u0440\u043e\u043f\u0430 \u041f\u043b\u044e\u0441",
            artist = "Daft Punk, Pharrell Williams, Nile Rodgers \u2014 Get Lucky (Radio Edit)",
            isRadio = true,
            progress = null,
            source = "\u0420\u0410\u0414\u0418\u041e",
            liveTitle = "Get Lucky",
            liveArtist = "Daft Punk, Pharrell Williams, Nile Rodgers"
        )
        assertEquals(0, flippersOf({ PlayerWidgetContent(radio) }, dpSize).size)
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun flippersOf(content: @Composable () -> Unit, dpSize: DpSize): List<ViewFlipper> {
        val composed = runBlocking {
            GlanceRemoteViews().compose(context, dpSize) {
                CompositionLocalProvider(LocalSize provides dpSize) {
                    content()
                }
            }
        }
        val host = FrameLayout(context)
        host.addView(composed.remoteViews.apply(context, host))
        val flippers = mutableListOf<ViewFlipper>()
        fun walk(v: View) {
            if (v is ViewFlipper) flippers += v
            if (v is ViewGroup) {
                for (i in 0 until v.childCount) walk(v.getChildAt(i))
            }
        }
        walk(host)
        return flippers
    }
}
