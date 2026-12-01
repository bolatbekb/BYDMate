@file:Suppress("MatchingDeclarationName") // the player's parts by size live beside the brick that draws them

package com.bydmate.app.ui.home.bricks

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.home.livePosition
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.sizeOf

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
    BrickSize.C1x1, BrickSize.C2x1, BrickSize.S, BrickSize.C4x2 -> PlayerParts(false, false, false, false, false)
    BrickSize.C3x1 -> PlayerParts(false, skip = true, artist = false, progress = false, source = false)
    BrickSize.C3x3 -> PlayerParts(true, skip = true, artist = true, progress = false, source = false, stacked = true)
    BrickSize.M -> PlayerParts(true, skip = true, artist = true, progress = false, source = false)
    BrickSize.C3x4 -> PlayerParts(true, skip = true, artist = true, progress = true, source = false, stacked = true)
    BrickSize.C4x4 -> PlayerParts(true, skip = true, artist = true, progress = true, source = false)
    BrickSize.L -> PlayerParts(true, skip = true, artist = true, progress = true, source = true)
}

/**
 * The media player by size ([playerParts]): without the art one line (the track, ⏯, and ⏮ ⏭ when the
 * size has them); with it the art beside the text, or above it when [PlayerParts.stacked], then the
 * progress and the keys. The music is read only here.
 */
@Composable
fun PlayerBrick(instance: BrickInstance, deps: BrickDeps) {
    val np = deps.music.value
    val parts = playerParts(sizeOf(instance.rect) ?: BrickSize.M)
    BrickCard {
        if (!parts.art) {
            Row(
                Modifier.fillMaxSize().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TrackText(np, parts, Modifier.weight(1f))
                if (parts.skip) {
                    PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 36.dp, deps.controls::previous)
                }
                PlayPause(np, deps)
                if (parts.skip) {
                    PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 36.dp, deps.controls::next)
                }
            }
        } else {
            Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (parts.stacked) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Art(np) }
                    TrackText(np, parts, Modifier.fillMaxWidth())
                } else {
                    Row(
                        Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Art(np)
                        TrackText(np, parts, Modifier.weight(1f))
                    }
                }
                np.durationMs?.takeIf { parts.progress && np.positionMs != null && it > 0 }?.let { Progress(np, it) }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (parts.skip) {
                        PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 40.dp, deps.controls::previous)
                    }
                    PlayPause(np, deps)
                    if (parts.skip) {
                        PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 40.dp, deps.controls::next)
                    }
                }
            }
        }
    }
}

/** The cover, square, as tall as its row; a note when the player gives none. */
@Composable
private fun Art(np: NowPlaying) {
    val p = SkinState.palette
    val artBmp = remember(np.art) { np.art?.asImageBitmap() }
    Box(
        Modifier.fillMaxHeight().aspectRatio(1f, true).clip(LocalBrickSkin.current.card)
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

/** The track's title, then the artist and the source line when [parts] has them. */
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
 * The track's progress, run forward from the player's anchor ([livePosition]). The tick is read while
 * drawing, so each second only the bar redraws.
 */
@Composable
private fun Progress(np: NowPlaying, durationMs: Long) {
    val p = SkinState.palette
    val tick = rememberGraphTick()
    Canvas(Modifier.fillMaxWidth().height(PROGRESS_H)) {
        tick.value
        val pos = np.livePosition(SystemClock.elapsedRealtime()) ?: return@Canvas
        val r = CornerRadius(size.height / 2f)
        drawRoundRect(p.cardBorder, cornerRadius = r)
        val w = (pos.toFloat() / durationMs).coerceIn(0f, 1f) * size.width
        if (w > 0f) drawRoundRect(p.accentGreen, size = Size(maxOf(w, size.height), size.height), cornerRadius = r)
    }
}

@Composable
private fun PlayPause(np: NowPlaying, deps: BrickDeps) = PlayerButton(
    if (np.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
    stringResource(R.string.bricks_play_pause), 52.dp, deps.controls::playPause,
)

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

private val MIN_TAP = 48.dp
private val PROGRESS_H = 6.dp
