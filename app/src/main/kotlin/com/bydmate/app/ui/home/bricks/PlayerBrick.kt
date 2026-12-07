@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // the player's parts by size live beside the brick that draws them

package com.bydmate.app.ui.home.bricks

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.home.graphite.eqLevel
import com.bydmate.app.ui.home.livePosition
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.profile
import com.bydmate.bricks.sizeOf
import java.util.Locale

/** How the player lays out at a size. */
internal enum class PlayerLayout { MINI, COMPACT, FULL }

internal fun playerLayout(size: BrickSize): PlayerLayout = when (size) {
    BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1 -> PlayerLayout.MINI
    BrickSize.S, BrickSize.C4x2 -> PlayerLayout.COMPACT
    else -> PlayerLayout.FULL // C3x3, M(4×3), C3x4, C4x4, L
}

/** The FULL (Graphite-style) sizes' parts; [stacked] puts the art above the text. */
internal data class PlayerParts(
    val artist: Boolean,
    val progress: Boolean,
    val source: Boolean,
    val stacked: Boolean = false,
)

internal fun playerParts(size: BrickSize): PlayerParts = when (size) {
    BrickSize.C3x3 -> PlayerParts(artist = true, progress = false, source = false, stacked = true)
    BrickSize.M -> PlayerParts(artist = true, progress = true, source = true) // 4×3: progress on (owner)
    BrickSize.C3x4 -> PlayerParts(artist = true, progress = true, source = true, stacked = true)
    BrickSize.C4x4 -> PlayerParts(artist = true, progress = true, source = true)
    BrickSize.L -> PlayerParts(artist = true, progress = true, source = true)
    else -> PlayerParts(artist = true, progress = false, source = true)
}

/**
 * The media player by size, styled like the Graphite theme's player but on the app skin and without the volume
 * slider. MINI (2×1/3×1): band over song (marquee) + play/pause. COMPACT (3×2/4×2): a full-square cover with a
 * glow, then «Сейчас играет» + equalizer, band over song (marquee) and play/pause + next. FULL (3×3…L): source
 * pill, cover + glow, meta, a progress bar (M and up) and the transport row. Every size shows a status dot that
 * lights green when a media source is connected. A tap on the cover or text opens the linked app. Read only.
 */
@Composable
fun PlayerBrick(instance: BrickInstance, deps: BrickDeps) {
    val np = deps.music.value
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val open = openSourceTap(np.hasTrack) { deps.controls.openSource() }
    val connected = np.hasTrack || np.sourceLabel != null
    BrickCard {
        when (playerLayout(size)) {
            PlayerLayout.MINI -> MiniPlayer(np, deps, connected, open, wide = size.profile.playerWide)
            PlayerLayout.COMPACT -> CompactPlayer(np, deps, connected, open, coverRight = false) // 3×2 and 4×2: cover left (owner)
            PlayerLayout.FULL -> FullPlayer(np, deps, playerParts(size), connected, open)
        }
    }
}

/** 2×1 / 3×1: the band over the song (marquee when long) and a play/pause (next on 3×1), with the status dot. */
@Composable
private fun MiniPlayer(np: NowPlaying, deps: BrickDeps, connected: Boolean, open: Modifier, wide: Boolean) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConnDot(connected)
        TwoLines(np, bandSp = 14f, songSp = 17f, modifier = Modifier.weight(1f).then(open))
        PlayPause(np, deps, 40.dp)
        if (wide) PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 28.dp, deps.controls::next)
    }
}

/**
 * 3×2 / 4×2: a full-square cover with a glow and, beside it, «Сейчас играет» + equalizer (led by the status
 * dot), the band over the song (marquee) and ⏮⏯⏭, all scaled to the tile. The cover sits on the right and the
 * text on the left when [coverRight] (3×2), else the cover is on the left (4×2).
 */
@Composable
private fun CompactPlayer(np: NowPlaying, deps: BrickDeps, connected: Boolean, open: Modifier, coverRight: Boolean) {
    val p = SkinState.palette
    val cover: @Composable () -> Unit = { Art(np, np.isPlaying, open) }
    Row(
        Modifier.fillMaxSize().padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!coverRight) cover()
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ConnDot(connected)
                Text(
                    stringResource(if (np.isPlaying) R.string.home_gr_now_playing else R.string.home_gr_paused)
                        .uppercase(Locale.getDefault()),
                    maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    style = brickText(p.textMuted, FontWeight.Medium).copy(fontSize = 11.sp),
                )
                Spacer(Modifier.width(4.dp))
                Equalizer(np.isPlaying, p.accentGreen)
            }
            TwoLines(np, bandSp = 15f, songSp = 19f, modifier = Modifier.fillMaxWidth().then(open))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 26.dp, deps.controls::previous)
                PlayPause(np, deps, 40.dp)
                PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 26.dp, deps.controls::next)
            }
        }
        if (coverRight) cover()
    }
}

/** 3×3 / M / 3×4 / 4×4 / L: the Graphite-style player — source pill (with the dot), cover + glow, meta, a
 *  progress bar (M and up) and the transport row. */
@Composable
private fun FullPlayer(np: NowPlaying, deps: BrickDeps, parts: PlayerParts, connected: Boolean, open: Modifier) {
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SourceHeader(np, connected, open)
        if (parts.stacked) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Art(np, np.isPlaying, open) }
            Meta(np, parts, Modifier.fillMaxWidth().then(open))
        } else {
            Row(
                Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Art(np, np.isPlaying, open)
                Meta(np, parts, Modifier.weight(1f).fillMaxHeight().then(open))
            }
        }
        np.durationMs?.takeIf { parts.progress && np.positionMs != null && it > 0 }?.let { Progress(np, it) }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 38.dp, deps.controls::previous)
            PlayPause(np, deps, 56.dp)
            PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 38.dp, deps.controls::next)
        }
    }
}

/** The media-source status dot: green when a source is connected (like other bricks' header dot), else dim. */
@Composable
private fun ConnDot(connected: Boolean) {
    val p = SkinState.palette
    Box(Modifier.size(6.dp).background(if (connected) p.accentGreen else p.textMuted.copy(alpha = 0.4f), CircleShape))
}

/** Two lines: the band (artist) over the song (title), each a marquee; «Нет музыки» when there is no track. */
@Composable
private fun TwoLines(np: NowPlaying, bandSp: Float, songSp: Float, modifier: Modifier) {
    val p = SkinState.palette
    Column(modifier, verticalArrangement = Arrangement.Center) {
        if (np.title == null) {
            Text(
                stringResource(R.string.bricks_no_music), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = brickText(p.textMuted, FontWeight.Bold).copy(fontSize = songSp.sp),
            )
            return@Column
        }
        np.artist?.let {
            MarqueeLine(it, brickText(p.textSecondary, FontWeight.Medium).copy(fontSize = bandSp.sp))
            Spacer(Modifier.height(2.dp))
        }
        MarqueeLine(np.title.orEmpty(), brickText(p.textPrimary, FontWeight.Bold).copy(fontSize = songSp.sp))
    }
}

/** A single line that scrolls (marquee) while it overflows its width. */
@Composable
private fun MarqueeLine(text: String, style: TextStyle) {
    Text(
        text, Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE),
        maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, style = style,
    )
}

/** Opens the linked app on a tap, only [enabled]; no ripple, like the Graphite player. */
@Composable
private fun openSourceTap(enabled: Boolean, onOpen: () -> Unit): Modifier {
    if (!enabled) return Modifier
    val source = remember { MutableInteractionSource() }
    return Modifier.clickable(interactionSource = source, indication = null, onClick = onOpen)
}

/** The source pill at the top: the status dot, a note and the source name (the row opens the app on a tap). */
@Composable
private fun SourceHeader(np: NowPlaying, connected: Boolean, open: Modifier) {
    val p = SkinState.palette
    Row(
        Modifier.fillMaxWidth().height(24.dp).then(open),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ConnDot(connected)
        Icon(Icons.Rounded.MusicNote, null, tint = p.textMuted, modifier = Modifier.size(18.dp))
        Text(
            np.sourceLabel ?: stringResource(R.string.bricks_no_music),
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            style = brickText(p.textMuted, FontWeight.Medium).copy(fontSize = 12.sp),
        )
    }
}

/** The cover, square, with a soft glow behind it while [playing]; a note when there is none. */
@Composable
private fun Art(np: NowPlaying, playing: Boolean, open: Modifier) {
    val p = SkinState.palette
    val artBmp = remember(np.art) { np.art?.asImageBitmap() }
    Box(Modifier.fillMaxHeight().aspectRatio(1f, true), contentAlignment = Alignment.Center) {
        CoverGlow(playing && np.hasTrack, p.accentGreen, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().then(open).clip(LocalBrickSkin.current.card)
                .background(p.cardBorder.copy(alpha = 0.35f)),
            contentAlignment = Alignment.Center,
        ) {
            if (artBmp != null) {
                Image(artBmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Rounded.MusicNote, null, tint = p.textMuted, modifier = Modifier.size(40.dp))
            }
        }
    }
}

/** A soft radial glow behind the cover that breathes gently while [on]. */
@Composable
private fun CoverGlow(on: Boolean, color: Color, modifier: Modifier) {
    val breath by rememberInfiniteTransition(label = "glow").animateFloat(
        0.10f, 0.26f,
        infiniteRepeatable(tween(4000, easing = LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "breath",
    )
    val alpha = if (on) breath else 0f
    Canvas(modifier) {
        if (alpha <= 0.001f) return@Canvas
        val r = size.minDimension * 0.75f
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = alpha), Color.Transparent), center, r),
            r, center,
        )
    }
}

/**
 * «Сейчас играет» + equalizer, then the title and the artist, in the Graphite player's font ratio
 * (label : title : artist ≈ 12 : 30 : 18).
 */
@Composable
private fun Meta(np: NowPlaying, parts: PlayerParts, modifier: Modifier) {
    val p = SkinState.palette
    Column(modifier, verticalArrangement = Arrangement.Center) {
        if (np.title == null) {
            FitText(
                text = stringResource(R.string.bricks_no_music),
                style = brickText(p.textMuted, FontWeight.Bold), maxSize = 28f, minSize = 16f, modifier = Modifier,
            )
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(if (np.isPlaying) R.string.home_gr_now_playing else R.string.home_gr_paused)
                    .uppercase(Locale.getDefault()),
                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = brickText(p.textMuted, FontWeight.Medium).copy(fontSize = 12.sp),
            )
            Spacer(Modifier.width(8.dp))
            Equalizer(np.isPlaying, p.accentGreen)
        }
        Spacer(Modifier.height(6.dp))
        FitText(
            text = np.title.orEmpty(),
            style = brickText(p.textPrimary, FontWeight.Bold), maxSize = 30f, minSize = 16f, modifier = Modifier,
        )
        val artist = np.artist
        if (parts.artist && artist != null) {
            Spacer(Modifier.height(2.dp))
            FitText(
                text = artist,
                style = brickText(p.textSecondary, FontWeight.Medium), maxSize = 18f, minSize = 12f, modifier = Modifier,
            )
        }
    }
}

/** Four equalizer bars after «Сейчас играет»; they dance while [playing], else rest low. */
@Composable
private fun Equalizer(playing: Boolean, color: Color) {
    val t by rememberInfiniteTransition(label = "eq").animateFloat(
        0f, EQ_SPAN, infiniteRepeatable(tween(EQ_SPAN_MS, easing = LinearEasing)), label = "eqT",
    )
    Canvas(Modifier.size(width = 17.dp, height = 12.dp)) {
        val bar = size.width / 7f
        val gap = bar * 0.75f
        for (i in 0 until 4) {
            val f = if (playing) eqLevel(i, t) else EQ_REST
            val h = size.height * f
            drawRoundRect(color, Offset(i * (bar + gap), size.height - h), Size(bar, h), CornerRadius(bar / 2f))
        }
    }
}

private const val EQ_SPAN = 60f
private const val EQ_SPAN_MS = 60_000
private const val EQ_REST = 0.25f

/**
 * The track's progress with a knob and the elapsed / total times, run forward from the player's anchor
 * ([livePosition]); the tick is read while drawing, so each second only the bar redraws.
 */
@Composable
private fun Progress(np: NowPlaying, durationMs: Long) {
    val p = SkinState.palette
    val tick = rememberGraphTick()
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(16.dp)) {
            tick.value
            val pos = np.livePosition(SystemClock.elapsedRealtime()) ?: 0L
            val h = 6.dp.toPx()
            val top = (size.height - h) / 2f
            val r = CornerRadius(h / 2f)
            drawRoundRect(p.cardBorder, Offset(0f, top), Size(size.width, h), r)
            val w = (pos.toFloat() / durationMs).coerceIn(0f, 1f) * size.width
            if (w > 0f) drawRoundRect(p.accentGreen, Offset(0f, top), Size(maxOf(w, h), h), r)
            val cx = w.coerceIn(6.dp.toPx(), size.width - 6.dp.toPx())
            drawCircle(p.accentGreen, 6.dp.toPx(), Offset(cx, size.height / 2f))
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            tick.value
            val pos = np.livePosition(SystemClock.elapsedRealtime())
            val st = brickText(p.textMuted, FontWeight.Medium).copy(fontSize = 12.sp)
            Text(fmtTime(pos), maxLines = 1, softWrap = false, style = st)
            Text(fmtTime(durationMs), maxLines = 1, softWrap = false, style = st)
        }
    }
}

/** mm:ss, «--:--» when unknown. */
private fun fmtTime(ms: Long?): String {
    if (ms == null || ms < 0) return "--:--"
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun PlayPause(np: NowPlaying, deps: BrickDeps, diameter: Dp) {
    val p = SkinState.palette
    Box(
        Modifier.size(diameter).clip(CircleShape).background(p.accentGreen).clickable(onClick = deps.controls::playPause),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (np.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            stringResource(R.string.bricks_play_pause),
            tint = p.cardSurface, modifier = Modifier.size(diameter * 0.52f),
        )
    }
}

@Composable
private fun PlayerButton(icon: ImageVector, description: String, glyph: Dp, onClick: () -> Unit) {
    val p = SkinState.palette
    Box(
        Modifier.size(MIN_TAP.coerceAtLeast(glyph + 8.dp)).clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = p.textPrimary, modifier = Modifier.size(glyph))
    }
}

private val MIN_TAP = 40.dp
