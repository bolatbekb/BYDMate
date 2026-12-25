package com.bydmate.app.ui.home.bricks

import android.content.Context
import android.content.Intent
import androidx.activity.compose.ReportDrawnWhen
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.res.stringResource
import com.bydmate.app.R
import com.bydmate.app.fork.navtile.NavTileSession
import com.bydmate.app.ui.home.bricks.custom.navmap.LocalBrickPageActive
import com.bydmate.app.ui.home.bricks.custom.navmap.AppTilePlaceDialog
import com.bydmate.app.ui.home.bricks.custom.navmap.AppTileZones
import com.bydmate.app.ui.home.bricks.custom.navmap.LocalAppTileLive
import com.bydmate.app.ui.home.bricks.custom.navmap.LocalAppTilePick
import com.bydmate.app.ui.home.bricks.art.BrickArts
import com.bydmate.app.ui.home.bricks.art.LocalBrickArt
import com.bydmate.app.ui.skin.AppLook
import com.bydmate.bricks.NavMap
import com.bydmate.app.service.TrackingService
import com.bydmate.app.ui.home.bricks.edit.BricksHint
import com.bydmate.app.ui.home.bricks.edit.CatalogSheet
import com.bydmate.app.ui.home.bricks.edit.ConfirmCard
import com.bydmate.app.ui.home.bricks.edit.EditAsk
import com.bydmate.app.ui.home.bricks.edit.EditBar
import com.bydmate.app.ui.home.bricks.edit.TemplatesSheet
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.Catalog
import com.bydmate.bricks.CatalogEntry
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.EditOps
import com.bydmate.bricks.Gaps
import com.bydmate.bricks.PageTemplate
import com.bydmate.bricks.PageTemplates
import com.bydmate.bricks.Pages
import com.bydmate.app.ui.home.bricks.edit.EditGrid
import com.bydmate.app.ui.home.bricks.edit.SETTINGS_MIN_W
import com.bydmate.app.ui.home.bricks.edit.SETTINGS_SHARE
import com.bydmate.app.ui.home.bricks.edit.PanelSettingsPanel
import com.bydmate.app.ui.home.bricks.edit.SettingsPanel
import com.bydmate.app.ui.home.bricks.edit.longPressAnywhere
import com.bydmate.bricks.EditSession
import com.bydmate.bricks.ParkGate
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.fork.bricks.BrickHistory
import com.bydmate.app.fork.bricks.BrickLayoutStore
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.fork.bricks.visibleBricks
import com.bydmate.app.fork.bricks.brickValuesFlow
import com.bydmate.app.fork.bricks.data.BrickExtraSources
import com.bydmate.bricks.StatusPills
import com.bydmate.app.fork.bricks.data.bricksData
import com.bydmate.app.fork.bricks.data.bricksExtraSources
import com.bydmate.app.fork.bricks.BrickWarm
import com.bydmate.app.fork.bricks.data.bricksCellDiag
import com.bydmate.app.fork.bricks.data.bricksCellDiagNow
import com.bydmate.app.fork.bricks.data.bricksPsi
import com.bydmate.app.fork.range.ui.HomeRangeViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import com.bydmate.app.fork.bricks.visibleBricks
import com.bydmate.app.fork.weather.WeatherRuntime
import com.bydmate.bricks.hasWeatherBrick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.app.ui.home.MusicControls
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.RetroTab
import com.bydmate.app.ui.graphite.LocalGr
import com.bydmate.app.ui.graphite.LocalGrLook
import com.bydmate.app.ui.skin.CardStyle
import com.bydmate.app.ui.skin.graphiteLookFor
import com.bydmate.app.ui.skin.graphitePaletteFor
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.trackedGraphKeys
import com.bydmate.app.fork.bricks.photos.PhotoCache
import com.bydmate.app.fork.bricks.photos.PhotoFolder
import com.bydmate.app.fork.bricks.photos.PhotoPick
import com.bydmate.bricks.PhotoExtra
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.startSettings
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.newAppTileExtra
import kotlinx.coroutines.launch

/** Whether the car is a PHEV, for the bricks that hide what an EV has not got. */
internal val LocalBricksPhev = staticCompositionLocalOf { false }

/** Whether battery-cell diagnostics is on, for its cell-only metrics (Ruling 3). */
internal val LocalBricksCellDiag: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/** Space between neighbouring bricks: the cards of the «Машина» tab (owner, 2026-12-01). */
private val GAP = 12.dp

/** From the screen edge to a brick, as on the «Машина» tab: 16 dp. */
private val EDGE = 16.dp

/**
 * The «Конструктор» home: the saved brick layout, one swipeable page per [com.bydmate.bricks.BrickPage],
 * each a 12 x 6 grid. Only the page on screen subscribes to the car's values; the others show dashes.
 */
@Composable
fun BricksHome(
    state: StateFlow<DashboardUiState>,
    music: State<NowPlaying>,
    controls: MusicControls,
    tabs: List<RetroTab>,
    onTab: (RetroTab) -> Unit,
) {
    val context = LocalContext.current
    val phevFlow = remember(state) { state.map { it.vehicleKind == VehicleKind.HYBRID }.distinctUntilChanged() }
    val isPhev by phevFlow.collectAsStateWithLifecycle(remember(state) { startsPhev(state) })
    // The extra sources (Ruling 17), built once; each is collected only while the page on screen needs it.
    // The real range reads the one shared honest-range source, as «Две энергии» does (Ruling 18).
    val rng: HomeRangeViewModel = hiltViewModel()
    val sources = remember(context, rng) { bricksExtraSources(context.applicationContext, rng) }
    // The thematic data (Ruling 16): cold flows, collected only by a brick that draws them.
    val brickData = remember(context, state) { bricksData(context.applicationContext, state) }
    val cellDiagFlow = remember(context) { bricksCellDiag(context.applicationContext) }
    // Seeded with the profile now, so the page's subscription does not restart once at the first frame.
    val cellDiag by cellDiagFlow.collectAsStateWithLifecycle(remember(context) { bricksCellDiagNow(context.applicationContext) })
    val psiFlow = remember(context) { bricksPsi(context.applicationContext) }
    val psi by psiFlow.collectAsStateWithLifecycle(false)
    val store = remember(context) {
        BrickLayoutStore(context.getSharedPreferences(BrickLayoutStore.PREFS_NAME, Context.MODE_PRIVATE))
    }
    var saved by remember(isPhev) { mutableStateOf(store.load(isPhev)) }
    // The owner's page templates ([PageTemplates]); saved at once to the layout's prefs (so a backup carries them).
    var mine by remember(store) { mutableStateOf(store.loadTemplates()) }
    // The edit session (null: not editing); while it runs, the home shows its layout.
    var session by remember { mutableStateOf<EditSession?>(null) }
    val layout = session?.current ?: saved
    var hint by remember { mutableStateOf<Int?>(null) }
    var hintSerial by remember { mutableIntStateOf(0) }
    // The editor's overlays: the catalog (for the whole page or for a gap), the templates, a question.
    var catalog by remember { mutableStateOf<CatalogFor?>(null) }
    var templates by remember { mutableStateOf(false) }
    var ask by remember { mutableStateOf<EditAsk?>(null) }
    // The brick whose settings panel is open (its id), on the session's current page.
    var settingsFor by remember { mutableStateOf<String?>(null) }
    // «Настройки панели» open in the editor (the home's own settings, owner 2026-12-25)
    var panelSettings by remember { mutableStateOf(false) }
    // The fill hint on «Готово» is asked once per session (ruling 13).
    var fillAsked by remember { mutableStateOf(false) }

    /** A refusal: the pill again, its timer restarted even for the same text. */
    fun showHint(res: Int) {
        hint = res
        hintSerial++
    }

    fun closeOverlays() {
        catalog = null
        templates = false
        ask = null
        settingsFor = null
        panelSettings = false
    }

    /** Ends the session as «Готово»: a changed layout is written and becomes the saved one. */
    fun done() {
        session?.finish()?.let { store.save(it); saved = it }
        session = null
        closeOverlays()
    }

    /** «Отмена»: the session is dropped, nothing is written. */
    fun cancel() {
        session = null
        closeOverlays()
    }

    /** «Готово» from the bar: first, once per session, the fill hint for a page with room (ruling 13). */
    fun askDone() {
        val s = session ?: return
        // The hint is a light one: only when this session changed something (empty space may be meant).
        val roomy = if (s.changed) Gaps.fillHintPage(s.current) else null
        if (roomy == null || fillAsked) {
            done()
            return
        }
        fillAsked = true
        ask = EditAsk(
            R.string.bricks_edit_gap_hint,
            no = R.string.bricks_edit_save_anyway, yes = R.string.bricks_edit_fill,
            onNo = { done() },
            onYes = { session = session?.onPage(roomy) },
        )
    }

    // Leaving the home (another tab, the screen stopped) ends the session as «Готово» (ruling 12).
    val lifecycleOwner = LocalLifecycleOwner.current
    val doneNow by rememberUpdatedState(::done)
    DisposableEffect(lifecycleOwner) {
        // The photo folder picker stops the home too; that is not leaving it (the panel must get the folder).
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !PhotoPick.open) doneNow()
            // Back from the picker (or Home pressed in it): the flag never outlives the picker.
            if (event == Lifecycle.Event.ON_START) PhotoPick.open = false
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            doneNow()
        }
    }
    // The park gate: the car moving off ends the session as «Готово» (ruling 12). Gear and speed are
    // collected only while a session runs, in the effect, so they never recompose the home.
    val inSession = session != null
    LaunchedEffect(inSession) {
        if (!inSession) return@LaunchedEffect
        TrackingService.lastData.map { it?.gear to it?.speed }.distinctUntilChanged().collect { (gear, speed) ->
            if (ParkGate.mustLeave(gear, speed)) doneNow()
        }
    }
    // While editing, the saved layout's graphs keep their history too: an edit, then «Отмена», loses none.
    // After «Готово» or «Отмена» the set narrows to the (new) saved layout.
    val editLayout = session?.current
    LaunchedEffect(saved, editLayout, isPhev, cellDiag) {
        BrickHistory.track(trackedGraphKeys(saved, editLayout, isPhev, cellDiag))
    }
    // One PM2.5 poll shared by the status pill and the Graphite tile (they used to poll each on its own).
    val homeScope = rememberCoroutineScope()
    val sharedPm25 = remember(sources.pm25, homeScope) {
        sources.pm25.shareIn(homeScope, SharingStarted.WhileSubscribed(5_000), replay = 1)
    }
    // Weather (ruling 19): the cache once, then the network only while a weather brick is in the saved or
    // the edited layout and the home is started. Templates, the catalog and previews never fetch.
    val appContext = context.applicationContext
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { WeatherRuntime.ensureLoaded(appContext) } }
    val showWeather = remember(saved, editLayout) { hasWeatherBrick(saved) || editLayout?.let(::hasWeatherBrick) == true }
    // The app tiles: the saved layout tells the session which tiles are live (the first two) with their apps and
    // settings. BYDMate's windows are watched by the session itself (from the app's start). An app picked in a tile's
    // grid is written into the saved layout at once (outside an edit session).
    LaunchedEffect(saved) { NavTileSession.onLayout(appContext, saved) }
    val appTilesLive = remember(saved) { NavMap.liveBrickIds(saved) }
    val pickApp: (String, String) -> Unit = remember(store) {
        { id, pkg ->
            val next = saved.copy(pages = saved.pages.map { pg ->
                pg.copy(bricks = pg.bricks.map { b ->
                    if (b.id == id) b.copy(settings = b.settings.copy(extra = b.settings.extra + (NavMap.KEY_APP to pkg))) else b
                })
            })
            store.save(next)
            saved = next
        }
    }
    val lifecycle = lifecycleOwner.lifecycle
    LaunchedEffect(showWeather, lifecycle) {
        if (showWeather) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { WeatherRuntime.run(appContext) }
    }
    // The photo slider's leftovers, outside an edit session: the cache dirs of photo bricks no longer saved,
    // and the folder grants no saved brick shows (a folder picked, then «Отмена» or another folder).
    LaunchedEffect(saved, inSession) {
        if (inSession) return@LaunchedEffect
        val photos = saved.pages.flatMap { it.bricks }.filter { it.typeId == BrickTypes.PHOTOS }
        PhotoCache.pruneBricks(appContext, photos.map { it.id }.toSet())
        val dirs = photos.mapNotNull { PhotoExtra.read(it.settings.extra).dirUri }.toSet()
        withContext(Dispatchers.IO) { PhotoFolder.releaseUnused(appContext, dirs) }
    }
    val pages = layout.pages
    if (pages.isEmpty()) return

    val pageCount by rememberUpdatedState(pages.size)
    val pager = rememberPagerState { pageCount }
    val shownLayout by rememberUpdatedState(layout)
    val editPage = session?.page
    LaunchedEffect(editPage) {
        // Another page: the settings panel of a brick on the old one closes.
        settingsFor = null
        if (editPage != null) pager.scrollToPage(editPage)
    }
    val onLongPress = remember(pager, isPhev) {
        {
            val (gear, speed) = parkNow()
            if (ParkGate.canEnter(gear, speed)) {
                session = EditSession(saved, saved).onPage(pager.currentPage)
                fillAsked = false
                closeOverlays()
            } else {
                showHint(R.string.bricks_edit_parked)
            }
        }
    }
    // the status line's pills read their car values with the page on screen (one subscription)
    val pillKeys = StatusPills.keys(BricksHomeSettings.statusPills, BricksHomeSettings.energyShow, isPhev)
    val shown = rememberPageValues(state, pager, pages, isPhev, cellDiag, sources, pillKeys)
    // «Fully drawn» in the system log once the page has its values: the open lag, measurable (am start -W).
    ReportDrawnWhen { shown.value.page >= 0 }
    val deps by rememberUpdatedState(
        remember(music, controls, tabs, onTab, context) {
            BrickDeps(music, controls, tabs, onTab, appLauncher(context), sharedPm25)
        },
    )

    // The skin, read here once for every brick: its fonts and corners, and where its cards are Graphite cards (a Graphite
    // scheme, or any scheme with a material, relief or 2.5D edges — owner 2026-12-09) the scheme's Graphite palette and
    // the card look, live, as the skinned parts provide them.
    val skin = SkinState.current
    val graphiteCards = skin.kit.controls.card == CardStyle.GRAPHITE
    val brickSkin = remember(skin.kit, graphiteCards) { brickSkin(skin.kit, graphiteCards) }
    CompositionLocalProvider(
        LocalBricksPhev provides isPhev,
        LocalBricksCellDiag provides cellDiag,
        LocalBricksPsi provides psi,
        LocalBrickSkin provides brickSkin,
        LocalGr provides graphitePaletteFor(graphiteCards),
        LocalGrLook provides graphiteLookFor(graphiteCards),
        LocalBrickArt provides BrickArts.byId(AppLook.art),
    ) {
        // A long press anywhere, over the player's and the buttons' own taps, opens the editor when parked. Over an app
        // tile one finger is the app's; two fingers there turn the page or (held) open the editor (owner 2026-12-24).
        val boxOrigin = remember { floatArrayOf(0f, 0f) }
        val inAppTile: (Offset) -> Boolean = remember { { p -> AppTileZones.contains(Offset(p.x + boxOrigin[0], p.y + boxOrigin[1])) } }
        val onPage: (Int) -> Unit = remember(pager) {
            { dir ->
                val to = (pager.currentPage + dir).coerceIn(0, pageCount - 1)
                homeScope.launch { pager.animateScrollToPage(to) }
            }
        }
        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned { val o = it.positionInRoot(); boxOrigin[0] = o.x; boxOrigin[1] = o.y }
                .longPressAnywhere(session == null, onLongPress, inAppTile, onPage),
        ) {
            // The grid's cells keep half a gap round every brick, so the padding is the edge less that half.
            Column(Modifier.fillMaxSize().padding(horizontal = EDGE - GAP / 2, vertical = GAP / 2)) {
                // While editing, the edit bar takes the status line's place (ruling 18).
                val barSession = session
                if (barSession != null) {
                    Box(Modifier.padding(horizontal = GAP / 2)) {
                        EditBar(
                            session = barSession,
                            isPhev = isPhev,
                            onSession = { session = it },
                            onDone = ::askDone,
                            onCancel = ::cancel,
                            onAdd = { catalog = CatalogFor(null) },
                            onTemplates = { templates = true },
                            onSettings = { settingsFor = null; panelSettings = true },
                            onHint = ::showHint,
                            onAsk = { ask = it },
                        )
                    }
                } else if (statusShown()) {
                    BricksStatusBar(
                        graphiteCards, Modifier.padding(horizontal = GAP / 2), brickData.alertsStatus,
                        pills = { shown.value.values }, pm25 = sharedPm25, isPhev = isPhev,
                    )
                }
                // A composed page is not recomposed when only the captures of the page lambda change, so the
                // pages read what changes from state ([shownLayout], [session], [shown], [deps]); the pager
                // state, and so the page on screen, stays. No swipe while editing (ruling 14).
                // Only the home's pages (and the settings preview) get the live thematic data; the catalog and
                // the templates, outside this provider, draw the idle state.
                CompositionLocalProvider(LocalBrickData provides brickData) {
                    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.fillMaxSize(),
                            userScrollEnabled = session == null,
                        ) { index ->
                            val page = shownLayout.pages.getOrNull(index) ?: return@HorizontalPager
                            val now = shown.value
                            val values = if (now.page == index) now.values else emptyMap()
                            val editing = session
                            if (editing != null && editing.page == index) {
                                EditGrid(
                                    editing, values, deps, GAP,
                                    onSession = { session = it },
                                    onSettings = { settingsFor = it; panelSettings = false },
                                    onGap = { catalog = CatalogFor(it) },
                                )
                            } else {
                                val bricks = remember(page, isPhev) { visibleBricks(page, isPhev) }
                                CompositionLocalProvider(
                                    LocalBrickPageActive provides (pager.settledPage == index && session == null),
                                    LocalAppTileLive provides appTilesLive,
                                    LocalAppTilePick provides pickApp,
                                ) {
                                    BrickGrid(bricks, values, deps)
                                }
                            }
                        }
                        val panelSession = session
                        val panelBrick = settingsFor?.let { id ->
                            panelSession?.current?.pages?.getOrNull(panelSession.page)?.bricks?.firstOrNull { it.id == id }
                        }
                        if (panelSession != null && panelBrick != null) {
                            // On the right, 5/12 of the grid, at least 360 dp, the grid's full height (ruling 18).
                            val panelW = maxOf(SETTINGS_MIN_W, maxWidth * SETTINGS_SHARE).coerceAtMost(maxWidth)
                            // Keyed by the brick: ⚙ on another brick starts a fresh panel (fields, scroll, open parts).
                            key(panelBrick.id) {
                                SettingsPanel(
                                    instance = panelBrick,
                                    isPhev = isPhev,
                                    cellDiag = cellDiag,
                                    // Read in the panel's preview, so a values update recomposes only it.
                                    values = { shown.value.let { if (it.page == panelSession.page) it.values else emptyMap() } },
                                    deps = deps,
                                    // A folder grant stays while the saved layout or another brick of the session shows it.
                                    others = {
                                        saved.pages.flatMap { it.bricks } + session?.current?.pages.orEmpty()
                                            .flatMap { it.bricks }.filter { it.id != panelBrick.id }
                                    },
                                    cell = cellSize(maxWidth.value, maxHeight.value),
                                    gap = GAP,
                                    onChange = { next ->
                                        session = session?.let {
                                            it.apply(EditOps.updateSettings(it.current, it.page, panelBrick.id, next))
                                        }
                                    },
                                    onDesign = { design ->
                                        session = session?.let {
                                            it.apply(EditOps.updateDesign(it.current, it.page, panelBrick.id, design))
                                        }
                                    },
                                    onClose = { settingsFor = null },
                                    modifier = Modifier.align(Alignment.CenterEnd).width(panelW).fillMaxHeight()
                                        .padding(GAP / 2),
                                )
                            }
                        } else if (panelSession != null && panelSettings) {
                            val panelW = maxOf(SETTINGS_MIN_W, maxWidth * SETTINGS_SHARE).coerceAtMost(maxWidth)
                            PanelSettingsPanel(
                                // the status line as it is now (the edit bar holds its place while editing)
                                preview = {
                                    BricksStatusBar(
                                        graphiteCards, Modifier, brickData.alertsStatus,
                                        pills = { shown.value.values }, pm25 = sharedPm25, isPhev = isPhev,
                                    )
                                },
                                onClose = { panelSettings = false },
                                modifier = Modifier.align(Alignment.CenterEnd).width(panelW).fillMaxHeight().padding(GAP / 2),
                            )
                        }
                    }
                }
                if (session == null && pages.size > 1 && BricksHomeSettings.pageDots) PageDots(pages.size, pager)
            }
            val overSession = session
            if (overSession != null) {
                EditOverlays(
                    session = overSession,
                    isPhev = isPhev,
                    catalog = catalog,
                    templates = templates,
                    mine = mine,
                    values = shown,
                    deps = deps,
                    onSession = { session = it },
                    onHint = ::showHint,
                    onAsk = { ask = it },
                    onCloseCatalog = { catalog = null },
                    onCloseTemplates = { templates = false },
                    onSaveTemplate = { name ->
                        val pg = session?.let { it.current.pages.getOrNull(it.page) }
                        val next = pg?.let { PageTemplates.add(mine, name, it) }
                        if (next != null) { mine = next; store.saveTemplates(next); showHint(R.string.bricks_template_saved) }
                    },
                    onDeleteTemplate = { t ->
                        val next = mine.filterNot { it === t }
                        mine = next
                        store.saveTemplates(next)
                    },
                )
            }
            ask?.let { a -> if (overSession != null) ConfirmCard(a) { ask = null } }
            BricksHint(hint?.let { stringResource(it) }, hintSerial) { hint = null }
        }
    }
}

/** What the catalog adds to: a gap ([area]) or, with null, the first free place of the page. */
private class CatalogFor(val area: CellRect?)

/**
 * The catalog and the templates over the home while editing. A pick that has no room says so with
 * [onHint]; a template asks first ([onAsk]) and then replaces the page or the whole layout.
 */
@Composable
@Suppress("LongParameterList") // the session and what is open, the owner's templates, the catalog's data, callbacks
private fun EditOverlays(
    session: EditSession,
    isPhev: Boolean,
    catalog: CatalogFor?,
    templates: Boolean,
    mine: List<PageTemplate>,
    values: State<PageValues>,
    deps: BrickDeps,
    onSession: (EditSession) -> Unit,
    onHint: (Int) -> Unit,
    onAsk: (EditAsk) -> Unit,
    onCloseCatalog: () -> Unit,
    onCloseTemplates: () -> Unit,
    onSaveTemplate: (name: String) -> Unit,
    onDeleteTemplate: (PageTemplate) -> Unit,
) {
    val page = session.current.pages.getOrNull(session.page) ?: return
    // the app tile's size while its two choices are asked (null: not asking)
    var placingApp by remember { mutableStateOf<BrickSize?>(null) }
    if (catalog != null) {
        val area = catalog.area
        val types = remember(isPhev, area) {
            val all = Catalog.types(isPhev)
            if (area != null) Catalog.forArea(all, area) else all.map { CatalogEntry(it, null) }
        }
        // The values are read here, not by the home, so their updates recompose only the overlays.
        val now = values.value
        val pageValues = if (now.page == session.page) now.values else emptyMap()
        fun place(typeId: String, size: BrickSize, settings: BrickSettings) {
            val added = EditOps.add(session.current, session.page, typeId, size, settings, area = area)
            if (added == null) {
                onHint(R.string.bricks_edit_no_room)
            } else {
                onSession(session.apply(added.first))
                onCloseCatalog()
            }
        }
        CatalogSheet(types, area, page, pageValues, deps, onPick = { typeId, size ->
            when {
                typeId != BrickTypes.NAV_MAP -> place(typeId, size, startSettings(typeId, size))
                // owner 2026-12-24: at most two app tiles; a new one asks its two choices before it is placed
                NavMap.count(session.current) >= NavMap.MAX_LIVE -> onHint(R.string.navtile_max_two)
                else -> placingApp = size
            }
        }, onClose = onCloseCatalog)
        placingApp?.let { size ->
            AppTilePlaceDialog(onCancel = { placingApp = null }) { giveBack, autoStart ->
                placingApp = null
                place(BrickTypes.NAV_MAP, size, BrickSettings(extra = newAppTileExtra(giveBack, autoStart)))
            }
        }
    }
    if (templates) {
        TemplatesSheet(
            isPhev = isPhev,
            mine = mine,
            pageHasBricks = visibleBricks(page, isPhev).isNotEmpty(),
            onPick = { template, whole ->
                onAsk(
                    EditAsk(
                        R.string.bricks_edit_template_confirm,
                        no = R.string.bricks_edit_cancel, yes = R.string.bricks_edit_replace,
                        onNo = {},
                        onYes = {
                            val next = session.apply(Pages.applyTemplate(session.current, session.page, template, whole))
                            // After the whole layout the page may be past the template's last one.
                            onSession(next.onPage(next.page))
                            onCloseTemplates()
                        },
                    ),
                )
            },
            onSave = onSaveTemplate,
            onDelete = { t ->
                onAsk(
                    EditAsk(
                        R.string.bricks_template_delete_confirm,
                        no = R.string.bricks_edit_cancel, yes = R.string.bricks_template_delete,
                        onNo = {},
                        onYes = { onDeleteTemplate(t) },
                    ),
                )
            },
            onClose = onCloseTemplates,
        )
    }
}

/** The values of one page: [page] is the index they belong to, -1 before the first. */
private class PageValues(val page: Int, val values: Map<String, MetricValue?>)

/**
 * One subscription to the car's values, for the page on screen: the page comes from the pager's state
 * (a snapshot flow, not a recomposition), a swipe to another page starts a fresh one; it runs while
 * the screen is started.
 */
@Composable
@Suppress("LongParameterList") // the dashboard, the pager and its pages, the car, the extra sources
private fun rememberPageValues(
    state: StateFlow<DashboardUiState>,
    pager: PagerState,
    pages: List<BrickPage>,
    isPhev: Boolean,
    cellDiag: Boolean,
    sources: BrickExtraSources,
    pillKeys: Set<String> = emptySet(),
): State<PageValues> {
    // What the page showed last in this process (BrickWarm), so a new screen opens with values, not «—».
    val out = remember {
        mutableStateOf(warmPage(pager.currentPage.coerceIn(0, pages.lastIndex)) ?: PageValues(-1, emptyMap()))
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state, pager, pages, isPhev, cellDiag, sources, pillKeys, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { pager.currentPage.coerceIn(0, pages.lastIndex) }
                .distinctUntilChanged()
                .collectLatest { page ->
                    if (out.value.page != page) out.value = warmPage(page) ?: PageValues(page, emptyMap())
                    brickValuesFlow(
                        state, pageKeys(pages[page], isPhev, cellDiag) + pillKeys, sources,
                        extraKeys = pageExtraKeys(pages[page], isPhev, cellDiag) + pillKeys,
                    ).collect {
                        out.value = PageValues(page, it)
                        BrickWarm.keepPage(page, it)
                    }
                }
        }
    }
    return out
}

/** Page [page] with its last values in this process; null: none yet. */
private fun warmPage(page: Int): PageValues? = BrickWarm.page(page)?.let { PageValues(page, it) }

/** The bricks of one page, each placed on its cells of the grid. */
@Composable
private fun BrickGrid(bricks: List<BrickInstance>, values: Map<String, MetricValue?>, deps: BrickDeps) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = cellSize(maxWidth.value, maxHeight.value)
        for (b in bricks) {
            key(b.id) {
                val box = brickBounds(b.rect, cell, GAP.value)
                Box(Modifier.offset(box.x.dp, box.y.dp).size(box.w.dp, box.h.dp)) {
                    BrickHost(b, values, b.rect, deps)
                }
            }
        }
    }
}

/** Which page is on screen: a short pill for the current one, dots for the rest. Reads the pager itself. */
@Composable
private fun PageDots(count: Int, pager: PagerState) {
    val p = SkinState.palette
    val current = pager.currentPage
    Row(
        Modifier.fillMaxWidth().height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            val on = i == current
            val color by animateColorAsState(if (on) p.accentGreen else p.textMuted.copy(alpha = 0.45f), label = "dot")
            val width by animateDpAsState(if (on) 22.dp else 8.dp, label = "dotW")
            Box(Modifier.size(width, 8.dp).background(color, CircleShape))
        }
    }
}

/** Starts an installed app by its package, in a new task; a missing app or a refused start does nothing. */
private fun appLauncher(context: Context): (String) -> Unit = { pkg ->
    runCatching {
        context.packageManager.getLaunchIntentForPackage(pkg)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?.let(context::startActivity)
    }
}

/** The car type the first frame uses, so a PHEV never flashes the EV template; later changes come from the flow. */
private fun startsPhev(state: StateFlow<DashboardUiState>): Boolean = state.value.vehicleKind == VehicleKind.HYBRID

/** Gear and speed right now, for the park gate at a long press (read at the press, not in composition). */
private fun parkNow(): Pair<Int?, Int?> = TrackingService.lastData.value.let { it?.gear to it?.speed }
