package com.bydmate.app.ui.home.bricks.custom.disus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.disus.DisusLevel
import com.bydmate.app.fork.disus.DisusMove
import com.bydmate.app.fork.disus.DisusReading
import com.bydmate.app.fork.disus.demoDisus
import com.bydmate.app.fork.disus.disusFlow
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.BrickHeader
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * The hydraulic-suspension (DiSus) tile — read only (owner 2026-12-19): drawn like the other tiles — a header with
 * its editable name, the level as the hero (with a five-step scale and an arrow while it moves), and the clearance
 * and height as labelled cells. It polls the suspension fids only while it is on screen ([disusFlow]); off a car it
 * runs the demo. No reading shows «—». fork-owned.
 */
@Composable
internal fun DisusBrick(instance: BrickInstance) {
    val context = LocalContext.current
    val source = remember(context) {
        when {
            DemoMode.isOn(context) -> demoDisusFlow()
            else -> {
                val helper = runCatching {
                    EntryPointAccessors.fromApplication(context.applicationContext, DisusDeps::class.java).helperClient()
                }.getOrNull()
                if (helper == null) flowOf(null) else disusFlow({ helper.readBatch(it) })
            }
        }
    }
    val reading by source.collectAsStateWithLifecycle(null)
    val title = instance.settings.title ?: stringResource(R.string.bricks_title_disus)
    BrickCard {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp)) {
            val showCells = maxHeight >= CELLS_MIN_HEIGHT
            Column(Modifier.fillMaxSize()) {
                BrickHeader(title, 0)
                Spacer(Modifier.height(10.dp))
                Hero(reading)
                Spacer(Modifier.height(8.dp))
                LevelScale(reading?.level, SkinState.palette.accentGreen, SkinState.palette.textMuted)
                if (showCells) {
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Cell(stringResource(R.string.bricks_disus_clearance_label), mm(reading?.clearanceMm), Modifier.weight(1f))
                        Cell(stringResource(R.string.bricks_disus_height_label), mm(reading?.heightMm), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** The hero: the level name big, with an arrow and a word while the suspension is moving. */
@Composable
private fun Hero(r: DisusReading?) {
    val p = SkinState.palette
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            r?.level?.let { stringResource(levelName(it)) } ?: DASH,
            color = p.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        )
        val moveRes = moveName(r?.move)
        if (moveRes != null) {
            Spacer(Modifier.width(10.dp))
            Text(
                "${arrow(r!!.move)} ${stringResource(moveRes)}",
                color = p.accentTeal, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}

/** A labelled value cell in the tiles' usual style: small muted label over the value. */
@Composable
private fun Cell(label: String, value: String, modifier: Modifier) {
    val p = SkinState.palette
    Column(modifier) {
        FitText(label, brickText(p.textMuted, FontWeight.Medium), maxSize = 13f, minSize = 10f, modifier = Modifier.fillMaxWidth())
        FitText(value, brickText(p.textPrimary, FontWeight.SemiBold), maxSize = 22f, minSize = 14f, modifier = Modifier.fillMaxWidth())
    }
}

/** Five steps bottom(ultra-low) to top(ultra-high); the current one lit. */
@Composable
private fun LevelScale(level: DisusLevel?, lit: Color, dim: Color) {
    Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DisusLevel.entries.forEach { step ->
            Box(
                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(3.dp))
                    .background(if (step == level) lit else dim.copy(alpha = 0.35f)),
            )
        }
    }
}

@Composable
private fun mm(value: Int?): String = if (value == null) DASH else stringResource(R.string.bricks_disus_value_mm, value)

private fun levelName(l: DisusLevel): Int = when (l) {
    DisusLevel.ULTRA_LOW -> R.string.bricks_disus_ultra_low
    DisusLevel.LOW -> R.string.bricks_disus_low
    DisusLevel.STANDARD -> R.string.bricks_disus_standard
    DisusLevel.HIGH -> R.string.bricks_disus_high
    DisusLevel.ULTRA_HIGH -> R.string.bricks_disus_ultra_high
}

private fun moveName(m: DisusMove?): Int? = when (m) {
    DisusMove.UP -> R.string.bricks_disus_up
    DisusMove.DOWN -> R.string.bricks_disus_down
    else -> null
}

private fun arrow(m: DisusMove): String = if (m == DisusMove.UP) "↑" else "↓"

/** The demo as a cold flow: a fresh [demoDisus] every [DEMO_TICK_MS] while the tile is shown. */
private fun demoDisusFlow(): Flow<DisusReading?> = flow {
    val start = System.currentTimeMillis()
    while (true) {
        emit(demoDisus(System.currentTimeMillis() - start))
        delay(DEMO_TICK_MS)
    }
}

private const val DASH = "—"
private const val DEMO_TICK_MS = 500L
private val CELLS_MIN_HEIGHT = 150.dp
