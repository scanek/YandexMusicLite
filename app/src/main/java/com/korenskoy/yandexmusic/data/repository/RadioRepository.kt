package com.korenskoy.yandexmusic.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.korenskoy.yandexmusic.data.dto.YandexRadioRecentTrackDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioStationDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioWidgetDto
import com.korenskoy.yandexmusic.data.dto.YandexRadioWidgetsResponseDto
import com.korenskoy.yandexmusic.data.network.YandexRadioApi
import com.korenskoy.yandexmusic.domain.model.RadioCategory
import com.korenskoy.yandexmusic.domain.model.RadioStation
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Live track title ("Artist — Title") and optional artwork URL returned by recently-played. */
data class RadioNowPlaying(
    val title: String?,
    val coverUri: String? = null,
    val pollAfterMs: Long? = null,
    val isAuthoritative: Boolean = true
)

private val Context.radioDataStore: DataStore<Preferences> by preferencesDataStore(name = "radio_settings")

@Singleton
class RadioRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val api: YandexRadioApi?,
    private val json: Json
) {
    constructor(context: Context) : this(context, null, Json { ignoreUnknownKeys = true })

    private val favoritesKey = stringSetPreferencesKey("favorite_station_ids")
    private val lastKey = stringPreferencesKey("last_station_id")
    private val cacheFile: File by lazy { File(context.filesDir, CACHE_FILE_NAME) }

    private val _stations = MutableStateFlow(loadCachedOrBuiltin())
    val stations: StateFlow<List<RadioStation>> = _stations.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    val lastStationId: Flow<String?> = context.radioDataStore.data
        .catch { exception -> if (exception is IOException) emit(emptyPreferences()) else throw exception }
        .map { prefs -> prefs[lastKey] }

    suspend fun setLastStation(stationId: String) {
        context.radioDataStore.edit { prefs -> prefs[lastKey] = stationId }
    }

    val favoriteStationIds: Flow<Set<String>> = context.radioDataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { prefs -> prefs[favoritesKey] ?: emptySet() }

    fun getBuiltinStations(): List<RadioStation> = _stations.value.ifEmpty { curatedStations() }

    /**
     * Fetches personalized & full live FM/online station catalog from Yandex Radio
     * (radio.api.music.yandex.net / radio.yandex.ru).
     */
    suspend fun refreshStations() {
        val remote = api ?: return
        if (_isLoading.value) return
        _isLoading.value = true
        _loadFailed.value = false
        try {
            val merged = withContext(Dispatchers.IO) {
                coroutineScope {
                    val forYouDeferred = async {
                        runCatching { remote.getBlocksForYou().block?.stations.orEmpty() }.getOrNull()
                    }
                    val allDeferred = async {
                        runCatching { fetchAllPages(remote) }.getOrNull()
                    }
                    val forYou = forYouDeferred.await()
                    val all = allDeferred.await()
                    if (forYou == null && all == null) null else mergeStations(forYou.orEmpty(), all.orEmpty())
                }
            }
            if (!merged.isNullOrEmpty()) {
                _stations.value = merged
                saveCache(merged)
            } else {
                _loadFailed.value = true
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.w(TAG, "Failed to refresh Yandex Radio catalog", e)
            _loadFailed.value = true
        } finally {
            _isLoading.value = false
        }
    }

    private suspend fun fetchAllPages(remote: YandexRadioApi): List<YandexRadioStationDto> {
        val collected = ArrayList<YandexRadioStationDto>(320)
        var continueFrom: String? = null
        var pages = 0
        while (pages < MAX_PAGES) {
            val page = remote.getStations(limit = PAGE_LIMIT, continueFrom = continueFrom)
            collected += page.stations
            pages++
            val next = page.continueFrom
            if (!page.hasNext || next.isNullOrBlank() || next == continueFrom) break
            continueFrom = next
        }
        return collected
    }

    /**
     * Resolves a fresh signed HTTPS HLS (.m3u8) stream URL from Yandex Radio for [station].
     */
    suspend fun resolveStreamUrl(station: RadioStation): String? {
        val remote = api ?: return station.streamUrl.takeIf { it.startsWith("https://") }
        val initialStream = station.streamSlug.ifBlank {
            runCatching { remote.getStation(station.id) }.getOrNull()?.let(::pickDefaultStream)?.slug.orEmpty()
        }
        if (initialStream.isNotBlank()) {
            val firstTry = runCatching { remote.getStreamUrl(station.id, initialStream).url }
            val url = firstTry.getOrNull()
            if (!url.isNullOrBlank() && url.startsWith("https://")) return url
            val err = firstTry.exceptionOrNull()
            if (err != null && err !is HttpException) {
                Log.w(TAG, "Stream url request error for ${station.id}/$initialStream", err)
            }
        }
        val refreshedSlug = runCatching {
            remote.getStation(station.id).let(::pickDefaultStream)?.slug
        }.getOrNull().orEmpty()
        if (refreshedSlug.isNotBlank() && refreshedSlug != initialStream) {
            val retryUrl = runCatching { remote.getStreamUrl(station.id, refreshedSlug).url }.getOrNull()
            if (!retryUrl.isNullOrBlank() && retryUrl.startsWith("https://")) return retryUrl
        }
        return station.streamUrl.takeIf { it.startsWith("https://") }
    }

    /** Returns what is airing right now (preferring live widgets over recently-played history). */
    suspend fun fetchNowPlaying(station: RadioStation): RadioNowPlaying? {
        val remote = api ?: return null
        val streamId = station.streamSlug.ifBlank { station.streamShortSlug }
        if (streamId.isBlank()) return null
        if (station.supportsWidgets) {
            val widgets = runCatching { remote.getWidgets(station.id, streamId) }.getOrNull()
            if (widgets != null) return parseWidgetResponse(widgets)
        }
        if (!station.supportsRecentlyPlayed) return null
        val recent = runCatching {
            remote.getRecentlyPlayed(station.id, streamId)
        }.getOrNull()?.tracks.orEmpty()
        val track = recent.firstOrNull()?.track ?: return null
        return parseRecentTrack(track)?.copy(isAuthoritative = false)
    }

    suspend fun addFavorite(stationId: String) {
        context.radioDataStore.edit { prefs ->
            val current = prefs[favoritesKey] ?: emptySet()
            prefs[favoritesKey] = current + stationId
        }
    }

    suspend fun removeFavorite(stationId: String) {
        context.radioDataStore.edit { prefs ->
            val current = prefs[favoritesKey] ?: emptySet()
            prefs[favoritesKey] = current - stationId
        }
    }

    suspend fun toggleFavorite(stationId: String) {
        context.radioDataStore.edit { prefs ->
            val current = prefs[favoritesKey] ?: emptySet()
            prefs[favoritesKey] = if (stationId in current) current - stationId else current + stationId
        }
    }

    private fun loadCachedOrBuiltin(): List<RadioStation> {
        val cached = runCatching {
            if (!cacheFile.exists()) return@runCatching null
            json.decodeFromString(ListSerializer(RadioStation.serializer()), cacheFile.readText())
        }.getOrNull()
        return cached?.takeIf { it.isNotEmpty() } ?: curatedStations()
    }

    private suspend fun saveCache(list: List<RadioStation>) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(context.filesDir, "$CACHE_FILE_NAME.tmp")
            tmp.writeText(json.encodeToString(ListSerializer(RadioStation.serializer()), list))
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }

    internal fun mergeStations(
        forYou: List<YandexRadioStationDto>,
        all: List<YandexRadioStationDto>
    ): List<RadioStation> {
        val curatedById = curatedStations().associateBy { it.id }
        val seen = LinkedHashMap<String, RadioStation>()
        for (dto in forYou) {
            mapDto(dto, curatedById[dto.slug])?.let { seen.putIfAbsent(it.id, it) }
        }
        val sortedAll = all.sortedByDescending { it.listeners?.count ?: 0 }
        for (dto in sortedAll) {
            mapDto(dto, curatedById[dto.slug])?.let { seen.putIfAbsent(it.id, it) }
        }
        if (seen.isEmpty()) return curatedStations()
        return seen.values.toList()
    }

    internal fun mapDto(dto: YandexRadioStationDto, fallback: RadioStation? = null): RadioStation? {
        val slug = dto.slug.trim()
        val name = dto.name.trim()
        if (slug.isBlank() || name.isBlank()) return null

        val stream = pickDefaultStream(dto)
        val streamSlug = stream?.slug?.takeIf { it.isNotBlank() }
            ?: dto.userDefaultStreamSlug?.takeIf { it.isNotBlank() }
            ?: fallback?.streamSlug.orEmpty()
        val shortSlug = stream?.shortSlug?.takeIf { it.isNotBlank() } ?: fallback?.streamShortSlug.orEmpty()
        if (streamSlug.isBlank()) return null

        val rawLogo = dto.cardInfo?.logo ?: stream?.logo ?: fallback?.logoUrl.orEmpty()
        val logoUrl = normalizeLogoUrl(rawLogo)
        val colorHex = dto.cardInfo?.logoBackgroundColor ?: dto.cardInfo?.themeColor ?: stream?.logoBackgroundColor
        val startColor = parseColorLong(colorHex) ?: fallback?.brandColorStart ?: 0xFF282D3C
        val endColor = darkenColor(startColor)

        val genreSlugs = dto.genres.map { it.slug }
        val category = if (genreSlugs.isNotEmpty()) {
            RadioCategory.fromGenres(genreSlugs)
        } else {
            fallback?.category ?: RadioCategory.POPULAR
        }

        val freq = stream?.frequencyLabel ?: fallback?.frequency ?: "Online"
        val features = dto.availableFeatures + (stream?.availableFeatures ?: emptyList())
        val supportsRecent = "recently-played" in features || (fallback?.supportsRecentlyPlayed == true)
        val supportsWidgets = if (features.isNotEmpty()) "widgets" in features else (fallback?.supportsWidgets ?: true)

        return RadioStation(
            id = slug,
            name = name,
            frequency = freq,
            streamUrl = fallback?.streamUrl.orEmpty(),
            logoUrl = logoUrl,
            category = category,
            format = "HLS AAC",
            loudness = fallback?.loudness,
            brandColorStart = startColor,
            brandColorEnd = endColor,
            streamSlug = streamSlug,
            streamShortSlug = shortSlug,
            listenersCount = dto.listeners?.count ?: fallback?.listenersCount ?: 0,
            supportsRecentlyPlayed = supportsRecent,
            supportsWidgets = supportsWidgets
        )
    }

    private fun pickDefaultStream(dto: YandexRadioStationDto) =
        dto.streams.firstOrNull { it.slug == dto.userDefaultStreamSlug } ?: dto.streams.firstOrNull()

    companion object {
        private const val TAG = "RadioRepository"
        private const val CACHE_FILE_NAME = "yandex_radio_cache_v2.json"
        private const val MAX_PAGES = 8
        private const val PAGE_LIMIT = 100

        fun parseWidgetResponse(response: YandexRadioWidgetsResponseDto): RadioNowPlaying {
            val poll = response.pollAfterMs
            val trackWidget = response.widgets.firstOrNull { it.type == "music_track" && it.track != null }
            if (trackWidget?.track != null) {
                val parsed = parseRecentTrack(trackWidget.track)
                if (parsed != null) return parsed.copy(pollAfterMs = poll, isAuthoritative = true)
            }
            val showWidget = response.widgets.firstOrNull { it.type == "show" && !it.show?.name.isNullOrBlank() }
            if (showWidget != null) {
                return parseShowWidget(showWidget, poll)
            }
            return RadioNowPlaying(title = null, coverUri = null, pollAfterMs = poll, isAuthoritative = true)
        }

        private fun parseShowWidget(widget: YandexRadioWidgetDto, pollAfterMs: Long?): RadioNowPlaying {
            val showName = widget.show?.name?.trim()?.takeIf { it.isNotEmpty() }
            val showCover = widget.show?.imageUrl?.takeIf { it.isNotBlank() }?.let(::normalizeLogoUrl)?.takeIf { it.isNotBlank() }
            return RadioNowPlaying(title = showName, coverUri = showCover, pollAfterMs = pollAfterMs, isAuthoritative = true)
        }

        fun parseRecentTrack(track: YandexRadioRecentTrackDto): RadioNowPlaying? {
            val artist = track.artist?.trim().orEmpty()
            val title = track.title?.trim().orEmpty()
            val formatted = when {
                artist.isNotEmpty() && title.isNotEmpty() -> "$artist — $title"
                title.isNotEmpty() -> title
                artist.isNotEmpty() -> artist
                else -> null
            }
            val rawCover = track.yandexCover?.takeIf { it.isNotBlank() } ?: track.externalCover?.takeIf { it.isNotBlank() }
            val coverUri = rawCover?.let(::normalizeLogoUrl)?.takeIf { it.isNotBlank() }
            if (formatted == null && coverUri == null) return null
            return RadioNowPlaying(title = formatted, coverUri = coverUri)
        }

        fun normalizeLogoUrl(raw: String?): String {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty()) return ""
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://${trimmed.removePrefix("//")}"
            }
            return withScheme.replace("%%", "400x400")
        }

        internal fun parseColorLong(hex: String?): Long? {
            val clean = hex?.trim()?.removePrefix("#") ?: return null
            if (clean.length != 6) return null
            val rgb = clean.toLongOrNull(16) ?: return null
            return 0xFF000000L or rgb
        }

        internal fun darkenColor(argb: Long): Long {
            val r = (((argb ushr 16) and 0xFF) * 0.55f).toLong().coerceIn(0L, 255L)
            val g = (((argb ushr 8) and 0xFF) * 0.55f).toLong().coerceIn(0L, 255L)
            val b = ((argb and 0xFF) * 0.55f).toLong().coerceIn(0L, 255L)
            return 0xFF000000L or (r shl 16) or (g shl 8) or b
        }

        private fun st(
            slug: String,
            name: String,
            frequency: String,
            streamSlug: String,
            shortSlug: String,
            logoUrl: String,
            category: RadioCategory,
            color: Long,
            recent: Boolean = true
        ) = RadioStation(
            id = slug,
            name = name,
            frequency = frequency,
            streamUrl = "",
            logoUrl = logoUrl,
            category = category,
            format = "HLS AAC",
            brandColorStart = color,
            brandColorEnd = darkenColor(color),
            streamSlug = streamSlug,
            streamShortSlug = shortSlug,
            supportsRecentlyPlayed = recent
        )

        /**
         * Built-in curated stations matching live radio.yandex.ru (radio.api.music.yandex.net/radio/v1/stations)
         * so playback, voice search and FM dial work immediately before/without a catalog refresh.
         */
        fun curatedStations(): List<RadioStation> = listOf(
            st("europa-plus", "Европа Плюс", "106.2 FM", "europa-plus-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/69699/img.6a05a6a0f7cf54356f39bdef/400x400", RadioCategory.POPULAR, 0xFF00609E),
            st("avtoradio", "Авторадио", "90.3 FM", "avtoradio-moscow-and-moscow-oblast", "moscow-and-moscow-oblast", "https://avatars.mds.yandex.net/get-music-misc/28052/img.6a0629419125a3736bf500f5/400x400", RadioCategory.POPULAR, 0xFF4B80C1),
            st("marusya", "Маруся ФМ", "91.4 FM", "marusya-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a6dd9dbba16c1621981d/400x400", RadioCategory.POPULAR, 0xFF12100B),
            st("radiovanya", "Радио Ваня", "Online", "radiovanya-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/49997/img.6a05a74f9dbba16c1621983f/400x400", RadioCategory.POPULAR, 0xFFE20816),
            st("rusradio", "Русское радио", "105.7 FM", "rusradio-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a7659125a3736bf4fcd8/400x400", RadioCategory.POPULAR, 0xFFE31E24),
            st("dorognoe-radio", "Дорожное радио", "96.0 FM", "dorognoe-radio-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a6999125a3736bf4fcaa/400x400", RadioCategory.POPULAR, 0xFFFFCC00),
            st("new-radio", "Новое радио", "98.4 FM", "new-radio-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a6eb820b9421738613f7/400x400", RadioCategory.POPULAR, 0xFFDC0C15),
            st("like-fm", "Like FM", "87.9 FM", "like-fm-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a6d30b363c1b09568201/400x400", RadioCategory.DANCE, 0xFFBE185D),
            st("energy", "Радио ЭНЕРДЖИ (NRG)", "104.2 FM", "energy-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a69d820b9421738613da/400x400", RadioCategory.DANCE, 0xFFFF0000),
            st("hit-fm", "Хит FM", "107.4 FM", "hit-fm-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a6adf7cf54356f39bdf3/400x400", RadioCategory.POPULAR, 0xFFDB3459),
            st("love-radio", "Love Radio", "106.6 FM", "love-radio-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/69699/img.6a05a6d8f7cf54356f39bdfd/400x400", RadioCategory.POPULAR, 0xFFFF0000, recent = false),
            st("record", "Радио Рекорд", "88.9 FM", "record-moscow-and-moscow-oblast", "moscow-and-moscow-oblast", "https://avatars.mds.yandex.net/get-music-misc/49997/img.6a05a754f7cf54356f39be15/400x400", RadioCategory.DANCE, 0xFF404040),
            st("radio-dfm", "DFM", "101.2 FM", "radio-dfm-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a7124acda977fc15d071/400x400", RadioCategory.DANCE, 0xFFFFE601),
            st("deep-fm", "Deep FM", "Online", "deep-fm-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/69699/img.6a05a69204649b6fb4c9bc20/400x400", RadioCategory.DANCE, 0xFFD55B5C),
            st("nashe", "НАШЕ Радио", "101.7 FM", "nashe-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/69699/img.6a05a6ea0b363c1b09568205/400x400", RadioCategory.ROCK, 0xFFC53A37),
            st("maximum", "Maximum", "103.7 FM", "maximum-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a6def7cf54356f39be01/400x400", RadioCategory.ROCK, 0xFF404040),
            st("rock-fm", "ROCK FM", "95.2 FM", "rock-fm-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a75c820b94217386141d/400x400", RadioCategory.ROCK, 0xFFD14A43),
            st("rusrock", "Радио Русский Рок", "Online", "rusrock-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a7669dbba16c16219845/400x400", RadioCategory.ROCK, 0xFFAD423D),
            st("retro-fm", "Ретро FM", "88.3 FM", "retro-fm-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a75804649b6fb4c9bc49/400x400", RadioCategory.RETRO, 0xFFE10F78),
            st("radio-dacha", "Радио Дача", "92.4 FM", "radio-dacha-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/34161/img.6a673fa77b405521c9c6de56/400x400", RadioCategory.RETRO, 0xFF1A82C1, recent = false),
            st("chanson", "Радио Шансон", "103.0 FM", "chanson-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/2419084/img.6a69f83a9968bd3071cabd33/400x400", RadioCategory.RETRO, 0xFF3752A6),
            st("radio7", "Радио 7 на семи холмах", "104.7 FM", "radio7-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a74b16538b5c96decdd7/400x400", RadioCategory.RETRO, 0xFFFD652E),
            st("retro-hit", "Ретро Хит", "Online", "retro-hit-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/49997/img.6a05a7599dbba16c16219843/400x400", RadioCategory.RETRO, 0xFF935253),
            st("relax-fm", "Relax FM", "90.8 FM", "relax-fm-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a7554acda977fc15d082/400x400", RadioCategory.RELAX, 0xFF1E5D54, recent = false),
            st("monte-carlo", "Монте Карло", "102.1 FM", "monte-carlo-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/2419084/img.6a2acc5e6b6bc332aaa13b57/orig", RadioCategory.RELAX, 0xFF10312B),
            st("chocolate", "Кавер-радио Шоколад", "98.0 FM", "chocolate-moscow-and-moscow-oblast", "moscow-and-moscow-oblast", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a68e820b9421738613d2/400x400", RadioCategory.RELAX, 0xFFE92D1C),
            st("romantika", "Romantika", "98.8 FM", "romantika-moscow-and-moscow-oblast", "moscow-and-moscow-oblast", "https://avatars.mds.yandex.net/get-music-misc/28592/img.6a05a7609125a3736bf4fcd6/400x400", RadioCategory.RELAX, 0xFF582671),
            st("comedy-radio", "Comedy radio", "102.5 FM", "comedy-radio-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a6919dbba16c16219811/400x400", RadioCategory.TALK, 0xFFE30613),
            st("veseloeradio", "Юмор FM", "88.7 FM", "veseloeradio-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/49997/img.6a05a7904acda977fc15d08c/400x400", RadioCategory.TALK, 0xFFFFDD00, recent = false),
            st("vesti-fm", "Вести FM", "97.6 FM", "vesti-fm-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/49997/img.6a05a7919dbba16c16219853/400x400", RadioCategory.TALK, 0xFF3D3D95, recent = false),
            st("mayak", "Маяк", "103.4 FM", "mayak-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a6df9f12022e9d458b25/400x400", RadioCategory.TALK, 0xFFFF0000, recent = false),
            st("komsomolskaya-pravda", "Комсомольская правда", "97.2 FM", "komsomolskaya-pravda-moscow", "moscow", "https://avatars.mds.yandex.net/get-music-misc/69699/img.6a05a6c416538b5c96decdc7/400x400", RadioCategory.TALK, 0xFF0071BB, recent = false),
            st("radio-sputnik", "Радио Sputnik", "91.2 FM", "radio-sputnik-russia", "russia", "https://avatars.mds.yandex.net/get-music-misc/70850/img.6a05a7419125a3736bf4fcd0/400x400", RadioCategory.TALK, 0xFFFF9609)
        )
    }
}
