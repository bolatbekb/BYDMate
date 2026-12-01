package com.bydmate.app.ui.home.bricks

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.NavDistance
import com.bydmate.bricks.NavInfo
import com.bydmate.bricks.NavShow
import com.bydmate.bricks.NavTurn
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.clockParts
import com.bydmate.bricks.navActive
import com.bydmate.bricks.navArrivalMs
import com.bydmate.bricks.navDistance
import com.bydmate.bricks.navShow
import com.bydmate.bricks.navTurn
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/** The arrow drawn for [turn]: our own seven vectors; a right turn is its left one mirrored, an unknown one straight. */
@DrawableRes
internal fun navIconRes(turn: NavTurn): Int = when (turn) {
    NavTurn.STRAIGHT, NavTurn.OTHER -> R.drawable.bricks_nav_straight
    NavTurn.LEFT, NavTurn.RIGHT -> R.drawable.bricks_nav_left
    NavTurn.SLIGHT_LEFT, NavTurn.SLIGHT_RIGHT -> R.drawable.bricks_nav_slight_left
    NavTurn.HARD_LEFT, NavTurn.HARD_RIGHT -> R.drawable.bricks_nav_hard_left
    NavTurn.UTURN, NavTurn.UTURN_RIGHT -> R.drawable.bricks_nav_uturn
    NavTurn.ROUNDABOUT -> R.drawable.bricks_nav_roundabout
    NavTurn.ARRIVE -> R.drawable.bricks_nav_arrive
}

/** Whether [navIconRes] of [turn] is drawn mirrored: the right turns and the right U-turn. */
internal fun navIconMirrored(turn: NavTurn): Boolean =
    turn == NavTurn.RIGHT || turn == NavTurn.SLIGHT_RIGHT || turn == NavTurn.HARD_RIGHT || turn == NavTurn.UTURN_RIGHT

/** «350 м», «1,2 км», «13 км» in [locale]. */
internal fun navDistanceText(d: NavDistance, metres: String, km: String, locale: Locale = Locale.getDefault()): String =
    String.format(locale, "%.${d.decimals}f", d.amount) + " " + if (d.km) km else metres

private val NO_NAV: Flow<NavInfo?> = flowOf(null)

/**
 * «Навигатор» (Ruling 14): the next manoeuvre's arrow and the distance to it at every size; by [navShow] the
 * next street, and the arrival time with the distance left. Without a route, «Нет маршрута». The guidance is
 * collected only while this brick is composed (and the screen started); catalog previews draw the idle state.
 */
@Composable
fun NavigatorBrick(instance: BrickInstance) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val data = LocalBrickData.current
    val flow = remember(data) { data?.nav ?: NO_NAV }
    val info by flow.collectAsStateWithLifecycle(null)
    val pad = if (size.shape == SizeShape.TINY) 8.dp else 14.dp
    BrickCard {
        val current = info
        val m = Modifier.fillMaxSize().padding(pad)
        if (current == null || !navActive(current)) NavIdle(size.shape, m) else NavFace(current, size.shape, navShow(size), m)
    }
}

@Composable
private fun NavIdle(shape: SizeShape, modifier: Modifier) {
    val p = SkinState.palette
    val text = stringResource(R.string.bricks_nav_idle)
    val style = brickText(p.textMuted, FontWeight.Medium)
    val icon: @Composable (Modifier) -> Unit = { m ->
        Icon(painterResource(R.drawable.gr_ic_route), contentDescription = null, tint = p.textMuted, modifier = m)
    }
    if (shape == SizeShape.ROW) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            icon(Modifier.fillMaxHeight().aspectRatio(1f))
            FitText(text, style, maxSize = 26f, minSize = 10f, modifier = Modifier.weight(1f).padding(start = 10.dp))
        }
    } else {
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            icon(Modifier.fillMaxWidth().weight(1f))
            if (shape != SizeShape.TINY) FitText(text, style, maxSize = 26f, minSize = 10f, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
private fun NavFace(info: NavInfo, shape: SizeShape, show: NavShow, modifier: Modifier) {
    val p = SkinState.palette
    val metres = stringResource(R.string.bricks_unit_m)
    val km = stringResource(R.string.bricks_unit_km)
    val distance = navDistance(info.distanceM)?.let { navDistanceText(it, metres, km) } ?: DASH
    val street = info.street.trim().takeIf { show.street && it.isNotEmpty() }
    val etaLine = if (show.eta) etaText(info, metres, km) else null
    val arrow: @Composable (Modifier) -> Unit = { m -> NavArrow(navTurn(info.code), p.accentGreen, m) }
    when (shape) {
        SizeShape.TINY -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            arrow(Modifier.fillMaxWidth().weight(1f).padding(bottom = 2.dp))
            NavValue(distance, TINY_NUMBER, Modifier)
        }
        SizeShape.ROW -> Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            arrow(Modifier.fillMaxHeight().aspectRatio(1f))
            Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.Center) {
                NavValue(distance, ROW_NUMBER, Modifier)
                if (street != null) NavWords(street, ROW_WORDS, p.textSecondary)
            }
        }
        SizeShape.BOX, SizeShape.TALL -> Column(
            modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            arrow(Modifier.fillMaxWidth().weight(1f))
            NavValue(distance, BIG_NUMBER, Modifier)
            if (street != null) NavWords(street, BIG_WORDS, p.textSecondary)
            if (etaLine != null) NavWords(etaLine, ETA_WORDS, p.textMuted)
        }
    }
}

/**
 * «Прибытие 14:05 · Осталось 12 км», the parts it knows; null when it knows neither. The arrival follows the
 * system 12/24-hour setting and the app language's AM/PM order, as the clock brick does.
 */
@Composable
private fun etaText(info: NavInfo, metres: String, km: String): String? {
    val context = LocalContext.current
    val parts = remember(info, context) {
        navArrivalMs(System.currentTimeMillis(), info.etaSec)
            ?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()) }
            ?.let { clockParts(it.hour, it.minute, DateFormat.is24HourFormat(context)) }
    }
    val arrival = parts?.let { amPmText("${it.hours}:${it.minutes}", it.pm) }
    val left = navDistance(info.remainM)?.let { navDistanceText(it, metres, km) }
    val texts = listOfNotNull(
        arrival?.let { stringResource(R.string.bricks_nav_arrive, it) },
        left?.let { stringResource(R.string.bricks_nav_left, it) },
    )
    return texts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun NavArrow(turn: NavTurn?, tint: Color, modifier: Modifier) {
    val t = turn ?: NavTurn.STRAIGHT
    val mirror = navIconMirrored(t)
    Icon(
        painterResource(navIconRes(t)),
        contentDescription = null,
        tint = tint,
        modifier = modifier.graphicsLayer { if (mirror) scaleX = -1f },
    )
}

@Composable
private fun NavValue(text: String, maxSize: Float, modifier: Modifier) {
    val color = SkinState.palette.textPrimary
    FitText(text, brickNumber(text, maxSize, color, hero = true), maxSize = maxSize, minSize = 10f, modifier = modifier)
}

@Composable
private fun NavWords(text: String, maxSize: Float, color: Color) {
    FitText(text, brickText(color, FontWeight.Medium), maxSize = maxSize, minSize = 10f, modifier = Modifier)
}

private const val TINY_NUMBER = 28f
private const val ROW_NUMBER = 44f
private const val BIG_NUMBER = 64f
private const val ROW_WORDS = 22f
private const val BIG_WORDS = 26f
private const val ETA_WORDS = 22f
