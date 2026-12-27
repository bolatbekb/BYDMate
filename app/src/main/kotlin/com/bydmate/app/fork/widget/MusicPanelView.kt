package com.bydmate.app.fork.widget

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.NowPlayingSource
import com.bydmate.app.ui.home.livePosition
import com.bydmate.app.ui.home.tapeTime
import com.bydmate.app.ui.theme.BydTheme
import com.bydmate.app.ui.theme.tabularNumbers
import com.bydmate.app.ui.widget.WidgetPreferences
import com.bydmate.app.ui.widget.WidgetStyle
import com.bydmate.app.ui.widget.widgetStyle
import kotlinx.coroutines.delay

/** What both looks paint with: the widget card's style, its edge and the scaled density. */
@Composable
private fun PanelFrame(scale: Float, padding: PaddingValues?, content: @Composable BoxScope.(WidgetStyle, TextStyle) -> Unit) {
    val context = LocalContext.current
    val look = remember(context) { WidgetPreferences(context).getLook() }
    val colors = BydTheme.colors
    // the card's own clamp: never fainter than 0.3
    val style = remember(look, colors) { widgetStyle(look.theme, colors, look.alpha.coerceIn(MIN_ALPHA, 1f)) }
    val edge by WidgetMusicPanel.edge
    val base = LocalDensity.current
    val shape = RoundedCornerShape(style.cornerRadius)
    val font = TextStyle(fontFamily = style.fontFamily).let { if (style.tabularDigits) it.tabularNumbers() else it }
    CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
        Box(
            Modifier.fillMaxSize().alpha(style.contentAlpha)
                .shadow(elevation = if (style.contentAlpha >= 1f) style.elevation else 0.dp, shape = shape)
                .background(style.cardFill, shape)
                .then(edgeModifier(edge, style.topHighlight, style.cornerRadius, shape))
                .clip(shape)
                .padding(padding ?: PaddingValues(horizontal = style.horizontalPadding, vertical = 8.dp)),
        ) { content(style, font) }
    }
}

/**
 * fork: the twin — the player panel as a twin of the widget card ([MusicPanelSize] × [scale]): the card's fill,
 * corners, shadow, edge ([WidgetMusicPanel.edge]: classic's status line, calm's top light), padding, font and opacity;
 * the keys and the bar in the widget buttons' colour. The cover (a tap opens the playing app), title, artist and app,
 * the progress with its times in one line, and ⏮ ⏯ ⏭ at [KEY_DP] — big enough for a finger in the car.
 */
@Composable
internal fun MusicPanelView(scale: Float) {
    val music by NowPlayingSource.state.collectAsState()
    PanelFrame(scale, padding = null) { style, font ->
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(music, style.icon, COVER_DP)
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(
                    music.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = font.copy(color = style.text, fontSize = 14.sp, fontWeight = style.unitWeight),
                )
                Text(
                    listOfNotNull(music.artist, music.sourceLabel).joinToString(" · "), maxLines = 1,
                    overflow = TextOverflow.Ellipsis, style = font.copy(color = style.icon, fontSize = 11.sp),
                )
                Progress(music, style.buttonContent, style.icon, font)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Key(Icons.Filled.SkipPrevious, style.buttonContent, KEY_DP) { NowPlayingSource.previous() }
                    PlayKey(music, style.buttonContent, KEY_DP)
                    Key(Icons.Filled.SkipNext, style.buttonContent, KEY_DP) { NowPlayingSource.next() }
                }
            }
        }
    }
}

/**
 * fork: the strip — a low panel the card's width ([MusicPanelSize.STRIP_HEIGHT_DP] high): a small cover (a tap opens
 * the playing app), title and artist, ⏯ ⏭ at [STRIP_KEY_DP] and the progress as a thin line along the bottom edge.
 */
@Composable
internal fun MusicStripView(scale: Float) {
    val music by NowPlayingSource.state.collectAsState()
    PanelFrame(scale, padding = PaddingValues(start = 6.dp, end = 2.dp)) { style, font ->
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(music, style.icon, STRIP_COVER_DP)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    music.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = font.copy(color = style.text, fontSize = 13.sp, fontWeight = style.unitWeight),
                )
                Text(
                    music.artist.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = font.copy(color = style.icon, fontSize = 10.sp),
                )
            }
            PlayKey(music, style.buttonContent, STRIP_KEY_DP)
            Key(Icons.Filled.SkipNext, style.buttonContent, STRIP_KEY_DP) { NowPlayingSource.next() }
        }
        StripLine(music, style.buttonContent)
    }
}

/** The card's edge: a line all round in [edge]'s colour, else the calm top light, else nothing. */
private fun edgeModifier(edge: Color?, highlight: Color?, corner: Dp, shape: RoundedCornerShape): Modifier = when {
    edge != null -> Modifier.border(EDGE_DP.dp, edge, shape)
    highlight != null -> Modifier.drawBehind {
        val inset = corner.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                HIGHLIGHT_FADE to highlight.copy(alpha = 0f), 0.5f to highlight, 1f - HIGHLIGHT_FADE to highlight.copy(alpha = 0f),
                startX = inset, endX = size.width - inset,
            ),
            topLeft = Offset(inset, 0f),
            size = Size(size.width - 2 * inset, 1.dp.toPx()),
        )
    }
    else -> Modifier
}

@Composable
private fun Cover(music: NowPlaying, tint: Color, sizeDp: Int) {
    val art = music.art
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape((sizeDp / COVER_ROUND_SHARE).dp)).background(tint.copy(alpha = 0.12f))
            .clickable { NowPlayingSource.openSource() },
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(art.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = tint, modifier = Modifier.size((sizeDp / 2).dp))
        }
    }
}

/** The position run forward once a second while playing, and the share of the track behind it. */
@Composable
private fun rememberProgress(music: NowPlaying): Triple<Long?, Long?, Float> {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(music.isPlaying, music.positionAtMs) {
        while (music.isPlaying) {
            now = SystemClock.elapsedRealtime()
            delay(1_000)
        }
        now = SystemClock.elapsedRealtime()
    }
    val pos = music.livePosition(now)
    val dur = music.durationMs?.takeIf { it > 0 }
    val share = if (pos != null && dur != null) (pos.toFloat() / dur).coerceIn(0f, 1f) else 0f
    return Triple(pos, dur, share)
}

/** «1:45 ━━━━── 4:47» in one line. */
@Composable
private fun Progress(music: NowPlaying, bar: Color, muted: Color, font: TextStyle) {
    val (pos, dur, share) = rememberProgress(music)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(pos.tapeTime(), style = font.copy(color = muted, fontSize = 10.sp))
        Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(muted.copy(alpha = 0.3f))) {
            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(bar))
        }
        Text(dur.tapeTime(), style = font.copy(color = muted, fontSize = 10.sp))
    }
}

/** The strip's progress: a thin line along its bottom edge. */
@Composable
private fun BoxScope.StripLine(music: NowPlaying, bar: Color) {
    val (_, _, share) = rememberProgress(music)
    Box(Modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp).fillMaxWidth().height(2.dp).background(bar.copy(alpha = 0.2f))) {
        Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(bar))
    }
}

@Composable
private fun PlayKey(music: NowPlaying, tint: Color, sizeDp: Int) =
    Key(if (music.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, tint, sizeDp) { NowPlayingSource.playPause() }

@Composable
private fun Key(icon: ImageVector, tint: Color, sizeDp: Int, onClick: () -> Unit) {
    Box(
        Modifier.size(sizeDp.dp).clip(RoundedCornerShape(50)).background(tint.copy(alpha = KEY_FILL_ALPHA)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size((sizeDp * ICON_SHARE).dp))
    }
}

/** The panel's design size: the widget card's (WidgetButtonLayout.PANEL_WIDTH_DP × PANEL_HEIGHT_DP). */
internal object MusicPanelSize {
    const val WIDTH_DP = 260
    const val HEIGHT_DP = 108
    /** The strip's height (owner 2026-12-27 mockup). */
    const val STRIP_HEIGHT_DP = 48
}

private const val COVER_DP = 72
private const val KEY_DP = 40
private const val STRIP_COVER_DP = 36
private const val STRIP_KEY_DP = 44
private const val COVER_ROUND_SHARE = 7
private const val ICON_SHARE = 0.6f
private const val KEY_FILL_ALPHA = 0.08f
private const val EDGE_DP = 1.5f
private const val MIN_ALPHA = 0.3f
private const val HIGHLIGHT_FADE = 0.12f
