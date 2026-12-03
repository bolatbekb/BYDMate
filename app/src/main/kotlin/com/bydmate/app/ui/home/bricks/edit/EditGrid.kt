package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.fork.bricks.visibleBricks
import com.bydmate.app.ui.home.bricks.BrickBox
import com.bydmate.app.ui.home.bricks.BrickDeps
import com.bydmate.app.ui.home.bricks.BrickHost
import com.bydmate.app.ui.home.bricks.CellSize
import com.bydmate.app.ui.home.bricks.LocalBrickEditing
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.LocalBricksPhev
import com.bydmate.app.ui.home.bricks.brickBounds
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.home.bricks.brickTitleRes
import com.bydmate.app.ui.home.bricks.cellSize
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.CellRect
import com.bydmate.bricks.EditOps
import com.bydmate.bricks.EditSession
import com.bydmate.bricks.Gaps
import com.bydmate.bricks.Grid
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.Push
import com.bydmate.bricks.preview

/** The touch target of every edit key (ruling 18: 40 dp keys). */
private val KEY = 40.dp

/** The drawn face of ✕ and ⚙, in the middle of its [KEY] touch target. */
private val KEY_FACE = 32.dp

/**
 * How far the keys stand past the brick's top edge: half the 12 dp gap between bricks, so a key never
 * reaches a neighbour's box and a neighbour never takes its taps.
 */
private val KEY_OVERHANG = 6.dp

/** The space between ✕ and ⚙ in the middle of the top edge. */
private val KEY_SPACING = 8.dp

/** The cell lines of the edit grid: the card border at this alpha. */
private const val LINE_ALPHA = 0.30f

/** A gap's box: the accent at this alpha (Task 12). */
private const val GAP_FILL_ALPHA = 0.08f

/** The dashes of a gap's border. */
private val DASH_ON = 6.dp
private val DASH_OFF = 4.dp

/** How long the finger holds a drop cell before the bricks it would push glide aside. */
private const val PUSH_PREVIEW_DELAY_MS = 150L

/** A brick this car does not show is drawn this faint in edit mode. */
private const val HIDDEN_ALPHA = 0.35f

/**
 * The current page of [session] in edit mode: the cell lines behind, a «＋» box on every gap a brick
 * fits ([onGap] with the gap; every gap fits 1×1, so every gap has one), every brick wobbling, draggable,
 * resizable by its four corner handles, with ✕ and ⚙ in the middle of its top edge (⚙ at the bottom on a
 * brick one cell wide). A brick
 * this car does not show (PHEV-only on an EV) is a faint placeholder with its ✕: it holds its cells.
 * Every change goes to [onSession]; ⚙ calls [onSettings] with the id.
 */
@Composable
@Suppress("LongParameterList") // the session, the page's values and the home's parts, three callbacks
internal fun EditGrid(
    session: EditSession,
    values: Map<String, MetricValue?>,
    deps: BrickDeps,
    gap: Dp,
    onSession: (EditSession) -> Unit,
    onSettings: (String) -> Unit,
    onGap: (CellRect) -> Unit,
) {
    val now by rememberUpdatedState(session)
    val change by rememberUpdatedState(onSession)
    val page = session.current.pages.getOrNull(session.page) ?: return
    val isPhev = LocalBricksPhev.current
    val bricks = remember(page, isPhev) { visibleBricks(page, isPhev) }
    val hidden = remember(page, bricks) { page.bricks - bricks.toSet() }
    val gaps = remember(page) { Gaps.emptyAreas(page).filter { Gaps.fittingSizes(it).isNotEmpty() } }
    // The brick dragged and the cells it is over, live; the same once held PUSH_PREVIEW_DELAY_MS; the push shown.
    var hover by remember { mutableStateOf<Pair<String, CellRect>?>(null) }
    var settled by remember { mutableStateOf<Pair<String, CellRect>?>(null) }
    LaunchedEffect(hover) { settleHover(hover, PUSH_PREVIEW_DELAY_MS) { settled = it } }
    val shown = shownHover(hover, settled)
    // Taken from the page itself, so a drop that lands is never drawn with a preview of the old page.
    val preview = remember(page, shown) { shown?.let { (id, to) -> Push.preview(page, id, to) } ?: emptyMap() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cell = cellSize(maxWidth.value, maxHeight.value)
        CellLines()
        for (area in gaps) {
            key("gap", area) { GapBox(brickBounds(area, cell, gap.value)) { onGap(area) } }
        }
        for (b in hidden) {
            key(b.id) {
                HiddenBrick(b, brickBounds(b.rect, cell, gap.value), preview[b.id], cell) {
                    change(now.apply(EditOps.remove(now.current, now.page, b.id)))
                }
            }
        }
        for (b in bricks) {
            key(b.id) {
                EditableBrick(
                    brick = b,
                    box = brickBounds(b.rect, cell, gap.value),
                    cell = cell,
                    canLand = { r -> Push.plan(now.current.pages[now.page], b.id, r) != null },
                    onDrop = { r ->
                        val next = EditOps.movePushing(now.current, now.page, b.id, r.col, r.row)
                        if (next != null) change(now.apply(next))
                        next != null
                    },
                    onHover = { r -> hover = r?.let { b.id to it } },
                    pushedTo = preview[b.id],
                    snap = { anchor, w, h -> EditOps.snapAnchored(now.current, now.page, b.id, anchor, w, h) },
                    onResize = { s, anchor ->
                        change(now.apply(EditOps.resizeAnchored(now.current, now.page, b.id, s, anchor)))
                    },
                    content = { CompositionLocalProvider(LocalBrickEditing provides true) { BrickHost(b, values, b.rect, deps) } },
                    chrome = {
                        BrickChrome(
                            brick = b,
                            onRemove = { change(now.apply(EditOps.remove(now.current, now.page, b.id))) },
                            onSettings = { onSettings(b.id) },
                        )
                    },
                )
            }
        }
    }
}

/** A gap a brick fits: the accent at [GAP_FILL_ALPHA], a dashed card border, «＋» in the middle; a tap adds there. */
@Composable
private fun GapBox(box: BrickBox, onClick: () -> Unit) {
    val p = SkinState.palette
    val shape = LocalBrickSkin.current.card
    Box(
        Modifier.offset(box.x.dp, box.y.dp).size(box.w.dp, box.h.dp)
            .clip(shape)
            .background(p.accentGreen.copy(alpha = GAP_FILL_ALPHA))
            .drawBehind {
                val outline = shape.createOutline(size, layoutDirection, this)
                drawOutline(
                    outline, p.cardBorder,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON.toPx(), DASH_OFF.toPx())),
                    ),
                )
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text("＋", style = brickText(p.textMuted, FontWeight.Light).copy(fontSize = 48.sp))
    }
}

/**
 * A brick this car does not show, in edit mode only: the skin card at [HIDDEN_ALPHA] with the brick's
 * title, and its ✕ ([onRemove]), so the user sees what holds the cells and can free them. A drag
 * pushes it like any brick: it stands shifted to [pushedTo] (cells of [cell]) while previewed.
 */
@Composable
private fun HiddenBrick(
    brick: BrickInstance,
    box: BrickBox,
    pushedTo: CellRect?,
    cell: CellSize,
    onRemove: () -> Unit,
) {
    val p = SkinState.palette
    val density = LocalDensity.current.density
    val shift = rememberPushShift(brick.rect, pushedTo, CellSize(cell.w * density, cell.h * density))
    Box(
        Modifier.offset(box.x.dp, box.y.dp).size(box.w.dp, box.h.dp).graphicsLayer {
            val pushed = shift()
            translationX = pushed.x
            translationY = pushed.y
        },
    ) {
        Card(
            modifier = Modifier.fillMaxSize().alpha(HIDDEN_ALPHA),
            shape = LocalBrickSkin.current.card,
            colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textMuted),
        ) {
            Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    brick.settings.title ?: stringResource(brickTitleRes(brick.typeId)),
                    style = brickText(p.textMuted, FontWeight.Medium).copy(fontSize = 22.sp),
                    maxLines = 1,
                )
            }
        }
        Box(Modifier.fillMaxSize()) {
            TopKeys { ChromeKey(stringResource(R.string.bricks_edit_delete), onRemove) { Icons.Filled.Close } }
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

/**
 * ✕ and ⚙ (not on the player: nothing to set) side by side in the middle of the top edge, a little
 * past it: the four corners belong to the resize handles. A brick one cell wide has no room for both
 * up there (ruling 12): ✕ stays at the top, ⚙ goes to the middle of the bottom edge.
 */
@Composable
private fun BrickChrome(brick: BrickInstance, onRemove: () -> Unit, onSettings: () -> Unit) {
    val settings: @Composable () -> Unit = {
        if (brick.typeId != BrickTypes.PLAYER) {
            ChromeKey(stringResource(R.string.bricks_edit_settings), onSettings) { Icons.Filled.Settings }
        }
    }
    val narrow = brick.rect.w == 1
    Box(Modifier.fillMaxSize()) {
        TopKeys {
            ChromeKey(stringResource(R.string.bricks_edit_delete), onRemove) { Icons.Filled.Close }
            if (!narrow) settings()
        }
        if (narrow) EdgeKeys(Alignment.BottomCenter, settings)
    }
}

/** The edit keys in a row, centred on the brick's top edge and [KEY_OVERHANG] past it. */
@Composable
private fun BoxScope.TopKeys(keys: @Composable () -> Unit) = EdgeKeys(Alignment.TopCenter, keys)

/** The edit keys in a row, centred on the brick's top or bottom edge ([at]) and [KEY_OVERHANG] past it. */
@Composable
private fun BoxScope.EdgeKeys(at: Alignment, keys: @Composable () -> Unit) {
    Row(
        Modifier.align(at).offset(y = if (at == Alignment.TopCenter) -KEY_OVERHANG else KEY_OVERHANG),
        horizontalArrangement = Arrangement.spacedBy(KEY_SPACING),
    ) { keys() }
}

/** One edit key: a [KEY] touch target with a solid [KEY_FACE] skin key in its middle, an icon on it. */
@Composable
private fun ChromeKey(label: String, onClick: () -> Unit, icon: () -> ImageVector) {
    Box(
        Modifier.size(KEY)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = KEY / 2),
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        SolidKey(Modifier.size(KEY_FACE)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(icon(), contentDescription = label, tint = SkinState.palette.textPrimary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

/**
 * The skin key [LocalBrickSkin] shape in the raised colour at full opacity: the plain colour under the
 * skin card keeps it solid where the skin's card is see-through.
 */
@Composable
private fun SolidKey(modifier: Modifier, content: @Composable () -> Unit) {
    val p = SkinState.palette
    val shape = LocalBrickSkin.current.key
    val solid = p.cardSurfaceElevated.copy(alpha = 1f)
    Card(
        modifier = modifier.background(solid, shape),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = solid, contentColor = p.textPrimary),
    ) { content() }
}

