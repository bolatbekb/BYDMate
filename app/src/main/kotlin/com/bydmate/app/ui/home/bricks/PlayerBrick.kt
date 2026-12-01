package com.bydmate.app.ui.home.bricks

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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance

/** The media player: art, title and artist, previous / play-pause / next. The music is read only here. */
@Composable
fun PlayerBrick(instance: BrickInstance, deps: BrickDeps) {
    val p = SkinState.palette
    val np = deps.music.value
    val showArt = instance.rect.w >= ART_MIN_CELLS
    val artBmp = remember(np.art) { np.art?.asImageBitmap() }
    BrickCard {
        Row(
            Modifier.fillMaxSize().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showArt) {
                val shape = LocalBrickSkin.current.card
                Box(
                    Modifier.fillMaxHeight().aspectRatio(1f, true).clip(shape).background(p.cardBorder.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (artBmp != null) {
                        Image(artBmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        Icon(Icons.Rounded.MusicNote, null, tint = p.textMuted, modifier = Modifier.size(40.dp))
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                FitText(
                    text = np.title ?: stringResource(R.string.bricks_no_music),
                    style = brickText(if (np.title != null) p.textPrimary else p.textMuted, FontWeight.Bold),
                    maxSize = 30f, minSize = 16f, modifier = Modifier,
                )
                val sub = np.artist ?: np.sourceLabel
                if (np.title != null && sub != null) {
                    FitText(
                        text = sub,
                        style = brickText(p.textMuted, FontWeight.Medium),
                        maxSize = 22f, minSize = 12f, modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                PlayerButton(Icons.Rounded.SkipPrevious, stringResource(R.string.bricks_prev), 40.dp, deps.controls::previous)
                PlayerButton(
                    if (np.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    stringResource(R.string.bricks_play_pause), 52.dp, deps.controls::playPause,
                )
                PlayerButton(Icons.Rounded.SkipNext, stringResource(R.string.bricks_next), 40.dp, deps.controls::next)
            }
        }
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

private const val ART_MIN_CELLS = 6
private val MIN_TAP = 48.dp
