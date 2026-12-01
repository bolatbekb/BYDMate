package com.bydmate.app.fork.bricks

import android.content.SharedPreferences
import com.bydmate.bricks.BrickLayout
import com.bydmate.bricks.BrickInstance
import com.bydmate.bricks.BrickPage
import com.bydmate.bricks.BrickTypes
import com.bydmate.bricks.LayoutJson
import com.bydmate.bricks.Metrics
import com.bydmate.bricks.Templates
import com.bydmate.bricks.VIEW_GRAPH15
import com.bydmate.bricks.VIEW_GRAPH5
import com.bydmate.bricks.VIEW_GRAPH60

/** fork (bricks): the home layout in its own prefs file. Reading never writes. */
class BrickLayoutStore(private val prefs: SharedPreferences) {

    /** Unreadable or missing JSON gives the template for the current car type; the raw text is left alone. */
    fun load(isPhev: Boolean): BrickLayout =
        LayoutJson.decode(
            prefs.getString(KEY_LAYOUT, null),
            BrickTypes.ALL.map { it.id }.toSet(),
        ) { typeId -> BrickTypes.byId(typeId)?.designs?.map { it.id }?.toSet().orEmpty() }
            ?: Templates.default(isPhev)

    /** The only write; called by the editor. */
    fun save(layout: BrickLayout) {
        prefs.edit().putString(KEY_LAYOUT, LayoutJson.encode(layout)).apply()
    }

    companion object {
        const val PREFS_NAME = "bydmate_bricks"
        const val KEY_LAYOUT = "layout_json"
    }
}

fun visibleBricks(page: BrickPage, isPhev: Boolean): List<BrickInstance> =
    page.bricks.filter { isPhev || BrickTypes.byId(it.typeId)?.phevOnly != true }

private val GRAPH_VIEWS = setOf(VIEW_GRAPH5, VIEW_GRAPH15, VIEW_GRAPH60)

/** Metric keys of "single value" bricks shown as a graph, on all pages. */
fun graphKeys(layout: BrickLayout): Set<String> =
    layout.pages.flatMap { it.bricks }
        .filter { it.typeId == BrickTypes.SINGLE }
        .mapNotNull { b ->
            val key = b.settings.metrics.firstOrNull() ?: return@mapNotNull null
            key.takeIf { b.settings.views[key] in GRAPH_VIEWS && Metrics.byKey(key)?.graphable == true }
        }
        .toSet()
