package com.bydmate.app.fork.cells.motors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.ui.tech.TechPanelUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** The composables' handle on [MotorTempsSource]; it adds nothing to the values. */
@HiltViewModel
class MotorTempsViewModel @Inject constructor(
    choice: MotorFrameChoice,
    source: MotorTempsSource,
) : ViewModel() {
    /** Whether the 0x4DA frame is in use (a Leopard whose author values fail); the card then shows rpm as magnitudes. */
    val dm40Resolved: StateFlow<Boolean> = choice.dm40

    /** Motor and inverter °C of the chosen car; the source polls only while this is collected. */
    val temps: StateFlow<MotorTemps> = source.temps
}

/** The «Моторы» card's state: temperatures from the one source, rpm by [applyMotorsCard]. */
@Composable
fun motorsCardState(state: TechPanelUiState, vm: MotorTempsViewModel = hiltViewModel()): TechPanelUiState {
    val dm40Resolved by vm.dm40Resolved.collectAsStateWithLifecycle()
    val temps by vm.temps.collectAsStateWithLifecycle()
    return applyMotorsCard(state, temps, dm40Resolved)
}
