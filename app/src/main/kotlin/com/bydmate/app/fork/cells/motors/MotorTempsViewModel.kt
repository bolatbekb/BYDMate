package com.bydmate.app.fork.cells.motors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.bydmate.app.fork.fidprobe.FrontierRegistry
import com.bydmate.app.fork.fidprobe.FrontierResolverManager
import com.bydmate.app.fork.fidprobe.Resolution
import com.bydmate.app.ui.tech.TechPanelUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The composables' handle on [MotorTempsSource]; it adds nothing to the values. */
@HiltViewModel
class MotorTempsViewModel @Inject constructor(
    manager: FrontierResolverManager,
    source: MotorTempsSource,
) : ViewModel() {
    /** The _DM40 frame (Leopard 5): its card shows rpm as magnitudes ([applyMotorsCard]). */
    val leopard5: StateFlow<Boolean> = manager.resolved
        .map { r -> FrontierRegistry.MOTOR_SIGNALS.any { r[it] is Resolution.Accepted } }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Motor and inverter °C of the chosen car; the source polls only while this is collected. */
    val temps: StateFlow<MotorTemps> = source.temps
}

/** The «Моторы» card's state: temperatures from the one source, rpm by [applyMotorsCard]. */
@Composable
fun motorsCardState(state: TechPanelUiState, vm: MotorTempsViewModel = hiltViewModel()): TechPanelUiState {
    val leopard5 by vm.leopard5.collectAsStateWithLifecycle()
    val temps by vm.temps.collectAsStateWithLifecycle()
    return applyMotorsCard(state, temps, leopard5)
}
