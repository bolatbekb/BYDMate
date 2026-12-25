package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.BrickDeps
import com.bydmate.app.ui.home.bricks.BrickHost
import com.bydmate.app.ui.home.bricks.CellSize
import com.bydmate.app.ui.home.bricks.LocalBrickEditing
import com.bydmate.app.ui.home.bricks.LocalBrickSkin
import com.bydmate.app.ui.home.bricks.brickBounds
import com.bydmate.app.ui.home.bricks.brickText
import com.bydmate.app.ui.home.bricks.brickTitleRes
import com.bydmate.app.ui.home.bricks.metricLabelRes
import com.bydmate.app.ui.skin.Card
import com.bydmate.app.ui.theme.SkinState
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.MetricValue
import com.bydmate.bricks.NavMap
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.SettingsOps
import com.bydmate.bricks.sizeOf

/** The brick types that draw no caption, so their panel has no caption field. */
private val NO_CAPTION = setOf(BrickTypes.CLOCK, BrickTypes.WEATHER, BrickTypes.CLUSTER, BrickTypes.TWO_ENERGIES, BrickTypes.GRAPHITE, BrickTypes.NAV_MAP)

/** The settings panel takes 5/12 of the grid's width, never less than this (ruling 18). */
internal val SETTINGS_MIN_W = 360.dp
internal const val SETTINGS_SHARE = 5f / 12f

/** A caption is cut to this many characters (as [SettingsOps.setTitle] does). */
private const val TITLE_MAX = 40

/** The small square keys of a settings row (check, ★, ▲, ▼, ✕). */
private val ROW_KEY = 44.dp

/**
 * The settings of one brick (ruling 18), a skin card filling [modifier]'s place on the right of the
 * grid: a live preview (the brick at its real cell size, [cell] and [gap] as on the grid, scaled to the
 * panel's width; [values] from the page on screen, read by the preview alone so their updates recompose
 * only it), the caption, then by type the metrics of a group (none for a brick with fixed parts, only a note),
 * the one metric of a single brick, or the keys of a buttons brick, and «Закрыть» ([onClose]).
 * Every change goes to [onChange] at once, so the brick on the grid changes with the preview.
 */
@Composable
@Suppress("LongParameterList") // the brick, the car, what the preview draws with, the grid's cell, callbacks
internal fun SettingsPanel(
    instance: BrickInstance,
    isPhev: Boolean,
    cellDiag: Boolean,
    values: () -> Map<String, MetricValue?>,
    deps: BrickDeps,
    cell: CellSize,
    gap: Dp,
    onChange: (BrickSettings) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    others: () -> List<BrickInstance> = { emptyList() },
    onDesign: (String) -> Unit = {},
) {
    val p = SkinState.palette
    val size = sizeOf(instance.rect) ?: BrickSize.M
    val spec = BrickTypes.byId(instance.typeId)
    Card(
        // The panel takes its own taps, so they do not reach the grid under it.
        modifier = modifier.clickable(remember { MutableInteractionSource() }, indication = null) {},
        shape = LocalBrickSkin.current.card,
        colors = CardDefaults.cardColors(containerColor = p.cardSurface, contentColor = p.textPrimary),
        border = sidePanelBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = SIDE_PANEL_ELEVATION),
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                // the preview's room: at most a share of the panel's height, so the brick's settings show under it
                val previewMaxH = maxHeight * PREVIEW_MAX_SHARE
                LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item(key = "preview") { SettingsPreview(instance, values, deps, cell, gap, previewMaxH) }
                    // The clock, the weather, the cluster, «Две энергии», «Graphite» and the navigator's map draw no caption, so they have no caption field.
                    if (instance.typeId !in NO_CAPTION) {
                        item(key = "title") { TitleField(instance, onChange) }
                    }
                    // The dial faces: only the tacho bricks offer more than one design (ruling: owner wants variants).
                    if (spec != null && spec.designs.size > 1) {
                        item(key = "design") { DesignField(instance, spec, onDesign) }
                    }
                    when {
                        // a custom brick whose parts are its design (the cluster): nothing to switch, only why
                        spec?.fixedParts == true -> item(key = "fixed") { RowNote(stringResource(R.string.bricks_cluster_fixed_parts)) }
                        instance.typeId == BrickTypes.SINGLE -> singleMetricItems(instance, isPhev, cellDiag, size, onChange)
                        instance.typeId == BrickTypes.BUTTONS -> buttonsItems(instance, deps, size, onChange)
                        instance.typeId == BrickTypes.CLOCK -> clockItems(instance, onChange)
                        instance.typeId == BrickTypes.WEATHER -> weatherItems(instance, onChange)
                        instance.typeId == BrickTypes.PHOTOS -> photoItems(instance, others, onChange)
                        instance.typeId == BrickTypes.GRAPHITE -> graphiteTileItems(instance, onChange)
                        instance.typeId == BrickTypes.CLIMATE_KEYS -> climateKeysItems(instance, size, onChange)
                        instance.typeId == BrickTypes.NAV_MAP -> {
                            item(key = "navGiveBack") { NavMapSwitchRow(instance, NavMap.KEY_ALWAYS, R.string.navtile_giveback_title, R.string.navtile_giveback_desc, onChange, inverted = true) }
                            item(key = "navAuto") { NavMapSwitchRow(instance, NavMap.KEY_AUTO, R.string.navtile_auto_title, R.string.navtile_auto_desc, onChange) }
                            item(key = "navApp") { com.bydmate.app.ui.home.bricks.custom.navmap.AppTileChangeRow(instance, onChange) }
                        }
                        spec != null && spec.metrics.isNotEmpty() ->
                            groupMetricItems(instance, spec, isPhev, cellDiag, size, onChange)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                EditTextKey(stringResource(R.string.bricks_set_close), accent = true, onClick = onClose)
            }
        }
    }
}

/**
 * The brick drawn at its real size on the grid, scaled down to fit the panel's width and [maxH] (never up), with
 * a cover that takes the taps of its own keys (player, buttons).
 */
@Composable
@Suppress("LongParameterList") // the brick, what it draws with, the grid's cell, the room
private fun SettingsPreview(
    instance: BrickInstance,
    values: () -> Map<String, MetricValue?>,
    deps: BrickDeps,
    cell: CellSize,
    gap: Dp,
    maxH: Dp,
) {
    val box = brickBounds(instance.rect, cell, gap.value)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = previewScale(box.w, box.h, maxWidth.value, maxH.value)
        Box(Modifier.fillMaxWidth().height((box.h * scale).dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.requiredSize(box.w.dp, box.h.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            ) {
                CompositionLocalProvider(LocalBrickEditing provides true) { BrickHost(instance, values(), instance.rect, deps) }
            }
            Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, indication = null) {})
        }
    }
}

/** «Подпись»: the brick's own caption; empty is the default one, shown as the placeholder. */
@Composable
private fun TitleField(instance: BrickInstance, onChange: (BrickSettings) -> Unit) {
    val s = instance.settings
    // The text as typed: the stored caption is trimmed, the field keeps what the finger wrote.
    var text by remember(instance.id) { mutableStateOf(s.title.orEmpty()) }
    val default = when (instance.typeId) {
        BrickTypes.SINGLE -> s.metrics.firstOrNull()?.let { Metrics.byKey(it) }
            ?.let { stringResource(metricLabelRes(it.key)) }
            ?: stringResource(R.string.bricks_title_single)
        BrickTypes.PHOTOS -> stringResource(R.string.bricks_photos_default_title)
        else -> stringResource(brickTitleRes(instance.typeId))
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(stringResource(R.string.bricks_set_title))
        SkinField(text, placeholder = default) {
            text = it.take(TITLE_MAX)
            onChange(SettingsOps.setTitle(instance.settings, text))
        }
    }
}

/**
 * The design of a brick, as a row of chips; the current one in the accent. For a tacho brick it is the
 * dial face («Вид циферблата»); for the tyres brick the whole-tile view («Оформление»: Схема / Сетка).
 */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun DesignField(instance: BrickInstance, spec: BrickTypeSpec, onDesign: (String) -> Unit) {
    val current = instance.designId
    val tyres = instance.typeId == BrickTypes.TYRES
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(stringResource(if (tyres) R.string.bricks_set_appearance else R.string.bricks_set_dial))
        FlowRow(
            Modifier.fillMaxWidth().padding(start = 52.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (d in spec.designs) {
                val name = if (tyres) tyresViewNameRes(d.id) else dialDesignNameRes(d.id)
                EditTextKey(stringResource(name), accent = d.id == current) {
                    if (d.id != current) onDesign(d.id)
                }
            }
        }
    }
}

/** A section's header in the panel. */
@Composable
internal fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = brickText(SkinState.palette.textMuted, FontWeight.SemiBold).copy(fontSize = 18.sp),
        modifier = modifier.padding(top = 8.dp),
    )
}

/** A line of text in the panel: [muted] for what is off. */
@Composable
internal fun RowLabel(text: String, modifier: Modifier = Modifier, muted: Boolean = false) {
    val p = SkinState.palette
    Text(
        text,
        style = brickText(if (muted) p.textMuted else p.textPrimary, FontWeight.Medium).copy(fontSize = 18.sp),
        maxLines = 2,
        modifier = modifier,
    )
}

/** A small note under a row, in the muted colour. */
@Composable
internal fun RowNote(text: String) {
    Text(text, style = brickText(SkinState.palette.textMuted, FontWeight.Normal).copy(fontSize = 15.sp))
}

/**
 * A one-line text field in the skin's colours: filled with the card's raised colour (as the row keys),
 * edged with its border, or [error] in the skin's red; the [placeholder] muted while it is empty.
 */
@Composable
internal fun SkinField(
    text: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    error: Boolean = false,
    number: Boolean = false,
    onText: (String) -> Unit,
) {
    val p = SkinState.palette
    val shape = LocalBrickSkin.current.key
    BasicTextField(
        value = text,
        onValueChange = onText,
        singleLine = true,
        textStyle = brickText(p.textPrimary, FontWeight.Medium).copy(fontSize = 18.sp),
        cursorBrush = SolidColor(p.accentGreen),
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        modifier = modifier.fillMaxWidth().height(EDIT_KEY_H)
            .background(p.cardSurfaceElevated, shape)
            .border(if (error) 2.dp else 1.dp, if (error) p.socRed else p.cardBorder, shape),
        decorationBox = { inner ->
            Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) {
                    Text(
                        placeholder,
                        style = brickText(p.textMuted, FontWeight.Normal).copy(fontSize = 18.sp),
                        maxLines = 1,
                    )
                }
                inner()
            }
        },
    )
}

/** A small square key of a settings row with an icon; [on] colours it in the accent; off it is faint. */
@Composable
internal fun RowKey(
    icon: ImageVector,
    label: String,
    on: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val p = SkinState.palette
    val color = if (on) p.accentGreen else p.textPrimary
    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(ROW_KEY).alpha(if (enabled) 1f else EDIT_OFF_ALPHA),
        shape = LocalBrickSkin.current.key,
        colors = CardDefaults.cardColors(
            containerColor = p.cardSurfaceElevated, contentColor = color,
            disabledContainerColor = p.cardSurfaceElevated, disabledContentColor = color,
        ),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(24.dp))
        }
    }
}

/**
 * A switch of the app tile (`extra[key]` = «1»): «Запускать сразу»; [inverted] shows the opposite — «Отдавать системе»
 * is checked while «always» (KEY_ALWAYS) is off.
 */
@Composable
@Suppress("LongParameterList") // the tile, its key, two texts, the change and the inversion
private fun NavMapSwitchRow(
    instance: BrickInstance, key: String, title: Int, desc: Int, onChange: (BrickSettings) -> Unit, inverted: Boolean = false,
) {
    val s = instance.settings
    val set = s.extra[key] == "1"
    val on = set != inverted
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RowKey(if (on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank, stringResource(title), on = on) {
                onChange(s.copy(extra = s.extra + (key to if (set) "0" else "1")))
            }
            RowLabel(stringResource(title), Modifier.weight(1f))
        }
        RowNote(stringResource(desc))
    }
}

/** The side panels of the editor (a brick's settings, the panel's) stand out of the grid: an accent edge and a shadow. */
@Composable
internal fun sidePanelBorder(): BorderStroke = BorderStroke(2.dp, SkinState.palette.accentGreen.copy(alpha = SIDE_PANEL_EDGE_ALPHA))

internal val SIDE_PANEL_ELEVATION = 16.dp
private const val SIDE_PANEL_EDGE_ALPHA = 0.6f
