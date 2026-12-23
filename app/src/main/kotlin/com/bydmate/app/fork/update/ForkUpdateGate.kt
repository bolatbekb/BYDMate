package com.bydmate.app.fork.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.bydmate.app.R
import com.bydmate.app.service.TrackingService
import com.bydmate.app.service.UpdateChecker
import com.bydmate.app.ui.overlay.OverlayNotificationManager
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How long the open-time decision waits for the car's first gear and speed. */
private const val PARK_WAIT_MS = 15_000L

/**
 * The fork's app-open update gate, called once from `AppNavigation`. Replaces the author's inline
 * «download + install» dialog: the APK is downloaded silently in the background, and at open we
 * either offer to install (parked), unobtrusively notify (moving), or stay silent. The install
 * itself runs only from the prompt, i.e. only when parked. fork-local.
 */
@Composable
fun ForkUpdateGate() {
    val context = LocalContext.current
    val manager = remember {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            BackgroundUpdateEntryPoint::class.java,
        ).backgroundUpdateManager()
    }

    val scope = rememberCoroutineScope()
    val prompt = remember { mutableStateOf<ReadyApk?>(null) }
    val promptDismissed = remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!UpdateChecker.isAutoCheckEnabled(context)) return@LaunchedEffect

        suspend fun applyDecision() {
            val decision = manager.decide()
            when (decision.offer) {
                UpdateOffer.OFFER ->
                    if (!promptDismissed.value && prompt.value == null) prompt.value = decision.ready
                UpdateOffer.NOTIFY -> {
                    val version = decision.ready?.version
                    if (version != null && manager.shouldNotifyThisLaunch()) {
                        OverlayNotificationManager.show(
                            context,
                            context.getString(R.string.fork_update_notify_title, version),
                            context.getString(R.string.fork_update_notify_text),
                        )
                    }
                }
                UpdateOffer.SILENT -> Unit
            }
        }

        // the first real gear and speed: right after the start the service has not polled the car yet, and an
        // unknown state must not show «установить можно на стоянке» to a parked car (owner 2026-12-24)
        withTimeoutOrNull(PARK_WAIT_MS) { TrackingService.lastData.first { it?.gear != null && it.speed != null } }
        applyDecision() // a ready APK left by an earlier session
        runCatching { manager.refresh() } // silent background download of a newer release, over any network
        applyDecision() // in case that download just finished this session
    }

    // the prompt is for a parked car only: it goes the moment the car leaves P or moves (owner 2026-12-24: it stayed
    // up while driving, and one tap opened the system installer on the move)
    val shown = prompt.value
    LaunchedEffect(shown) {
        if (shown == null) return@LaunchedEffect
        TrackingService.lastData.map { ParkState.state(it?.gear, it?.speed) }.first { it == false }
        prompt.value = null
        notifyParkOnly(context, shown.version)
    }

    shown?.let { ready ->
        ForkInstallPrompt(
            version = ready.version,
            onInstall = {
                prompt.value = null
                promptDismissed.value = true
                // checked again at the tap: never the installer on the move
                if (manager.parkedNow() == true) manager.install(ready) else scope.launch { notifyParkOnly(context, ready.version) }
            },
            onDismiss = {
                prompt.value = null
                promptDismissed.value = true
            },
        )
    }
}

/** «Обновление X скачано · установить можно на стоянке». */
private suspend fun notifyParkOnly(context: android.content.Context, version: String) {
    OverlayNotificationManager.show(
        context,
        context.getString(R.string.fork_update_notify_title, version),
        context.getString(R.string.fork_update_notify_text),
    )
}
