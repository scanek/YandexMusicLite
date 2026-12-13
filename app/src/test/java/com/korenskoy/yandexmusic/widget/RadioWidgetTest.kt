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
 * «Радио» on the home screen: the station that played last is one tap away, its presets are the neighbour buttons,
 * and the card itself opens the radio page. Nothing here opens the app to start the music.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class RadioWidgetTest {

    private val context = ApplicationProvider.getApplicationContext<Application>()

    private fun station(
        name: String = "Европа Плюс",
        subtitle: String = "106.2 FM",
        playing: Boolean = false,
        favourite: Boolean = false
    ) = WidgetRadio(
        stationId = "europa-plus",
        name = name,
        subtitle = subtitle,
        isPlaying = playing,
        isCurrentStation = playing,
        isFavourite = favourite,
        previousId = "avtoradio",
        nextId = "rusradio",
        logo = null
    )

    @Test
    fun theStationIsOneTapAway() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(320.dp, 72.dp))
        provideComposable { RadioWidgetContent(station()) }
        onNode(hasText("Европа Плюс")).assertExists()
        onNode(hasText("106.2 FM")).assertExists()
        // The knob starts the station, not the app; the presets step to its neighbours
        onNode(hasContentDescription("Включить радио")).assertExists()
        onNode(hasContentDescription("Предыдущий")).assertExists()
        onNode(hasContentDescription("Следующий")).assertExists()
    }

    @Test
    fun aStationThatSoundsPausesInsteadOfRestarting() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(320.dp, 72.dp))
        provideComposable { RadioWidgetContent(station(subtitle = "Прямой эфир", playing = true)) }
        onNode(hasText("Прямой эфир")).assertExists()
        onNode(hasContentDescription("Воспроизведение или пауза")).assertExists()
    }

    @Test
    fun theWideWidgetMarksTheStationAsAFavourite() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(430.dp, 72.dp))
        provideComposable { RadioWidgetContent(station(favourite = true)) }
        onNode(hasContentDescription("Нравится")).assertExists()
    }

    @Test
    fun liveRadioShowsTrackTitleAndArtistOnTheLineWidget() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(430.dp, 72.dp))
        provideComposable {
            RadioWidgetContent(
                station(subtitle = "Прямой эфир", playing = true).copy(
                    liveTitle = "Get Lucky",
                    liveArtist = "Daft Punk"
                )
            )
        }
        onNode(hasText("Get Lucky")).assertExists()
        onNode(hasText("Daft Punk · Европа Плюс")).assertExists()
    }

    @Test
    fun withNoCatalogTheSameTapStartsTheRadio() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(320.dp, 72.dp))
        provideComposable {
            RadioWidgetContent(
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
