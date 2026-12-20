package com.bydmate.app.ui.home.bricks.custom.disus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.disus.DisusLevel
import com.bydmate.app.fork.disus.DisusMove
import com.bydmate.app.fork.disus.DisusReading
import com.bydmate.app.fork.disus.demoDisus
import com.bydmate.app.fork.disus.disusFlow
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.theme.SkinState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * The hydraulic-suspension (DiSus) tile — read only (owner 2026-12-19): the level by name, a five-step scale with
 * the current step lit, an arrow while it is moving, the ground clearance and (on the larger size) the vehicle
 * height. It polls the suspension fids only while it is on screen ([disusFlow]); off a car it runs the demo. No
 * reading shows «—» and «no suspension data». fork-owned.
 */
@Composable
internal fun DisusBrick() {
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
    BrickCard {
        BoxWithConstraints(Modifier.fillMaxSize().padding(14.dp)) {
            val tall = maxHeight >= HEIGHT_ROW_MIN
            DisusContent(reading, tall)
        }
    }
}

@Composable
private fun DisusContent(r: DisusReading?, tall: Boolean) {
    val p = SkinState.palette
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                r?.level?.let { stringResource(levelName(it)) } ?: DASH,
                color = p.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
            )
            val moveRes = moveName(r?.move)
            if (moveRes != null) {
                Text(
                    "  ${arrow(r!!.move)} ${stringResource(moveRes)}",
                    color = p.accentTeal, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1,
                )
            }
        }
        LevelScale(r?.level, p.accentTeal, p.textMuted)
        Text(
            r?.clearanceMm?.let { stringResource(R.string.bricks_disus_clearance, it) }
                ?: stringResource(R.string.bricks_disus_no_data),
            color = if (r?.clearanceMm != null) p.textSecondary else p.textMuted, fontSize = 13.sp, maxLines = 1,
        )
        if (tall) {
            r?.heightMm?.let {
                Text(stringResource(R.string.bricks_disus_height, it), color = p.textSecondary, fontSize = 13.sp, maxLines = 1)
            }
        }
    }
}

/** Five steps bottom(ultra-low) to top(ultra-high); the current one lit. */
@Composable
private fun LevelScale(level: DisusLevel?, lit: androidx.compose.ui.graphics.Color, dim: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DisusLevel.entries.forEach { step ->
            Box(
                Modifier.weight(1f).fillMaxSize()
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (step == level) lit else dim.copy(alpha = 0.35f)),
            )
        }
    }
}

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
private val HEIGHT_ROW_MIN = 150.dp
