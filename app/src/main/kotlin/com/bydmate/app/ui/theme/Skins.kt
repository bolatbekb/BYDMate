package com.bydmate.app.ui.theme

import com.bydmate.app.ui.skin.AppLook
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.bydmate.app.ui.graphite.GrFont
import com.bydmate.app.ui.graphite.GrPalette
import com.bydmate.app.ui.graphite.GrScheme
import com.bydmate.app.ui.skin.BackgroundStyle
import com.bydmate.app.ui.skin.CardStyle
import com.bydmate.app.ui.skin.CheckStyle
import com.bydmate.app.ui.skin.CornerStyle
import com.bydmate.app.ui.skin.SkinControls
import com.bydmate.app.ui.skin.SkinCorners
import com.bydmate.app.ui.skin.SkinFont
import com.bydmate.app.ui.skin.SkinFonts
import com.bydmate.app.ui.skin.SkinKit
import com.bydmate.app.ui.skin.LEGACY_GRAPHITE_SKIN_ID
import com.bydmate.app.ui.skin.LIGHT_SKINS
import com.bydmate.app.ui.skin.NavStyle
import com.bydmate.app.ui.skin.SliderStyle
import com.bydmate.app.ui.skin.SwitchStyle
import com.bydmate.app.ui.skin.graphiteFonts
import com.bydmate.app.ui.skin.graphiteSkin
import com.bydmate.app.ui.skin.graphiteSkinId
import com.bydmate.app.ui.skin.skinToGrPalette

/**
 * Every color token the app reads through Color.kt. A skin swaps the whole set at once;
 * screens keep using the old names (AccentGreen, CardSurface, ...) and recompose on change.
 *
 * fork-local: the author's screens are untouched, only Color.kt delegates here.
 */
data class SkinPalette(
    // Background gradient anchors
    val navyDark: Color,
    val navyDeep: Color,
    val navyMid: Color,
    // Surface / cards
    val cardSurface: Color,
    val cardSurfaceElevated: Color,
    val cardBorder: Color,
    // Accents: [accentGreen] is the app's primary accent, not "green" as such
    val accentGreen: Color,
    val accentBlue: Color,
    val accentOrange: Color,
    val accentTeal: Color,
    // Text
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    // Charts / navigation
    val chartGrid: Color,
    val navBarBackground: Color,
    val navIndicator: Color = lerp(navBarBackground, accentGreen, 0.22f),
    // Traffic-light semantics: the same meaning in every skin
    val socGreen: Color = Color(0xFF4ADE80),
    val socYellow: Color = Color(0xFFFBBF24),
    val socRed: Color = Color(0xFFEF4444),
)

/**
 * A selectable skin: stable [id] for storage, [title] shown as is (proper names, not translated). [gr] — a Graphite
 * scheme's own palette (Soft, Dark, …); any other skin derives one from its colours ([grPalette]).
 */
data class Skin(
    val id: String,
    val title: String,
    val palette: SkinPalette,
    val kit: SkinKit = SkinKit(),
    val gr: GrPalette? = null,
) {
    /**
     * One of the Graphite schemes (owner 2026-12-09: app colour schemes like any other), known by its id
     * (`graphite_<scheme>`; Graphite Pro is `graphite`). Set once: a field read. A light scheme has its own [gr] too.
     */
    val isGraphite: Boolean = id.startsWith(GRAPHITE_SCHEME_ID_PREFIX)

    /** The palette of the Graphite homes, the «Graphite» brick and Graphite cards in this skin's colours. */
    val grPalette: GrPalette by lazy { gr ?: skinToGrPalette(palette) }
}

object Skins {
    /** The author's original look. */
    val CLASSIC = Skin(
        "classic", "Classic",
        SkinPalette(
            navyDark = Color(0xFF0A1628),
            navyDeep = Color(0xFF0D1B2A),
            navyMid = Color(0xFF1B2838),
            cardSurface = Color(0xFF162032),
            cardSurfaceElevated = Color(0xFF1D2940),
            cardBorder = Color(0xFF2A3A52),
            accentGreen = Color(0xFF4ADE80),
            accentBlue = Color(0xFF60A5FA),
            accentOrange = Color(0xFFFB923C),
            accentTeal = Color(0xFF2DD4BF),
            textPrimary = Color(0xFFE2E8F0),
            textSecondary = Color(0xFF94A3B8),
            textMuted = Color(0xFF64748B),
            chartGrid = Color(0xFF1E3048),
            navBarBackground = Color(0xFF0F1923),
            navIndicator = Color(0xFF1B3A4B),
        )
    )

    /**
     * The Graphite schemes as app colour schemes (owner 2026-12-09): Soft, Dark, Edge, Mocha, Hub, One, Code, DiLink,
     * each with the Graphite kit (card, switch, bottom menu, background); its type follows «Оформление» ([live]).
     */
    val GRAPHITE_SCHEMES: List<Skin> = GrScheme.entries.map { graphiteSkin(it, GrFont.SKIN) }

    /** 1 · Cockpit: near-black instrument panel, cyan accent. */
    val COCKPIT = Skin(
        "cockpit", "Cockpit",
        SkinPalette(
            navyDark = Color(0xFF05070A),
            navyDeep = Color(0xFF05070A),
            navyMid = Color(0xFF0B0F14),
            cardSurface = Color(0xFF090D12),
            cardSurfaceElevated = Color(0xFF0F151C),
            cardBorder = Color(0xFF1E2630),
            accentGreen = Color(0xFF3DE8FF),
            accentBlue = Color(0xFF9AF3FF),
            accentOrange = Color(0xFFFFB020),
            accentTeal = Color(0xFF7CFF6B),
            textPrimary = Color(0xFFE6EDF3),
            textSecondary = Color(0xFF8B98A5),
            textMuted = Color(0xFF5F6C78),
            chartGrid = Color(0xFF141B23),
            navBarBackground = Color(0xFF05070A),
        ),
        SkinKit(SkinFonts(SkinFont.EXO2, 0.95f, SkinFont.EXO2, glow = true), SkinCorners(CornerStyle.ROUNDED, 0f), SkinControls(SwitchStyle.HUD, CardStyle.BRACKETS, SliderStyle.THIN, NavStyle.TOP, CheckStyle.SQUARE), BackgroundStyle.GRID),
    )

    /** 2 · Graphite Pro: neutral graphite, periwinkle accent. */
    val GRAPHITE = Skin(
        "graphite", "Graphite Pro",
        SkinPalette(
            navyDark = Color(0xFF0F1013),
            navyDeep = Color(0xFF0F1013),
            navyMid = Color(0xFF16171B),
            cardSurface = Color(0xFF141519),
            cardSurfaceElevated = Color(0xFF1A1C21),
            cardBorder = Color(0xFF24262C),
            accentGreen = Color(0xFF8B96FF),
            accentBlue = Color(0xFFA5B0FF),
            accentOrange = Color(0xFFF0A35E),
            accentTeal = Color(0xFF5EEAD4),
            textPrimary = Color(0xFFEDEEF0),
            textSecondary = Color(0xFF8E939C),
            textMuted = Color(0xFF6E737C),
            chartGrid = Color(0xFF202227),
            navBarBackground = Color(0xFF0F1013),
            navIndicator = Color(0xFF2A2C33),
        ),
        SkinKit(SkinFonts(SkinFont.INTER, 0.97f), SkinCorners(CornerStyle.ROUNDED, 1f), SkinControls(SwitchStyle.IOS, CardStyle.OUTLINED, SliderStyle.MATERIAL, NavStyle.DOT), BackgroundStyle.AUTHOR),
    )

    /** 3 · Volt: deep navy, electric green with fuel amber. */
    val VOLT = Skin(
        "volt", "Volt",
        SkinPalette(
            navyDark = Color(0xFF060A14),
            navyDeep = Color(0xFF0A0F1E),
            navyMid = Color(0xFF0B1020),
            cardSurface = Color(0xFF0C1324),
            cardSurfaceElevated = Color(0xFF13203A),
            cardBorder = Color(0xFF1B2440),
            accentGreen = Color(0xFF39F5A0),
            accentBlue = Color(0xFF4DA3FF),
            accentOrange = Color(0xFFFFB020),
            accentTeal = Color(0xFFB98CFF),
            textPrimary = Color(0xFFE8ECF6),
            textSecondary = Color(0xFF8C96AE),
            textMuted = Color(0xFF6F7A94),
            chartGrid = Color(0xFF141C33),
            navBarBackground = Color(0xFF0A0F1E),
        ),
        SkinKit(SkinFonts(SkinFont.MANROPE, 0.97f, glow = true), SkinCorners(CornerStyle.ROUNDED, 1.5f), SkinControls(SwitchStyle.GLOW, CardStyle.GLASS, SliderStyle.GLOW, NavStyle.DOCK), BackgroundStyle.NEON),
    )

    /** 4 · Telemetry: race-telemetry black, signal orange. */
    val TELEMETRY = Skin(
        "telemetry", "Telemetry",
        SkinPalette(
            navyDark = Color(0xFF0B0B0B),
            navyDeep = Color(0xFF0B0B0B),
            navyMid = Color(0xFF0E0E0E),
            cardSurface = Color(0xFF111111),
            cardSurfaceElevated = Color(0xFF151515),
            cardBorder = Color(0xFF2A2A2A),
            accentGreen = Color(0xFFFF5A1F),
            accentBlue = Color(0xFFE8FF3D),
            accentOrange = Color(0xFFFFB020),
            accentTeal = Color(0xFFFF3D5A),
            textPrimary = Color(0xFFF2F2F2),
            textSecondary = Color(0xFF9A9A9A),
            textMuted = Color(0xFF6E6E6E),
            chartGrid = Color(0xFF1C1C1C),
            navBarBackground = Color(0xFF0B0B0B),
        ),
        SkinKit(SkinFonts(SkinFont.ROBOTO_CONDENSED, 1f, SkinFont.RAJDHANI), SkinCorners(CornerStyle.ROUNDED, 0.5f), SkinControls(SwitchStyle.SQUARE, CardStyle.STRIPE, SliderStyle.GRADIENT, NavStyle.UNDERLINE, CheckStyle.SQUARE), BackgroundStyle.CARBON),
    )

    /** 5 · OLED: pure black, lime accent. */
    val OLED = Skin(
        "oled", "OLED",
        SkinPalette(
            navyDark = Color(0xFF000000),
            navyDeep = Color(0xFF000000),
            navyMid = Color(0xFF000000),
            cardSurface = Color(0xFF0A0A0A),
            cardSurfaceElevated = Color(0xFF141414),
            cardBorder = Color(0xFF262626),
            accentGreen = Color(0xFFC6FF3D),
            accentBlue = Color(0xFF5CE1FF),
            accentOrange = Color(0xFFFFB020),
            accentTeal = Color(0xFF5CE1FF),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFA3A3A3),
            textMuted = Color(0xFF5C5C5C),
            chartGrid = Color(0xFF1A1A1A),
            navBarBackground = Color(0xFF000000),
        ),
        SkinKit(SkinFonts(SkinFont.INTER, 0.97f), SkinCorners(CornerStyle.ROUNDED, 1f), SkinControls(SwitchStyle.OUTLINE, CardStyle.BORDER_ONLY, SliderStyle.MATERIAL, NavStyle.OUTLINE), BackgroundStyle.AUTHOR),
    )

    /** Arctic: cool slate with a clear ice-blue accent and quiet, technical surfaces. */
    val ARCTIC = Skin(
        "arctic", "Arctic",
        SkinPalette(
            navyDark = Color(0xFF09131C), navyDeep = Color(0xFF0B1721), navyMid = Color(0xFF102330),
            cardSurface = Color(0xFF11212D), cardSurfaceElevated = Color(0xFF172C39), cardBorder = Color(0xFF29404E),
            accentGreen = Color(0xFF6EDCFF), accentBlue = Color(0xFF8BAEFF), accentOrange = Color(0xFFFFBD72), accentTeal = Color(0xFF78E6D1),
            textPrimary = Color(0xFFEAF5FA), textSecondary = Color(0xFFA1B8C4), textMuted = Color(0xFF718895),
            chartGrid = Color(0xFF1A303D), navBarBackground = Color(0xFF09131C), navIndicator = Color(0xFF173B4A),
        ),
        SkinKit(SkinFonts(SkinFont.INTER, 0.98f), SkinCorners(CornerStyle.ROUNDED, 1f), SkinControls(SwitchStyle.OUTLINE, CardStyle.OUTLINED, SliderStyle.THIN, NavStyle.DOT), BackgroundStyle.AUTHOR),
    )

    /** Desert: warm charcoal, sand surfaces and copper controls. */
    val DESERT = Skin(
        "desert", "Desert",
        SkinPalette(
            navyDark = Color(0xFF17130F), navyDeep = Color(0xFF1B1611), navyMid = Color(0xFF282018),
            cardSurface = Color(0xFF241D16), cardSurfaceElevated = Color(0xFF30271D), cardBorder = Color(0xFF493A2B),
            accentGreen = Color(0xFFE9B66E), accentBlue = Color(0xFF89B8C4), accentOrange = Color(0xFFFF965C), accentTeal = Color(0xFFB8C77A),
            textPrimary = Color(0xFFF4EBDD), textSecondary = Color(0xFFC1AF98), textMuted = Color(0xFF8E7D68),
            chartGrid = Color(0xFF34291E), navBarBackground = Color(0xFF17130F), navIndicator = Color(0xFF45321E),
        ),
        SkinKit(SkinFonts(SkinFont.MANROPE, 0.98f), SkinCorners(CornerStyle.ROUNDED, 1.5f), SkinControls(SwitchStyle.PILL, CardStyle.FLAT, SliderStyle.GRADIENT, NavStyle.UNDERLINE), BackgroundStyle.AUTHOR),
    )

    /** Rally: deep racing blue with red timing accents and high-visibility yellow signals. */
    val RALLY = Skin(
        "rally", "Rally",
        SkinPalette(
            navyDark = Color(0xFF080E19), navyDeep = Color(0xFF0B1422), navyMid = Color(0xFF101E30),
            cardSurface = Color(0xFF111B29), cardSurfaceElevated = Color(0xFF192638), cardBorder = Color(0xFF2A3A4E),
            accentGreen = Color(0xFFFF4D55), accentBlue = Color(0xFF58B8FF), accentOrange = Color(0xFFFFC247), accentTeal = Color(0xFFE8F04A),
            textPrimary = Color(0xFFF2F4F7), textSecondary = Color(0xFFA5B0BE), textMuted = Color(0xFF717D8D),
            chartGrid = Color(0xFF1B2939), navBarBackground = Color(0xFF080E19), navIndicator = Color(0xFF48242B),
        ),
        SkinKit(SkinFonts(SkinFont.ROBOTO_CONDENSED, 1f, SkinFont.RAJDHANI), SkinCorners(CornerStyle.CUT, 0.7f), SkinControls(SwitchStyle.SQUARE, CardStyle.STRIPE, SliderStyle.SEGMENTED, NavStyle.CUT, CheckStyle.SQUARE), BackgroundStyle.CARBON),
    )

    /** Aurora: deep blue-green night with a soft mint-to-violet glow. */
    val AURORA = Skin(
        "aurora", "Aurora",
        SkinPalette(
            navyDark = Color(0xFF071319), navyDeep = Color(0xFF0A1B20), navyMid = Color(0xFF10272B),
            cardSurface = Color(0xFF102126), cardSurfaceElevated = Color(0xFF173034), cardBorder = Color(0xFF294548),
            accentGreen = Color(0xFF78E6C0), accentBlue = Color(0xFF86B8FF), accentOrange = Color(0xFFFFC18B), accentTeal = Color(0xFFB5A1FF),
            textPrimary = Color(0xFFE8F4F0), textSecondary = Color(0xFF9EB8B2), textMuted = Color(0xFF708C86),
            chartGrid = Color(0xFF1A3436), navBarBackground = Color(0xFF071319), navIndicator = Color(0xFF183A3B),
        ),
        SkinKit(SkinFonts(SkinFont.INTER, 0.98f, SkinFont.RAJDHANI), SkinCorners(CornerStyle.ROUNDED, 1.2f), SkinControls(SwitchStyle.GLOW, CardStyle.GLASS, SliderStyle.GLOW, NavStyle.DOCK), BackgroundStyle.GLOW),
    )

    /** Sakura: dusky plum and warm cherry blossom pink, kept low contrast at the surfaces. */
    val SAKURA = Skin(
        "sakura", "Sakura",
        SkinPalette(
            navyDark = Color(0xFF160F19), navyDeep = Color(0xFF1B1220), navyMid = Color(0xFF281A2B),
            cardSurface = Color(0xFF241827), cardSurfaceElevated = Color(0xFF302033), cardBorder = Color(0xFF49304A),
            accentGreen = Color(0xFFFF91B8), accentBlue = Color(0xFFA7C5FF), accentOrange = Color(0xFFFFC18E), accentTeal = Color(0xFFB7E4D0),
            textPrimary = Color(0xFFF8EDF3), textSecondary = Color(0xFFC2AAB9), textMuted = Color(0xFF927C8D),
            chartGrid = Color(0xFF38253A), navBarBackground = Color(0xFF160F19), navIndicator = Color(0xFF422538),
        ),
        SkinKit(SkinFonts(SkinFont.MANROPE, 0.98f, SkinFont.MANROPE, glow = true), SkinCorners(CornerStyle.ROUNDED, 1.7f), SkinControls(SwitchStyle.PILL, CardStyle.GLASS, SliderStyle.GRADIENT, NavStyle.DOT), BackgroundStyle.GLOW),
    )

    /** Moss: a quiet forest palette with pale sage and weathered brass accents. */
    val MOSS = Skin(
        "moss", "Moss",
        SkinPalette(
            navyDark = Color(0xFF0B130F), navyDeep = Color(0xFF101A14), navyMid = Color(0xFF17231A),
            cardSurface = Color(0xFF151F18), cardSurfaceElevated = Color(0xFF1E2A20), cardBorder = Color(0xFF344333),
            accentGreen = Color(0xFFA8D18B), accentBlue = Color(0xFF8EC6D4), accentOrange = Color(0xFFE5B978), accentTeal = Color(0xFF72D4B6),
            textPrimary = Color(0xFFEDF2E8), textSecondary = Color(0xFFAAB7A3), textMuted = Color(0xFF788574),
            chartGrid = Color(0xFF263329), navBarBackground = Color(0xFF0B130F), navIndicator = Color(0xFF28382B),
        ),
        SkinKit(SkinFonts(SkinFont.INTER, 0.98f, SkinFont.ROBOTO_CONDENSED), SkinCorners(CornerStyle.ROUNDED, 1.4f), SkinControls(SwitchStyle.IOS, CardStyle.OUTLINED, SliderStyle.MATERIAL, NavStyle.DOT), BackgroundStyle.AUTHOR),
    )

    /** Lagoon: dark ocean teal, sea-glass highlights and a small coral signal. */
    val LAGOON = Skin(
        "lagoon", "Lagoon",
        SkinPalette(
            navyDark = Color(0xFF071419), navyDeep = Color(0xFF091B21), navyMid = Color(0xFF0E2830),
            cardSurface = Color(0xFF0E2229), cardSurfaceElevated = Color(0xFF153039), cardBorder = Color(0xFF24464D),
            accentGreen = Color(0xFF53D8C5), accentBlue = Color(0xFF78B9F2), accentOrange = Color(0xFFFF987F), accentTeal = Color(0xFF9CE6D2),
            textPrimary = Color(0xFFE8F5F4), textSecondary = Color(0xFF9BB9BA), textMuted = Color(0xFF6D8D91),
            chartGrid = Color(0xFF19363D), navBarBackground = Color(0xFF071419), navIndicator = Color(0xFF164044),
        ),
        SkinKit(SkinFonts(SkinFont.MANROPE, 0.98f, SkinFont.RAJDHANI), SkinCorners(CornerStyle.ROUNDED, 1.3f), SkinControls(SwitchStyle.OUTLINE, CardStyle.GLASS, SliderStyle.THIN, NavStyle.DOCK), BackgroundStyle.AUTHOR),
    )

    /** Plum: muted violet ink with lavender, rose and antique-gold details. */
    val PLUM = Skin(
        "plum", "Plum",
        SkinPalette(
            navyDark = Color(0xFF111019), navyDeep = Color(0xFF171522), navyMid = Color(0xFF211E30),
            cardSurface = Color(0xFF1C1A28), cardSurfaceElevated = Color(0xFF272438), cardBorder = Color(0xFF3B374F),
            accentGreen = Color(0xFFB8A5FF), accentBlue = Color(0xFF91C8F4), accentOrange = Color(0xFFE9C37B), accentTeal = Color(0xFFFF91C7),
            textPrimary = Color(0xFFF0EDF8), textSecondary = Color(0xFFB3ADC6), textMuted = Color(0xFF817B96),
            chartGrid = Color(0xFF2A273A), navBarBackground = Color(0xFF111019), navIndicator = Color(0xFF302B43),
        ),
        SkinKit(SkinFonts(SkinFont.EXO2, 0.97f, SkinFont.RAJDHANI), SkinCorners(CornerStyle.CUT, 0.8f), SkinControls(SwitchStyle.OUTLINE, CardStyle.BRACKETS, SliderStyle.SEGMENTED, NavStyle.OUTLINE), BackgroundStyle.SCANLINES),
    )

    /** Ember: warm charcoal, oxblood and ember-orange with soft gold indicators. */
    val EMBER = Skin(
        "ember", "Ember",
        SkinPalette(
            navyDark = Color(0xFF160E0D), navyDeep = Color(0xFF1C1210), navyMid = Color(0xFF2A1916),
            cardSurface = Color(0xFF241613), cardSurfaceElevated = Color(0xFF321E19), cardBorder = Color(0xFF4A3028),
            accentGreen = Color(0xFFFF805D), accentBlue = Color(0xFF86BCE0), accentOrange = Color(0xFFFFC46B), accentTeal = Color(0xFFE9A0A0),
            textPrimary = Color(0xFFF7ECE5), textSecondary = Color(0xFFC4AAA0), textMuted = Color(0xFF92786F),
            chartGrid = Color(0xFF392520), navBarBackground = Color(0xFF160E0D), navIndicator = Color(0xFF48241C),
        ),
        SkinKit(SkinFonts(SkinFont.EXO2, 0.97f, SkinFont.EXO2, glow = true), SkinCorners(CornerStyle.ROUNDED, 0.8f), SkinControls(SwitchStyle.SQUARE, CardStyle.STRIPE, SliderStyle.GRADIENT, NavStyle.UNDERLINE), BackgroundStyle.CARBON),
    )

    /** «Цвета приложения»: the app-wide colour schemes; the Graphite ones last (owner, 2026-12-09). */
    val ALL = listOf(CLASSIC, COCKPIT, GRAPHITE, VOLT, TELEMETRY, OLED, ARCTIC, DESERT, RALLY, AURORA, SAKURA, MOSS, LAGOON, PLUM, EMBER) + GRAPHITE_SCHEMES

    fun byId(id: String?): Skin = ALL.firstOrNull { it.id == id } ?: CLASSIC

    /** The choices for the light theme: Classic (the author's light set) and the light schemes (owner, 2026-12-11). */
    val LIGHT: List<Skin> = listOf(CLASSIC) + LIGHT_SKINS

    /** A stored light-theme choice; anything unknown is Classic. */
    fun byLightId(id: String?): Skin = LIGHT.firstOrNull { it.id == id } ?: CLASSIC
}

/**
 * This skin as it shows now, in the type of «Оформление» (owner 2026-12-09, any scheme). A Graphite scheme is its kit
 * in that type; any other skin keeps its own kit with the type swapped — the material, relief and 2.5D edges are a
 * layer over its own cards (SkinCard, surfaceLook), never a different card. Reads AppLook (snapshot state).
 */
fun Skin.live(): Skin = SkinLooks.of(this, AppLook.font)

/** The skins in the chosen type, one instance per (skin, type); no allocation on a read. */
internal object SkinLooks {
    private val schemeById: Map<String, GrScheme> = GrScheme.entries.associateBy { graphiteSkinId(it) }
    private val caches: Map<GrFont, java.util.concurrent.ConcurrentHashMap<String, Skin>> =
        GrFont.entries.associateWith { java.util.concurrent.ConcurrentHashMap<String, Skin>() }

    fun of(skin: Skin, font: GrFont): Skin {
        schemeById[skin.id]?.let { return graphiteSkin(it, font) }
        if (font == GrFont.SKIN) return skin
        return caches.getValue(font).getOrPut(skin.id) {
            // only the type changes: the scheme's numeral glow (Cockpit, Volt) stays (review 2026-12-10)
            skin.copy(kit = skin.kit.copy(fonts = graphiteFonts(font).copy(glow = skin.kit.fonts.glow)))
        }
    }
}

/** What [SkinState.schemeMove] gives: the skin to keep or set, whether the type becomes DiLink, whether the look starts plain. */
internal data class SchemeMove(val skinId: String?, val dilinkFont: Boolean, val resetLook: Boolean = false)

/**
 * The skin in effect. Snapshot state: any composable that reads a color token
 * recomposes when the skin changes, so the switch is live, no restart needed.
 */
object SkinState {
    private const val PREFS = "bydmate_skin"
    private const val KEY = "skin_id"

    /** The light theme's scheme (owner, 2026-12-11). */
    private const val LIGHT_KEY = "skin_light_id"

    /** The once-only move of [init] is done (stored next to the skin). */
    private const val KEY_MOVED = "schemes_as_skins"
    private const val HOME_PREFS = "bydmate_home"
    private const val HOME_STYLE_KEY = "home_style"
    private const val GRAPHITE_HOME_STYLE = "graphite"
    private const val LAYERS_HOME_STYLE = "layers"

    /** The scheme the Graphite and «Две энергии» homes had before the schemes became app skins (read by the move). */
    private const val LAYERS_SCHEME_KEY = "graphite_scheme"
    private const val BRICKS_PREFS = "bydmate_bricks"
    private const val BRICKS_LAYOUT_KEY = "layout_json"

    /** A «Graphite» brick in the saved layout's JSON (LayoutJson writes the type so). */
    private const val GRAPHITE_BRICK_JSON = "\"type\":\"graphite\""

    /** The skin chosen in settings, as listed in [Skins.ALL]. */
    var selected: Skin by mutableStateOf(Skins.CLASSIC)
        private set

    /** The scheme chosen for the light theme ([Skins.LIGHT]): Classic is the author's light set. */
    var selectedLight: Skin by mutableStateOf(Skins.CLASSIC)
        private set

    /** The scheme for a [dark] or a light theme: «Цвета приложения» by night, the light choice by day. */
    fun schemeFor(dark: Boolean): Skin = if (dark) selected else selectedLight

    /** The skin in effect: the scheme for the theme in effect ([dark]) in its [live] form, with «Оформление». */
    val current: Skin get() = schemeFor(dark).live()

    /**
     * Day or night as the theme decides (the author's ThemeModeController since 5.0.0). Only Classic, the author's own
     * look, follows it ([palette]); [BYDMateTheme] keeps it current. Starts at the controller's value, so the first frame
     * already has the right one.
     */
    var dark: Boolean by mutableStateOf(ThemeModeController.isDark.value)

    /** The palette in effect: the selected scheme's; Classic by day — the author's light set ([ClassicLightPalette]). */
    val palette: SkinPalette get() = paletteFor(dark)

    /** The palette of the scheme for a [dark] or light theme; Classic by day is the author's light set. */
    fun paletteFor(dark: Boolean): SkinPalette {
        val skin = schemeFor(dark)
        return if (!dark && skin.id == Skins.CLASSIC.id) ClassicLightPalette else skin.palette
    }

    /** The Graphite palette in effect: the Graphite homes, the «Graphite» brick and every Graphite card read it. */
    val grPalette: GrPalette get() {
        val skin = schemeFor(dark)
        // Classic by day: its Graphite palette is derived for the dark set; Porcelain's light one is the nearest
        return if (!dark && skin.id == Skins.CLASSIC.id) LIGHT_SKINS.first().grPalette else skin.grPalette
    }

    /**
     * Loads the saved skin. Call once from Application.onCreate, before any UI. Once, the move to the schemes as app
     * skins ([schemeMove]); its DiLink type is written through AppLook, whichever of the two loads first.
     */
    fun init(context: Context) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            var id = prefs.getString(KEY, null)
            if (!prefs.getBoolean(KEY_MOVED, false)) {
                val home = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE).getString(HOME_STYLE_KEY, null)
                val layout = context.getSharedPreferences(BRICKS_PREFS, Context.MODE_PRIVATE).getString(BRICKS_LAYOUT_KEY, null)
                val layersScheme = context.getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE).getString(LAYERS_SCHEME_KEY, null)
                val move = schemeMove(id, home, layout?.contains(GRAPHITE_BRICK_JSON) == true, layersScheme)
                id = move.skinId
                prefs.edit().putString(KEY, id).putBoolean(KEY_MOVED, true).apply()
                if (move.resetLook) AppLook.reset(context)
                if (move.dilinkFont) AppLook.selectFont(context, GrFont.DILINK)
            }
            selected = Skins.byId(id)
            selectedLight = Skins.byLightId(prefs.getString(LIGHT_KEY, null))
        }
    }

    /**
     * The once-only move to the schemes as app skins (owner, 2026-12-09; review 2026-12-10):
     * - whoever used the Graphite home ([homeStyle]), the «Graphite» brick ([graphiteBrick]) or the old single «Graphite»
     *   skin ([saved]) gets DiLink in the DiLink type; the material, relief and 2.5D edges chosen before stay;
     * - the «Две энергии» home with a scheme chosen for it ([layersScheme]) gets that scheme as the app's (its home keeps
     *   its colours);
     * - everyone else keeps the skin.
     * The look (type, material, relief, edges) applied only to the Graphite home before: for all but the Graphite users
     * it starts plain, never something tried on that home once and now laid over the whole app.
     */
    internal fun schemeMove(saved: String?, homeStyle: String?, graphiteBrick: Boolean, layersScheme: String? = null): SchemeMove {
        val graphiteUser = saved == LEGACY_GRAPHITE_SKIN_ID || homeStyle == GRAPHITE_HOME_STYLE || graphiteBrick
        return when {
            graphiteUser -> SchemeMove(graphiteSkinId(GrScheme.DILINK), dilinkFont = true, resetLook = false)
            homeStyle == LAYERS_HOME_STYLE && layersScheme != null ->
                SchemeMove(graphiteSkinId(GrScheme.fromId(layersScheme)), dilinkFont = false, resetLook = true)
            else -> SchemeMove(saved, dilinkFont = false, resetLook = true)
        }
    }

    fun select(context: Context, skin: Skin) {
        selected = skin
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, skin.id).apply()
    }

    /** Chooses the light theme's scheme ([Skins.LIGHT]) and stores it. */
    fun selectLight(context: Context, skin: Skin) {
        selectedLight = skin
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(LIGHT_KEY, skin.id).apply()
    }
}

/** The id prefix of the Graphite schemes' skins (graphiteSkinId). */
private const val GRAPHITE_SCHEME_ID_PREFIX = "graphite_"
