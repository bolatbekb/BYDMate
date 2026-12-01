package com.bydmate.app.ui.home.bricks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bydmate.app.ui.home.RetroTab
import com.bydmate.app.ui.home.graphite.FitText
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Columns and rows for [count] buttons in an area [w] x [h] cells: one row fills the width, otherwise the grid
 * follows the area's shape. Nothing to show gives (0, 0).
 */
internal fun buttonsGrid(count: Int, w: Int, h: Int): Pair<Int, Int> {
    if (count <= 0) return 0 to 0
    val cols = if (h <= 1) min(count, maxOf(w, 1))
    else ceil(sqrt(count * w / h.toDouble())).toInt().coerceIn(1, count)
    return cols to ceil(count / cols.toDouble()).toInt()
}

/** The app's tabs as a grid of buttons: icon and name, a tap opens the tab. */
@Composable
fun ButtonsBrick(instance: BrickInstance, deps: BrickDeps) {
    val tabs = deps.tabs
    val (cols, rows) = buttonsGrid(tabs.size, instance.rect.w, instance.rect.h)
    BrickCard {
        Column(Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(GAP)) {
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(GAP)) {
                    for (c in 0 until cols) {
                        val tab = tabs.getOrNull(r * cols + c)
                        if (tab != null) {
                            TabButton(tab, { deps.onTab(tab) }, Modifier.weight(1f).fillMaxHeight())
                        } else {
                            Box(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * One tab as a key: a skin Card inside the brick's card, so it takes the skin's nested look (for «Graphite»
 * the edge of a card in a Graphite card) on the raised key colour, in the skin's key corners.
 */
@Composable
private fun TabButton(tab: RetroTab, onClick: () -> Unit, modifier: Modifier) {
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
            Icon(tab.icon, contentDescription = null, tint = p.accentGreen, modifier = Modifier.size(28.dp))
            FitText(
                text = tab.label,
                style = brickText(p.textPrimary, FontWeight.Medium),
                maxSize = 22f, minSize = 12f, modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

private val GAP = 8.dp
