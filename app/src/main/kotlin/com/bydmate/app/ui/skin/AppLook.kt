package com.bydmate.app.ui.skin

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bydmate.app.ui.graphite.GrFont
import com.bydmate.app.ui.graphite.GrLook
import com.bydmate.app.ui.graphite.GrMaterial
import com.bydmate.app.ui.graphite.GrRelief

/**
 * fork: «Оформление» (Settings › Внешний вид) — the type and the cards' material, relief and 2.5D edges for the whole
 * app, whatever the colour scheme (owner 2026-12-09). A non-Graphite scheme draws the look as a layer over its own card
 * (SkinCard, [surfaceLook]); a Graphite scheme draws it in its Graphite card. Snapshot state: everything redraws live.
 * Stored in `bydmate_home` under the keys the Graphite home's look used, so a choice made there stays.
 */
object AppLook {
    private const val PREFS = "bydmate_home"
    private const val KEY_MATERIAL = "graphite_material"
    private const val KEY_RELIEF = "graphite_relief"
    private const val KEY_EDGES = "graphite_edges25d"
    private const val KEY_FONT = "graphite_font"
    private const val KEY_ART = "brick_art"

    var material: GrMaterial by mutableStateOf(GrMaterial.NONE)
        private set
    var relief: GrRelief by mutableStateOf(GrRelief.FLAT)
        private set
    var edges25d: Boolean by mutableStateOf(false)
        private set

    /** The type: [GrFont.SKIN] — the scheme's own (the default). */
    var font: GrFont by mutableStateOf(GrFont.SKIN)
        private set

    /** The tiles' set of icons, rings, bars and dials (BrickArts): its id; null — the standard set. */
    var art: String? by mutableStateOf(null)
        private set

    val look: GrLook get() = GrLook(material, relief, edges25d)

    /** Loads the saved look; call once at startup, before any UI. */
    fun init(context: Context) {
        runCatching {
            val prefs = prefs(context)
            material = GrMaterial.fromId(prefs.getString(KEY_MATERIAL, null))
            relief = GrRelief.fromId(prefs.getString(KEY_RELIEF, null))
            edges25d = prefs.getBoolean(KEY_EDGES, false)
            font = GrFont.fromId(prefs.getString(KEY_FONT, null))
            art = prefs.getString(KEY_ART, null)
        }
    }

    /** The plain look in the scheme's own type (the once-only move: SkinState.schemeMove). */
    fun reset(context: Context) {
        material = GrMaterial.NONE
        relief = GrRelief.FLAT
        edges25d = false
        font = GrFont.SKIN
        prefs(context).edit().putString(KEY_MATERIAL, material.id).putString(KEY_RELIEF, relief.id)
            .putBoolean(KEY_EDGES, false).putString(KEY_FONT, font.id).apply()
    }

    fun selectMaterial(context: Context, value: GrMaterial) {
        material = value
        prefs(context).edit().putString(KEY_MATERIAL, value.id).apply()
    }

    fun selectRelief(context: Context, value: GrRelief) {
        relief = value
        prefs(context).edit().putString(KEY_RELIEF, value.id).apply()
    }

    fun selectEdges25d(context: Context, on: Boolean) {
        edges25d = on
        prefs(context).edit().putBoolean(KEY_EDGES, on).apply()
    }

    fun selectFont(context: Context, value: GrFont) {
        font = value
        prefs(context).edit().putString(KEY_FONT, value.id).apply()
    }

    fun selectArt(context: Context, id: String) {
        art = id
        prefs(context).edit().putString(KEY_ART, id).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
