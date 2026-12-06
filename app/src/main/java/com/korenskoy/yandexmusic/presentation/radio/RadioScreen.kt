package com.korenskoy.yandexmusic.presentation.radio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.korenskoy.yandexmusic.R
import com.korenskoy.yandexmusic.domain.model.RadioCategory
import com.korenskoy.yandexmusic.domain.model.RadioStation
import com.korenskoy.yandexmusic.presentation.hifi.GlassCircleButton
import com.korenskoy.yandexmusic.presentation.hifi.HiFi
import com.korenskoy.yandexmusic.presentation.hifi.HiFiCollapsingTitle
import com.korenskoy.yandexmusic.presentation.hifi.HiFiFilterPill
import com.korenskoy.yandexmusic.presentation.hifi.HiFiKnob
import com.korenskoy.yandexmusic.presentation.hifi.HiFiMotion
import com.korenskoy.yandexmusic.presentation.hifi.HiFiSectionHeader
import com.korenskoy.yandexmusic.presentation.hifi.HiFiType
import com.korenskoy.yandexmusic.presentation.hifi.LocalHiFiLite
import com.korenskoy.yandexmusic.presentation.hifi.PlayPauseGlyph
import com.korenskoy.yandexmusic.presentation.hifi.fadeUnderHeader
import com.korenskoy.yandexmusic.presentation.hifi.hifiGrain
import com.korenskoy.yandexmusic.presentation.hifi.hifiPress
import com.korenskoy.yandexmusic.presentation.hifi.hifiRecessed
import com.korenskoy.yandexmusic.presentation.hifi.hifiSoftShadow
import com.korenskoy.yandexmusic.presentation.hifi.rememberHeaderCollapse
import com.korenskoy.yandexmusic.presentation.main.components.DockClearance
import com.korenskoy.yandexmusic.utils.isLandscapeWindow
import com.korenskoy.yandexmusic.utils.russianQuantityString

private val RadioFadeStart = 72.dp
private val RadioFadeLength = 24.dp
private val RadioFadeRise = 10.dp
private val RadioPinnedGenresTop = 62.dp
private val RadioGenresPadding = 16.dp

/**
 * Yandex Radio (Rotor stations): personalized recommendations, genres, moods, activities, epochs and search.
 * Plays full-quality Yandex Music streams within Yandex domains (whitelist-friendly) with track controls and caching.
 */
@Composable
fun RadioScreen(
    stations: List<RadioStation>,
    allStations: List<RadioStation>,
    selectedCategory: RadioCategory,
    onCategorySelect: (RadioCategory) -> Unit,
    currentStationId: String?,
    isPlaying: Boolean,
    favoriteStationIds: Set<String>,
    onStationClick: (RadioStation) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPlayPause: () -> Unit,
    modifier: Modifier = Modifier,
    hasActiveTrack: Boolean = false,
    searchQuery: String = "",
    onSearchQueryChange: (String) -> Unit = {},
    isLoading: Boolean = false,
    onRefresh: () -> Unit = {},
    currentTrackLine: String? = null
) {
    val palette = HiFi.palette
    val isLandscape = isLandscapeWindow()
    val contentStart = 16.dp
    val bottomSafe = WindowInsets.navigationBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Bottom).asPaddingValues().calculateBottomPadding()
    val contentBottom = if (isLandscape) DockClearance + bottomSafe else (if (hasActiveTrack) 168.dp else 100.dp) + bottomSafe
    val current = allStations.firstOrNull { it.id == currentStationId }
    val hero = current ?: allStations.firstOrNull { it.id in favoriteStationIds } ?: allStations.firstOrNull()
    val favorites = remember(allStations, favoriteStationIds) { allStations.filter { it.id in favoriteStationIds } }

    val statusBar = WindowInsets.systemBars.union(WindowInsets.displayCutout).only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current
    val list = rememberLazyListState()
    val collapseState = rememberHeaderCollapse(list)
    val pinTopPx = with(density) { (statusBar + RadioPinnedGenresTop).toPx() }
    val genresTopInsidePx = with(density) { RadioGenresPadding.toPx() }
    val genresPinned by remember(list, pinTopPx, genresTopInsidePx) {
        derivedStateOf {
            val info = list.layoutInfo
            val genres = info.visibleItemsInfo.firstOrNull { it.key == "genres" }
            if (genres != null) genres.offset - info.viewportStartOffset + genresTopInsidePx <= pinTopPx
            else list.firstVisibleItemIndex >= 2
        }
    }
    val fadeStartPx = {
        with(density) {
            val start = if (genresPinned) RadioPinnedGenresTop + 36.dp + 2.dp else RadioFadeStart - RadioFadeRise * collapseState.value
            (statusBar + start).toPx()
        }
    }

    Box(modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().fadeUnderHeader(fadeStartPx, with(density) { RadioFadeLength.toPx() }),
            contentPadding = PaddingValues(top = statusBar + RadioFadeStart + RadioFadeLength + 2.dp, bottom = contentBottom)
        ) {
            if (hero != null) {
                item(key = "hero") {
                    OnAirCard(
                        station = hero,
                        live = current != null && isPlaying,
                        active = current?.id == hero.id,
                        trackLine = currentTrackLine?.takeIf { current?.id == hero.id },
                        isFavorite = hero.id in favoriteStationIds,
                        onKnob = { if (current?.id == hero.id) onPlayPause() else onStationClick(hero) },
                        onToggleFavorite = { onToggleFavorite(hero.id) },
                        modifier = Modifier
                            .padding(start = contentStart, end = 16.dp)
                            .widthIn(max = 720.dp)
                    )
                }
            }
            item(key = "search") {
                StationSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    modifier = Modifier
                        .padding(start = contentStart, end = 16.dp, top = 14.dp)
                        .widthIn(max = 720.dp)
                )
            }
            item(key = "genres") {
                GenreRow(selectedCategory, onCategorySelect, contentStart, Modifier.padding(top = RadioGenresPadding))
            }
            if (favorites.isNotEmpty() && selectedCategory == RadioCategory.ALL && searchQuery.isBlank()) {
                item(key = "fav_title") {
                    HiFiSectionHeader(stringResource(R.string.radio_favorites), Modifier.padding(start = contentStart + 4.dp, end = 20.dp, top = 22.dp, bottom = 12.dp))
                }
                item(key = "favorites") {
                    LazyRow(contentPadding = PaddingValues(start = contentStart, end = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(favorites, key = { "fav_" + it.id }) { station ->
                            Column(
                                Modifier.width(84.dp).hifiPress({ onStationClick(station) }),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                StationLogo(station, 76.dp, 20.dp, Modifier.hifiSoftShadow(RoundedCornerShape(20.dp), 16.dp))
                                Spacer(Modifier.height(7.dp))
                                BasicText(
                                    station.name,
                                    style = TextStyle(color = palette.textPrimary, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp)
                                )
                            }
                        }
                    }
                }
            }
            item(key = "all_title") {
                HiFiSectionHeader(
                    if (selectedCategory == RadioCategory.ALL) stringResource(R.string.radio_all_stations) else selectedCategory.title,
                    Modifier.padding(start = contentStart + 4.dp, end = 20.dp, top = 22.dp, bottom = 4.dp)
                )
            }
            if (stations.isEmpty()) {
                item(key = "empty") {
                    Text(
                        text = stringResource(R.string.radio_empty_search),
                        style = HiFiType.Caption.copy(color = palette.textSecondary, fontSize = 14.sp),
                        modifier = Modifier.padding(start = contentStart + 4.dp, end = 20.dp, top = 16.dp)
                    )
                }
            } else {
                items(stations, key = { it.id }, contentType = { "station" }) { station ->
                    StationRow(
                        station = station,
                        isCurrent = station.id == currentStationId,
                        isPlaying = isPlaying && station.id == currentStationId,
                        isFavorite = station.id in favoriteStationIds,
                        onClick = { onStationClick(station) },
                        onToggleFavorite = { onToggleFavorite(station.id) },
                        modifier = Modifier.padding(start = contentStart + 4.dp, end = 12.dp)
                    )
                }
            }
        }

        HiFiCollapsingTitle(
            stringResource(R.string.radio_yandex_title),
            collapse = { collapseState.value },
            modifier = Modifier
                .padding(start = contentStart + 4.dp, end = 112.dp, top = statusBar + 14.dp)
                .graphicsLayer { translationY = -collapseState.value * 6.dp.toPx() }
        )
        Text(
            russianQuantityString(allStations.size, R.string.stations_count_one, R.string.stations_count_few, R.string.stations_count_many),
            style = HiFiType.Caption.copy(color = palette.textSecondary, fontSize = 15.sp),
            modifier = Modifier
                .padding(start = contentStart + 4.dp, top = statusBar + 50.dp)
                .graphicsLayer {
                    alpha = if (current != null) (1f - collapseState.value * 1.8f).coerceAtLeast(0f) else 1f
                    translationY = -collapseState.value * 12.dp.toPx()
                }
        )
        if (current != null) {
            Row(
                Modifier
                    .padding(start = contentStart + 4.dp, end = 112.dp, top = statusBar + 50.dp)
                    .height(20.dp)
                    .graphicsLayer {
                        alpha = (collapseState.value * 1.8f - 0.8f).coerceIn(0f, 1f)
                        translationY = -collapseState.value * 12.dp.toPx()
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isPlaying) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(palette.live))
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    stringResource(R.string.radio_on_air_station, current.name),
                    color = palette.textPrimary.copy(alpha = 0.84f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val knobShown by remember(collapseState) { derivedStateOf { collapseState.value > 0.45f } }
            AnimatedVisibility(
                visible = knobShown,
                enter = fadeIn(HiFiMotion.standard()),
                exit = fadeOut(HiFiMotion.quick()),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 20.dp, top = statusBar + 10.dp)
            ) {
                HiFiKnob(onClick = onPlayPause, contentDescription = stringResource(R.string.cd_vosproizvedenie_ili_pauza), size = 44.dp) {
                    PlayPauseGlyph(isPlaying = isPlaying, size = 22.dp)
                }
            }
        } else {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 20.dp, top = statusBar + 12.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(enabled = !isLoading, role = Role.Button, onClick = onRefresh),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.textPrimary)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.radio_refresh), tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (genresPinned) {
            GenreRow(selectedCategory, onCategorySelect, contentStart, Modifier.padding(top = statusBar + RadioPinnedGenresTop))
        }
    }
}

@Composable
private fun StationSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HiFi.palette
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .hifiRecessed(14.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    stringResource(R.string.radio_search_hint),
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                cursorBrush = SolidColor(palette.textPrimary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).clickable(role = Role.Button) { onQueryChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_ochistit), tint = palette.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun GenreRow(selected: RadioCategory, onSelect: (RadioCategory) -> Unit, contentStart: Dp, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(start = contentStart, end = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(RadioCategory.entries, key = { it.name }) { category ->
            HiFiFilterPill(
                text = category.title,
                selected = category == selected,
                onClick = { onSelect(category) },
                icon = if (category == RadioCategory.FAVORITES) Icons.Rounded.Favorite else null
            )
        }
    }
}

@Composable
private fun OnAirCard(
    station: RadioStation,
    live: Boolean,
    active: Boolean,
    trackLine: String?,
    isFavorite: Boolean,
    onKnob: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val start by animateColorAsState(Color(station.brandColorStart), HiFiMotion.tint(), label = "radio_card_start")
    val end by animateColorAsState(Color(station.brandColorEnd), HiFiMotion.tint(), label = "radio_card_end")
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .fillMaxWidth()
            .hifiSoftShadow(shape, 30.dp, start.copy(alpha = 0.45f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(start, end, HiFi.Ground)))
            .hifiGrain(enabled = !LocalHiFiLite.current, alpha = 0.5f)
            .drawBehind { drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), endY = 2.dp.toPx())) }
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .height(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(if (live) HiFi.Live else Color.White.copy(alpha = 0.45f)))
                Spacer(Modifier.width(7.dp))
                Text(
                    stringResource(if (active) R.string.radio_on_air else R.string.radio_yandex_badge),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                )
            }
            Spacer(Modifier.weight(1f))
            GlassCircleButton(onClick = onToggleFavorite, contentDescription = stringResource(R.string.cd_v_izbrannoe)) {
                Icon(if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, contentDescription = null, tint = if (isFavorite) HiFi.Love else Color.White, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            StationLogo(station, 76.dp, 18.dp, Modifier.hifiSoftShadow(RoundedCornerShape(18.dp), 16.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(station.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    trackLine ?: stationSubtitle(station),
                    color = Color.White.copy(alpha = 0.80f),
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(10.dp))
            HiFiKnob(onClick = onKnob, contentDescription = stringResource(R.string.cd_vosproizvedenie_ili_pauza), size = 60.dp) {
                PlayPauseGlyph(isPlaying = live, size = 26.dp)
            }
        }
    }
}

private fun stationSubtitle(station: RadioStation): String =
    listOfNotNull(station.category.title, station.subtitle.takeIf { it.isNotBlank() && it != station.category.title }).joinToString(" · ")

@Composable
private fun StationRow(
    station: RadioStation,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HiFi.palette
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clip(RoundedCornerShape(14.dp))
            .hifiPress(onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StationLogo(station, 48.dp, 12.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                station.name,
                color = if (isCurrent) palette.textPrimary else palette.textPrimary.copy(alpha = 0.95f),
                fontSize = 16.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(stationSubtitle(station), style = HiFiType.Caption.copy(color = palette.textSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (isPlaying) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = palette.textPrimary, modifier = Modifier.size(20.dp))
        }
        Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onToggleFavorite), contentAlignment = Alignment.Center) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = stringResource(R.string.cd_v_izbrannoe),
                tint = if (isFavorite) palette.love else palette.textPrimary.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Station artwork rendered over its brand gradient background (Rotor icons use transparent emblems). */
@Composable
private fun StationLogo(station: RadioStation, size: Dp, corner: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(corner)
    val url = station.logoUrl.ifEmpty { null }
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(station.brandColorStart), Color(station.brandColorEnd)))),
        contentAlignment = Alignment.Center
    ) {
        if (url != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(url)
                    .crossfade(true)
                    .build(),
                contentDescription = station.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Rounded.Radio, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(size * 0.48f))
        }
    }
}
