package com.bydmate.bricks

/**
 * The metrics a brick shows: its own choice, else the type's defaults, minus those this car has not got. A brick
 * with [BrickTypeSpec.fixedParts] always shows its defaults.
 */
fun enabledKeys(s: BrickSettings, spec: BrickTypeSpec, isPhev: Boolean, cellDiag: Boolean = false): List<String> =
    (if (spec.fixedParts) spec.defaults else s.metrics.ifEmpty { spec.defaults })
        .filter { key -> Metrics.byKey(key)?.let { Metrics.available(it, isPhev, cellDiag) } == true }

/** View of a metric inside a group brick: the chosen one, else the type's default, else a number. */
fun groupView(s: BrickSettings, spec: BrickTypeSpec, key: String, size: BrickSize): String {
    val def = Metrics.byKey(key) ?: return VIEW_NUMBER
    val view = s.views[key] ?: spec.defaultViews[key] ?: VIEW_NUMBER
    val p = size.profile
    return when {
        view !in groupViews(def) -> VIEW_NUMBER
        p.groupForceNumber -> VIEW_NUMBER
        p.groupNonGraphToNumber && !isGraphView(view) -> VIEW_NUMBER
        !p.graphRoom && isGraphView(view) -> VIEW_NUMBER
        else -> view
    }
}

/** View of the metric of a single-value brick. */
fun singleView(s: BrickSettings, def: MetricDef, size: BrickSize): String =
    s.views[def.key]?.takeIf { it in singleViewsFor(def, size) } ?: VIEW_NUMBER

/** Metric keys shown as a graph by the bricks of [layout], on all pages. */
fun graphKeys(layout: BrickLayout, isPhev: Boolean, cellDiag: Boolean = false): Set<String> =
    layout.pages.flatMap { it.bricks }
        .filter { isPhev || BrickTypes.byId(it.typeId)?.phevOnly != true }
        .flatMapTo(linkedSetOf()) { brickGraphKeys(it, isPhev, cellDiag) }

/**
 * The keys whose history the app collects: the graphs of [saved] and, while an edit
 * session runs, of its [current] layout too, so an edit (a size, a view, a template, then «Отмена») never
 * drops the history of a graph the saved layout still shows. Metrics this car has not got are left out
 * (a single brick's metric is not filtered by [graphKeys] itself).
 */
fun trackedGraphKeys(
    saved: BrickLayout,
    current: BrickLayout?,
    isPhev: Boolean,
    cellDiag: Boolean = false,
): Set<String> {
    val keys = graphKeys(saved, isPhev, cellDiag) + (current?.let { graphKeys(it, isPhev, cellDiag) } ?: emptySet())
    return keys.filterTo(linkedSetOf()) { k ->
        Metrics.byKey(k)?.let { Metrics.available(it, isPhev, cellDiag) } == true
    }
}

private fun brickGraphKeys(b: BrickInstance, isPhev: Boolean, cellDiag: Boolean): List<String> {
    val size = sizeOf(b.rect) ?: return emptyList()
    if (b.typeId == BrickTypes.SINGLE) {
        val def = b.settings.metrics.firstOrNull()?.let { Metrics.byKey(it) } ?: return emptyList()
        return if (def.graphable && isGraphView(singleView(b.settings, def, size))) listOf(def.key) else emptyList()
    }
    val spec = BrickTypes.byId(b.typeId) ?: return emptyList()
    if (spec.metrics.isEmpty() || (!graphRoom(size) && size.shape == SizeShape.BOX)) return emptyList()
    val enabled = enabledKeys(b.settings, spec, isPhev, cellDiag)
    val lay = sizedLayout(enabled, b.settings.hero, size, { groupView(b.settings, spec, it, size) }, hero2 = b.settings.hero2)
    val shown = if (size.shape == SizeShape.TINY || size.shape == SizeShape.ROW) listOfNotNull(lay.graph)
    else listOfNotNull(lay.hero, lay.hero2, lay.graph) + lay.small
    return shown.filter { k ->
        Metrics.byKey(k)?.graphable == true && isGraphView(groupView(b.settings, spec, k, size))
    }
}
