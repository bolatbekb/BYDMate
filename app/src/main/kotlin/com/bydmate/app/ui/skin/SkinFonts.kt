package com.bydmate.app.ui.skin

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.bydmate.app.R
import com.bydmate.app.ui.graphite.GrRajdhani

private val Weights = intArrayOf(300, 400, 500, 600, 700)

/** A variable font at the weights the app uses, the way the Graphite home loads Inter. */
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int): FontFamily = FontFamily(
    Weights.map { w ->
        Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

/**
 * [res] with every weight drawn [step] heavier: a Light text comes out Regular, a Medium one SemiBold. One place for
 * the light schemes, where thin dark type on a white card looked faint (2026-12-12), instead of a weight per screen.
 */
@OptIn(ExperimentalTextApi::class)
private fun heavier(res: Int, step: Int): FontFamily = FontFamily(
    Weights.map { w ->
        val drawn = (w + step).coerceAtMost(MAX_WEIGHT)
        Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(drawn)))
    },
)

private const val MAX_WEIGHT = 900
internal const val LIGHT_WEIGHT_STEP = 100

private val Inter: FontFamily by lazy { variable(R.font.gr_inter) }
private val InterHeavier: FontFamily by lazy { heavier(R.font.gr_inter, LIGHT_WEIGHT_STEP) }
private val Exo2: FontFamily by lazy { variable(R.font.skin_exo2) }
private val Manrope: FontFamily by lazy { variable(R.font.skin_manrope) }
private val RobotoCondensed: FontFamily by lazy { variable(R.font.skin_roboto_condensed) }

/** The family of a skin font; SYSTEM gives null, which leaves the author's typography untouched. */
fun SkinFont.family(): FontFamily? = when (this) {
    SkinFont.SYSTEM -> null
    SkinFont.INTER -> Inter
    SkinFont.INTER_HEAVIER -> InterHeavier
    SkinFont.EXO2 -> Exo2
    SkinFont.MANROPE -> Manrope
    SkinFont.ROBOTO_CONDENSED -> RobotoCondensed
    SkinFont.RAJDHANI -> GrRajdhani
}

/** [base] with [family] on all 15 styles, sizes untouched; a null family returns [base] itself. */
fun skinTypography(base: Typography, family: FontFamily?): Typography {
    if (family == null) return base
    return base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = family),
        displayMedium = base.displayMedium.copy(fontFamily = family),
        displaySmall = base.displaySmall.copy(fontFamily = family),
        headlineLarge = base.headlineLarge.copy(fontFamily = family),
        headlineMedium = base.headlineMedium.copy(fontFamily = family),
        headlineSmall = base.headlineSmall.copy(fontFamily = family),
        titleLarge = base.titleLarge.copy(fontFamily = family),
        titleMedium = base.titleMedium.copy(fontFamily = family),
        titleSmall = base.titleSmall.copy(fontFamily = family),
        bodyLarge = base.bodyLarge.copy(fontFamily = family),
        bodyMedium = base.bodyMedium.copy(fontFamily = family),
        bodySmall = base.bodySmall.copy(fontFamily = family),
        labelLarge = base.labelLarge.copy(fontFamily = family),
        labelMedium = base.labelMedium.copy(fontFamily = family),
        labelSmall = base.labelSmall.copy(fontFamily = family),
    )
}
