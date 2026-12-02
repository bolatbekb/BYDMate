package com.bydmate.app.fork.tank.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bydmate.app.fork.tank.TankCurveSource
import com.bydmate.bricks.TankCurve
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** «Кривая бака» in «Мой автомобиль»: the app's one curve and «Сбросить». fork-local. */
@HiltViewModel
class TankCurveViewModel @Inject constructor(private val source: TankCurveSource) : ViewModel() {
    val curve: StateFlow<TankCurve?> = source.curve

    /** The curve starts over from now; the ledger DB write runs off Main. */
    fun reset() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                source.reset()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                Log.w("TankCurveViewModel", "tank curve reset failed: ${e.message}", e)
            }
        }
    }
}
