package com.bydmate.app.fork.widget

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.NowPlayingSource
import com.bydmate.app.ui.home.livePosition
import com.bydmate.app.ui.home.tapeTime
import com.bydmate.app.ui.theme.BydTheme
import com.bydmate.app.ui.widget.WidgetPreferences
import com.bydmate.app.ui.widget.widgetStyle
import kotlinx.coroutines.delay

/**
 * fork: the player panel's face, the widget card's size ([MusicPanelSize] × [scale]) in the widget's own theme
 * and opacity: the cover (a tap opens the playing app), title, artist and app, the progress with its times, and
 * ⏮ ⏯ ⏭ — the usual media commands. A light line on the [side] facing the widget, fading at its ends.
 */
@Composable
internal fun MusicPanelView(side: MusicPanelSide, scale: Float) {
    val context = LocalContext.current
    val look = remember(context) { WidgetPreferences(context).getLook() }
    val colors = BydTheme.colors
    val style = remember(look, colors) { widgetStyle(look.theme, colors, look.alpha) }
    val music by NowPlayingSource.state.collectAsState()
    val base = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(base.density * scale, base.fontScale)) {
        Box(
            Modifier.fillMaxSize().alpha(style.contentAlpha)
                .clip(RoundedCornerShape(style.cornerRadius))
                .background(style.cardFill),
        ) {
            Row(
                Modifier.fillMaxSize().padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(music, style.icon)
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        music.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(color = style.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        listOfNotNull(music.artist, music.sourceLabel).joinToString(" · "), maxLines = 1,
                        overflow = TextOverflow.Ellipsis, style = TextStyle(color = style.unit, fontSize = 11.sp),
                    )
                    Progress(music, style.text, style.unit)
                    Keys(music, style.icon)
                }
            }
            Seam(side, style.divider)
        }
    }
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
private fun Progress(music: NowPlaying, text: Color, muted: Color) {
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
            Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(text))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(pos.tapeTime(), style = TextStyle(color = muted, fontSize = 10.sp))
            Text(dur.tapeTime(), style = TextStyle(color = muted, fontSize = 10.sp))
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

/** The light line between the widget and the panel, on the [side] facing the widget, fading at its ends. */
@Composable
private fun BoxScope.Seam(side: MusicPanelSide, color: Color) {
    val fade = listOf(Color.Transparent, color, Color.Transparent)
    when (side) {
        MusicPanelSide.RIGHT -> Box(Modifier.align(Alignment.CenterStart).width(1.dp).fillMaxHeight().background(Brush.verticalGradient(fade)))
        MusicPanelSide.LEFT -> Box(Modifier.align(Alignment.CenterEnd).width(1.dp).fillMaxHeight().background(Brush.verticalGradient(fade)))
        MusicPanelSide.BELOW -> Box(Modifier.align(Alignment.TopCenter).height(1.dp).fillMaxWidth().background(Brush.horizontalGradient(fade)))
        MusicPanelSide.ABOVE -> Box(Modifier.align(Alignment.BottomCenter).height(1.dp).fillMaxWidth().background(Brush.horizontalGradient(fade)))
    }
}

/** The panel's design size: the widget card's (WidgetButtonLayout.PANEL_WIDTH_DP × PANEL_HEIGHT_DP). */
internal object MusicPanelSize {
    const val WIDTH_DP = 260
    const val HEIGHT_DP = 108
}

private const val COVER_DP = 92
private const val KEY_DP = 26
