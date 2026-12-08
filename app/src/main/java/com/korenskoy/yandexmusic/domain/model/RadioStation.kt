package com.korenskoy.yandexmusic.domain.model

import androidx.annotation.DrawableRes
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class RadioStation(
    val id: String,
    val name: String,
    val frequency: String,
    val streamUrl: String,
    val logoUrl: String,
    val category: RadioCategory,
    val format: String? = null,
    val loudness: Double? = null,
    val isFavorite: Boolean = false,
    @Transient @DrawableRes val iconRes: Int? = null,
    val brandColorStart: Long = 0xFF33333C,
    val brandColorEnd: Long = 0xFF1E1E24,
    val streamSlug: String = "",
    val streamShortSlug: String = "",
    val listenersCount: Int = 0,
    val supportsRecentlyPlayed: Boolean = false,
    val supportsWidgets: Boolean = true
)

enum class RadioCategory(val title: String) {
    ALL("Все"),
    FAVORITES("Избранное"),
    POPULAR("Популярные"),
    DANCE("Dance & Club"),
    ROCK("Рок"),
    RETRO("Ретро"),
    RELAX("Relax"),
    TALK("Разговорные");

    companion object {
        private val DANCE_GENRES = setOf("dance", "electronic", "house", "techno", "trance", "synthwave", "gta", "hip-hop", "russian-rap", "rnb", "funk")
        private val ROCK_GENRES = setOf("rock", "russian-rock", "classic-rock", "hard-rock", "alternative", "punk", "grunge", "indie", "ska")
        private val RETRO_GENRES = setOf("retro", "disco", "chanson")
        private val RELAX_GENRES = setOf("lounge", "chillout", "ambient", "jazz", "smooth-jazz", "soft-jazz", "classical", "neoclassical", "new-age", "blues", "soul", "swing")
        private val TALK_GENRES = setOf("talk", "news", "interview", "sport", "humor", "kids")

        fun fromGenres(genreSlugs: List<String>, fallbackPopular: Boolean = true): RadioCategory {
            val normalized = genreSlugs.map { it.lowercase() }
            return when {
                normalized.any { it in TALK_GENRES } -> TALK
                normalized.any { it in DANCE_GENRES } -> DANCE
                normalized.any { it in ROCK_GENRES } -> ROCK
                normalized.any { it in RETRO_GENRES } -> RETRO
                normalized.any { it in RELAX_GENRES } -> RELAX
                fallbackPopular -> POPULAR
                else -> POPULAR
            }
        }
    }
}
