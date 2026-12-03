package com.bydmate.app.fork.alerts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.fork.alerts.center.AlertCenter
import com.bydmate.app.fork.alerts.source.Readiness
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import com.bydmate.app.fork.alerts.center.AlertSettings
import com.bydmate.app.fork.alerts.center.AlertsConfig
import com.bydmate.app.fork.alerts.model.AlertSourceId
import com.bydmate.app.fork.alerts.model.Severity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Backs the «Предупреждения» settings section: the per-source choices and the storage threshold. */
@HiltViewModel
class AlertsSettingsViewModel @Inject constructor(
    private val settings: AlertSettings,
    center: AlertCenter, // fork: source readiness
) : ViewModel() {
    /** Per-source readiness for the captions under each toggle. */ // fork: source readiness
    val readiness: StateFlow<Map<AlertSourceId, Readiness>> =
        center.readiness.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val config: StateFlow<AlertsConfig> = settings.config

    fun setEnabled(id: AlertSourceId, on: Boolean) = settings.setEnabled(id, on)
    fun setMinSeverity(id: AlertSourceId, severity: Severity) = settings.setMinSeverity(id, severity)
    fun setStorageWarnPercent(percent: Int) = settings.setStorageWarnPercent(percent)
    fun setBackground(on: Boolean) = settings.setBackground(on)
    fun setPopupLevel(level: Severity) = settings.setPopupLevel(level)
}
