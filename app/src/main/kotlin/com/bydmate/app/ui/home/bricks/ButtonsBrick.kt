@file:Suppress("MatchingDeclarationName") // AppKey is the buttons brick's own app model

package com.bydmate.app.ui.home.bricks

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.bydmate.app.ui.home.RetroTab
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.ButtonRef
import com.bydmate.bricks.Buttons
import com.bydmate.bricks.SizeShape
import com.bydmate.bricks.shape
import com.bydmate.bricks.sizeOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An installed app as a key shows it: its name and its icon. */
internal class AppKey(val label: String, val icon: ImageBitmap)

/** Apps already looked up, by package; null: not installed. Shared by every buttons brick and the settings. */
private object AppKeys {
    private val known = HashMap<String, AppKey?>()

    @Synchronized fun cached(pkg: String): Pair<Boolean, AppKey?> = (pkg in known) to known[pkg]

    @Synchronized private fun put(pkg: String, key: AppKey?) { known[pkg] = key }

    /** Looks [pkg] up (PackageManager; call off Main) and remembers it; any failure counts as not installed. */
    fun load(context: Context, pkg: String): AppKey? {
        cached(pkg).let { (has, key) -> if (has) return key }
        val pm = context.packageManager
        val key = runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            AppKey(info.loadLabel(pm).toString(), info.loadIcon(pm).toBitmap(ICON_PX, ICON_PX).asImageBitmap())
        }.getOrNull()
        put(pkg, key)
        return key
    }
}

/**
 * The apps of [pkgs] as far as they are known: a package missing from the map is still being looked
 * up (off Main), a null value is an app that is not installed. Cached apps are there at once.
 */
@Composable
internal fun rememberAppKeys(pkgs: List<String>): Map<String, AppKey?> {
    val context = LocalContext.current
    val apps = remember(pkgs) {
        mutableStateOf(pkgs.mapNotNull { p -> AppKeys.cached(p).takeIf { it.first }?.let { p to it.second } }.toMap())
    }
    LaunchedEffect(pkgs) {
        apps.value = withContext(Dispatchers.IO) { pkgs.associateWith { AppKeys.load(context.applicationContext, it) } }
    }
    return apps.value
}

/**
 * The keys a buttons brick shows, in order: repeats count once, a tab not in [tabs] and an app known
 * not to be installed ([installed] false) are skipped, an app still being looked up (not in
 * [installed]) keeps its place as null; then cut to [capacity].
 */
internal fun buttonKeys(
    refs: List<ButtonRef>,
    tabs: Collection<String>,
    installed: Map<String, Boolean>,
    capacity: Int,
): List<ButtonRef?> = buildList {
    for (ref in refs.distinct()) {
        if (size >= capacity) break
        when (ref) {
            is ButtonRef.Tab -> if (ref.route in tabs) add(ref)
            is ButtonRef.App -> when (installed[ref.pkg]) {
                true -> add(ref)
                null -> add(null)
                false -> Unit
            }
        }
    }
}

/** One key of the brick: an app tab or an installed app. */
private sealed interface Key {
    data class Tab(val tab: RetroTab) : Key
    class App(val pkg: String, val app: AppKey) : Key
}

/**
 * The chosen app tabs and apps ([Buttons]) on the size's grid: icon and name, a tap opens the tab or
 * starts the app. Repeats count once, what does not fit the grid is not shown, and an app that is
 * not installed is skipped.
 */
@Composable
fun ButtonsBrick(instance: BrickInstance, deps: BrickDeps) {
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val (cols, rows) = Buttons.grid(size)
    // One-row sizes (1×1, 2×1, 3×1): the keys show only their icon (ruling 9).
    val labels = size.shape != SizeShape.TINY && size.shape != SizeShape.ROW
    val refs = remember(instance.settings.extra, deps.tabs) {
        Buttons.parse(instance.settings.extra, deps.tabs.map { it.route })
    }
    val pkgs = remember(refs) { refs.filterIsInstance<ButtonRef.App>().map { it.pkg }.distinct() }
    val apps = rememberAppKeys(pkgs)
    val keys = remember(refs, apps, deps.tabs) {
        buttonKeys(refs, deps.tabs.map { it.route }, apps.mapValues { it.value != null }, Buttons.capacity(size))
            .map { ref ->
                when (ref) {
                    is ButtonRef.Tab -> deps.tabs.firstOrNull { it.route == ref.route }?.let { Key.Tab(it) }
                    is ButtonRef.App -> apps[ref.pkg]?.let { Key.App(ref.pkg, it) }
                    null -> null
                }
            }
    }
    BrickCard {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(GAP)) {
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    for (c in 0 until cols) {
                        val cell = Modifier.weight(1f).fillMaxHeight()
                        when (val k = keys.getOrNull(r * cols + c)) {
                            is Key.Tab -> KeyButton(k.tab.label, labels, { deps.onTab(k.tab) }, cell) {
                                Icon(
                                    k.tab.icon, contentDescription = null,
                                    tint = SkinState.palette.accentGreen, modifier = Modifier.size(ICON),
                                )
                            }
                            is Key.App -> KeyButton(k.app.label, labels, { deps.launchApp(k.pkg) }, cell) {
                                Image(k.app.icon, contentDescription = null, modifier = Modifier.size(ICON))
                            }
                            null -> Box(cell)
                        }
                    }
                }
            }
        }
    }
}

/**
 * One key ([showLabel] false: the icon only): a skin Card inside the brick's card, so it takes the skin's nested look (for «Graphite» the
 * edge of a card in a Graphite card) on the raised key colour, in the skin's key corners.
 */
@Composable
private fun KeyButton(
    label: String,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    icon: @Composable ColumnScope.() -> Unit,
) {
    val p = SkinState.palette
    Card(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = LocalBrickSkin.current.key,
        colors = CardDefaults.cardColors(containerColor = p.cardSurfaceElevated, contentColor = p.textPrimary),
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            icon()
            if (showLabel) {
                FitText(
                    text = label,
                    style = brickText(p.textPrimary, FontWeight.Medium),
                    maxSize = 22f, minSize = 12f, modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

private val GAP = 8.dp
private val ICON = 28.dp
private const val ICON_PX = 96
