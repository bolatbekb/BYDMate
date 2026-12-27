package com.bydmate.app.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.bydmate.app.data.local.LocalePreferences
import androidx.compose.runtime.SideEffect // fork: the fork palette follows day/night
import com.bydmate.app.ui.skin.LocalUserFontScale // fork: the user's own text scale
import com.bydmate.app.ui.skin.family // fork: skin font family
import com.bydmate.app.ui.skin.skinShapes // fork: skin corner shapes
import com.bydmate.app.ui.skin.skinTypography // fork: skin typography

val LocalBydColors = compositionLocalOf { DarkBydColors }

object BydTheme {
    val colors: BydColors
        @Composable
        @ReadOnlyComposable
        get() = LocalBydColors.current

    val polish: BydPolishColors
        @Composable
        @ReadOnlyComposable
        get() = com.bydmate.app.ui.skin.skinPolishColors(LocalBydColors.current) // fork: the fork's schemes keep their own look
            ?: bydPolishColors(LocalBydColors.current.isLight)
}

private fun BydColors.toDarkColorScheme(): ColorScheme = darkColorScheme(
    background = navyDark,
    surface = cardSurface,
    surfaceVariant = cardSurfaceElevated,
    primary = accentGreen,
    secondary = accentBlue,
    tertiary = accentTeal,
    error = socRed,
    onBackground = textPrimary,
    onSurface = textPrimary,
    onSurfaceVariant = textSecondary,
    onPrimary = onAccent,
    onSecondary = onAccent,
    onTertiary = onAccent,
    onError = onDanger,
    outline = cardBorder,
    outlineVariant = divider,
    surfaceTint = Color.Transparent,
)

private fun BydColors.toLightColorScheme(): ColorScheme = lightColorScheme(
    background = navyDark,
    surface = cardSurface,
    surfaceVariant = cardSurfaceElevated,
    primary = accentGreen,
    secondary = accentBlue,
    tertiary = accentTeal,
    error = socRed,
    onBackground = textPrimary,
    onSurface = textPrimary,
    onSurfaceVariant = textSecondary,
    onPrimary = onAccent,
    onSecondary = onAccent,
    onTertiary = onAccent,
    onError = onDanger,
    outline = cardBorder,
    outlineVariant = divider,
    surfaceTint = Color.Transparent,
)

private val DarkColorScheme = DarkBydColors.toDarkColorScheme()
private val LightColorScheme = LightBydColors.toLightColorScheme()

/** Multiplies only the sp scale; dp sizes stay put. Returns [base] itself for 1f. */
internal fun scaledDensity(base: Density, fontScale: Float): Density =
    if (fontScale == 1f) base else Density(base.density, base.fontScale * fontScale)

/** In-app text size multiplier, so nested windows (dialogs, popups) can re-apply it. */
val LocalAppFontScale = compositionLocalOf { 1f }

/**
 * Applies the in-app text size setting on top of the system font scale.
 * Always the same group (no branch on 1f): switching the setting must not remount the subtree.
 */
@Composable
fun WithAppFontScale(fontScale: Float, content: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalDensity provides scaledDensity(LocalDensity.current, fontScale),
        content = content
    )
}

/**
 * Dialog and popup windows re-provide LocalDensity from their own window, dropping the
 * theme-level override; wrap their content in this to re-apply the setting.
 */
@Composable
fun ScaledDialogContent(content: @Composable () -> Unit) =
    WithAppFontScale(LocalAppFontScale.current, content)

@Composable
fun BYDMateTheme(
    darkTheme: Boolean = true,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val skin = SkinState.schemeFor(darkTheme).live() // fork: the scheme for this theme (night: «Цвета приложения», day: the light choice)
    val bydColors = remember(skin, darkTheme) { skinBydColors(skin, darkTheme) } // fork: the scheme's colours (SkinBydColors.kt)
    val colorScheme = remember(bydColors) { // fork: Material follows the scheme as well
        when (bydColors) { DarkBydColors -> DarkColorScheme; LightBydColors -> LightColorScheme; else -> if (bydColors.isLight) bydColors.toLightColorScheme() else bydColors.toDarkColorScheme() } // fork
    } // fork
    SideEffect { SkinState.dark = darkTheme } // fork: the fork's own screens follow Classic's day/night too
    val kit = skin.kit // fork: the skin's kit (type, corners)
    val scale = fontScale * kit.fonts.sizeFactor // fork: user scale x the skin's size factor
    val typography = remember(kit) { skinTypography(BYDMateTypography, kit.fonts.text.family()) } // fork: built once per kit
    val shapes = remember(kit) { skinShapes(kit.corners) } // fork: built once per kit
    CompositionLocalProvider(
        LocalBydColors provides bydColors,
        LocalUserFontScale provides fontScale, // fork: keep the user's scale apart for neutral homes
        LocalAppFontScale provides scale, // fork: the combined value, so dialogs follow
    ) {
        WithAppFontScale(scale) { // fork: combined scale instead of fontScale
            MaterialTheme(
                colorScheme = colorScheme,
                typography = typography, // fork: skin font
                shapes = shapes, // fork: skin corners
                content = content,
            )
        }
    }
}

/**
 * Theme wrapper for standalone system ComposeView overlays (floating widget, voice pill/dialog,
 * notification banner, split pill/picker, automation confirm overlay). Observes live theme changes
 * from [ThemeModeController.isDark] and optionally tracks the in-app font scale preference.
 */
@Composable
fun BYDMateOverlayTheme(
    context: Context,
    applyFontScale: Boolean = true,
    content: @Composable () -> Unit,
) {
    val isDark by ThemeModeController.isDark.collectAsState()
    val effectiveScale = if (applyFontScale) {
        val appCtx = context.applicationContext ?: context
        val prefs = remember(appCtx) {
            appCtx.getSharedPreferences(LocalePreferences.FILE, Context.MODE_PRIVATE)
        }
        var fontScale by remember(prefs) { mutableFloatStateOf(LocalePreferences.readFontScale(prefs)) }
        DisposableEffect(prefs) {
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
                if (key == LocalePreferences.KEY_FONT_SCALE || key == null) {
                    fontScale = LocalePreferences.readFontScale(p)
                }
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        fontScale
    } else {
        1f
    }

    BYDMateTheme(darkTheme = isDark, fontScale = effectiveScale, content = content)
}
