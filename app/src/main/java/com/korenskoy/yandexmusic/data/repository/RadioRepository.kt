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
import com.korenskoy.yandexmusic.data.dto.RotorStationEntryDto
import com.korenskoy.yandexmusic.data.network.YandexMusicApi
import com.korenskoy.yandexmusic.domain.model.RadioCategory
import com.korenskoy.yandexmusic.domain.model.RadioStation
import com.korenskoy.yandexmusic.utils.CoverSize
import com.korenskoy.yandexmusic.utils.toCoverUrl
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
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.radioDataStore: DataStore<Preferences> by preferencesDataStore(name = "radio_settings")

@Singleton
class RadioRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val api: YandexMusicApi?,
    private val json: Json
) {
    constructor(context: Context) : this(context, null, Json { ignoreUnknownKeys = true })

    private val favoritesKey = stringSetPreferencesKey("favorite_station_ids")
    private val lastKey = stringPreferencesKey("last_station_id")
    private val cacheFile: File get() = File(context.filesDir, CACHE_FILE_NAME)

    private val _stations = MutableStateFlow(loadCachedOrBuiltin())
    val stations: StateFlow<List<RadioStation>> = _stations.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    /** The station that played last: «Радио» in the car starts it again. */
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

    /**
     * Current station list: cached/API stations if fetched, otherwise curated Yandex Radio fallback stations.
     */
    fun getBuiltinStations(): List<RadioStation> = _stations.value.ifEmpty { curatedStations() }

    /**
     * Fetches personalized dashboard recommendations + the full Yandex Radio Rotor catalog.
     * Operates strictly over Yandex Music API endpoints (whitelist-friendly, high quality).
     */
    suspend fun refreshStations() {
        val remote = api ?: return
        if (_isLoading.value) return
        _isLoading.value = true
        _loadFailed.value = false
        try {
            val merged = withContext(Dispatchers.IO) {
                coroutineScope {
                    val dashboardDeferred = async { runCatching { remote.getRotorStationsDashboard().result?.stations.orEmpty() }.getOrNull() }
                    val listDeferred = async { runCatching { remote.getRotorStationsList().result.orEmpty() }.getOrNull() }
                    val dashboard = dashboardDeferred.await()
                    val all = listDeferred.await()
                    if (dashboard == null && all == null) {
                        null
                    } else {
                        mergeStations(dashboard.orEmpty(), all.orEmpty())
                    }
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
            Log.w(TAG, "Failed to refresh Yandex Radio stations", e)
            _loadFailed.value = true
        } finally {
            _isLoading.value = false
        }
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
                tmp.copyTo(cacheFile, overwrite = true)
                tmp.delete()
            }
        }.onFailure { Log.w(TAG, "Could not cache Yandex Radio stations", it) }
    }

    internal fun mergeStations(
        dashboard: List<RotorStationEntryDto>,
        all: List<RotorStationEntryDto>
    ): List<RadioStation> {
        val byId = LinkedHashMap<String, RadioStation>()
        for (entry in dashboard) {
            mapDto(entry, recommended = true)?.let { byId.putIfAbsent(it.id, it) }
        }
        val recommendedIds = byId.keys.toSet()
        for (entry in all) {
            val mapped = mapDto(entry, recommended = false) ?: continue
            val existing = byId[mapped.id]
            if (existing == null) {
                byId[mapped.id] = mapped
            } else if (existing.subtitle.isBlank() && mapped.subtitle.isNotBlank()) {
                byId[mapped.id] = existing.copy(subtitle = mapped.subtitle)
            }
        }
        // Keep curated fallback stations available at top-level if API returned partial data
        for (fallback in curatedStations()) {
            val existing = byId[fallback.id]
            if (existing == null) {
                byId[fallback.id] = fallback
            } else if (existing.id in recommendedIds && !existing.isRecommended) {
                byId[fallback.id] = existing.copy(isRecommended = true)
            }
        }
        return byId.values.toList()
    }

    internal fun mapDto(entry: RotorStationEntryDto, recommended: Boolean): RadioStation? {
        val meta = entry.station ?: return null
        val idDto = meta.id ?: return null
        if (idDto.type.isBlank() || idDto.tag.isBlank()) return null
        val rotorId = "${idDto.type}:${idDto.tag}"
        val name = meta.name?.takeIf { it.isNotBlank() } ?: entry.data?.title?.takeIf { it.isNotBlank() } ?: return null
        val category = RadioCategory.fromRotorType(idDto.type)
        val rawDesc = entry.data?.description?.takeIf { it.isNotBlank() }
            ?: entry.rupDescription?.takeIf { it.isNotBlank() }
            ?: category.title
        val rawLogo = meta.icon?.imageUrl ?: entry.data?.imageUri ?: meta.fullImageUrl
        val logoUrl = formatImageUrl(rawLogo)
        val (startColor, endColor) = gradientFromHex(meta.icon?.backgroundColor)
        return RadioStation(
            id = rotorId,
            name = name,
            subtitle = rawDesc,
            logoUrl = logoUrl,
            category = category,
            stationType = idDto.type,
            isRecommended = recommended,
            brandColorStart = startColor,
            brandColorEnd = endColor
        )
    }

    companion object {
        private const val TAG = "RadioRepository"
        private const val CACHE_FILE_NAME = "yandex_radio_stations.json"

        internal fun formatImageUrl(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            val resolved = raw.toCoverUrl(CoverSize.Medium) ?: return ""
            return if (resolved.startsWith("http")) resolved else "https://$resolved"
        }

        internal fun gradientFromHex(hex: String?): Pair<Long, Long> {
            val clean = hex?.trim()?.removePrefix("#")
            val rgb = clean?.toLongOrNull(16)
            if (rgb == null || clean.length != 6) {
                return 0xFF2B3242L to 0xFF171A22L
            }
            val start = 0xFF000000L or rgb
            val r = (((rgb ushr 16) and 0xFF) * 0.45).toLong().coerceIn(0, 255)
            val g = (((rgb ushr 8) and 0xFF) * 0.45).toLong().coerceIn(0, 255)
            val b = ((rgb and 0xFF) * 0.45).toLong().coerceIn(0, 255)
            val end = 0xFF000000L or (r shl 16) or (g shl 8) or b
            return start to end
        }

        fun curatedStations(): List<RadioStation> = listOf(
            RadioStation("genre:pop", "Поп", "Главные поп-хиты", category = RadioCategory.GENRES, isRecommended = true, brandColorStart = 0xFFFF6665, brandColorEnd = 0xFF732E2D),
            RadioStation("genre:rusrock", "Русский рок", "Классика и новинки русского рока", category = RadioCategory.GENRES, isRecommended = true, brandColorStart = 0xFF3E4A5B, brandColorEnd = 0xFF1C2129),
            RadioStation("genre:rock", "Рок", "Мировой рок всех поколений", category = RadioCategory.GENRES, isRecommended = true, brandColorStart = 0xFF7F1D1D, brandColorEnd = 0xFF390D0D),
            RadioStation("genre:electronics", "Электроника", "Электронная сцена и биты", category = RadioCategory.GENRES, isRecommended = true, brandColorStart = 0xFF0E7490, brandColorEnd = 0xFF063441),
            RadioStation("genre:dance", "Танцевальная", "Клубные и танцевальные хиты", category = RadioCategory.GENRES, isRecommended = true, brandColorStart = 0xFF7C3AED, brandColorEnd = 0xFF381A6B),
            RadioStation("activity:driving", "В дорогу", "Музыка для комфортной поездки", category = RadioCategory.ACTIVITIES, stationType = "activity", isRecommended = true, brandColorStart = 0xFF1D4ED8, brandColorEnd = 0xFF0D2361),
            RadioStation("genre:rusrap", "Русский рэп", "Актуальный русскоязычный хип-хоп", category = RadioCategory.GENRES, brandColorStart = 0xFF374151, brandColorEnd = 0xFF191D24),
            RadioStation("genre:rap", "Рэп и хип-хоп", "Зарубежный и отечественный рэп", category = RadioCategory.GENRES, brandColorStart = 0xFF4B5563, brandColorEnd = 0xFF22262C),
            RadioStation("genre:rusestrada", "Русская эстрада", "Любимые отечественные песни", category = RadioCategory.GENRES, brandColorStart = 0xFFB91C1C, brandColorEnd = 0xFF530D0D),
            RadioStation("genre:chill", "Чилл", "Спокойная атмосферная музыка", category = RadioCategory.GENRES, brandColorStart = 0xFF0F766E, brandColorEnd = 0xFF073532),
            RadioStation("genre:lounge", "Лаунж", "Мягкий фоновый звук", category = RadioCategory.GENRES, brandColorStart = 0xFF334155, brandColorEnd = 0xFF171D26),
            RadioStation("genre:jazz", "Джаз", "Классический и современный джаз", category = RadioCategory.GENRES, brandColorStart = 0xFF92400E, brandColorEnd = 0xFF421D06),
            RadioStation("genre:disco", "Диско", "Танцевальная классика диско", category = RadioCategory.GENRES, brandColorStart = 0xFFBE185D, brandColorEnd = 0xFF550B2A),
            RadioStation("genre:retro", "Ретро", "Проверенные временем хиты", category = RadioCategory.GENRES, brandColorStart = 0xFFB45309, brandColorEnd = 0xFF512504),
            RadioStation("genre:shanson", "Шансон", "Душевные песни в дорогу", category = RadioCategory.GENRES, brandColorStart = 0xFF78350F, brandColorEnd = 0xFF361807),
            RadioStation("genre:indie", "Инди", "Независимая музыка и альт-поп", category = RadioCategory.GENRES, brandColorStart = 0xFF4338CA, brandColorEnd = 0xFF1E195B),
            RadioStation("genre:metal", "Метал", "Тяжёлый звук и драйв", category = RadioCategory.GENRES, brandColorStart = 0xFF1F2937, brandColorEnd = 0xFF0E1219),
            RadioStation("genre:classical", "Классика", "Шедевры академической музыки", category = RadioCategory.GENRES, brandColorStart = 0xFF581C87, brandColorEnd = 0xFF280D3D),
            RadioStation("mood:energetic", "Бодрое", "Заряд энергии на всю дорогу", category = RadioCategory.MOODS, stationType = "mood", brandColorStart = 0xFFEA580C, brandColorEnd = 0xFF692805),
            RadioStation("mood:calm", "Спокойное", "Ровный и мягкий ритм", category = RadioCategory.MOODS, stationType = "mood", brandColorStart = 0xFF0D9488, brandColorEnd = 0xFF06433D),
            RadioStation("mood:happy", "Весёлое", "Позитивные треки без грусти", category = RadioCategory.MOODS, stationType = "mood", brandColorStart = 0xFFD97706, brandColorEnd = 0xFF623603),
            RadioStation("epoch:nineties", "90-е", "Главные хиты девяностых", category = RadioCategory.EPOCHS, stationType = "epoch", brandColorStart = 0xFF9333EA, brandColorEnd = 0xFF421769),
            RadioStation("epoch:twothousands", "2000-е", "Золотая эпоха нулевых", category = RadioCategory.EPOCHS, stationType = "epoch", brandColorStart = 0xFF2563EB, brandColorEnd = 0xFF112D6A),
            RadioStation("epoch:eighties", "80-е", "Легенды восьмидесятых", category = RadioCategory.EPOCHS, stationType = "epoch", brandColorStart = 0xFFDB2777, brandColorEnd = 0xFF631236)
        )
    }
}
