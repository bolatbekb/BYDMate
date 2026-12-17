package com.bydmate.app.ui.graphite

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
 * that is Inter), or a selected app-wide font. [id] is stored; [SKIN]'s title is a
 * translated string (Settings), the other two are names.
 */
enum class GrFont(val id: String, val title: String) {
    SKIN("skin", ""),
    INTER("inter", "Inter"),
    DILINK("dilink", "DiLink"),
    EXO2("exo2", "Exo 2"),
    MANROPE("manrope", "Manrope"),
    CONDENSED("condensed", "Roboto Condensed"),
    RAJDHANI("rajdhani", "Rajdhani"),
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

/** The card look in effect (AppLook); the «Graphite» brick and every Graphite card read it. */
val LocalGrLook = staticCompositionLocalOf { GrLook() }
