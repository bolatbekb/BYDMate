package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.visibleBricks
import com.bydmate.app.ui.home.bricks.BrickDeps
import com.bydmate.app.ui.home.bricks.BrickHost
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.LocalBricksPhev
import com.bydmate.app.ui.home.bricks.brickBounds
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.home.bricks.cellSize
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.EditOps
import com.bydmate.bricks.EditSession
import com.bydmate.bricks.Grid
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.sizeOf

/** The edit keys on a brick: 40 dp skin keys (ruling 18). */
private val KEY = 40.dp

/** How far the keys sit in from the brick's edge. */
private val KEY_INSET = 6.dp

/** A size the brick cannot take here is drawn this faint. */
private const val DISABLED_ALPHA = 0.35f

/** The cell lines of the edit grid: the card border at this alpha. */
private const val LINE_ALPHA = 0.30f

/**
 * The current page of [session] in edit mode: the cell lines behind, every brick wobbling, draggable,
 * with ✕, ⚙ and its S/M/L sizes. Every change goes to [onSession]; ⚙ calls [onSettings] with the id.
 */
@Composable
@Suppress("LongParameterList") // the session, the page's values and the home's parts, two callbacks
internal fun EditGrid(
    session: EditSession,
    values: Map<String, MetricValue?>,
    deps: BrickDeps,
    gap: Dp,
    onSession: (EditSession) -> Unit,
    onSettings: (String) -> Unit,
) {
    val now by rememberUpdatedState(session)
    val change by rememberUpdatedState(onSession)
    val page = session.current.pages.getOrNull(session.page) ?: return
    val isPhev = LocalBricksPhev.current
    val bricks = remember(page, isPhev) { visibleBricks(page, isPhev) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = cellSize(maxWidth.value, maxHeight.value)
        CellLines()
        for (b in bricks) {
            key(b.id) {
                EditableBrick(
                    brick = b,
                    box = brickBounds(b.rect, cell, gap.value),
                    cell = cell,
                    canLand = { r -> Grid.canPlace(now.current.pages[now.page], r, b.id) },
                    onDrop = { r ->
                        val next = EditOps.move(now.current, now.page, b.id, r.col, r.row)
                        if (next != null) change(now.apply(next))
                        next != null
                    },
                    content = { BrickHost(b, values, b.rect, deps) },
                    chrome = {
                        BrickChrome(
                            brick = b,
                            sizes = EditOps.availableSizes(session.current, session.page, b.id),
                            onRemove = { change(now.apply(EditOps.remove(now.current, now.page, b.id))) },
                            onSize = { s -> change(now.apply(EditOps.resize(now.current, now.page, b.id, s))) },
                            onSettings = { onSettings(b.id) },
                        )
                    },
                )
            }
        }
    }
}

/** The grid's cells, as thin lines in the card border colour, behind the bricks. */
@Composable
private fun CellLines() {
    val color = SkinState.palette.cardBorder.copy(alpha = LINE_ALPHA)
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 1.dp.toPx()
        val cw = size.width / Grid.COLS
        val ch = size.height / Grid.ROWS
        for (c in 0..Grid.COLS) drawLine(color, Offset(c * cw, 0f), Offset(c * cw, size.height), stroke)
        for (r in 0..Grid.ROWS) drawLine(color, Offset(0f, r * ch), Offset(size.width, r * ch), stroke)
    }
}

/** ✕ top-left, ⚙ top-right (not on the player: nothing to set), the S/M/L chips at the bottom centre. */
@Composable
@Suppress("LongParameterList") // the brick, its sizes and its three actions
private fun BrickChrome(
    brick: BrickInstance,
    sizes: Set<BrickSize>,
    onRemove: () -> Unit,
    onSize: (BrickSize) -> Unit,
    onSettings: () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(KEY_INSET)) {
        ChromeKey(Modifier.align(Alignment.TopStart), stringResource(R.string.bricks_edit_delete), onRemove) {
            Icons.Filled.Close
        }
        if (brick.typeId != BrickTypes.PLAYER) {
            ChromeKey(Modifier.align(Alignment.TopEnd), stringResource(R.string.bricks_edit_settings), onSettings) {
                Icons.Filled.Settings
            }
        }
        SizeChips(Modifier.align(Alignment.BottomCenter), sizeOf(brick.rect), sizes, onSize)
    }
}

/** One square edit key of the skin, with an icon. */
@Composable
private fun ChromeKey(modifier: Modifier, label: String, onClick: () -> Unit, icon: () -> ImageVector) {
    val p = SkinState.palette
    Card(
        onClick = onClick,
        modifier = modifier.size(KEY),
        shape = LocalBrickSkin.current.key,
        colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon(), contentDescription = label, tint = p.textPrimary, modifier = Modifier.size(22.dp))
        }
    }
}

/** S, M, L: the brick's own size in the accent, a size that does not fit here faint and off. */
@Composable
private fun SizeChips(modifier: Modifier, current: BrickSize?, sizes: Set<BrickSize>, onSize: (BrickSize) -> Unit) {
    val p = SkinState.palette
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (s in BrickSize.entries) {
            val on = s == current
            val can = s in sizes
            val color = if (on) p.accentGreen else p.textPrimary
            Card(
                onClick = { if (!on) onSize(s) },
                enabled = can,
                modifier = Modifier.size(KEY).alpha(if (can) 1f else DISABLED_ALPHA),
                shape = LocalBrickSkin.current.key,
                colors = CardDefaults.cardColors(
                    containerColor = p.cardSurface, contentColor = color,
                    disabledContainerColor = p.cardSurface, disabledContentColor = color,
                ),
                border = if (on) BorderStroke(2.dp, p.accentGreen) else null,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(sizeLabel(s)), style = brickText(color, FontWeight.Bold).copy(fontSize = 18.sp))
                }
            }
        }
    }
}

private fun sizeLabel(s: BrickSize): Int = when (s) {
    BrickSize.S -> R.string.bricks_size_s
    BrickSize.M -> R.string.bricks_size_m
    BrickSize.L -> R.string.bricks_size_l
}
