package com.bydmate.bricks

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** A page the owner saved as a template: its [name] and its bricks with their settings. */
data class PageTemplate(val name: String, val page: BrickPage)

/**
 * The owner's own page templates (beside the built-in «EV» / «PHEV»): at most [MAX], each a page in the layout's
 * JSON, kept in the layout's prefs file (so a backup carries them). Applied to one page like a built-in one
 * ([Pages.applyTemplate], whole = false). Reading is as forgiving as the layout's: a template that does not
 * parse, or whose bricks all fall away (an unknown type, a size that no longer fits), is left out; the others stay.
 */
object PageTemplates {
    const val MAX = 10
    const val NAME_MAX = 40
    private const val VERSION = 1

    fun encode(list: List<PageTemplate>): String {
        val arr = JSONArray()
        for (t in list.take(MAX)) {
            val layout = JSONObject(LayoutJson.encode(BrickLayout(pages = listOf(t.page))))
            arr.put(JSONObject().put("name", t.name).put("layout", layout))
        }
        return JSONObject().put("version", VERSION).put("templates", arr).toString()
    }

    fun decode(
        raw: String?,
        knownTypes: Set<String>,
        knownDesigns: (typeId: String) -> Set<String>,
    ): List<PageTemplate> {
        if (raw.isNullOrBlank()) return emptyList()
        val arr = try {
            val root = JSONObject(raw)
            if (root.optInt("version", VERSION) > VERSION) return emptyList()
            root.optJSONArray("templates") ?: return emptyList()
        } catch (@Suppress("SwallowedException") e: JSONException) {
            return emptyList() // unreadable: no templates of the owner's, the built-in ones remain
        }
        val out = ArrayList<PageTemplate>()
        for (i in 0 until arr.length()) {
            if (out.size >= MAX) break
            val o = arr.optJSONObject(i) ?: continue
            val name = cleanName(o.optString("name"))
            val layoutJson = o.optJSONObject("layout")?.toString()
            val page = LayoutJson.decode(layoutJson, knownTypes, knownDesigns)?.pages?.firstOrNull() ?: continue
            if (name.isEmpty() || page.bricks.isEmpty()) continue
            out += PageTemplate(name, page)
        }
        return out
    }

    /**
     * [list] with [page] saved under [name] at its end; null when it cannot be: [MAX] reached, an empty page, or a
     * blank name. The name is trimmed and cut to [NAME_MAX].
     */
    fun add(list: List<PageTemplate>, name: String, page: BrickPage): List<PageTemplate>? {
        val n = cleanName(name)
        if (list.size >= MAX || page.bricks.isEmpty() || n.isEmpty()) return null
        return list + PageTemplate(n, page)
    }

    /** [list] without its [index]th template; [list] itself for an index out of range. */
    fun remove(list: List<PageTemplate>, index: Int): List<PageTemplate> =
        if (index in list.indices) list.filterIndexed { i, _ -> i != index } else list

    /** The first «<base> N» (N from 1) no template of [list] is called; [named] builds it («Моя страница 3»). */
    fun defaultName(list: List<PageTemplate>, named: (Int) -> String): String {
        val taken = list.map { it.name }.toSet()
        var n = list.size + 1
        while (named(n) in taken) n++
        return named(n)
    }

    /**
     * [t] for this car: on an EV without the PHEV-only bricks (they would be hidden yet hold their cells, so the
     * page would look empty with no room in it). Its page may be left empty: then it is not offered.
     */
    fun forCar(t: PageTemplate, isPhev: Boolean): PageTemplate =
        if (isPhev) t else t.copy(page = t.page.copy(bricks = t.page.bricks.filter { BrickTypes.byId(it.typeId)?.phevOnly != true }))

    /** The template as the one-page layout [Pages.applyTemplate] takes. */
    fun asLayout(t: PageTemplate): BrickLayout = BrickLayout(pages = listOf(t.page))

    private fun cleanName(name: String): String = name.trim().take(NAME_MAX)
}
