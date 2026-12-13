package com.korenskoy.yandexmusic.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import com.korenskoy.yandexmusic.R
import com.korenskoy.yandexmusic.presentation.main.components.MainTab
import kotlin.math.roundToInt

/**
 * «Радио-эфир» 4×2: the station on top — its logo, its name — and what is on the air below it: the song and its artist,
 * calmly cut, never scrolled (a live station's words change every few seconds). The knob starts the station with the
 * app closed, the heart marks it as a preset, the card itself opens the radio page. A short card folds into one row.
 */
class RadioNowWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent { RadioNowWidgetContent(rememberWidgetRadio(context)) }
    }
}

class RadioNowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RadioNowWidget()
}

@Composable
fun RadioNowWidgetContent(radio: WidgetRadio) {
    val context = LocalContext.current
    val (w, h) = LocalSize.current.safeOrDefault(250f, 150f)
    val fs = context.resources.configuration.fontScale
    // The song's own words exist only while the station is the one playing: otherwise the station is the whole story
    val hasLive = radio.liveTitle != null && radio.isCurrentStation
    val spec = radioNowSpec(w, h, fs, radio.hasStation, hasLive)
    val theme = WidgetTheme.of(radio.isLightTheme)

    Box(
        modifier = GlanceModifier.fillMaxSize().widgetCardBackground(theme.bg28, 28.dp),
        contentAlignment = Alignment.Center
    ) {
        WidgetGlowBackdrop(radio.glow, w, h, theme)
        if (spec.vertical) {
            RadioNowVertical(context, radio, spec, theme, hasLive, w, fs)
        } else {
            RadioNowCompact(context, radio, spec, theme, hasLive, w, fs)
        }
    }
}

/** The tall card: the station's row, the song, the artist, the controls at the foot. */
@Composable
private fun RadioNowVertical(
    context: Context,
    radio: WidgetRadio,
    spec: RadioNowSpec,
    theme: WidgetTheme,
    hasLive: Boolean,
    w: Float,
    fs: Float
) {
    Column(GlanceModifier.fillMaxSize().padding(spec.pad.dp)) {
        val artGap = if (spec.artSide >= 120f) 16f else 12f
        val heartReserve = if (spec.showHeart) spec.heart + 8f else 0f
        val textW = (
            w - 2f * spec.pad -
                (if (spec.artSide > 0f) spec.artSide + artGap else 0f) -
                heartReserve
            ).coerceAtLeast(48f)
        Row(
            modifier = GlanceModifier.fillMaxWidth().defaultWeight()
                .clickable(WidgetActions.open(context, MainTab.CAR.route)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (spec.artSide > 0f) {
                RadioArt(radio, sideDp = spec.artSide, cornerDp = spec.artCorner, theme = theme)
                Spacer(GlanceModifier.width(artGap.dp))
            }
            RadioNowTextPane(context, radio, spec, theme, hasLive, textW, fs, GlanceModifier.defaultWeight())
            if (spec.showHeart) {
                Spacer(GlanceModifier.width(8.dp))
                RadioNowCornerHeart(context, radio, spec, theme)
            }
        }
        Spacer(GlanceModifier.height(spec.blockGap.dp))
        RadioNowControls(context, radio, spec, theme, fillWidth = true)
    }
}

@Composable
private fun RadioNowCornerHeart(
    context: Context,
    radio: WidgetRadio,
    spec: RadioNowSpec,
    theme: WidgetTheme
) {
    Column(modifier = GlanceModifier.fillMaxHeight(), verticalAlignment = Alignment.Top) {
        WidgetRound(
            icon = if (radio.isFavourite) R.drawable.ic_notification_liked else R.drawable.ic_notification_like,
            description = context.getString(R.string.cd_nravitsya),
            action = RadioWidgetActions.favourite(context, radio.stationId.orEmpty()),
            size = spec.heart.dp,
            iconSize = (spec.heart * 0.48f).roundToInt().dp,
            fill = WidgetFill.CHIP,
            tint = if (radio.isFavourite) theme.love else theme.iconTint,
            isLight = theme.isLight
        )
    }
}

@Composable
private fun RadioNowTextPane(
    context: Context,
    radio: WidgetRadio,
    spec: RadioNowSpec,
    theme: WidgetTheme,
    hasLive: Boolean,
    textW: Float,
    fs: Float,
    modifier: GlanceModifier
) {
    val title = when {
        hasLive -> radio.liveTitle.orEmpty()
        radio.hasStation -> radio.name.orEmpty()
        else -> context.getString(R.string.widget_radio_hint)
    }
    Column(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        RadioNowCapsRow(context, radio, spec, theme, hasLive, textW, fs)
        WidgetText(
            fitWords(title, tickerCharsPerLine(textW, spec.titleSp, fs, bold = true), spec.titleLines),
            spec.titleSp.sp,
            theme.text,
            bold = true,
            lines = spec.titleLines
        )
        if (spec.showArtist) {
            WidgetText(
                fitWords(
                    subtitleText(radio, context, hasLive),
                    tickerCharsPerLine(textW, spec.artistSp, fs, bold = false),
                    spec.artistLines
                ),
                spec.artistSp.sp,
                theme.textSoft,
                lines = spec.artistLines
            )
        }
    }
}

@Composable
private fun RadioNowCapsRow(
    context: Context,
    radio: WidgetRadio,
    spec: RadioNowSpec,
    theme: WidgetTheme,
    hasLive: Boolean,
    textW: Float,
    fs: Float
) {
    val showBadgeInCaps = spec.showLogo && (spec.artSide <= 0f || radio.hasLiveCover)
    val badgeGap = if (spec.artSide > 0f) 6f else 10f
    val capsAvail = (textW - if (showBadgeInCaps) spec.logo + badgeGap else 0f).coerceAtLeast(48f)
    Row(
        modifier = GlanceModifier.fillMaxWidth().height(spec.capsRow.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showBadgeInCaps) {
            RadioArt(radio, sideDp = spec.logo, cornerDp = spec.logoCorner, theme = theme, preferStationLogo = true)
            Spacer(GlanceModifier.width(badgeGap.dp))
        }
        WidgetText(
            fitWords(capsText(radio, context, hasLive), tickerCharsPerLine(capsAvail, spec.capsSp, fs, bold = true)),
            spec.capsSp.sp,
            theme.caps,
            bold = true
        )
    }
}

/** The short card: one row — the logo, the station and the song, the controls beside them. */
@Composable
private fun RadioNowCompact(
    context: Context,
    radio: WidgetRadio,
    spec: RadioNowSpec,
    theme: WidgetTheme,
    hasLive: Boolean,
    w: Float,
    fs: Float
) {
    val textW = (
        w - 2f * spec.pad -
            (if (spec.showLogo) spec.logo + 10f else 0f) -
            (if (spec.showPrev) spec.chip + spec.rowGap else 0f) -
            spec.knob - spec.rowGap - (if (spec.showNext) spec.chip + spec.rowGap else 0f)
        ).coerceAtLeast(48f)
    Row(
        modifier = GlanceModifier.fillMaxSize()
            .padding(horizontal = spec.pad.dp, vertical = (spec.pad / 2f).dp)
            .clickable(WidgetActions.open(context, MainTab.CAR.route)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (spec.showLogo) {
            RadioArt(radio, sideDp = spec.logo, cornerDp = spec.logoCorner, theme = theme)
            Spacer(GlanceModifier.width(10.dp))
        }
        Column(modifier = GlanceModifier.defaultWeight()) {
            if (spec.showCaps) {
                WidgetText(
                    fitWords(capsText(radio, context, hasLive), tickerCharsPerLine(textW, spec.capsSp, fs, bold = true)),
                    spec.capsSp.sp,
                    theme.caps,
                    bold = true
                )
            }
            val title = when {
                hasLive -> radio.liveTitle.orEmpty()
                radio.hasStation -> radio.name.orEmpty()
                else -> context.getString(R.string.widget_radio_hint)
            }
            WidgetText(
                fitWords(title, tickerCharsPerLine(textW, spec.titleSp, fs, bold = true)),
                spec.titleSp.sp,
                theme.text,
                bold = true
            )
            if (spec.showArtist) {
                WidgetText(
                    fitWords(subtitleText(radio, context, hasLive), tickerCharsPerLine(textW, spec.artistSp, fs, bold = false)),
                    spec.artistSp.sp,
                    theme.textSoft
                )
            }
        }
        Spacer(GlanceModifier.width(6.dp))
        RadioNowControls(context, radio, spec, theme, fillWidth = false)
    }
}

/** The station's own name above its song, or the word «Радио» when the station says nothing about the song. */
private fun capsText(radio: WidgetRadio, context: Context, hasLive: Boolean): String = when {
    !radio.hasStation -> context.getString(R.string.widget_radio_title)
    hasLive -> radio.name.orEmpty().uppercase()
    else -> context.getString(R.string.widget_source_radio)
}

private fun subtitleText(radio: WidgetRadio, context: Context, hasLive: Boolean): String = when {
    hasLive -> radio.liveArtist ?: radio.frequency ?: context.getString(R.string.mini_player_live)
    else -> radio.frequency ?: context.getString(R.string.mini_player_live)
}

@Composable
private fun RadioNowControls(
    context: Context,
    radio: WidgetRadio,
    spec: RadioNowSpec,
    theme: WidgetTheme,
    fillWidth: Boolean
) {
    val knobIcon = (spec.knob * 0.46f).roundToInt().dp
    val chipIcon = (spec.chip * 0.46f).roundToInt().dp
    Row(
        modifier = if (fillWidth) GlanceModifier.fillMaxWidth() else GlanceModifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (spec.showPrev) {
            WidgetRound(
                icon = R.drawable.ic_widget_prev,
                description = context.getString(R.string.cd_predyduschiy),
                action = RadioWidgetActions.playStation(context, radio.previousId ?: radio.stationId),
                size = spec.chip.dp,
                iconSize = chipIcon,
                fill = WidgetFill.CHIP,
                tint = theme.iconTint,
                isLight = theme.isLight
            )
            if (fillWidth) Spacer(GlanceModifier.defaultWeight()) else Spacer(GlanceModifier.width(spec.rowGap.dp))
        }
        WidgetRound(
            icon = if (radio.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
            description = context.getString(
                if (radio.isCurrentStation) R.string.cd_vosproizvedenie_ili_pauza else R.string.widget_radio_start
            ),
            action = if (radio.isCurrentStation) WidgetActions.playPause(context) else RadioWidgetActions.playStation(context, radio.stationId),
            size = spec.knob.dp,
            iconSize = knobIcon,
            fill = WidgetFill.KNOB,
            tint = theme.onKnob,
            isLight = theme.isLight
        )
        if (spec.showNext) {
            if (fillWidth) Spacer(GlanceModifier.defaultWeight()) else Spacer(GlanceModifier.width(spec.rowGap.dp))
            WidgetRound(
                icon = R.drawable.ic_widget_next,
                description = context.getString(R.string.cd_sleduyuschiy),
                action = RadioWidgetActions.playStation(context, radio.nextId ?: radio.stationId),
                size = spec.chip.dp,
                iconSize = chipIcon,
                fill = WidgetFill.CHIP,
                tint = theme.iconTint,
                isLight = theme.isLight
            )
        }
    }
}
