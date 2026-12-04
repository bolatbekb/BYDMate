@file:Suppress("MatchingDeclarationName") // the player's parts by size live beside the brick that draws them

package com.bydmate.app.ui.home.bricks

import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.home.graphite.eqLevel
import com.bydmate.app.ui.home.livePosition
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.sizeOf
import java.util.Locale

/** What the player draws at a size, besides the track and ⏯; [stacked] puts the art above the text. */
internal data class PlayerParts(
    val art: Boolean,
    val skip: Boolean,
    val artist: Boolean,
    val progress: Boolean,
    val source: Boolean,
    val stacked: Boolean = false,
)

/** Ruling 10: the player's parts by size; 1×1 (not allowed for the player) draws as 2×1. */
internal fun playerParts(size: BrickSize): PlayerParts = when (size) {
    BrickSize.C1x1, BrickSize.C2x1, BrickSize.S -> PlayerParts(false, false, false, false, false)
    // 4×2 is wide enough for the cover, the track title and ⏮⏯⏭ (owner).
    BrickSize.C4x2 -> PlayerParts(art = true, skip = true, artist = false, progress = false, source = false)
    BrickSize.C3x1 -> PlayerParts(false, skip = true, artist = false, progress = false, source = false)
    BrickSize.C3x3 -> PlayerParts(true, skip = true, artist = true, progress = false, source = false, stacked = true)
    BrickSize.M -> PlayerParts(true, skip = true, artist = true, progress = false, source = true)
    BrickSize.C3x4 -> PlayerParts(true, skip = true, artist = true, progress = true, source = true, stacked = true)
    BrickSize.C4x4 -> PlayerParts(true, skip = true, artist = true, progress = true, source = true)
    BrickSize.L -> PlayerParts(true, skip = true, artist = true, progress = true, source = true)
}

/**
 * The media player by size ([playerParts]), styled like the Graphite theme's player (source pill, cover with a
 * soft glow, «Сейчас играет» + equalizer, title/artist, a progress bar with a knob and times, the transport
 * row) but on the app skin and without the volume slider. A tap on the cover or the text opens the linked app
 * ([MusicControls.openSource], like Graphite). The music is read only here.
 */
@Composable
fun PlayerBrick(instance: BrickInstance, deps: BrickDeps) {
    val np = deps.music.value
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val parts = playerParts(size)
    val open = openSourceTap(np.hasTrack) { deps.controls.openSource() }
    BrickCard {
        if (size == BrickSize.C4x2) {
            CompactPlayer(np, deps, open)
        } else if (!parts.art) {
            Row(
                Modifier.fillMaxSize().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackText(np, parts, Modifier.weight(1f).then(open))
                if (parts.skip) {
                    PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 34.dp, deps.controls::previous)
                }
                PlayPause(np, deps, 48.dp)
                if (parts.skip) {
                    PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 34.dp, deps.controls::next)
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SourceHeader(np, open)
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
                    if (parts.skip) {
                        PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 38.dp, deps.controls::previous)
                    }
                    PlayPause(np, deps, 56.dp)
                    if (parts.skip) {
                        PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 38.dp, deps.controls::next)
                    }
                }
            }
        }
    }
}

/**
 * The compact 4×2 player (owner): an equalizer animation in place of the cover, two lines — the artist (band)
 * over the song title — and small transport keys; no «Сейчас играет» label.
 */
@Composable
private fun CompactPlayer(np: NowPlaying, deps: BrickDeps, open: Modifier) {
    Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtEqualizer(np.isPlaying && np.hasTrack, Modifier.fillMaxHeight().aspectRatio(1f))
            CompactText(np, Modifier.weight(1f).fillMaxHeight().then(open))
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 28.dp, deps.controls::previous)
            PlayPause(np, deps, 40.dp)
            PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 28.dp, deps.controls::next)
        }
    }
}

/** A square of equalizer bars filling the cover's slot; they dance while [playing], else rest low. */
@Composable
private fun ArtEqualizer(playing: Boolean, modifier: Modifier) {
    val p = SkinState.palette
    val t by rememberInfiniteTransition(label = "arteq").animateFloat(
        0f, EQ_SPAN, infiniteRepeatable(tween(EQ_SPAN_MS, easing = LinearEasing)), label = "arteqT",
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize(0.66f)) {
            val bars = 5
            val slot = size.width / bars
            val bar = slot * 0.58f
            for (i in 0 until bars) {
                val f = (if (playing) eqLevel(i % 4, t) else EQ_REST).coerceIn(0.12f, 1f)
                val h = size.height * f
                drawRoundRect(
                    p.accentGreen, Offset(i * slot + (slot - bar) / 2f, size.height - h),
                    Size(bar, h), CornerRadius(bar / 2f),
                )
            }
        }
    }
}

/** Two lines for the compact player: the artist (band) over the song title. */
@Composable
private fun CompactText(np: NowPlaying, modifier: Modifier) {
    val p = SkinState.palette
    Column(modifier, verticalArrangement = Arrangement.Center) {
        if (np.title == null) {
            FitText(
                text = stringResource(R.string.bricks_no_music),
                style = brickText(p.textMuted, FontWeight.Bold), maxSize = 26f, minSize = 15f, modifier = Modifier,
            )
            return@Column
        }
        np.artist?.let {
            FitText(text = it, style = brickText(p.textSecondary, FontWeight.Medium), maxSize = 22f, minSize = 12f, modifier = Modifier)
            Spacer(Modifier.height(3.dp))
        }
        FitText(
            text = np.title.orEmpty(),
            style = brickText(p.textPrimary, FontWeight.Bold), maxSize = 28f, minSize = 15f, modifier = Modifier,
        )
    }
}

/** Opens the linked app on a tap, only [enabled]; no ripple, like the Graphite player. */
@Composable
private fun openSourceTap(enabled: Boolean, onOpen: () -> Unit): Modifier {
    if (!enabled) return Modifier
    val source = remember { MutableInteractionSource() }
    return Modifier.clickable(interactionSource = source, indication = null, onClick = onOpen)
}

/** The source pill at the top: a note and the source name (the whole row opens the app on a tap). */
@Composable
private fun SourceHeader(np: NowPlaying, open: Modifier) {
    val p = SkinState.palette
    Row(
        Modifier.fillMaxWidth().height(24.dp).then(open),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.MusicNote, null, tint = p.textMuted, modifier = Modifier.size(18.dp))
        Text(
            np.sourceLabel ?: stringResource(R.string.bricks_no_music),
            maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            style = brickText(p.textMuted, FontWeight.Medium),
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
        infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Reverse), label = "breath",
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

/** «Сейчас играет» + equalizer, then the title and the artist. */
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
                style = brickText(p.textMuted, FontWeight.Medium),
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
                style = brickText(p.textSecondary, FontWeight.Medium), maxSize = 22f, minSize = 12f, modifier = Modifier,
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
            drawRoundRect(
                color, Offset(i * (bar + gap), size.height - h), Size(bar, h),
                CornerRadius(bar / 2f),
            )
        }
    }
}

private const val EQ_SPAN = 60f
private const val EQ_SPAN_MS = 60_000
private const val EQ_REST = 0.25f

/** The track's title (and the source line on the compact row), read only here. */
@Composable
private fun TrackText(np: NowPlaying, parts: PlayerParts, modifier: Modifier) {
    val p = SkinState.palette
    Column(modifier, verticalArrangement = Arrangement.Center) {
        FitText(
            text = np.title ?: stringResource(R.string.bricks_no_music),
            style = brickText(if (np.title != null) p.textPrimary else p.textMuted, FontWeight.Bold),
            maxSize = 30f, minSize = 16f, modifier = Modifier,
        )
        val artist = np.artist
        if (parts.artist && np.title != null && artist != null) {
            FitText(
                text = artist,
                style = brickText(p.textSecondary, FontWeight.Medium),
                maxSize = 22f, minSize = 12f, modifier = Modifier.padding(top = 2.dp),
            )
        }
        val source = np.sourceLabel
        if (parts.source && source != null) {
            FitText(
                text = source,
                style = brickText(p.textMuted, FontWeight.Medium),
                maxSize = 20f, minSize = 12f, modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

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
            val st = brickText(p.textMuted, FontWeight.Medium)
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
private fun PlayerButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, glyph: Dp, onClick: () -> Unit) {
    val p = SkinState.palette
    Box(
        Modifier.size(MIN_TAP.coerceAtLeast(glyph + 8.dp)).clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = p.textPrimary, modifier = Modifier.size(glyph))
    }
}

private val MIN_TAP = 48.dp
