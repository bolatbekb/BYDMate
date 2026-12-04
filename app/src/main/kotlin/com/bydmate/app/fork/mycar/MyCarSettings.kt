package com.bydmate.app.fork.mycar

import android.content.SharedPreferences
import com.bydmate.app.fork.range.RangeVariant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * «Мой автомобиль» own settings in a small prefs file: the user's car name and the one-shot flag that
 * records the model was autofilled from the head unit once (so a later manual «Не выбрано» sticks), and the
 * range forecast variant shown on the home.
 * The model itself, battery size and tank live in their existing stores — this holds only what is new.
 * fork-local.
 */
class MyCarSettings(private val prefs: SharedPreferences) {

    private val nameState = MutableStateFlow(prefs.getString(KEY_NAME, "").orEmpty())
    val carName: StateFlow<String> = nameState.asStateFlow()

    fun setCarName(name: String) {
        prefs.edit().putString(KEY_NAME, name).apply()
        nameState.value = name
    }

    private val variantState = MutableStateFlow(RangeVariant.parse(prefs.getString(KEY_RANGE_VARIANT, null)))

    /** Which fuel consumption the home forecasts use (Variant A by default). */
    val rangeVariant: StateFlow<RangeVariant> = variantState.asStateFlow()

    fun setRangeVariant(v: RangeVariant) {
        prefs.edit().putString(KEY_RANGE_VARIANT, v.name).apply()
        variantState.value = v
    }

    val modelAutofilled: Boolean get() = prefs.getBoolean(KEY_MODEL_AUTOFILLED, false)

    fun markModelAutofilled() = prefs.edit().putBoolean(KEY_MODEL_AUTOFILLED, true).apply()

    companion object {
        const val PREFS_NAME = "bydmate_fork_my_car"
        private const val KEY_NAME = "car_name"
        private const val KEY_MODEL_AUTOFILLED = "model_autofilled"
        private const val KEY_RANGE_VARIANT = "range_variant"
    }
}
