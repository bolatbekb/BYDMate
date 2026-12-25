package com.bydmate.app.ui.home.bricks.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bydmate.app.R
import com.bydmate.app.ui.home.bricks.metricLabelRes
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickSettings
import com.bydmate.bricks.BrickSize
import com.bydmate.bricks.BrickTypeSpec
import com.bydmate.bricks.Collect
import com.bydmate.bricks.MetricDef
import com.bydmate.bricks.MetricKind
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.SettingsOps
import com.bydmate.bricks.Thresholds
import com.bydmate.bricks.VIEW_NUMBER
import com.bydmate.bricks.VIEW_TACHO
import com.bydmate.bricks.enabledKeys
import com.bydmate.bricks.graphRoom
import com.bydmate.bricks.groupView
import com.bydmate.bricks.groupViews
import com.bydmate.bricks.isGraphView
import com.bydmate.bricks.label
import com.bydmate.bricks.singleView
import com.bydmate.bricks.singleViews
import com.bydmate.bricks.singleViewsFor

/** Whether this car has [def]. */
private fun shown(def: MetricDef, isPhev: Boolean, cellDiag: Boolean) = Metrics.available(def, isPhev, cellDiag)

/**
 * «Показатели» of a group brick: the enabled metrics first, in their order, then the type's other
 * metrics this car has. Each row: the check (the last enabled one stays, ruling 17), the label,
 * ★ «Главный» (filled on the hero the brick really shows), ▲▼, the view chips and the colour thresholds.
 */
@Suppress("LongParameterList") // the brick, its spec, the car flags, the size and the change callback
internal fun LazyListScope.groupMetricItems(
    instance: BrickInstance,
    spec: BrickTypeSpec,
    isPhev: Boolean,
    cellDiag: Boolean,
    size: BrickSize,
    onChange: (BrickSettings) -> Unit,
) {
    val s = instance.settings
    val enabled = enabledKeys(s, spec, isPhev, cellDiag)
    val others = spec.metrics.filter { k -> k !in enabled && Metrics.byKey(k)?.let { shown(it, isPhev, cellDiag) } == true }
    val hero = s.hero?.takeIf { it in enabled } ?: enabled.firstOrNull()
    item(key = "h-metrics") { SectionTitle(stringResource(R.string.bricks_set_metrics)) }
    item(key = "h-main-note") { RowNote(stringResource(R.string.bricks_set_main_note)) }
    items(enabled + others, key = { "m-$it" }) { key ->
        val def = Metrics.byKey(key) ?: return@items
        val i = enabled.indexOf(key)
        GroupMetricRow(
            def = def,
            row = MetricRowState(on = i >= 0, hero = key == hero || (key == s.hero2 && key in enabled), index = i, count = enabled.size),
            shownHero = hero,
            settings = s,
            spec = spec,
            size = size,
            onChange = onChange,
        )
    }
}

/** Where a metric stands in its group: enabled, the hero, its place among the [count] enabled ones. */
private class MetricRowState(val on: Boolean, val hero: Boolean, val index: Int, val count: Int)

@Composable
@Suppress("LongParameterList") // the metric, its place, the brick's settings and type, the size, one callback
private fun GroupMetricRow(
    def: MetricDef,
    row: MetricRowState,
    shownHero: String?,
    settings: BrickSettings,
    spec: BrickTypeSpec,
    size: BrickSize,
    onChange: (BrickSettings) -> Unit,
) {
    val key = def.key
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RowKey(
                if (row.on) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                stringResource(metricLabelRes(key)),
                on = row.on,
                // Ruling 17: the last enabled metric cannot be unchecked.
                enabled = !row.on || row.count > 1,
            ) { onChange(SettingsOps.toggle(settings, spec, key)) }
            RowLabel(stringResource(metricLabelRes(key)), Modifier.weight(1f), muted = !row.on)
            if (def.collect != null) RowNote(stringResource(R.string.bricks_collect_tag))
            if (row.on) {
                RowKey(
                    if (row.hero) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    stringResource(R.string.bricks_set_main),
                    on = row.hero,
                ) { onChange(SettingsOps.toggleHero(settings, key, shownHero)) }
                RowKey(Icons.Filled.KeyboardArrowUp, "▲", enabled = row.index > 0) {
                    onChange(SettingsOps.move(settings, spec, key, -1))
                }
                RowKey(Icons.Filled.KeyboardArrowDown, "▼", enabled = row.index < row.count - 1) {
                    onChange(SettingsOps.move(settings, spec, key, 1))
                }
            }
        }
        if (row.on) def.collect?.let { CollectNote(it) }
        if (row.on) {
            // only the hero is drawn as a dial: the others are not offered «Тахометр»
            val views = groupViews(def).filter { row.hero || it != VIEW_TACHO }
            val saved = settings.views[key] ?: spec.defaultViews[key]
            val current = saved?.takeIf { it in views } ?: VIEW_NUMBER
            if (views.size > 1) {
                ViewChips(views, current, graphsOff = !graphRoom(size)) {
                    onChange(SettingsOps.setView(settings, key, it))
                }
            }
            // Ruling 8: the brick may draw the chosen view as a number (at this size, or a dial off the hero).
            val heldTacho = !row.hero && saved == VIEW_TACHO && VIEW_TACHO in groupViews(def)
            if ((views.size > 1 && groupView(settings, spec, key, size) != current) || heldTacho) SizeNumberNote(size)
            ThresholdsBlock(def, settings, onChange)
        }
    }
}

/**
 * «Показатель» of a single brick: every metric this car has, under its group's header, as radio rows;
 * then «Вид» for the chosen one at this size and its colour thresholds.
 */
internal fun LazyListScope.singleMetricItems(
    instance: BrickInstance,
    isPhev: Boolean,
    cellDiag: Boolean,
    size: BrickSize,
    onChange: (BrickSettings) -> Unit,
) {
    val s = instance.settings
    val chosen = s.metrics.firstOrNull()?.let { Metrics.byKey(it) }
    if (chosen != null) {
        val views = singleViewsFor(chosen, size)
        val shownView = singleView(s, chosen, size)
        if (views.size > 1) {
            item(key = "h-view") { SectionTitle(stringResource(R.string.bricks_set_view)) }
            item(key = "views") {
                ViewChips(views, shownView, graphsOff = false) {
                    onChange(SettingsOps.setView(s, chosen.key, it))
                }
            }
        }
        // Ruling 8: a view chosen at another size that this size draws as a number.
        val stored = s.views[chosen.key]?.takeIf { it in singleViews(chosen) } ?: VIEW_NUMBER
        if (stored != shownView) item(key = "size-note") { SizeNumberNote(size) }
        item(key = "thresholds") { ThresholdsBlock(chosen, s, onChange) }
    }
    item(key = "h-metric") { SectionTitle(stringResource(R.string.bricks_set_metric)) }
    val groups = Metrics.ALL.filter { shown(it, isPhev, cellDiag) }.groupBy { it.group }
    for ((group, defs) in groups) {
        item(key = "g-${group.name}") {
            SectionTitle(stringResource(metricGroupRes(group)), Modifier.padding(start = 8.dp))
        }
        items(defs, key = { "r-${it.key}" }) { def ->
            val on = def.key == chosen?.key
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RowKey(
                    if (on) Icons.Filled.RadioButtonChecked else Icons.Filled.RadioButtonUnchecked,
                    stringResource(metricLabelRes(def.key)),
                    on = on,
                ) { if (!on) onChange(SettingsOps.setSingleMetric(s, def.key)) }
                RowLabel(stringResource(metricLabelRes(def.key)), Modifier.weight(1f), muted = !on)
                if (def.collect != null) RowNote(stringResource(R.string.bricks_collect_tag))
            }
            if (on) def.collect?.let { CollectNote(it) }
        }
    }
}

/** Where to turn on the collection a metric depends on; the constructor never turns it on itself. */
@Composable
private fun CollectNote(collect: Collect) {
    Box(Modifier.padding(start = 52.dp)) { RowNote(stringResource(collectNoteRes(collect))) }
}

/** «в размере 3×2 — числом»: the chosen view is drawn as a number at [size]. */
@Composable
private fun SizeNumberNote(size: BrickSize) {
    Box(Modifier.padding(start = 52.dp)) { RowNote(stringResource(R.string.bricks_set_size_number, size.label)) }
}

/** The view chips: [current] in the accent; with [graphsOff] the graph views are faint and off. */
@OptIn(ExperimentalLayoutApi::class) // FlowRow
@Composable
private fun ViewChips(views: List<String>, current: String, graphsOff: Boolean, onView: (String) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(start = 52.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (v in views) {
            EditTextKey(
                stringResource(viewNameRes(v)),
                accent = v == current,
                enabled = !(graphsOff && isGraphView(v)),
            ) { if (v != current) onView(v) }
        }
    }
}

/**
 * «Пороги цвета» for a number or a span, folded: «Жёлтый от», «Красный от» (a number the field does not
 * read turns it red and is not applied; empty is no limit) and «выше порога» / «ниже порога».
 */
@Composable
private fun ThresholdsBlock(def: MetricDef, settings: BrickSettings, onChange: (BrickSettings) -> Unit) {
    if (def.kind != MetricKind.NUMBER && def.kind != MetricKind.SPAN) return
    val key = def.key
    val stored = settings.thresholds[key]
    var open by remember(key) { mutableStateOf(false) }
    var warn by remember(key) { mutableStateOf(stored?.warn?.let(::numberText).orEmpty()) }
    var alarm by remember(key) { mutableStateOf(stored?.alarm?.let(::numberText).orEmpty()) }
    var above by remember(key) { mutableStateOf(stored?.above ?: true) }
    val warnBad = warn.isNotBlank() && SettingsOps.parseNumber(warn) == null
    val alarmBad = alarm.isNotBlank() && SettingsOps.parseNumber(alarm) == null

    fun apply(w: String, a: String, up: Boolean) {
        val wv = if (w.isBlank()) null else SettingsOps.parseNumber(w) ?: return
        val av = if (a.isBlank()) null else SettingsOps.parseNumber(a) ?: return
        onChange(SettingsOps.setThresholds(settings, key, Thresholds(wv, av, up)))
    }

    Column(Modifier.padding(start = 52.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EditTextKey(
            stringResource(R.string.bricks_set_thresholds) + if (open) "  ▴" else "  ▾",
            accent = stored != null,
        ) { open = !open }
        if (open) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RowNote(stringResource(R.string.bricks_set_warn))
                    SkinField(warn, error = warnBad, number = true) {
                        warn = it
                        apply(it, alarm, above)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RowNote(stringResource(R.string.bricks_set_alarm))
                    SkinField(alarm, error = alarmBad, number = true) {
                        alarm = it
                        apply(warn, it, above)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EditTextKey(stringResource(R.string.bricks_set_above), accent = above) {
                    above = true
                    apply(warn, alarm, true)
                }
                EditTextKey(stringResource(R.string.bricks_set_below), accent = !above) {
                    above = false
                    apply(warn, alarm, false)
                }
            }
        }
    }
}

/** A stored limit as the field shows it: no «.0» on whole numbers. */
private fun numberText(v: Double): String =
    if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e15) v.toLong().toString() else v.toString()
