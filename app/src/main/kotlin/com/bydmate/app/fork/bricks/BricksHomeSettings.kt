package com.bydmate.app.fork.bricks

import com.bydmate.bricks.EnergyShow
import com.bydmate.bricks.StatusPill
import com.bydmate.bricks.StatusPills
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bydmate.app.data.vehicle.DriveMode

/**
 * fork (bricks): the «Конструктор» home's own options, in the layout's prefs file (so they go to the
 * backup with it). Page dots are off by default: they take a strip above the tab bar (owner, 2026-12-01).
 * The status line shows the date, the everyday drive mode and the off-road mode, each on its own switch.
 */
object BricksHomeSettings {
    private const val KEY_DOTS = "page_dots"
    private const val KEY_DATE = "status_date"
    private const val KEY_DRIVE = "status_drive_mode"
    private const val KEY_TERRAIN = "status_terrain"
    private const val KEY_COLOR = "color_values"
    private const val KEY_PILLS = "status_pills"
    private const val KEY_ENERGY = "status_energy_show"

    var pageDots: Boolean by mutableStateOf(false)
        private set
    var statusDate: Boolean by mutableStateOf(true)
        private set
    var statusDriveMode: Boolean by mutableStateOf(true)
        private set
    var statusTerrain: Boolean by mutableStateOf(true)
        private set

    var colorful: Boolean by mutableStateOf(true)
        private set

    /** The pills in the middle of the status line, in the order they were switched on (at most two). */
    var statusPills: List<StatusPill> by mutableStateOf(emptyList())
        private set
    var energyShow: EnergyShow by mutableStateOf(EnergyShow.LEVEL)
        private set

    fun init(context: Context) {
        runCatching {
            val p = prefs(context)
            pageDots = p.getBoolean(KEY_DOTS, false)
            statusDate = p.getBoolean(KEY_DATE, true)
            statusDriveMode = p.getBoolean(KEY_DRIVE, true)
            statusTerrain = p.getBoolean(KEY_TERRAIN, true)
            colorful = p.getBoolean(KEY_COLOR, true)
            statusPills = StatusPills.decode(p.getString(KEY_PILLS, null))
            energyShow = StatusPills.energyShow(p.getString(KEY_ENERGY, null))
        }
    }

    fun selectPageDots(context: Context, on: Boolean) {
        pageDots = on
        put(context, KEY_DOTS, on)
    }

    fun selectStatusDate(context: Context, on: Boolean) {
        statusDate = on
        put(context, KEY_DATE, on)
    }

    fun selectStatusDriveMode(context: Context, on: Boolean) {
        statusDriveMode = on
        put(context, KEY_DRIVE, on)
    }

    fun selectStatusTerrain(context: Context, on: Boolean) {
        statusTerrain = on
        put(context, KEY_TERRAIN, on)
    }

    fun selectColorful(context: Context, on: Boolean) {
        colorful = on
        put(context, KEY_COLOR, on)
    }

    /** [pill] off when on, on when there is room for it (see [StatusPills.toggle]). */
    fun toggleStatusPill(context: Context, pill: StatusPill) {
        statusPills = StatusPills.toggle(statusPills, pill)
        prefs(context).edit().putString(KEY_PILLS, StatusPills.encode(statusPills)).apply()
    }

    fun selectEnergyShow(context: Context, show: EnergyShow) {
        energyShow = show
        prefs(context).edit().putString(KEY_ENERGY, show.id).apply()
    }

    private fun put(context: Context, key: String, on: Boolean) {
        prefs(context).edit().putBoolean(key, on).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(BrickLayoutStore.PREFS_NAME, Context.MODE_PRIVATE)
}

/** What the status line shows of the car's mode: an everyday one (ECO / NORMAL / SPORT) or an off-road one. */
data class StatusModes(val everyday: DriveMode?, val terrain: DriveMode?)

/** The car runs one mode at a time: a terrain mode fills the off-road place, any other the everyday one. */
fun statusModes(mode: DriveMode?, showEveryday: Boolean, showTerrain: Boolean): StatusModes = StatusModes(
    everyday = mode?.takeIf { showEveryday && !it.terrain },
    terrain = mode?.takeIf { showTerrain && it.terrain },
)
