package com.bydmate.app.ui.home.graphite

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/*
 * The Graphite home's own look, chosen in Settings › Приложение › «Главный экран» › Graphite:
 * the colour scheme, the card material, the relief and the 2.5D edges. The rest of the app keeps
 * the skin from «Цвета приложения».
 */

/** A colour scheme of the Graphite home; [id] is stored, [title] shown as is. */
enum class GrScheme(val id: String, val title: String, val palette: GrPalette) {
    SOFT("soft", "Soft", GrSoft),
    DARK("dark", "Dark", GrDark),
    EDGE("edge", "Edge", GrEdge),
    MOCHA("mocha", "Mocha", GrMocha),
    HUB("hub", "Hub", GrHub),
    ONE("one", "One", GrOne),
    CODE("code", "Code", GrCode),
    DILINK("dilink", "DiLink", GrDiLink),
    ;

    companion object {
        fun fromId(id: String?): GrScheme = entries.firstOrNull { it.id == id } ?: DARK
    }
}

/** The surface of every card: a texture over the fill (glass, frosted glass, piano black: a glare over the content). [id] is stored. */
enum class GrMaterial(val id: String) {
    NONE("none"),
    GLASS("glass"),
    FROSTED_GLASS("frosted_glass"),
    PIANO_BLACK("piano_black"),
    METAL("metal"),
    TITANIUM("titanium"),
    SAND_FINE("sand_fine"),
    CONCRETE("concrete"),
    HONEYCOMB("honeycomb"),
    DARK_WOOD("dark_wood"),
    ;

    /** The name shown in Settings, in [lang]. */
    fun title(lang: GrLang): String = lang.words.materials[ordinal]

    /** The Russian name. */
    val title: String get() = title(GrLang.RU)

    companion object {
        /** The removed coarse sand reads as fine sand. */
        fun fromId(id: String?): GrMaterial =
            if (id == "sand_coarse") SAND_FINE else entries.firstOrNull { it.id == id } ?: NONE
    }
}

/** How the cards are shaped by light. [id] is stored. */
enum class GrRelief(val id: String) {
    FLAT("flat"),
    CONVEX("convex"),
    CONCAVE("concave"),
    ;

    /** The name shown in Settings, in [lang]. */
    fun title(lang: GrLang): String = lang.words.reliefs[ordinal]

    /** The Russian name. */
    val title: String get() = title(GrLang.RU)

    companion object {
        fun fromId(id: String?): GrRelief = entries.firstOrNull { it.id == id } ?: FLAT
    }
}

/**
 * The type of the app and the Graphite homes: [SKIN] — the colour scheme's own (the default; for the Graphite schemes
 * that is Inter), Inter everywhere, or DiLink — Roboto text with Rajdhani numerals. [id] is stored; [SKIN]'s title is a
 * translated string (Settings), the other two are names.
 */
enum class GrFont(val id: String, val title: String) {
    SKIN("skin", ""),
    INTER("inter", "Inter"),
    DILINK("dilink", "DiLink"),
    ;

    companion object {
        /** Nothing chosen yet: the scheme's own type (owner 2026-12-09: the look works with any scheme). */
        fun fromId(id: String?): GrFont = entries.firstOrNull { it.id == id } ?: SKIN
    }
}

/** Material, relief and 2.5D edges of the cards; the default is the plain look. */
data class GrLook(
    val material: GrMaterial = GrMaterial.NONE,
    val relief: GrRelief = GrRelief.FLAT,
    val edges25d: Boolean = false,
) {
    /** No material, flat, no 2.5D edges: a scheme keeps its own cards. */
    val plain: Boolean get() = material == GrMaterial.NONE && relief == GrRelief.FLAT && !edges25d
}

/** The card look of the Graphite home; GraphiteHome provides it. */
val LocalGrLook = staticCompositionLocalOf { GrLook() }

/**
 * The Graphite home's own places: the player's side and the weather card. The look («Оформление»: type, material,
 * relief, 2.5D edges) is the app's (ui/skin/AppLook.kt), the colours the app's scheme (SkinState). Snapshot state.
 * Stored in `bydmate_home` next to the home style.
 */
object GraphiteLookState {
    private const val PREFS = "bydmate_home"
    private const val KEY_MEDIA_LEFT = "graphite_media_left"
    private const val KEY_WEATHER = "weather_card"

    /** The player takes the top-left place and the range card the top-right one. */
    var mediaLeft: Boolean by mutableStateOf(false)
        private set

    /** The weather card takes the photo carousel's place (off by default: no fetch, nothing drawn). */
    var weatherCard: Boolean by mutableStateOf(false)
        private set

    /** Loads the saved places. */
    fun init(context: Context) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            mediaLeft = prefs.getBoolean(KEY_MEDIA_LEFT, false)
            weatherCard = prefs.getBoolean(KEY_WEATHER, false)
        }
    }

    fun selectMediaLeft(context: Context, on: Boolean) {
        mediaLeft = on
        prefs(context).edit().putBoolean(KEY_MEDIA_LEFT, on).apply()
    }

    fun selectWeatherCard(context: Context, on: Boolean) {
        weatherCard = on
        prefs(context).edit().putBoolean(KEY_WEATHER, on).apply()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
