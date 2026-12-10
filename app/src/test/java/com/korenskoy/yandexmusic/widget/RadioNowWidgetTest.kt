package com.korenskoy.yandexmusic.widget

import android.app.Application
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * «Радио-эфир» 4×2: the station on top, its song and artist below, the controls at the foot — and the same words
 * folded into one row in a short card, with a single tap starting the station when the app is closed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RadioNowWidgetTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun station(
        live: Boolean,
        playing: Boolean = live,
        name: String = "Европа Плюс",
        liveTitle: String? = "Get Lucky",
        liveArtist: String? = "Daft Punk"
    ) = WidgetRadio(
        stationId = "europa-plus",
        name = name,
        subtitle = if (playing) "Прямой эфир" else "106.2 FM",
        isPlaying = playing,
        isCurrentStation = playing,
        isFavourite = false,
        previousId = "avtoradio",
        nextId = "rusradio",
        logo = null,
        liveTitle = if (live) liveTitle else null,
        liveArtist = if (live) liveArtist else null,
        frequency = "106.2 FM"
    )

    @Test
    fun theTallCardShowsTheStationAndItsSong() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(472.dp, 353.dp))
        provideComposable { RadioNowWidgetContent(station(live = true)) }
        // The station's own name goes above the song it is playing
        onNode(hasText("ЕВРОПА ПЛЮС")).assertExists()
        onNode(hasText("Get Lucky")).assertExists()
        onNode(hasText("Daft Punk")).assertExists()
        onNode(hasContentDescription("Воспроизведение или пауза")).assertExists()
        onNode(hasContentDescription("Следующий")).assertExists()
    }

    @Test
    fun withNothingOnTheAirTheStationStandsAlone() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(472.dp, 353.dp))
        provideComposable { RadioNowWidgetContent(station(live = false)) }
        onNode(hasText("Европа Плюс")).assertExists()
        onNode(hasText("106.2 FM")).assertExists()
        // Nothing is playing from this widget yet: the knob starts it without opening the app
        onNode(hasContentDescription("Включить радио")).assertExists()
    }

    @Test
    fun theShortCardFoldsIntoOneRow() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(320.dp, 110.dp))
        provideComposable { RadioNowWidgetContent(station(live = true)) }
        onNode(hasText("ЕВРОПА ПЛЮС")).assertExists()
        onNode(hasText("Get Lucky")).assertExists()
        onNode(hasContentDescription("Воспроизведение или пауза")).assertExists()
    }

    @Test
    fun withoutACatalogTheSameTapStartsTheRadio() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(320.dp, 110.dp))
        provideComposable {
            RadioNowWidgetContent(
                WidgetRadio(
                    stationId = null, name = null, subtitle = null, isPlaying = false, isCurrentStation = false,
                    isFavourite = false, previousId = null, nextId = null, logo = null
                )
            )
        }
        onNode(hasText("Радио")).assertExists()
        onNode(hasContentDescription("Включить радио")).assertExists()
    }
}
