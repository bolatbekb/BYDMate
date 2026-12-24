package com.bydmate.app.ui.home.bricks.custom.navmap

import android.content.Context
import android.content.Intent
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bydmate.app.R
import com.bydmate.app.fork.navtile.AppTileSlot
import com.bydmate.app.fork.navtile.NavTileSession
import com.bydmate.app.ui.home.bricks.BrickCard
import com.bydmate.app.ui.home.bricks.LocalBrickEditing
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.NavMapShown
import com.bydmate.bricks.appTileApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Whether the page this brick is on is the one on screen (the home's pager settled on it, no edit session). */
internal val LocalBrickPageActive: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** The live app tiles of the saved layout ([com.bydmate.bricks.NavMap.liveBrickIds]); empty: none. */
internal val LocalAppTileLive: ProvidableCompositionLocal<Set<String>> = compositionLocalOf { emptySet() }

/** Saves the app picked in a tile's grid (brick id, package) into the saved layout; null: nothing can be saved here. */
internal val LocalAppTilePick: ProvidableCompositionLocal<((String, String) -> Unit)?> = compositionLocalOf { null }

/**
 * Where the live app tiles are on screen (root coordinates, by brick id): a one-finger long press there is the app's,
 * not the editor's, and two fingers there turn the page (owner 2026-12-24). fork-local.
 */
internal object AppTileZones {
    private val zones = mutableStateMapOf<String, Rect>()

    fun put(id: String, r: Rect) {
        zones[id] = r
    }

    fun remove(id: String) {
        zones.remove(id)
    }

    fun contains(p: Offset): Boolean = zones.values.any { it.contains(p) }
}

/**
 * «Приложение» (owner 2026-12-24; was «Карта навигатора»): any app, live, on a full-height tile. The live copies are the
 * first two of the saved layout, on the page on screen, outside the editor; every other copy, the editor, the catalog
 * and the settings preview show a still placeholder. A live tile with no app yet shows the app grid; a tap opens the
 * app and the tile keeps it. Over the picture, while it is not live, the reason and «Открыть» / «Повторить».
 */
@Composable
internal fun NavMapBrick(instance: BrickInstance) {
    val context = LocalContext.current
    val navigator = remember(context) { NavTileSession.author(context.applicationContext).navigatorPackage() }
    val pkg = appTileApp(instance.settings.extra, navigator)
    val liveIds = LocalAppTileLive.current
    val editing = LocalBrickEditing.current
    val live = !editing && LocalBrickPageActive.current && instance.id in liveIds
    val slots by NavTileSession.slots.collectAsStateWithLifecycle()
    BrickCard {
        when {
            // not saved yet (the catalog, templates, previews): nothing can be picked, nothing runs
            live && pkg == null && LocalAppTilePick.current == null -> AppTileNote(null, stringResource(R.string.navtile_preview), null) {}
            live && pkg == null -> AppGrid(instance.id, slots.values.map { it.pkg }.toSet(), navigator)
            live -> {
                val slot = slots[instance.id]
                when {
                    slot != null && slot.pkg == pkg -> AppTileLive(instance.id, slot)
                    slots.values.any { it.pkg == pkg } -> AppTileNote(pkg, stringResource(R.string.navtile_in_other_tile), null) {}
                    else -> AppTileNote(pkg, stringResource(R.string.navtile_opening), null) {}
                }
            }
            pkg == null -> AppTileNote(null, stringResource(R.string.navtile_pick_after_done), null) {}
            // a third tile on the home: only the first two are live
            !editing && LocalBrickPageActive.current && instance.id !in liveIds ->
                AppTileNote(pkg, stringResource(R.string.navtile_max_two), null) {}
            else -> AppTileNote(pkg, stringResource(R.string.navtile_preview), null) {}
        }
    }
}

@Composable
private fun AppTileLive(brickId: String, slot: AppTileSlot) {
    val app = LocalContext.current.applicationContext
    val state by slot.state.collectAsStateWithLifecycle()
    // On screen = the page shown and BYDMate started: started again → the surface is set again, fresh frames come.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, slot) {
        val watch = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> slot.onVisible(app)
                Lifecycle.Event.ON_STOP -> slot.onHidden(app)
                else -> Unit
            }
        }
        lifecycle.addObserver(watch) // replays ON_START when already started
        onDispose {
            lifecycle.removeObserver(watch)
            slot.onHidden(app)
        }
    }
    DisposableEffect(brickId) { onDispose { AppTileZones.remove(brickId) } }
    Box(Modifier.fillMaxSize().onGloballyPositioned { AppTileZones.put(brickId, it.boundsInRoot()) }) {
        AndroidView(factory = { appTexture(it, app, slot) }, modifier = Modifier.fillMaxSize())
        if (state != NavMapShown.LIVE) {
            val (text, button) = when (state) {
                NavMapShown.NOT_RUNNING -> R.string.navtile_not_running to R.string.navtile_open
                NavMapShown.OPENING -> R.string.navtile_opening to null
                NavMapShown.ON_CLUSTER -> R.string.navtile_on_cluster to null
                NavMapShown.IN_SPLIT -> R.string.navtile_in_split to null
                NavMapShown.FAILED -> R.string.navtile_failed to R.string.navtile_retry
                NavMapShown.LIVE -> R.string.navtile_preview to null
            }
            AppTileNote(slot.pkg, stringResource(text), button?.let { stringResource(it) }) { slot.open() }
        }
    }
}

/**
 * The TextureView showing the tile's texture, sized to the view once laid out; a size the tile has only for a moment
 * keeps the current one. Its frames are counted for the black-tile check. Every touch goes to the app; the page does
 * not swipe under one finger. Two fingers are watched by the home ([com.bydmate.app.ui.home.bricks.edit.longPressAnywhere]):
 * a page turn or the editor's long press takes the gesture, and the app gets a cancel.
 */
@android.annotation.SuppressLint("ClickableViewAccessibility") // the touches are the app's, not a click
private fun appTexture(context: Context, app: Context, slot: AppTileSlot): TextureView = TextureView(context).apply {
    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = Unit
        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit

        // ours is kept for the next view
        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = !slot.keeps(st)
        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = slot.onFrame()
    }
    val switchTo: (SurfaceTexture) -> Unit = { st -> if (surfaceTexture !== st) setSurfaceTexture(st) }
    addOnAttachStateChangeListener(object : android.view.View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: android.view.View) {
            slot.onNewTexture = switchTo
        }

        override fun onViewDetachedFromWindow(v: android.view.View) {
            if (slot.onNewTexture === switchTo) slot.onNewTexture = null
        }
    })
    addOnLayoutChangeListener { v, l, t, r, b, _, _, _, _ ->
        val w = r - l
        val h = b - t
        if (w > 0 && h > 0) {
            val st = slot.texture(app, w, h)
            val view = v as TextureView
            if (view.surfaceTexture !== st) view.setSurfaceTexture(st)
        }
    }
    setOnTouchListener { v, ev ->
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) v.parent?.requestDisallowInterceptTouchEvent(true)
        slot.touch(ev)
        true
    }
}

/** One app of the grid: its package, label and icon. */
private class LaunchApp(val pkg: String, val label: String, val icon: ImageBitmap?)

/** The apps a launcher shows (their first launcher activity), by label; BYDMate itself left out. */
private fun launchApps(context: Context): List<LaunchApp> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return runCatching { pm.queryIntentActivities(intent, 0) }.getOrDefault(emptyList())
        .distinctBy { it.activityInfo.packageName }
        .filter { it.activityInfo.packageName != context.packageName }
        .map { ri ->
            val icon = runCatching { ri.loadIcon(pm).toBitmap(ICON_PX, ICON_PX).asImageBitmap() }.getOrNull()
            LaunchApp(ri.activityInfo.packageName, ri.loadLabel(pm).toString(), icon)
        }
        .sortedBy { it.label.lowercase() }
}

/**
 * The app grid of a tile with no app yet: a tap saves the app into the tile (the session then opens it). An app
 * already in the other tile is dimmed and cannot be picked; the cluster's navigator carries its mark.
 */
@Composable
private fun AppGrid(brickId: String, taken: Set<String>, navigator: String) {
    val context = LocalContext.current
    val p = SkinState.palette
    val pick = LocalAppTilePick.current
    var apps by remember { mutableStateOf<List<LaunchApp>?>(null) }
    LaunchedEffect(context) { apps = withContext(Dispatchers.IO) { launchApps(context.applicationContext) } }
    Column(Modifier.fillMaxSize().background(p.cardSurface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.navtile_pick_title), style = brickText(p.textPrimary, FontWeight.SemiBold).copy(fontSize = 20.sp))
        val list = apps
        if (list != null && list.isEmpty()) {
            Text(stringResource(R.string.navtile_no_apps), style = brickText(p.textMuted, FontWeight.Normal).copy(fontSize = 16.sp))
        }
        LazyVerticalGrid(GridCells.Adaptive(GRID_CELL_DP.dp), Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(list.orEmpty(), key = { it.pkg }) { a ->
                val busy = a.pkg in taken
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).alpha(if (busy) DIM else 1f)
                        .clickable(enabled = !busy && pick != null) { pick?.invoke(brickId, a.pkg) }
                        .padding(6.dp),
                ) {
                    AppIcon(a.icon, ICON_DP)
                    Text(
                        a.label, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        style = brickText(p.textPrimary, FontWeight.Normal).copy(fontSize = 14.sp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val mark = when {
                        busy -> R.string.navtile_taken
                        a.pkg == navigator -> R.string.navtile_cluster_mark
                        else -> null
                    }
                    if (mark != null) {
                        Text(stringResource(mark), maxLines = 1, style = brickText(p.accentTeal, FontWeight.Medium).copy(fontSize = 12.sp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AppIcon(icon: ImageBitmap?, sizeDp: Int) {
    if (icon != null) {
        Image(icon, contentDescription = null, modifier = Modifier.size(sizeDp.dp))
    } else {
        Icon(
            painterResource(R.drawable.bricks_nav_straight), contentDescription = null, tint = SkinState.palette.accentTeal,
            modifier = Modifier.size(sizeDp.dp),
        )
    }
}

/** The placeholder: the app's icon and name ([pkg]; null — none chosen), [text], and a [button] calling [onButton]. */
@Composable
private fun AppTileNote(pkg: String?, text: String, button: String?, onButton: () -> Unit) {
    val p = SkinState.palette
    val context = LocalContext.current
    var app by remember { mutableStateOf<LaunchApp?>(null) }
    LaunchedEffect(pkg) { app = if (pkg == null) null else withContext(Dispatchers.IO) { appInfo(context.applicationContext, pkg) } }
    Box(Modifier.fillMaxSize().background(p.cardSurface), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            AppIcon(app?.icon, NOTE_ICON_DP)
            Text(
                (app?.label ?: stringResource(R.string.bricks_title_navmap)).uppercase(),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = brickText(p.textMuted, FontWeight.SemiBold).copy(fontSize = 13.sp, letterSpacing = 2.sp),
            )
            Text(text, textAlign = TextAlign.Center, style = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = 20.sp))
            if (button != null) {
                Text(
                    button,
                    style = brickText(p.accentTeal, FontWeight.SemiBold).copy(fontSize = 18.sp),
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(p.accentTeal.copy(alpha = 0.12f))
                        .clickable(onClick = onButton).padding(horizontal = 22.dp, vertical = 10.dp),
                )
            }
        }
    }
}

private fun appInfo(context: Context, pkg: String): LaunchApp? = runCatching {
    val pm = context.packageManager
    val ai = pm.getApplicationInfo(pkg, 0)
    LaunchApp(pkg, pm.getApplicationLabel(ai).toString(), pm.getApplicationIcon(ai).toBitmap(ICON_PX, ICON_PX).asImageBitmap())
}.getOrNull()

private const val ICON_PX = 128
private const val ICON_DP = 64
private const val NOTE_ICON_DP = 56
private const val GRID_CELL_DP = 110
private const val DIM = 0.35f
