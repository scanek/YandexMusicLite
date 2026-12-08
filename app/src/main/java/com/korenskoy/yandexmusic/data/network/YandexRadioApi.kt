package com.korenskoy.yandexmusic.data.network

import com.korenskoy.yandexmusic.data.dto.YandexRadioForYouResponseDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioRecentlyPlayedDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStationDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStationsPageDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStreamUrlDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioWidgetsResponseDto
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Official Yandex Radio (radio.yandex.ru / ru.yandex.mobile.fmradio) REST API.
 * Uses Yandex Music API hosts and serves adaptive HLS (.m3u8) live FM/online streams.
 */
interface YandexRadioApi {

    @Headers("X-Yandex-Music-Client: $CLIENT_HEADER")
    @GET("radio/v1/stations")
    suspend fun getStations(
        @Query("userRegion") userRegion: String = DEFAULT_REGION,
        @Query("limit") limit: Int = 100,
        @Query("continueFrom") continueFrom: String? = null
    ): YandexRadioStationsPageDto

    @Headers("X-Yandex-Music-Client: $CLIENT_HEADER")
    @GET("radio/v1/blocks/for-you")
    suspend fun getBlocksForYou(
        @Query("userRegion") userRegion: String = DEFAULT_REGION,
        @Query("limit") limit: Int = 30
    ): YandexRadioForYouResponseDto

    @Headers("X-Yandex-Music-Client: $CLIENT_HEADER")
    @GET("radio/v1/stations/{slug}")
    suspend fun getStation(
        @Path("slug") slug: String,
        @Query("userRegion") userRegion: String = DEFAULT_REGION
    ): YandexRadioStationDto

    @Headers(
        "X-Yandex-Music-Client: $CLIENT_HEADER",
        "Cache-Control: no-cache"
    )
    @GET("radio/v1/stations/{stationSlug}/streams/{streamSlug}/url")
    suspend fun getStreamUrl(
        @Path("stationSlug") stationSlug: String,
        @Path("streamSlug") streamSlug: String
    ): YandexRadioStreamUrlDto

    @Headers(
        "X-Yandex-Music-Client: $CLIENT_HEADER",
        "Cache-Control: no-cache"
    )
    @GET("radio/v1/stations/{stationSlug}/streams/{streamId}/recently-played")
    suspend fun getRecentlyPlayed(
        @Path("stationSlug") stationSlug: String,
        @Path("streamId") streamId: String
    ): YandexRadioRecentlyPlayedDto

    @Headers(
        "X-Yandex-Music-Client: $CLIENT_HEADER",
        "Cache-Control: no-cache"
    )
    @GET("radio/v1/stations/{stationSlug}/streams/{streamId}/widgets")
    suspend fun getWidgets(
        @Path("stationSlug") stationSlug: String,
        @Path("streamId") streamId: String
    ): YandexRadioWidgetsResponseDto

    companion object {
        const val BASE_URL = "https://radio.api.music.yandex.net/"
        const val DEFAULT_REGION = "moscow"
        const val CLIENT_HEADER = "YandexMusicAndroidRadio/24026611"
    }
}
