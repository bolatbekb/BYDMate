@file:Suppress("TooManyFunctions") // the tile split into one small composable per size and scale part

package com.bydmate.app.ui.home.bricks.custom.disus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.disus.DisusLevel
import com.bydmate.app.fork.disus.DisusMove
import com.bydmate.app.fork.disus.DisusReading
import com.bydmate.app.fork.disus.demoDisus
import com.bydmate.app.fork.disus.disusFlow
import com.bydmate.app.ui.graphite.FitText
import com.bydmate.app.ui.home.bricks.BrickHeader
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.sizeOf
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf

/**
 * The hydraulic-suspension (DiSus) tile — read only (owner 2026-12-19/20). Three sizes:
 * 1×1 and 1×2 show the status only — the level and the five-step scale, no numbers; 4×2 adds the clearance and the
 * height as big labelled values, like the other tiles, with the level as the hero. The header carries the tile's
 * editable name. Polls the suspension only while on screen ([disusFlow]); off a car it runs the demo. fork-owned.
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
        when (sizeOf(instance.rect)) {
            BrickSize.C4x2 -> FullTile(title, reading)
            BrickSize.C1x2 -> TallStatus(reading)
            else -> TinyStatus(reading)
        }
    }
}

/** 4×2: header, the level as the hero with the scale, and the clearance and height as big labelled cells. */
@Composable
private fun FullTile(title: String, r: DisusReading?) {
    val p = SkinState.palette
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        BrickHeader(title, 0)
        // level + scale on one compact line, so the numbers below get the full width and can be big
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            LevelHero(r, 20)
            Box(Modifier.weight(1f).padding(start = 12.dp)) { HScale(r?.level, p.accentGreen, p.textMuted) }
        }
        Row(Modifier.fillMaxWidth().weight(1f).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            BigCell(stringResource(R.string.bricks_disus_clearance_label), mm(r?.clearanceMm), Modifier.weight(1f))
            BigCell(stringResource(R.string.bricks_disus_height_label), mm(r?.heightMm), Modifier.weight(1f).padding(start = 10.dp))
        }
    }
}

/** 1×2: the vertical five-step scale with the level name under it — status only. */
@Composable
private fun TallStatus(r: DisusReading?) {
    val p = SkinState.palette
    Column(
        Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        VScale(r?.level, p.accentGreen, p.textMuted, Modifier.weight(1f))
        FitText(
            r?.level?.let { stringResource(levelName(it)) } ?: DASH,
            brickText(p.textPrimary, FontWeight.SemiBold), maxSize = 15f, minSize = 10f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 1×1: the level name over a small horizontal scale — status only. */
@Composable
private fun TinyStatus(r: DisusReading?) {
    val p = SkinState.palette
    Column(
        Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FitText(
            r?.level?.let { stringResource(levelName(it)) } ?: DASH,
            brickText(p.textPrimary, FontWeight.SemiBold), maxSize = 18f, minSize = 10f,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        HScale(r?.level, p.accentGreen, p.textMuted)
    }
}

/** The level name, with an arrow and a word while the suspension is moving. */
@Composable
private fun LevelHero(r: DisusReading?, size: Int) {
    val p = SkinState.palette
    Row(verticalAlignment = Alignment.Bottom) {
        FitText(
            r?.level?.let { stringResource(levelName(it)) } ?: DASH,
            brickText(p.textPrimary, FontWeight.SemiBold), maxSize = size.toFloat(), minSize = 16f, modifier = Modifier.weight(1f, false),
        )
        val moveRes = moveName(r?.move)
        if (moveRes != null) {
            androidx.compose.material3.Text(
                "  ${arrow(r!!.move)} ${stringResource(moveRes)}",
                color = p.accentTeal, style = brickText(p.accentTeal, FontWeight.Medium),
                modifier = Modifier.padding(bottom = 4.dp), maxLines = 1,
            )
        }
    }
}

/** A labelled value in the tiles' usual style, with a big value; both cells size to [FULL_MASK] so they match. */
@Composable
private fun BigCell(label: String, value: String, modifier: Modifier) {
    val p = SkinState.palette
    Column(modifier) {
        FitText(label, brickText(p.textMuted, FontWeight.Medium), maxSize = 14f, minSize = 10f, modifier = Modifier.fillMaxWidth())
        FitText(
            AnnotatedString(value), brickText(p.textPrimary, FontWeight.SemiBold), maxSize = 64f, minSize = 18f,
            modifier = Modifier.fillMaxWidth(), fitTo = AnnotatedString(FULL_MASK),
        )
    }
}

/** Horizontal five-step scale; the current one lit (bottom = ultra-low, left here). */
@Composable
private fun HScale(level: DisusLevel?, lit: Color, dim: Color) {
    Row(Modifier.fillMaxWidth().height(7.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        DisusLevel.entries.forEach { step -> ScaleSeg(step == level, lit, dim, Modifier.weight(1f).fillMaxHeight()) }
    }
}

/** Vertical five-step scale; the current one lit, ultra-high at the top. */
@Composable
private fun VScale(level: DisusLevel?, lit: Color, dim: Color, modifier: Modifier) {
    Column(modifier.width(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DisusLevel.entries.reversed().forEach { step -> ScaleSeg(step == level, lit, dim, Modifier.weight(1f).fillMaxWidth()) }
    }
}

@Composable
private fun ScaleSeg(on: Boolean, lit: Color, dim: Color, modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(3.dp)).background(if (on) lit else dim.copy(alpha = 0.35f)))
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
private const val FULL_MASK = "0000 mm"
private const val DEMO_TICK_MS = 500L
