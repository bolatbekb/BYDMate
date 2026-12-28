package com.bydmate.app.fork.mycar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.data.nativestack.VehicleKindMonitor
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.fork.ledger.data.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * «Мой автомобиль» state. The drive type is read-only (auto-detected, [VehicleKindMonitor]); battery size and tank
 * write the same keys the other screens use. The car model is no longer chosen here — the extra telemetry
 * (coolant, motor/inverter temps, cells) is auto-detected by fork/fidprobe. fork-local.
 */
@HiltViewModel
class MyCarViewModel @Inject constructor(
    private val myCar: MyCarSettings,
    private val settings: SettingsRepository,
    private val ledger: LedgerRepository,
    vehicleKind: VehicleKindMonitor,
) : ViewModel() {

    val carName: StateFlow<String> = myCar.carName
    val driveKind: StateFlow<VehicleKind> = vehicleKind.kind

    private val batteryState = MutableStateFlow("")
    val batteryCapacity: StateFlow<String> = batteryState.asStateFlow()

    private val tankState = MutableStateFlow("")
    val tankCapacity: StateFlow<String> = tankState.asStateFlow()

    private val reserveState = MutableStateFlow("")
    val batteryReserve: StateFlow<String> = reserveState.asStateFlow()

    /** When the tank field here was last typed in: the echo of a keystroke must not overwrite the next one. */
    @Volatile private var tankTypedAt = Long.MIN_VALUE / 2

    init {
        // the tank volume is one field: also typed in the author's settings and the ledger
        viewModelScope.launch {
            ledger.observeTankCapacityL().collect { liters ->
                if (android.os.SystemClock.elapsedRealtime() - tankTypedAt >= TYPING_MS) {
                    tankState.value = liters?.let(::trimNumber) ?: ""
                }
            }
        }
        viewModelScope.launch {
            batteryState.value =
                settings.getString(SettingsRepository.KEY_BATTERY_CAPACITY, SettingsRepository.DEFAULT_BATTERY_CAPACITY)
            reserveState.value =
                settings.getString(SettingsRepository.KEY_BATTERY_RESERVE_PCT, SettingsRepository.DEFAULT_BATTERY_RESERVE_PCT)
        }
    }

    fun setCarName(name: String) = myCar.setCarName(name)

    fun setBatteryCapacity(value: String) {
        batteryState.value = value
        viewModelScope.launch { settings.setString(SettingsRepository.KEY_BATTERY_CAPACITY, value) }
    }

    fun setBatteryReserve(value: String) {
        reserveState.value = value
        viewModelScope.launch { settings.setString(SettingsRepository.KEY_BATTERY_RESERVE_PCT, value) }
    }

    fun setTankCapacity(value: String) {
        tankTypedAt = android.os.SystemClock.elapsedRealtime()
        tankState.value = value
        viewModelScope.launch { ledger.setTankCapacityL(value.replace(',', '.').toDoubleOrNull()) }
    }
}

private const val TYPING_MS = 2_000L

/** A whole number without a trailing ".0", else the plain decimal. */
private fun trimNumber(v: Double): String = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
