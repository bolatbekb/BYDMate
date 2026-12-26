package com.bydmate.app.fork.widget

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import com.bydmate.app.ui.widget.widgetStyle
import kotlinx.coroutines.delay

/**
 * fork: the player panel's face — a twin of the widget card ([MusicPanelSize] × [scale]): the card's fill, corners,
 * shadow, edge ([WidgetMusicPanel.edge]: classic's status line, calm's top light), padding, font and opacity; the keys
 * and the bar in the widget buttons' colour. The cover (a tap opens the playing app), title, artist and app, the
 * progress with its times, and ⏮ ⏯ ⏭ — the usual media commands.
 */
@Composable
internal fun MusicPanelView(scale: Float) {
    val context = LocalContext.current
    val look = remember(context) { WidgetPreferences(context).getLook() }
    val colors = BydTheme.colors
    // the card's own clamp: never fainter than 0.3
    val style = remember(look, colors) { widgetStyle(look.theme, colors, look.alpha.coerceIn(MIN_ALPHA, 1f)) }
    val music by NowPlayingSource.state.collectAsState()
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
                .padding(horizontal = style.horizontalPadding, vertical = 8.dp),
        ) {
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(music, style.icon)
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
                    Keys(music, style.buttonContent)
                }
            }
        }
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
private fun Cover(music: NowPlaying, tint: Color) {
    val art = music.art
    Box(
        Modifier.size(COVER_DP.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.12f))
            .clickable { NowPlayingSource.openSource() },
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(art.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = tint, modifier = Modifier.size(36.dp))
        }
    }
}

/** The bar and «1:45 … 4:47», the position run forward once a second while playing. */
@Composable
private fun Progress(music: NowPlaying, bar: Color, muted: Color, font: TextStyle) {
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
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(muted.copy(alpha = 0.3f))) {
            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(bar))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(pos.tapeTime(), style = font.copy(color = muted, fontSize = 10.sp))
            Text(dur.tapeTime(), style = font.copy(color = muted, fontSize = 10.sp))
        }
    }
}

@Composable
private fun Keys(music: NowPlaying, tint: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Key(Icons.Filled.SkipPrevious, tint) { NowPlayingSource.previous() }
        Key(if (music.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, tint) { NowPlayingSource.playPause() }
        Key(Icons.Filled.SkipNext, tint) { NowPlayingSource.next() }
    }
}

@Composable
private fun Key(icon: ImageVector, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(KEY_DP.dp).clip(RoundedCornerShape(50)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** The panel's design size: the widget card's (WidgetButtonLayout.PANEL_WIDTH_DP × PANEL_HEIGHT_DP). */
internal object MusicPanelSize {
    const val WIDTH_DP = 260
    const val HEIGHT_DP = 108
}

private const val COVER_DP = 92
private const val KEY_DP = 26
private const val EDGE_DP = 1.5f
private const val MIN_ALPHA = 0.3f
private const val HIGHLIGHT_FADE = 0.12f
