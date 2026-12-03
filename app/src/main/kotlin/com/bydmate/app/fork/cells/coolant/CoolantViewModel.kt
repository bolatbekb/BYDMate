package com.bydmate.app.fork.cells.coolant

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

// fork: the poll lives in the shared CoolantTemps singleton; the view model only delegates
@HiltViewModel
class CoolantViewModel @Inject constructor(
    temps: CoolantTemps,
) : ViewModel() {
    val visible: StateFlow<Boolean> = temps.visible

    /** Polls only while collected and visible; a failed read is null (a dash), never a crash. */
    val tempC: StateFlow<Int?> = temps.tempC
}
