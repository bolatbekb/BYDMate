package com.bydmate.app.fork.cells.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.fork.cells.ui.views.ChosenView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// The entry of the battery check on «Машина»: a tap on «Батарея сейчас» or «Лимиты BMS» asks which check to open — the
// author's live cells window or the fork's battery check (owner 2026-12-20) — and the host of both. Each is one marked
// line in an author file. fork-local.

/** The «what to open» question, raised by the author's battery cards (their onOpenCells). */
object BatteryChoice {
    private val state = MutableStateFlow(false)
    val open: StateFlow<Boolean> = state.asStateFlow()
    fun show() { state.value = true }
    fun close() { state.value = false }
}

/**
 * The window while it is open. Leaving «Машина» closes it, so it never listens behind the driver's back; a
 * configuration change (the head unit's automatic day/night theme) keeps it: the view model outlives the activity.
 */
@Composable
fun BatteryCheckHost(onAuthorCells: () -> Unit, vm: BatteryCheckViewModel = hiltViewModel()) {
    val open by vm.open.collectAsStateWithLifecycle()
    val choosing by BatteryChoice.open.collectAsStateWithLifecycle()
    if (choosing) {
        BatteryChoiceDialog(
            onAuthor = { BatteryChoice.close(); onAuthorCells() },
            onFork = { BatteryChoice.close(); vm.openWindow() },
            onDismiss = BatteryChoice::close,
        )
    }
    val activity = LocalContext.current.findActivity()
    DisposableEffect(vm, activity) {
        onDispose { if (activity?.isChangingConfigurations != true) { BatteryChoice.close(); vm.closeWindow() } }
    }
    if (open) OpenWindow(vm)
}

@Composable
private fun OpenWindow(vm: BatteryCheckViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    // The app in the background: the window stays, the listening pauses.
    LifecycleStartEffect(vm) {
        vm.setVisible(true)
        onStopOrDispose { vm.setVisible(false) }
    }
    val actions = remember(vm) {
        BatteryCheckActions(
            select = vm::select,
            takeManual = vm::takeManual,
            enableCollection = vm::enableCollection,
            details = vm::showDetails,
            help = vm::showHelp,
            dismiss = { if (vm.ui.value.details != null) vm.showDetails(null) else vm.closeWindow() },
        )
    }
    BatteryCheckWindow(ui, actions) { ChosenView(it) }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
