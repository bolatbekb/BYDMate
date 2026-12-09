package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.R
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.common.fs
import com.bydmate.app.ui.home.common.px
import com.bydmate.app.ui.home.graphite.Chip
import com.bydmate.app.ui.home.graphite.LocalGr
import com.bydmate.app.ui.home.graphite.isOnline
import com.bydmate.app.ui.theme.SkinState
import kotlinx.coroutines.delay

// fork: the «Онлайн» sign at the right end of «Моя панель»'s status line (owner 2026-12-09, as the classic home's
// «Online»): a lit dot and «Онлайн» while the car's data comes in, a grey one and «Нет связи» when it stopped.

/** Re-checked this often while the home is started (the data's freshness goes stale on its own). */
private const val ONLINE_TICK_MS = 5_000L

/**
 * Online: the demo, or the car link up with a reading at most LIVE_FRESH_MS (90 s) old — the Graphite home's rule
 * (the service runs, the helper/ADB answers, the data is fresh).
 */
internal fun bricksOnline(demo: Boolean, connected: Boolean, lastDataAtMs: Long, nowMs: Long): Boolean =
    demo || isOnline(connected, lastDataAtMs, nowMs)

/** The car link as the status line shows it, re-read every few seconds while started. */
@Composable
private fun rememberBricksOnline(): Boolean {
    val context = LocalContext.current.applicationContext
    val demo = remember(context) { DemoMode.isOn(context) }
    val connected by TrackingService.vehicleDataConnected.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(ONLINE_TICK_MS)
            }
        }
    }
    return bricksOnline(demo, connected, TrackingService.lastDataAtMs, now)
}

/** The sign: a Graphite chip (on Graphite cards) or a pill in the scheme's colours, a dot and the word. */
@Composable
internal fun OnlineChip(graphite: Boolean, modifier: Modifier = Modifier) {
    val online = rememberBricksOnline()
    val text = stringResource(if (online) R.string.bricks_status_online else R.string.bricks_status_offline)
    if (graphite) {
        val p = LocalGr.current
        Chip(text, modifier, lead = { Dot(if (online) p.electric else p.textTertiary) })
        return
    }
    val p = SkinState.palette
    Row(
        modifier.height(px(56)).background(p.cardSurfaceElevated, RoundedCornerShape(px(28))).padding(start = px(20), end = px(24)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Dot(if (online) p.accentGreen else p.textMuted)
        Spacer(Modifier.width(px(12)))
        Text(text, maxLines = 1, softWrap = false, style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = fs(22f)))
    }
}

@Composable
private fun Dot(color: Color) {
    Box(Modifier.size(px(14)).background(color, CircleShape))
}
