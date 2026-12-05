package com.bydmate.app.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import android.os.SystemClock
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.bydmate.app.ui.navigation.Screen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.fork.range.RangeInputs
import com.bydmate.app.fork.range.ui.HomeRangeViewModel
import com.bydmate.app.service.TrackingService
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import com.bydmate.app.ui.dashboard.DashboardViewModel
import com.bydmate.app.ui.home.kenwood.KenwoodHome
import com.bydmate.app.ui.home.onkyo.OnkyoHome
import com.bydmate.app.ui.home.cdrive.CdHome
import com.bydmate.app.ui.home.graphite.GraphiteHome
import com.bydmate.app.ui.home.layers.LayersHome
import com.bydmate.app.ui.home.bricks.BricksHome
import com.bydmate.app.ui.skin.SkinNeutralTheme

/** True on the Dashboard tab while a home that draws the tabs itself is on (AppNavigation hook). */
fun hidesBottomBar(route: String?): Boolean =
    route == Screen.Dashboard.route && drawsOwnTabs(HomeStyleState.current)

/**
 * The retro stands draw the tabs into their own deck. The standard, Graphite, «Слои» and
 * «Конструктор» homes keep the app's bottom bar, so the bar stays put on every tab (owner, 2026-11-20).
 */
internal fun drawsOwnTabs(style: HomeStyle): Boolean =
    style != HomeStyle.STANDARD && style != HomeStyle.GRAPHITE && style != HomeStyle.LAYERS &&
        style != HomeStyle.BRICKS

/**
 * The Dashboard tab: the author's screen, or one of the fork's retro home screens.
 * The hooks in the author's code are this call and [hidesBottomBar], both in AppNavigation.
 * [onOpenTab] switches tabs exactly as the bottom bar does.
 */
@Composable
fun ForkHome(onOpenTab: (String) -> Unit, standard: @Composable () -> Unit) {
    when (val style = HomeStyleState.current) {
        HomeStyle.STANDARD -> standard()
        else -> {
            val tabs = Screen.entries.filter { it != Screen.Dashboard }
                .map { RetroTab(it.route, stringResource(it.labelRes), it.icon) }
            RetroHome(style, tabs, onTab = { onOpenTab(it.route) })
        }
    }
}

/** Retro counters (tape time, progress) run on this local tick; the source publishes only on change. */
private const val COUNTER_TICK_MS = 1_000L

@Composable
private fun RetroHome(
    style: HomeStyle,
    tabs: List<RetroTab>,
    onTab: (RetroTab) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
    rng: HomeRangeViewModel = hiltViewModel(), // the one honest-range source every fork home shares
) {
    // Same as the author's screen: period totals and the insight reload on every resume.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.refresh() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The media poll runs only while the app is STARTED (not behind the navigator); resumes at once on return.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> NowPlayingSource.start(context, scope)
                Lifecycle.Event.ON_STOP -> NowPlayingSource.stopPolling()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            NowPlayingSource.stopPolling()
        }
    }
    // A State, not a value: only the readers below recompose when the music changes.
    val music = NowPlayingSource.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { com.bydmate.app.fork.DriveModeSupport.ensureProbed(context) }
    when {
        style == HomeStyle.BRICKS -> SkinNeutralTheme { BricksHome(viewModel.uiState, music, NowPlayingSource, tabs, onTab) }
        buildsHomeData(style) -> {
            val data by rememberHomeData(viewModel, rng)
            when (style) {
                HomeStyle.KENWOOD -> SkinNeutralTheme { LiveMusic(music) { KenwoodHome(data = data, music = it, controls = NowPlayingSource, tabs = tabs, onTab = onTab) } }
                HomeStyle.ONKYO -> SkinNeutralTheme { LiveMusic(music) { OnkyoHome(data = data, music = it, controls = NowPlayingSource, tabs = tabs, onTab = onTab) } }
                HomeStyle.CDRIVE -> SkinNeutralTheme { LiveMusic(music) { CdHome(data = data, music = it, controls = NowPlayingSource, tabs = tabs, onTab = onTab) } }
                HomeStyle.GRAPHITE -> SkinNeutralTheme { GraphiteHome(data, music, NowPlayingSource) }
                HomeStyle.LAYERS -> SkinNeutralTheme { LayersHome(data) }
                else -> Unit
            }
        }
        else -> Unit
    }
}

/** Only the retro styles build [HomeData]; the standard and «Конструктор» homes have their own sources. */
internal fun buildsHomeData(style: HomeStyle): Boolean = style != HomeStyle.BRICKS && style != HomeStyle.STANDARD

/**
 * One flow builds HomeData off Main: the inputs are combined, sampled once a second, built and
 * compared there; the home recomposes only when a value on screen changed. The first value is
 * built from the current snapshot, so the home never opens blank.
 */
@Composable
private fun rememberHomeData(viewModel: DashboardViewModel, rng: HomeRangeViewModel): State<HomeData> {
    val dataFlow = remember(viewModel, rng) {
        homeDataFlow(
            viewModel.uiState, TrackingService.lastData,
            com.bydmate.app.fork.DriveModeSupport.supported, DayMileage.todayKm,
            combine(rng.consumption, rng.tankL, rng.capacityKwh, rng.reservePct, rng.tankCurve) { c, tank, cap, res, curve ->
                RangeInputs(model = c, tankL = tank, capacityKwh = cap, reservePct = res, tankCurve = curve)
            },
        )
    }
    val initial = remember(viewModel, rng) {
        HomeData.from(
            viewModel.uiState.value, TrackingService.lastData.value,
            com.bydmate.app.fork.DriveModeSupport.supported.value, DayMileage.todayKm.value,
            RangeInputs(
                model = rng.consumption.value, tankL = rng.tankL.value,
                capacityKwh = rng.capacityKwh.value, reservePct = rng.reservePct.value,
                tankCurve = rng.tankCurve.value,
            ),
        )
    }
    return dataFlow.collectAsStateWithLifecycle(initialValue = initial)
}

/**
 * The retro homes read the music as a value: this gives them the published state with its position
 * run to now, ticking once a second while a track plays (the source itself publishes only on change).
 */
@Composable
private fun LiveMusic(music: State<NowPlaying>, content: @Composable (NowPlaying) -> Unit) {
    val published = music.value
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, published.isPlaying) {
        if (!published.isPlaying) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = SystemClock.elapsedRealtime()
                delay(COUNTER_TICK_MS)
            }
        }
    }
    content(published.advancedTo(now))
}
