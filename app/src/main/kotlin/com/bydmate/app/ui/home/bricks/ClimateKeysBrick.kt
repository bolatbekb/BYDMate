package com.bydmate.app.ui.home.bricks

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.climate.ClimateKeyState
import com.bydmate.app.fork.bricks.climate.ClimateKeysController
import com.bydmate.app.fork.bricks.climate.ClimateKeysEntryPoint
import com.bydmate.app.ui.home.common.K
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.ClimateKey
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.levelsOf
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * «Климат: кнопки» (пробная): the driver's steering heat, seat heat and seat ventilation keys. A tap goes to
 * the [ClimateKeysController] (next level round the circle, the author's command); the key shows what the car
 * reports. Without [LocalBrickData] (catalog, templates) it draws the keys off and touches no car; in the
 * editor ([LocalBrickEditing]) it takes no taps. fork-local.
 */
@Composable
fun ClimateKeysBrick(instance: BrickInstance) {
    val size = sizeOf(instance.rect) ?: BrickSize.C3x1
    val live = LocalBrickData.current != null
    val editing = LocalBrickEditing.current
    val context = LocalContext.current
    val controller = remember(live) {
        if (live) {
            runCatching {
                EntryPointAccessors.fromApplication(context.applicationContext, ClimateKeysEntryPoint::class.java).climateKeysController()
            }.getOrNull()
        } else {
            null
        }
    }
    val flow: StateFlow<Map<ClimateKey, ClimateKeyState>> = remember(controller) { controller?.state ?: PREVIEW }
    val states by flow.collectAsStateWithLifecycle()
    if (controller != null) FollowWhileShown(controller)
    val tappable = controller != null && !editing
    val row = size.shape == SizeShape.ROW
    BrickCard {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = if (row) 8.dp else 14.dp)) {
            if (!row) {
                BrickHeader(instance.settings.title ?: stringResource(brickTitleRes(instance.typeId)), 0)
                Spacer(Modifier.height(6.dp))
            }
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (key in ClimateKey.entries) {
                    ClimateKeyButton(
                        key, states[key] ?: ClimateKeyState(),
                        onTap = if (tappable) ({ controller?.tap(key) }) else null,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

/**
 * While the tile is on screen: the seat keys follow the car from ON_START to ON_STOP ([ClimateKeysController.startFollowing]),
 * and every ON_RESUME (the first show included: a new observer is caught up to the current state) re-reads all keys.
 */
@Composable
private fun FollowWhileShown(controller: ClimateKeysController) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, controller) {
        var following: Job? = null
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (following == null) following = controller.startFollowing()
                Lifecycle.Event.ON_STOP -> { following?.cancel(); following = null }
                Lifecycle.Event.ON_RESUME -> controller.refresh()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            following?.cancel()
        }
    }
}

/** One key: the icon (a ring while busy), the level dots or «—» / «Нет у этой машины», the label. */
@Composable
private fun ClimateKeyButton(key: ClimateKey, st: ClimateKeyState, onTap: (() -> Unit)?, modifier: Modifier) {
    val p = SkinState.palette
    val notEquipped = st.levels == 0
    val on = (st.level ?: 0) > 0 && !notEquipped
    val tint = if (on) onColor(key) else p.textMuted
    BoxWithConstraints(
        modifier.clickable(enabled = onTap != null && !st.busy) { onTap?.invoke() },
        contentAlignment = Alignment.Center,
    ) {
        val h = maxHeight.value
        val w = maxWidth
        val iconDp = minOf(w.value * ICON_W_SHARE, h * ICON_H_SHARE)
        val lineDp = (h * LINE_SHARE).coerceIn(LINE_MIN_DP, LINE_MAX_DP)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(iconDp.dp), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(iconRes(key)),
                    contentDescription = stringResource(labelRes(key)),
                    colorFilter = ColorFilter.tint(tint),
                    modifier = Modifier.fillMaxSize(),
                )
                if (st.busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size((iconDp * BUSY_SHARE).dp).align(Alignment.BottomEnd),
                        color = p.textPrimary, strokeWidth = 2.dp,
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            LevelLine(key, st, notEquipped, lineDp, w.value)
            Spacer(Modifier.height(2.dp))
            FitText(
                text = stringResource(labelRes(key)),
                style = brickText(if (notEquipped) p.textMuted else p.textSecondary, FontWeight.Medium),
                maxSize = lineDp / K, minSize = minOf(lineDp, MIN_TEXT_DP) / K,
                modifier = Modifier.width(w).height(lineDp.dp),
            )
        }
    }
}

/** The dots of the circle (filled up to the level), «—» when unknown, the muted «not on this car». */
@Composable
private fun LevelLine(key: ClimateKey, st: ClimateKeyState, notEquipped: Boolean, lineDp: Float, widthDp: Float) {
    val p = SkinState.palette
    val levels = st.levels
    val level = st.level
    if (notEquipped || levels == null || level == null) {
        FitText(
            text = if (notEquipped) stringResource(R.string.bricks_climate_key_not_equipped) else "—",
            style = brickText(p.textMuted, FontWeight.Medium),
            maxSize = lineDp / K, minSize = minOf(lineDp, MIN_TEXT_DP) / K,
            modifier = Modifier.width(widthDp.dp).height(lineDp.dp),
        )
        return
    }
    val color = onColor(key)
    val dot = (lineDp * DOT_SHARE).coerceAtMost(DOT_MAX_DP)
    Row(Modifier.height(lineDp.dp), horizontalArrangement = Arrangement.spacedBy((dot * 0.6f).dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in 1..maxOf(levels, level)) {
            val filled = i <= level
            Box(
                Modifier.size(dot.dp)
                    .background(if (filled) color else Color.Transparent, CircleShape)
                    .border(1.dp, if (filled) color else p.textMuted, CircleShape),
            )
        }
    }
}

/** Heat in the skin's orange, ventilation in its blue. */
@Composable
private fun onColor(key: ClimateKey): Color {
    val p = SkinState.palette
    return if (key == ClimateKey.SEAT_VENT_DRIVER) p.accentBlue else p.accentOrange
}

@DrawableRes
private fun iconRes(key: ClimateKey): Int = when (key) {
    ClimateKey.STEERING_HEAT -> R.drawable.fork_ic_steering_heat
    ClimateKey.SEAT_HEAT_DRIVER -> R.drawable.fork_ic_seat_heat
    ClimateKey.SEAT_VENT_DRIVER -> R.drawable.fork_ic_seat_vent
}

@StringRes
private fun labelRes(key: ClimateKey): Int = when (key) {
    ClimateKey.STEERING_HEAT -> R.string.bricks_climate_key_steering
    ClimateKey.SEAT_HEAT_DRIVER -> R.string.bricks_climate_key_seat_heat
    ClimateKey.SEAT_VENT_DRIVER -> R.string.bricks_climate_key_seat_vent
}

/** The catalog / template look: every key off, a three-level wheel. */
private val PREVIEW: StateFlow<Map<ClimateKey, ClimateKeyState>> = MutableStateFlow(
    ClimateKey.entries.associateWith { ClimateKeyState(level = 0, levels = levelsOf(it, PREVIEW_STEERING_LEVELS)) },
)
private const val PREVIEW_STEERING_LEVELS = 3
private const val ICON_W_SHARE = 0.5f
private const val ICON_H_SHARE = 0.42f
private const val BUSY_SHARE = 0.45f
private const val LINE_SHARE = 0.16f
private const val LINE_MIN_DP = 12f
private const val LINE_MAX_DP = 26f
private const val MIN_TEXT_DP = 10f
private const val DOT_SHARE = 0.5f
private const val DOT_MAX_DP = 10f
