package com.bydmate.app.fork.alerts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.fork.alerts.center.AlertCenter
import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.ui.tech.TyrePressureUnit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The active alerts shown in Settings › «Предупреждения». [active] is the center's filtered, sorted
 * alerts; collecting it is what turns the sources on (the center is cold until watched). [pressureUnit]
 * is the app's bar/psi setting, so a tyre-pressure alert reads in the same unit as the rest of the app
 * (not raw kPa). fork-local.
 */
@HiltViewModel
class AlertsViewModel @Inject constructor(
    center: AlertCenter,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    val active: StateFlow<List<Alert>> = center.active

    val pressureUnit: StateFlow<TyrePressureUnit.Unit> =
        settingsRepository.observeString(SettingsRepository.KEY_PRESSURE_UNIT)
            .map { TyrePressureUnit.fromSetting(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, TyrePressureUnit.Unit.BAR)
}
