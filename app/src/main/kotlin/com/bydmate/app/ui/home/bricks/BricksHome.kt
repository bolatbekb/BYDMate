package com.bydmate.app.ui.home.bricks

import android.content.Context
import android.content.Intent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.bydmate.app.data.nativestack.VehicleKind
import com.bydmate.app.fork.bricks.BrickHistory
import com.bydmate.app.fork.bricks.BrickLayoutStore
import com.bydmate.app.fork.bricks.BricksHomeSettings
import com.bydmate.app.fork.bricks.brickValuesFlow
import com.bydmate.app.fork.bricks.visibleBricks
import com.bydmate.app.ui.dashboard.DashboardUiState
import com.bydmate.app.ui.home.MusicControls
import com.bydmate.app.ui.home.NowPlaying
import com.bydmate.app.ui.home.RetroTab
import com.bydmate.app.ui.home.graphite.LocalGr
import com.bydmate.app.ui.home.graphite.LocalGrLook
import com.bydmate.app.ui.skin.graphiteLookFor
import com.bydmate.app.ui.skin.graphitePaletteFor
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.graphKeys
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Whether the car is a PHEV, for the bricks that hide what an EV has not got. */
internal val LocalBricksPhev = staticCompositionLocalOf { false }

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
    val layout = remember(isPhev) {
        BrickLayoutStore(context.getSharedPreferences(BrickLayoutStore.PREFS_NAME, Context.MODE_PRIVATE)).load(isPhev)
    }
    LaunchedEffect(layout, isPhev) {
        // The core keys do not filter a single brick's metric by availability; do it here.
        BrickHistory.track(
            graphKeys(layout, isPhev).filterTo(linkedSetOf()) { k ->
                Metrics.byKey(k)?.let { Metrics.available(it, isPhev, leopard5 = false) } == true
            },
        )
    }
    val pages = layout.pages
    if (pages.isEmpty()) return

    val pageCount by rememberUpdatedState(pages.size)
    val pager = rememberPagerState { pageCount }
    val shown = rememberPageValues(state, pager, pages, isPhev)
    val deps by rememberUpdatedState(
        remember(music, controls, tabs, onTab, context) { BrickDeps(music, controls, tabs, onTab, appLauncher(context)) },
    )

    // The skin, read here once for every brick: its fonts and corners, and for «Graphite» the Graphite
    // home's palette and card look (material, relief, 2.5D edges), live, as the skinned parts provide them.
    val skin = SkinState.current
    val brickSkin = remember(skin.kit, skin.isGraphite) { brickSkin(skin.kit, skin.isGraphite) }
    CompositionLocalProvider(
        LocalBricksPhev provides isPhev,
        LocalBrickSkin provides brickSkin,
        LocalGr provides graphitePaletteFor(skin.isGraphite),
        LocalGrLook provides graphiteLookFor(skin.isGraphite),
    ) {
        // The grid's cells keep half a gap round every brick, so the padding is the edge less that half.
        Column(Modifier.fillMaxSize().padding(horizontal = EDGE - GAP / 2, vertical = GAP / 2)) {
            if (statusShown()) {
                BricksStatusBar(skin.isGraphite, Modifier.padding(horizontal = GAP / 2))
            }
            // A composed page is not recomposed when only the captures of the page lambda change, so the
            // pages read what changes from state ([shown], [deps]), and a new layout builds a new pager
            // content (the pager state, and so the page on screen, stays).
            key(layout) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().weight(1f)) { index ->
                    val page = pages.getOrNull(index) ?: return@HorizontalPager
                    val bricks = remember(page, isPhev) { visibleBricks(page, isPhev) }
                    val now = shown.value
                    BrickGrid(bricks, if (now.page == index) now.values else emptyMap(), deps)
                }
            }
            if (pages.size > 1 && BricksHomeSettings.pageDots) PageDots(pages.size, pager)
        }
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
private fun rememberPageValues(
    state: StateFlow<DashboardUiState>,
    pager: PagerState,
    pages: List<BrickPage>,
    isPhev: Boolean,
): State<PageValues> {
    val out = remember { mutableStateOf(PageValues(-1, emptyMap())) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state, pager, pages, isPhev, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            snapshotFlow { pager.currentPage.coerceIn(0, pages.lastIndex) }
                .distinctUntilChanged()
                .collectLatest { page ->
                    if (out.value.page != page) out.value = PageValues(page, emptyMap())
                    brickValuesFlow(state, pageKeys(pages[page], isPhev)).collect { out.value = PageValues(page, it) }
                }
        }
    }
    return out
}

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
