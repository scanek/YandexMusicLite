package com.korenskoy.yandexmusic.widget

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.RowScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.korenskoy.yandexmusic.MainActivity
import com.korenskoy.yandexmusic.R
import com.korenskoy.yandexmusic.data.player.MusicService
import com.korenskoy.yandexmusic.data.player.PlaylistSource
import com.korenskoy.yandexmusic.data.player.StationPlaybackCommands
import com.korenskoy.yandexmusic.data.repository.RadioRules
import com.korenskoy.yandexmusic.domain.model.AppThemeMode
import com.korenskoy.yandexmusic.domain.model.RadioStation
import com.korenskoy.yandexmusic.domain.model.ThemePolicy
import com.korenskoy.yandexmusic.domain.model.ThemeScheduleType
import com.korenskoy.yandexmusic.presentation.main.components.MainTab
import com.korenskoy.yandexmusic.utils.browserUserAgent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/** What the radio widget shows: the station that would play (last, a favourite, else the first) and the state of play. */
data class WidgetRadio(
    val stationId: String?,
    val name: String?,
    /** «Прямой эфир» while this very station sounds, its frequency otherwise. */
    val subtitle: String?,
    /** This station is the one playing right now: the knob pauses instead of starting it. */
    val isPlaying: Boolean,
    /** This station is the one the session has (it may be paused): the knob is the usual play/pause of it. */
    val isCurrentStation: Boolean,
    val isFavourite: Boolean,
    /** The presets' neighbours (see [RadioRules.step]); null when the station is the only one. */
    val previousId: String?,
    val nextId: String?,
    val logo: Bitmap?,
    val isLightTheme: Boolean = false,
    /** What is on the air right now, split from the one line the radio sends; null when it says nothing. */
    val liveTitle: String? = null,
    val liveArtist: String? = null,
    /** The station's frequency (from its own line, "106.2 FM • HLS AAC"). */
    val frequency: String? = null,
    /** Cover artwork of the song currently playing on the radio; null falls back to [logo]. */
    val cover: Bitmap? = null,
    /** Soft colour backdrop derived from [cover] or [logo]. */
    val glow: Bitmap? = null
) {
    val hasStation: Boolean get() = stationId != null && !name.isNullOrBlank()
    val displayArt: Bitmap? get() = cover ?: logo
    val hasLiveCover: Boolean get() = cover != null
}

/**
 * «Радио» 4×1: the station that played last — a favourite when there is no such one, else the first — with its logo,
 * its frequency and the controls. The knob starts it with the app closed (the session command of [MusicService]);
 * the card itself opens the radio page.
 */
class RadioWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { RadioWidgetContent(rememberWidgetRadio(context)) }
    }
}

class RadioWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RadioWidget()
}

@Composable
fun RadioWidgetContent(radio: WidgetRadio) {
    val context = LocalContext.current
    val (w, h) = LocalSize.current.safeOrDefault(250f, 64f)
    val fs = context.resources.configuration.fontScale
    // The same line the «Строка» widget uses, with a station in it: the geometry is shared and already checked
    val spec = lineSpec(w, h, fs, hasTrack = radio.hasStation, canReact = radio.hasStation)
    val theme = WidgetTheme.of(radio.isLightTheme)

    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(spec.cardH.dp)
                .widgetCardBackground(theme.bg24, 24.dp)
                .padding(horizontal = spec.padH.dp, vertical = spec.padV.dp)
                .clickable(WidgetActions.open(context, MainTab.RADIO.route)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = if (!radio.hasStation && !spec.showText) Alignment.CenterHorizontally else Alignment.Start
        ) {
            if (!radio.hasStation) {
                RadioEmptyContent(context, spec, theme)
                return@Row
            }
            val hasLive = radio.liveTitle != null && radio.isCurrentStation
            if (spec.showCover) {
                RadioArt(radio, sideDp = spec.cover, cornerDp = 14f, theme = theme)
                Spacer(GlanceModifier.width(spec.coverGap.dp))
            }
            RadioLineText(radio, spec, fs, theme, hasLive, GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(6.dp))
            RadioButtons(context, radio, spec, theme)
        }
    }
}

@Composable
private fun RadioLineText(
    radio: WidgetRadio,
    spec: LineSpec,
    fs: Float,
    theme: WidgetTheme,
    hasLive: Boolean,
    modifier: GlanceModifier
) {
    Column(modifier = modifier) {
        if (hasLive) {
            val title = fitWords(radio.liveTitle.orEmpty(), tickerCharsPerLine(spec.textW, 15f, fs, bold = true))
            WidgetText(title, 15.sp, theme.text, bold = true)
        } else {
            WidgetText(radio.name.orEmpty(), 15.sp, theme.text, bold = true, scrollWidthDp = spec.textW)
        }
        if (spec.showArtist) {
            RadioLineSubtitle(radio, spec, fs, theme, hasLive)
        }
    }
}

@Composable
private fun RadioLineSubtitle(
    radio: WidgetRadio,
    spec: LineSpec,
    fs: Float,
    theme: WidgetTheme,
    hasLive: Boolean
) {
    if (!hasLive) {
        WidgetText(radio.subtitle.orEmpty(), 12.sp, theme.textSoft, scrollWidthDp = spec.textW)
        return
    }
    val sub = radioLineSubtitle(
        artist = radio.liveArtist,
        stationName = radio.name,
        fallback = radio.subtitle.orEmpty(),
        maxChars = tickerCharsPerLine(spec.textW, 12f, fs, bold = false)
    )
    WidgetText(sub, 12.sp, theme.textSoft)
}

/** Nothing chosen yet: the same tap starts the radio, the last station or the first of the curated ones. */
@Composable
private fun RowScope.RadioEmptyContent(context: Context, spec: LineSpec, theme: WidgetTheme) {
    if (spec.showText) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            WidgetText(context.getString(R.string.widget_radio_title), 15.sp, theme.text, bold = true)
            if (spec.showArtist) {
                WidgetText(context.getString(R.string.widget_radio_hint), 12.sp, theme.textSoft)
            }
        }
        Spacer(GlanceModifier.width(8.dp))
    }
    WidgetRound(
        icon = R.drawable.ic_widget_play,
        description = context.getString(R.string.widget_radio_start),
        action = RadioWidgetActions.playStation(context, null),
        size = spec.knob.dp,
        iconSize = (spec.knob * 0.46f).roundToInt().dp,
        fill = WidgetFill.KNOB,
        tint = theme.onKnob,
        isLight = theme.isLight
    )
}

@Composable
internal fun RadioArt(
    radio: WidgetRadio,
    sideDp: Float,
    cornerDp: Float,
    theme: WidgetTheme,
    preferStationLogo: Boolean = false
) {
    val sourceBitmap = if (preferStationLogo) radio.logo else radio.displayArt
    val isTrackCover = !preferStationLogo && radio.hasLiveCover
    val bmp = rememberWidgetBitmap(sourceBitmap, sideDp, sideDp, cornerDp, cropToAspect = true)
    val chipRes = if (cornerDp >= 16f) theme.coverChip18 else theme.coverChip14
    val base = GlanceModifier.size(sideDp.dp).background(ImageProvider(chipRes))
    val boxMod = if (Build.VERSION.SDK_INT >= 31) base.cornerRadius(cornerDp.dp) else base
    Box(modifier = boxMod, contentAlignment = Alignment.Center) {
        if (bmp != null) {
            val imgBase = GlanceModifier.size(sideDp.dp)
            val imgMod = if (Build.VERSION.SDK_INT >= 31) imgBase.cornerRadius(cornerDp.dp) else imgBase
            val scale = when {
                Build.VERSION.SDK_INT < 31 -> ContentScale.FillBounds
                isTrackCover -> ContentScale.Crop
                else -> ContentScale.Fit
            }
            Image(ImageProvider(bmp), contentDescription = radio.name, modifier = imgMod, contentScale = scale)
        } else {
            val noteDp = (sideDp * 0.46f).roundToInt().coerceAtLeast(12).dp
            Image(
                ImageProvider(R.drawable.ic_widget_radio),
                contentDescription = null,
                modifier = GlanceModifier.size(noteDp),
                colorFilter = ColorFilter.tint(theme.text)
            )
        }
    }
}

@Composable
private fun RadioButtons(context: Context, radio: WidgetRadio, spec: LineSpec, theme: WidgetTheme) {
    val chipIcon = (spec.chip * 0.50f).roundToInt().dp
    val knobIcon = (spec.knob * 0.46f).roundToInt().dp
    val stationId = radio.stationId.orEmpty()
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (spec.showHeart) {
            WidgetRound(
                icon = if (radio.isFavourite) R.drawable.ic_notification_liked else R.drawable.ic_notification_like,
                description = context.getString(R.string.cd_nravitsya),
                action = RadioWidgetActions.favourite(context, stationId),
                size = spec.chip.dp,
                iconSize = chipIcon,
                fill = null,
                tint = if (radio.isFavourite) theme.love else theme.iconTint,
                isLight = theme.isLight
            )
            Spacer(GlanceModifier.width(spec.gap.dp))
        }
        if (spec.showPrev) {
            WidgetRound(
                icon = R.drawable.ic_widget_prev,
                description = context.getString(R.string.cd_predyduschiy),
                action = RadioWidgetActions.playStation(context, radio.previousId ?: stationId),
                size = spec.chip.dp,
                iconSize = chipIcon,
                fill = WidgetFill.CHIP,
                tint = theme.iconTint,
                isLight = theme.isLight
            )
            Spacer(GlanceModifier.width(spec.gap.dp))
        }
        // The station the session already has: the knob is the usual play/pause; anything else starts the station
        WidgetRound(
            icon = if (radio.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            description = context.getString(
                if (radio.isCurrentStation) R.string.cd_vosproizvedenie_ili_pauza else R.string.widget_radio_start
            ),
            action = if (radio.isCurrentStation) WidgetActions.playPause(context) else RadioWidgetActions.playStation(context, stationId),
            size = spec.knob.dp,
            iconSize = knobIcon,
            fill = WidgetFill.KNOB,
            tint = theme.onKnob,
            isLight = theme.isLight
        )
        if (spec.showNext) {
            Spacer(GlanceModifier.width(spec.gap.dp))
            WidgetRound(
                icon = R.drawable.ic_widget_next,
                description = context.getString(R.string.cd_sleduyuschiy),
                action = RadioWidgetActions.playStation(context, radio.nextId ?: stationId),
                size = spec.chip.dp,
                iconSize = chipIcon,
                fill = WidgetFill.CHIP,
                tint = theme.iconTint,
                isLight = theme.isLight
            )
        }
    }
}

/** The state of the radio widget: the station chosen like «Радио» does, its logo and the controls' state. */
@Composable
internal fun rememberWidgetRadio(context: Context): WidgetRadio {
    val deps = remember { EntryPointAccessors.fromApplication(context.applicationContext, WidgetDependencies::class.java) }
    val controller = deps.playbackController()
    val reactions = deps.reactions()
    val settings = deps.settingsRepository()
    val radio = deps.radioRepository()
    val stations by radio.stations.collectAsState()
    val favourites by reactions.favoriteStationIds.collectAsState()
    val lastStationId by radio.lastStationId.collectAsState(initial = null)
    val track by controller.currentTrack.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val source by controller.currentSource.collectAsState()
    val themeMode by settings.themeMode.collectAsState(initial = AppThemeMode.DARK)
    val scheduleType by settings.themeScheduleType.collectAsState(initial = ThemeScheduleType.SUNSET_TO_SUNRISE)
    val lightMinutes by settings.themeLightMinutes.collectAsState(initial = ThemePolicy.DEFAULT_LIGHT_MINUTES)
    val darkMinutes by settings.themeDarkMinutes.collectAsState(initial = ThemePolicy.DEFAULT_DARK_MINUTES)
    val tick by WidgetClock.tick.collectAsState()
    val systemDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    val nowMinutes = remember(tick) {
        val cal = Calendar.getInstance()
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }
    val isLightTheme = ThemePolicy.isLightTheme(
        mode = themeMode,
        scheduleType = scheduleType,
        lightMinutes = lightMinutes,
        darkMinutes = darkMinutes,
        nowMinutes = nowMinutes,
        systemDark = systemDark
    )
    val station = remember(stations, favourites, lastStationId) {
        RadioRules.start(stations, favourites, lastStationId)
    }
    val stationId = station?.id
    val artKey = stationId?.let { WidgetArtCache.keyForStation(it, station?.logoUrl) }
    val cachedLogo = remember(artKey) { artKey?.let { WidgetArtCache.get(it) } ?: (null to null) }
    var logoArt by remember(artKey) { mutableStateOf(cachedLogo) }
    LaunchedEffect(artKey) {
        val shown = station
        if (shown == null || artKey == null) {
            logoArt = null to null
        } else {
            val hit = WidgetArtCache.get(artKey)
            if (hit != null && hit.first != null) {
                logoArt = hit
            } else {
                val loaded = loadStationLogo(context, shown)
                val pair = if (loaded != null) loaded to makeArtGlow(loaded) else null to null
                if (pair.first != null) WidgetArtCache.put(artKey, pair)
                logoArt = pair
            }
        }
    }
    val playingThis = isPlaying && source == PlaylistSource.RADIO && track?.idString == stationId?.let { "radio_$it" }
    val currentThis = source == PlaylistSource.RADIO && track?.idString == stationId?.let { "radio_$it" }
    val liveCoverUri = track?.takeIf { currentThis }?.coverUri
        ?.takeIf { it.isNotBlank() && it != station?.logoUrl }
    val liveCoverKey = liveCoverUri?.let { uri -> track?.let { WidgetArtCache.keyFor(it.idString, uri) } }
    val cachedCover = remember(liveCoverKey) { liveCoverKey?.let { WidgetArtCache.get(it) } ?: (null to null) }
    var liveArt by remember(liveCoverKey) { mutableStateOf(cachedCover) }
    LaunchedEffect(liveCoverKey) {
        val currentTrack = track
        if (!currentThis || currentTrack == null || liveCoverKey == null) {
            liveArt = null to null
        } else {
            val hit = WidgetArtCache.get(liveCoverKey)
            if (hit != null && hit.first != null) {
                liveArt = hit
            } else {
                val loaded = loadWidgetTrackArt(context, currentTrack)
                if (loaded.first != null) WidgetArtCache.put(liveCoverKey, loaded)
                liveArt = loaded
            }
        }
    }
    val live = if (currentThis) widgetLive(track) else RadioLive(null, null, null)
    return WidgetRadio(
        stationId = stationId,
        name = station?.name,
        subtitle = if (playingThis) context.getString(R.string.mini_player_live) else station?.frequency,
        isPlaying = playingThis,
        isCurrentStation = currentThis,
        isFavourite = stationId != null && stationId in favourites,
        previousId = stationId?.let { RadioRules.step(stations, favourites, it, -1)?.id },
        nextId = stationId?.let { RadioRules.step(stations, favourites, it, +1)?.id },
        logo = logoArt.first,
        isLightTheme = isLightTheme,
        liveTitle = live.title,
        liveArtist = live.artist,
        frequency = live.frequency ?: station?.frequency,
        cover = liveArt.first,
        glow = liveArt.second ?: logoArt.second
    )
}

/** The logo of the station the widget would start, ready before the first paint. */
internal suspend fun ensureRadioWidgetLogoCached(context: Context) {
    val deps = EntryPointAccessors.fromApplication(context.applicationContext, WidgetDependencies::class.java)
    val radio = deps.radioRepository()
    val stations = radio.getBuiltinStations()
    if (stations.isEmpty()) return
    val favourites = runCatching { radio.favoriteStationIds.first() }.getOrNull().orEmpty()
    val lastId = runCatching { radio.lastStationId.first() }.getOrNull()
    val station = RadioRules.start(stations, favourites, lastId) ?: return
    val key = WidgetArtCache.keyForStation(station.id, station.logoUrl)
    if (WidgetArtCache.get(key)?.first != null) return
    loadStationLogo(context, station)?.let { WidgetArtCache.put(key, it to makeArtGlow(it)) }
}

private suspend fun loadStationLogo(context: Context, station: RadioStation): Bitmap? {
    val url = station.logoUrl.takeIf { it.isNotBlank() } ?: return null
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(LOGO_PX)
        .allowHardware(false)
        .apply { browserUserAgent() }
        .build()
    return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
}

private const val LOGO_PX = 240

/** The radio widget's buttons: they ask the session for a station, so the app may stay closed. */
internal object RadioWidgetActions {
    fun playStation(context: Context, stationId: String?): Action = actionSendBroadcast(
        Intent(context, RadioWidgetActionReceiver::class.java)
            .setAction(RadioWidgetActionReceiver.ACTION_PLAY)
            // Empty means "the last station": the session has the same rule for «Радио»
            .putExtra(RadioWidgetActionReceiver.EXTRA_STATION_ID, stationId.orEmpty())
    )

    fun favourite(context: Context, stationId: String): Action = actionSendBroadcast(
        Intent(context, RadioWidgetActionReceiver::class.java)
            .setAction(RadioWidgetActionReceiver.ACTION_FAVOURITE)
            .putExtra(RadioWidgetActionReceiver.EXTRA_STATION_ID, stationId)
    )
}

/**
 * A press in the radio widget. The station goes to [MusicService] as a session command: connecting to the session
 * starts the service, so the music gets its notification even when the app was closed. Should the session not answer
 * within [ANSWER_MS], the app opens on the radio page, where the same press works.
 */
class RadioWidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        when (intent.action) {
            ACTION_FAVOURITE -> {
                val stationId = intent.getStringExtra(EXTRA_STATION_ID)
                if (stationId.isNullOrBlank()) {
                    pending.finish()
                    return
                }
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        EntryPointAccessors.fromApplication(app, WidgetDependencies::class.java)
                            .radioRepository()
                            .toggleFavorite(stationId)
                    } finally {
                        pending.finish()
                    }
                }
            }
            ACTION_PLAY -> startStation(context, intent.getStringExtra(EXTRA_STATION_ID), pending)
            else -> pending.finish()
        }
    }

    private fun startStation(context: Context, stationId: String?, pending: PendingResult) {
        val app = context.applicationContext
        val future = runCatching {
            MediaController.Builder(app, SessionToken(app, ComponentName(app, MusicService::class.java))).buildAsync()
        }.onFailure {
            Log.w(TAG, "Cannot connect to the session", it)
        }.getOrNull()
        if (future == null) {
            pending.finish()
            return
        }
        val finished = AtomicBoolean(false)
        val main = Handler(Looper.getMainLooper())
        val executor = ContextCompat.getMainExecutor(app)
        // One way out of the press, whichever comes first: the session took the station, or it did not answer
        fun done(openPage: Boolean) {
            if (!finished.compareAndSet(false, true)) return
            main.removeCallbacksAndMessages(null)
            if (openPage) runCatching { openRadio(context) }
            MediaController.releaseFuture(future)
            pending.finish()
        }
        // The session has this long to answer the command: then the radio page opens instead of a dead press
        val noAnswer = Runnable { done(openPage = true) }
        main.postDelayed(noAnswer, ANSWER_MS)
        future.addListener({
            val controller = runCatching { future.get() }.getOrNull()
            if (controller == null) {
                Log.w(TAG, "The session did not answer")
                done(openPage = true)
                return@addListener
            }
            val sent = runCatching {
                controller.sendCustomCommand(
                    StationPlaybackCommands.PLAY_STATION,
                    StationPlaybackCommands.stationArgs(stationId)
                )
            }.getOrNull()
            if (sent == null) {
                Log.w(TAG, "The radio press did not reach the session")
                done(openPage = true)
                return@addListener
            }
            sent.addListener({
                main.removeCallbacks(noAnswer)
                // The station resolves its stream inside the service: keep the session bound a little longer, so a
                // cold service reaches the foreground before the last controller lets go of it
                main.postDelayed({ done(openPage = false) }, GRACE_MS)
            }, executor)
        }, executor)
    }

    private fun openRadio(context: Context) {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_OPEN_TAB, MainTab.RADIO.route)
        )
    }

    companion object {
        const val ACTION_PLAY = "YandexMusicLite.widget.RADIO_PLAY"
        const val ACTION_FAVOURITE = "YandexMusicLite.widget.RADIO_FAVOURITE"
        const val EXTRA_STATION_ID = "station_id"

        /** Long enough for a cold start of the service, short enough for Android's broadcast budget. */
        private const val ANSWER_MS = 4_000L

        /** How long the session is kept bound after it took the station, so a cold service reaches the foreground. */
        private const val GRACE_MS = 2_500L

        private const val TAG = "RadioWidget"
    }
}
