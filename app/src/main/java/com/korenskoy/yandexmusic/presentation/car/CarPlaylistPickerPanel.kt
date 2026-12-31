package com.korenskoy.yandexmusic.presentation.car

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.korenskoy.yandexmusic.R
import com.korenskoy.yandexmusic.data.dto.UserPlaylistDto
import com.korenskoy.yandexmusic.presentation.hifi.HiFi
import com.korenskoy.yandexmusic.presentation.hifi.HiFiActivityIndicator
import com.korenskoy.yandexmusic.presentation.hifi.hifiGlass
import com.korenskoy.yandexmusic.utils.CoverSize
import com.korenskoy.yandexmusic.utils.cover
import com.korenskoy.yandexmusic.utils.russianQuantityString

/**
 * Large touch-friendly playlist picker opened from the car dock's "Playlists" tile.
 * Lists the user's own playlists and saved/generated playlists (including Daily Playlist),
 * starting playback immediately on tap without leaving [CarScreen].
 */
@Composable
internal fun CarPlaylistPickerPanel(
    u: Scale,
    ownPlaylists: List<UserPlaylistDto>,
    savedPlaylists: List<UserPlaylistDto>,
    isLoading: Boolean,
    onPlay: (UserPlaylistDto) -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HiFi.palette
    val shape = RoundedCornerShape(u(30f))
    val hasAny = ownPlaylists.isNotEmpty() || savedPlaylists.isNotEmpty()
    Column(
        modifier
            .clip(shape)
            .background(palette.sheetFill.copy(alpha = 0.97f))
            .border(1.dp, palette.glassBorder, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .padding(start = u(12f), end = u(16f), top = u(18f), bottom = u(12f))
    ) {
        Row(
            Modifier.padding(start = u(12f), end = u(2f), bottom = u(10f)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.auto_playlists),
                color = palette.textPrimary,
                fontSize = u.sp(28f),
                lineHeight = u.sp(34f),
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(u(10f)))
            Box(
                Modifier
                    .size(u(52f))
                    .hifiGlass(CircleShape)
                    .clickable(role = Role.Button, onClick = onRefresh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.library_obnovit_mediateku),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(u(24f))
                )
            }
            Spacer(Modifier.width(u(10f)))
            Box(
                Modifier
                    .size(u(56f))
                    .hifiGlass(CircleShape)
                    .clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_zakryt),
                    tint = palette.textPrimary,
                    modifier = Modifier.size(u(24f))
                )
            }
        }
        when {
            isLoading && !hasAny -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    HiFiActivityIndicator(size = u(34f))
                }
            }
            !hasAny -> {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.car_playlists_empty_hint),
                        color = palette.textSecondary,
                        fontSize = u.sp(18f),
                        lineHeight = u.sp(26f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = u(20f))
                    )
                }
            }
            else -> {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(u(6f))
                ) {
                    if (ownPlaylists.isNotEmpty()) {
                        item(key = "hdr_own") {
                            PickerSectionHeader(u, stringResource(R.string.library_playlists_mine))
                        }
                        items(ownPlaylists, key = { "own:${it.ownerUid ?: "me"}:${it.kindString}" }) { playlist ->
                            PickerPlaylistRow(u, playlist) {
                                onPlay(playlist)
                                onClose()
                            }
                        }
                    }
                    if (savedPlaylists.isNotEmpty()) {
                        item(key = "hdr_saved") {
                            PickerSectionHeader(
                                u,
                                stringResource(R.string.library_playlists_saved),
                                modifier = if (ownPlaylists.isNotEmpty()) Modifier.padding(top = u(10f)) else Modifier
                            )
                        }
                        items(savedPlaylists, key = { "saved:${it.ownerUid ?: "ext"}:${it.kindString}" }) { playlist ->
                            PickerPlaylistRow(u, playlist) {
                                onPlay(playlist)
                                onClose()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerSectionHeader(u: Scale, title: String, modifier: Modifier = Modifier) {
    Text(
        title.uppercase(),
        color = HiFi.palette.textTertiary,
        fontSize = u.sp(13f),
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.14.em,
        maxLines = 1,
        modifier = modifier.padding(start = u(12f), end = u(12f), top = u(4f), bottom = u(2f))
    )
}

@Composable
private fun PickerPlaylistRow(u: Scale, playlist: UserPlaylistDto, onClick: () -> Unit) {
    val palette = HiFi.palette
    val shape = RoundedCornerShape(u(20f))
    val title = playlist.title.orEmpty().ifBlank { stringResource(R.string.bez_nazvaniya) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = u(76f))
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = u(12f), vertical = u(8f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PickerPlaylistCover(u, playlist)
        Spacer(Modifier.width(u(14f)))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = palette.textPrimary,
                fontSize = u.sp(21f),
                lineHeight = u.sp(26f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                russianQuantityString(playlist.trackCount, R.string.tracks_count_one, R.string.tracks_count_few, R.string.tracks_count_many),
                color = palette.textSecondary,
                fontSize = u.sp(15f),
                lineHeight = u.sp(20f),
                maxLines = 1
            )
        }
        Spacer(Modifier.width(u(10f)))
        Icon(
            Icons.Rounded.PlayArrow,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(u(28f))
        )
    }
}

@Composable
private fun PickerPlaylistCover(u: Scale, playlist: UserPlaylistDto) {
    val palette = HiFi.palette
    val shape = RoundedCornerShape(u(14f))
    Box(
        Modifier
            .size(u(56f))
            .clip(shape)
            .background(palette.placeholder),
        contentAlignment = Alignment.Center
    ) {
        val uri = playlist.coverUri
        if (uri != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).cover(uri, CoverSize.Small).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = null,
                tint = palette.textPrimary.copy(alpha = 0.5f),
                modifier = Modifier.size(u(26f))
            )
        }
    }
}
