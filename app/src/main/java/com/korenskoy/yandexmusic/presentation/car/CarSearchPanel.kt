package com.korenskoy.yandexmusic.presentation.car

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.korenskoy.yandexmusic.R
import com.korenskoy.yandexmusic.data.dto.AlbumDto
import com.korenskoy.yandexmusic.data.dto.ArtistDto
import com.korenskoy.yandexmusic.data.dto.TrackDetailsDto
import com.korenskoy.yandexmusic.presentation.hifi.HiFi
import com.korenskoy.yandexmusic.presentation.hifi.hifiGlass
import com.korenskoy.yandexmusic.presentation.hifi.hifiRecessed
import com.korenskoy.yandexmusic.utils.CoverSize
import com.korenskoy.yandexmusic.utils.toCoverUrl

/**
 * Large, touch-friendly search overlay drawn inside [CarScreen] so users in Car-Only mode can find
 * tracks, artists and albums without leaving the car layout.
 */
@Composable
internal fun CarSearchPanel(
    u: Scale,
    query: String,
    isSearching: Boolean,
    tracks: List<TrackDetailsDto>,
    artists: List<ArtistDto>,
    albums: List<AlbumDto>,
    history: List<String>,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onTrackClick: (TrackDetailsDto, List<TrackDetailsDto>) -> Unit,
    onArtistClick: (ArtistDto) -> Unit,
    onAlbumClick: (AlbumDto) -> Unit,
    onClearHistory: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HiFi.palette
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(u(30f))
    Column(
        modifier
            .clip(shape)
            .background(palette.sheetFill.copy(alpha = 0.97f))
            .border(1.dp, palette.glassBorder, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .padding(horizontal = u(20f), vertical = u(18f))
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(u(12f))
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .height(u(60f))
                    .hifiRecessed(u(30f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        focusRequester.requestFocus()
                    }
                    .padding(horizontal = u(18f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(u(12f))
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(u(24f)))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.car_search_placeholder),
                            color = palette.textTertiary,
                            fontSize = u.sp(20f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(color = palette.textPrimary, fontSize = u.sp(20f), fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            onSubmit()
                            focusManager.clearFocus()
                        }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
                    )
                }
                if (isSearching) {
                    CircularProgressIndicator(
                        color = palette.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(u(22f))
                    )
                } else if (query.isNotEmpty()) {
                    Box(
                        Modifier
                            .size(u(40f))
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onQueryChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_ochistit),
                            tint = palette.textSecondary,
                            modifier = Modifier.size(u(22f))
                        )
                    }
                }
            }
            Box(
                Modifier
                    .size(u(60f))
                    .hifiGlass(CircleShape)
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_zakryt), tint = palette.textPrimary, modifier = Modifier.size(u(26f)))
            }
        }
        Spacer(Modifier.height(u(14f)))
        if (query.trim().length <= 2) {
            CarSearchHistorySection(u, history, onPick = {
                onQueryChange(it)
                focusManager.clearFocus()
            }, onClearHistory = onClearHistory)
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(u(6f))) {
                items(tracks, key = { "tr_${it.idString}" }) { track ->
                    CarSearchTrackRow(u, track, onClick = {
                        focusManager.clearFocus()
                        onSubmit()
                        onTrackClick(track, tracks)
                        onClose()
                    })
                }
                if (artists.isNotEmpty()) {
                    items(artists, key = { "ar_${it.idString}" }) { artist ->
                        CarSearchMetaRow(
                            u = u,
                            title = artist.name.orEmpty(),
                            subtitle = stringResource(R.string.search_filter_artists),
                            icon = Icons.Rounded.Person,
                            onClick = {
                                focusManager.clearFocus()
                                onSubmit()
                                onArtistClick(artist)
                                onClose()
                            }
                        )
                    }
                }
                if (albums.isNotEmpty()) {
                    items(albums, key = { "al_${it.idString}" }) { album ->
                        CarSearchMetaRow(
                            u = u,
                            title = album.title.orEmpty(),
                            subtitle = stringResource(R.string.search_filter_albums),
                            icon = Icons.Rounded.Album,
                            onClick = {
                                focusManager.clearFocus()
                                onSubmit()
                                onAlbumClick(album)
                                onClose()
                            }
                        )
                    }
                }
                val hasResults = tracks.isNotEmpty() || artists.isNotEmpty() || albums.isNotEmpty()
                if (!isSearching && !hasResults) {
                    item {
                        Text(
                            stringResource(R.string.car_search_empty),
                            color = palette.textSecondary,
                            fontSize = u.sp(18f),
                            modifier = Modifier.padding(horizontal = u(8f), vertical = u(24f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarSearchHistorySection(
    u: Scale,
    history: List<String>,
    onPick: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val palette = HiFi.palette
    if (history.isEmpty()) {
        Text(
            stringResource(R.string.car_search_hint),
            color = palette.textSecondary,
            fontSize = u.sp(18f),
            modifier = Modifier.padding(horizontal = u(8f), vertical = u(16f))
        )
        return
    }
    Row(
        Modifier.fillMaxWidth().padding(bottom = u(8f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.car_search_recent),
            color = palette.textSecondary,
            fontSize = u.sp(15f),
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Text(
            stringResource(R.string.car_search_clear),
            color = palette.accent,
            fontSize = u.sp(15f),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(u(12f)))
                .clickable(role = Role.Button, onClick = onClearHistory)
                .padding(horizontal = u(10f), vertical = u(6f))
        )
    }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(u(10f))
    ) {
        history.take(8).forEach { item ->
            Box(
                Modifier
                    .heightIn(min = u(50f))
                    .hifiGlass(CircleShape, fill = palette.pillFill, border = palette.glassBorder)
                    .clickable(role = Role.Button) { onPick(item) }
                    .padding(horizontal = u(20f), vertical = u(10f)),
                contentAlignment = Alignment.Center
            ) {
                Text(item, color = palette.textPrimary, fontSize = u.sp(17f), fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CarSearchTrackRow(u: Scale, track: TrackDetailsDto, onClick: () -> Unit) {
    val palette = HiFi.palette
    val coverUrl = track.coverUri.toCoverUrl(CoverSize.Small)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = u(68f))
            .clip(RoundedCornerShape(u(16f)))
            .background(palette.cardFill)
            .border(1.dp, palette.cardBorder, RoundedCornerShape(u(16f)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = u(12f), vertical = u(8f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(u(12f))
    ) {
        if (coverUrl != null) {
            AsyncImage(
                model = coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(u(50f)).clip(RoundedCornerShape(u(10f))).background(palette.placeholder)
            )
        } else {
            Box(
                Modifier.size(u(50f)).clip(RoundedCornerShape(u(10f))).background(palette.placeholder),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(u(24f)))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(track.title.orEmpty(), color = palette.textPrimary, fontSize = u.sp(18f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                track.artists.joinToString { it.name.orEmpty() },
                color = palette.textSecondary,
                fontSize = u.sp(15f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = palette.accent, modifier = Modifier.size(u(26f)))
    }
}

@Composable
private fun CarSearchMetaRow(
    u: Scale,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val palette = HiFi.palette
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = u(62f))
            .clip(RoundedCornerShape(u(16f)))
            .background(palette.cardFill)
            .border(1.dp, palette.cardBorder, RoundedCornerShape(u(16f)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = u(14f), vertical = u(8f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(u(12f))
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(u(26f)))
        Column(Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = u.sp(18f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = palette.textSecondary, fontSize = u.sp(14f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
