package com.bydmate.app.ui.home.bricks

import androidx.annotation.StringRes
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

/**
 * One key: a large icon (a ring while busy) and under it the level squares, a short «—» when the level is
 * unknown, or the small muted «Нет у этой машины». The key's name is only its content description.
 */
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
        val lineDp = (h * LINE_SHARE).coerceIn(LINE_MIN_DP, LINE_MAX_DP)
        val iconDp = minOf(w.value * ICON_W_SHARE, h - lineDp - GAP_DP).coerceAtLeast(0f)
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(Modifier.size(iconDp.dp), contentAlignment = Alignment.Center) {
                val label = stringResource(labelRes(key))
                ClimateIcon(key, tint, Modifier.fillMaxSize().semantics { contentDescription = label })
                if (st.busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size((iconDp * BUSY_SHARE).dp).align(Alignment.BottomEnd),
                        color = p.textPrimary, strokeWidth = 2.dp,
                    )
                }
            }
            Spacer(Modifier.height(GAP_DP.dp))
            LevelLine(key, st, notEquipped, lineDp, w.value)
        }
        sideLabelRes(key)?.let { res ->
            val badge = (h * SIDE_SHARE).coerceIn(SIDE_MIN_DP, SIDE_MAX_DP)
            FitText(
                text = stringResource(res),
                style = brickText(p.textMuted, FontWeight.Bold),
                maxSize = badge / K, minSize = SIDE_MIN_DP / K,
                modifier = Modifier.align(Alignment.TopStart).size(badge.dp),
            )
        }
    }
}

/** The squares, one per level, lit up to the level; «—» when unknown; the small muted «not on this car». */
@Composable
private fun LevelLine(key: ClimateKey, st: ClimateKeyState, notEquipped: Boolean, lineDp: Float, widthDp: Float) {
    val p = SkinState.palette
    val marks = if (notEquipped) null else levelMarks(st.level, st.levels)
    if (marks == null) {
        FitText(
            text = if (notEquipped) stringResource(R.string.bricks_climate_key_not_equipped) else "—",
            style = brickText(p.textMuted, FontWeight.Medium),
            maxSize = lineDp / K, minSize = minOf(lineDp, MIN_TEXT_DP) / K,
            modifier = Modifier.width(widthDp.dp).height(lineDp.dp),
        )
        return
    }
    val color = onColor(key)
    val square = (lineDp * SQUARE_SHARE).coerceAtMost(SQUARE_MAX_DP)
    val shape = RoundedCornerShape(SQUARE_CORNER)
    Row(
        Modifier.height(lineDp.dp),
        horizontalArrangement = Arrangement.spacedBy((square * SQUARE_GAP_SHARE).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (lit in marks) {
            Box(
                Modifier.size(square.dp)
                    .background(if (lit) color else Color.Transparent, shape)
                    .border(1.dp, if (lit) color else p.textMuted, shape),
            )
        }
    }
}

/**
 * The squares of a key: one per level (more if the car reports a level above [levels]), the first [level] lit;
 * all unlit when off. Null when the level or the count is unknown, or the key is not on this car.
 */
internal fun levelMarks(level: Int?, levels: Int?): List<Boolean>? {
    if (level == null || levels == null || levels <= 0) return null
    return List(maxOf(levels, level)) { it < level }
}

/** Heat in the skin's orange, ventilation in its blue. */
@Composable
private fun onColor(key: ClimateKey): Color {
    val p = SkinState.palette
    val vent = key == ClimateKey.SEAT_VENT_DRIVER || key == ClimateKey.SEAT_VENT_PASSENGER
    return if (vent) p.accentBlue else p.accentOrange
}

@StringRes
private fun labelRes(key: ClimateKey): Int = when (key) {
    ClimateKey.STEERING_HEAT -> R.string.bricks_climate_key_steering
    ClimateKey.SEAT_HEAT_DRIVER -> R.string.bricks_climate_key_seat_heat
    ClimateKey.SEAT_VENT_DRIVER -> R.string.bricks_climate_key_seat_vent
    ClimateKey.SEAT_HEAT_PASSENGER -> R.string.bricks_climate_key_seat_heat_passenger
    ClimateKey.SEAT_VENT_PASSENGER -> R.string.bricks_climate_key_seat_vent_passenger
}

/** The small driver/passenger mark on the four seat keys; null for the wheel (it has no pair). */
@StringRes
private fun sideLabelRes(key: ClimateKey): Int? = when (key) {
    ClimateKey.SEAT_HEAT_DRIVER, ClimateKey.SEAT_VENT_DRIVER -> R.string.bricks_climate_side_driver
    ClimateKey.SEAT_HEAT_PASSENGER, ClimateKey.SEAT_VENT_PASSENGER -> R.string.bricks_climate_side_passenger
    ClimateKey.STEERING_HEAT -> null
}

/** The catalog / template look: every key off, a three-level wheel. */
private val PREVIEW: StateFlow<Map<ClimateKey, ClimateKeyState>> = MutableStateFlow(
    ClimateKey.entries.associateWith { ClimateKeyState(level = 0, levels = levelsOf(it, PREVIEW_STEERING_LEVELS)) },
)
private const val PREVIEW_STEERING_LEVELS = 3
private const val ICON_W_SHARE = 0.9f
private const val BUSY_SHARE = 0.4f
private const val LINE_SHARE = 0.16f
private const val LINE_MIN_DP = 10f
private const val LINE_MAX_DP = 20f
private const val GAP_DP = 4f
private const val MIN_TEXT_DP = 9f
private const val SQUARE_SHARE = 0.7f
private const val SQUARE_MAX_DP = 12f
private const val SQUARE_GAP_SHARE = 0.5f
private val SQUARE_CORNER = 2.dp
private const val SIDE_SHARE = 0.22f
private const val SIDE_MIN_DP = 8f
private const val SIDE_MAX_DP = 15f
