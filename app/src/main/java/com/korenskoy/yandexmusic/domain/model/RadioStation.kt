package com.korenskoy.yandexmusic.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class RadioStation(
    /** Rotor station identifier in "<type>:<tag>" format (e.g. "genre:rusrock", "activity:driving"). */
    val id: String,
    val name: String,
    val subtitle: String = "",
    val logoUrl: String = "",
    val category: RadioCategory = RadioCategory.GENRES,
    val stationType: String = "genre",
    val isRecommended: Boolean = false,
    val isFavorite: Boolean = false,
    val brandColorStart: Long = 0xFF33333C,
    val brandColorEnd: Long = 0xFF1E1E24
)

enum class RadioCategory(val title: String) {
    ALL("Все"),
    FAVORITES("Избранное"),
    RECOMMENDED("Для вас"),
    GENRES("Жанры"),
    MOODS("Настроения"),
    ACTIVITIES("Занятия"),
    EPOCHS("Эпохи"),
    EDITORIAL("Подборки");

    companion object {
        fun fromRotorType(type: String): RadioCategory = when (type) {
            "genre", "micro-genre", "mix-by-genre", "mix-by-micro-genre" -> GENRES
            "mood", "mix-by-mood", "tempo", "mix-by-tempo" -> MOODS
            "activity", "mix-by-activity" -> ACTIVITIES
            "epoch" -> EPOCHS
            else -> EDITORIAL
        }
    }
}
