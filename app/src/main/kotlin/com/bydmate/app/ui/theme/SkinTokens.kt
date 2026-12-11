package com.bydmate.app.ui.theme

import androidx.compose.ui.graphics.Color

// fork-local. The author's former top-level colour names (up to 4.7.1 they lived in Color.kt; since 5.0.0 the author's
// screens read BydTheme.colors). The fork's own code keeps these names: each reads the palette in effect
// ([SkinState.palette]), so it follows a scheme switch and Classic's day/night, also outside composition (DrawScope).

// Background gradient anchors
val NavyDark: Color get() = SkinState.palette.navyDark
val NavyDeep: Color get() = SkinState.palette.navyDeep
val NavyMid: Color get() = SkinState.palette.navyMid

// Surface / Cards
val CardSurface: Color get() = SkinState.palette.cardSurface
val CardSurfaceElevated: Color get() = SkinState.palette.cardSurfaceElevated
val CardBorder: Color get() = SkinState.palette.cardBorder

// Accent colors
val AccentGreen: Color get() = SkinState.palette.accentGreen
val AccentBlue: Color get() = SkinState.palette.accentBlue
val AccentOrange: Color get() = SkinState.palette.accentOrange
val AccentTeal: Color get() = SkinState.palette.accentTeal

// Text
val TextPrimary: Color get() = SkinState.palette.textPrimary
val TextSecondary: Color get() = SkinState.palette.textSecondary
val TextMuted: Color get() = SkinState.palette.textMuted

// SOC traffic light
val SocGreen: Color get() = SkinState.palette.accentGreen // the SOC gauge follows the scheme accent (owner)
val SocYellow: Color get() = SkinState.palette.socYellow
val SocRed: Color get() = SkinState.palette.socRed

// Consumption rating
val ConsumptionGood: Color get() = SkinState.palette.socGreen
val ConsumptionMid: Color get() = SkinState.palette.socYellow
val ConsumptionBad: Color get() = SkinState.palette.socRed

// Charts
val ChartGrid: Color get() = SkinState.palette.chartGrid

// Navigation
val NavBarBackground: Color get() = SkinState.palette.navBarBackground
val NavIndicator: Color get() = SkinState.palette.navIndicator
