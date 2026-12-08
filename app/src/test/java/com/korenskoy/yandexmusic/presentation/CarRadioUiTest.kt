package com.korenskoy.yandexmusic.presentation

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.korenskoy.yandexmusic.data.dto.ArtistDto
import com.korenskoy.yandexmusic.data.dto.TrackDetailsDto
import com.korenskoy.yandexmusic.data.player.PlaylistSource
import com.korenskoy.yandexmusic.presentation.car.CarScreen
import com.korenskoy.yandexmusic.presentation.main.components.SettingsActions
import com.korenskoy.yandexmusic.presentation.main.components.SettingsPage
import com.korenskoy.yandexmusic.presentation.main.components.SettingsSheet
import com.korenskoy.yandexmusic.presentation.main.components.SettingsUiState
import com.korenskoy.yandexmusic.ui.theme.YandexMusicTheme
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Verifies radio metadata/fallback cover in CarScreen and removal of support/disclaimer from About settings. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w1280dp-h720dp-land-mdpi", application = Application::class)
class CarRadioUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun carScreenUpdatesRadioArtistAndShowsInitialFallbackWhenCoverBlank() {
        var currentTrack by mutableStateOf(
            TrackDetailsDto(
                id = JsonPrimitive("radio_europa-plus"),
                title = "Европа Плюс",
                artists = emptyList(),
                coverUri = null,
                durationMs = 0,
                isRadio = true
            )
        )
        compose.setContent {
            YandexMusicTheme(darkTheme = true) {
                CarScreen(
                    currentTrack = currentTrack,
                    isPlaying = true,
                    likedTrackIds = emptySet(),
                    onPlayPauseClick = {},
                    onNextClick = {},
                    onPrevClick = {},
                    onToggleLike = {},
                    onDislikeClick = {},
                    onPlayMyVibe = {},
                    onPlayFavorites = {},
                    onPlayHits = {},
                    onPlayDownloaded = {},
                    onPlayRadio = {},
                    onExit = {},
                    isLandscape = true,
                    source = PlaylistSource.RADIO
                )
            }
        }
        compose.onNodeWithText("Прямой эфир").assertIsDisplayed()
        compose.onNodeWithText("Е").assertExists()

        compose.runOnUiThread {
            currentTrack = currentTrack.copy(
                artists = listOf(ArtistDto(id = JsonPrimitive("0"), name = "Daft Punk — Get Lucky"))
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("Daft Punk — Get Lucky").assertIsDisplayed()
    }

    @Test
    fun aboutSettingsHasNoSupportRowOrDisclaimer() {
        compose.setContent {
            YandexMusicTheme(darkTheme = true) {
                SettingsSheet(
                    state = SettingsUiState(),
                    actions = SettingsActions(),
                    onDismiss = {},
                    initialPage = SettingsPage.ABOUT
                )
            }
        }
        compose.onNodeWithText("Поддержать разработчика").assertDoesNotExist()
        compose.onNodeWithText("Неофициальный клиент", substring = true).assertDoesNotExist()
    }
}
