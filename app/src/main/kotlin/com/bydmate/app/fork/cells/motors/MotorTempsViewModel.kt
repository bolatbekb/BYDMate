package com.bydmate.app.fork.cells.motors

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.bydmate.app.fork.cells.data.CarProfile
import com.bydmate.app.fork.cells.data.CellsSettings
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
    settings: CellsSettings,
    source: MotorTempsSource,
) : ViewModel() {
    /** The Leopard 5 profile: its card shows rpm as magnitudes ([applyMotorsCard]). */
    val leopard5: StateFlow<Boolean> = settings.config
        .map { it.profile == CarProfile.LEOPARD5_318 }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.config.value.profile == CarProfile.LEOPARD5_318)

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
