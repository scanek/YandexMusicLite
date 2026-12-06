package com.korenskoy.yandexmusic.presentation.radio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.korenskoy.yandexmusic.data.player.PlayRequests
import com.korenskoy.yandexmusic.data.player.PlaybackController
import com.korenskoy.yandexmusic.data.repository.RadioRepository
import com.korenskoy.yandexmusic.data.repository.RadioRules
import com.korenskoy.yandexmusic.domain.model.RadioStation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Yandex Radio stations and favourites (a favourite station is the radio's "like" in the players). */
@HiltViewModel
class RadioViewModel @Inject constructor(
    private val radioRepository: RadioRepository,
    private val playbackController: PlaybackController,
    private val playRequests: PlayRequests
) : ViewModel() {

    val stations: StateFlow<List<RadioStation>> = radioRepository.stations
    val isLoading: StateFlow<Boolean> = radioRepository.isLoading

    val favoriteStationIds: StateFlow<Set<String>> = radioRepository.favoriteStationIds
        .let { flow ->
            // Keep existing StateFlow behavior with initial empty set
            kotlinx.coroutines.flow.SharingStarted.Lazily.let { started ->
                flow.let { f -> kotlinx.coroutines.flow.stateIn(f, viewModelScope, started, emptySet()) }
            }
        }

    init {
        viewModelScope.launch { radioRepository.refreshStations() }
    }

    fun refresh() {
        viewModelScope.launch { radioRepository.refreshStations() }
    }

    /** A station the user chose: switching music on, «Разворачивать плеер» opens the player for it (as for a track). */
    fun play(station: RadioStation) {
        playRequests.userStarted()
        playbackController.playRadioStation(station)
    }

    /** "Радио" in the car: the station that played last, else the first favourite, else the first of the list. */
    fun playFirst() {
        viewModelScope.launch {
            val start = RadioRules.start(stations.value, radioRepository.favoriteStationIds.first(), radioRepository.lastStationId.first())
            start?.let { play(it) }
        }
    }

    fun toggleFavorite(stationId: String) {
        viewModelScope.launch { radioRepository.toggleFavorite(stationId) }
    }

    fun removeFavorite(stationId: String) {
        viewModelScope.launch { radioRepository.removeFavorite(stationId) }
    }
}
