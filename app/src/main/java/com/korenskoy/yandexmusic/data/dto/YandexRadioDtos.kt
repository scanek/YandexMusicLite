package com.korenskoy.yandexmusic.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive

@Serializable
data class YandexRadioStationsPageDto(
    @SerialName("stations") val stations: List<YandexRadioStationDto> = emptyList(),
    @SerialName("hasNext") val hasNext: Boolean = false,
    @SerialName("continueFrom") val continueFrom: String? = null
)

@Serializable
data class YandexRadioForYouResponseDto(
    @SerialName("block") val block: YandexRadioForYouBlockDto? = null
)

@Serializable
data class YandexRadioForYouBlockDto(
    @SerialName("label") val label: String? = null,
    @SerialName("stations") val stations: List<YandexRadioStationDto> = emptyList()
)

@Serializable
data class YandexRadioStationDto(
    @SerialName("slug") val slug: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("cardInfo") val cardInfo: YandexRadioCardInfoDto? = null,
    @SerialName("genres") val genres: List<YandexRadioGenreDto> = emptyList(),
    @SerialName("streams") val streams: List<YandexRadioStreamDto> = emptyList(),
    @SerialName("listeners") val listeners: YandexRadioListenersDto? = null,
    @SerialName("userDefaultStreamSlug") val userDefaultStreamSlug: String? = null,
    @SerialName("availableFeatures") val availableFeatures: List<String> = emptyList()
)

@Serializable
data class YandexRadioCardInfoDto(
    @SerialName("logo") val logo: String? = null,
    @SerialName("logoBackgroundColor") val logoBackgroundColor: String? = null,
    @SerialName("themeColor") val themeColor: String? = null,
    @SerialName("shortDescription") val shortDescription: String? = null,
    @SerialName("ultraShortDescription") val ultraShortDescription: String? = null
)

@Serializable
data class YandexRadioGenreDto(
    @SerialName("slug") val slug: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("alternativeName") val alternativeName: String? = null
)

@Serializable
data class YandexRadioStreamDto(
    @SerialName("name") val name: String? = null,
    @SerialName("compactName") val compactName: String? = null,
    @SerialName("slug") val slug: String = "",
    @SerialName("shortSlug") val shortSlug: String = "",
    @SerialName("logo") val logo: String? = null,
    @SerialName("logoBackgroundColor") val logoBackgroundColor: String? = null,
    @SerialName("themeColor") val themeColor: String? = null,
    @SerialName("availableFeatures") val availableFeatures: List<String> = emptyList(),
    @SerialName("frequency") val frequency: JsonPrimitive? = null
) {
    val frequencyLabel: String?
        get() {
            val raw = frequency?.content?.takeIf { it.isNotBlank() && it != "null" } ?: return null
            val clean = if (raw.endsWith(".0")) raw.removeSuffix(".0") else raw
            return "$clean FM"
        }
}

@Serializable
data class YandexRadioListenersDto(
    @SerialName("type") val type: String? = null,
    @SerialName("count") val count: Int? = null
)

@Serializable
data class YandexRadioStreamUrlDto(
    @SerialName("url") val url: String? = null,
    @SerialName("episodeId") val episodeId: String? = null
)

@Serializable
data class YandexRadioRecentlyPlayedDto(
    @SerialName("tracks") val tracks: List<YandexRadioRecentItemDto> = emptyList()
)

@Serializable
data class YandexRadioRecentItemDto(
    @SerialName("track") val track: YandexRadioRecentTrackDto? = null,
    @SerialName("timestamp") val timestamp: Long? = null
)

@Serializable
data class YandexRadioRecentTrackDto(
    @SerialName("trackId") val trackId: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("artist") val artist: String? = null,
    @SerialName("yandexCover") val yandexCover: String? = null,
    @SerialName("externalCover") val externalCover: String? = null
)

@Serializable
data class YandexRadioWidgetsResponseDto(
    @SerialName("widgets") val widgets: List<YandexRadioWidgetDto> = emptyList(),
    @SerialName("timestamp") val timestamp: Long? = null,
    @SerialName("pollAfterMs") val pollAfterMs: Long? = null
)

@Serializable
data class YandexRadioWidgetDto(
    @SerialName("id") val id: String? = null,
    @SerialName("type") val type: String? = null,
    @SerialName("track") val track: YandexRadioRecentTrackDto? = null,
    @SerialName("show") val show: YandexRadioShowDto? = null
)

@Serializable
data class YandexRadioShowDto(
    @SerialName("id") val id: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("imageUrl") val imageUrl: String? = null
)
