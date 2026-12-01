package com.bydmate.bricks

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object LayoutJson {
    fun encode(layout: BrickLayout): String {
        val root = JSONObject()
        root.put("version", layout.version)
        val pages = JSONArray()
        for (p in layout.pages) {
            val bricks = JSONArray()
            for (b in p.bricks) bricks.put(encodeBrick(b))
            pages.put(JSONObject().put("id", p.id).put("bricks", bricks))
        }
        root.put("pages", pages)
        return root.toString()
    }

    private fun encodeBrick(b: BrickInstance): JSONObject {
        val s = b.settings
        val settings = JSONObject()
        settings.put("metrics", JSONArray(s.metrics))
        s.hero?.let { settings.put("hero", it) }
        settings.put("views", JSONObject(s.views))
        val th = JSONObject()
        for ((k, t) in s.thresholds) {
            val o = JSONObject()
            t.warn?.takeIf { it.isFinite() }?.let { o.put("warn", it) }
            t.alarm?.takeIf { it.isFinite() }?.let { o.put("alarm", it) }
            o.put("above", t.above)
            th.put(k, o)
        }
        settings.put("thresholds", th)
        s.title?.let { settings.put("title", it) }
        settings.put("extra", JSONObject(s.extra))
        return JSONObject()
            .put("id", b.id).put("type", b.typeId).put("design", b.designId)
            .put("col", b.rect.col).put("row", b.rect.row).put("w", b.rect.w).put("h", b.rect.h)
            .put("settings", settings)
    }

    fun decode(
        raw: String?,
        knownTypes: Set<String>,
        knownDesigns: (typeId: String) -> Set<String>,
    ): BrickLayout? {
        if (raw.isNullOrBlank()) return null
        return try {
            val root = JSONObject(raw)
            val version = root.optInt("version", LAYOUT_VERSION)
            if (version > LAYOUT_VERSION) return null
            val pagesJson = root.optJSONArray("pages") ?: return null
            val pages = ArrayList<BrickPage>()
            for (i in 0 until pagesJson.length()) {
                if (pages.size >= Grid.MAX_PAGES) break
                pagesJson.optJSONObject(i)?.let { pages.add(decodePage(it, knownTypes, knownDesigns)) }
            }
            if (pages.all { it.bricks.isEmpty() }) return null
            BrickLayout(version = version, pages = pages)
        } catch (@Suppress("SwallowedException") e: JSONException) {
            null // malformed stored layout: the caller falls back to the template
        }
    }

    private fun decodePage(
        pj: JSONObject,
        knownTypes: Set<String>,
        knownDesigns: (String) -> Set<String>,
    ): BrickPage {
        var page = BrickPage(pj.optString("id"), emptyList())
        val arr = pj.optJSONArray("bricks") ?: return page
        for (i in 0 until arr.length()) {
            val brick = arr.optJSONObject(i)?.let { decodeBrick(it, page, knownTypes, knownDesigns) } ?: continue
            page = page.copy(bricks = page.bricks + brick)
        }
        return page
    }

    private fun decodeBrick(
        bj: JSONObject,
        page: BrickPage,
        knownTypes: Set<String>,
        knownDesigns: (String) -> Set<String>,
    ): BrickInstance? {
        val type = bj.optString("type")
        if (type !in knownTypes) return null
        val design = bj.optString("design").let {
            if (it in knownDesigns(type)) it else STANDARD_DESIGN
        }
        val rect = CellRect(bj.optInt("col", -1), bj.optInt("row", -1), bj.optInt("w", 0), bj.optInt("h", 0))
        if (!Grid.inBounds(rect) || !Grid.canPlace(page, rect)) return null
        return BrickInstance(bj.optString("id"), type, design, rect, decodeSettings(bj.optJSONObject("settings")))
    }

    private fun decodeSettings(sj: JSONObject?): BrickSettings {
        if (sj == null) return BrickSettings()
        val metrics = sj.optJSONArray("metrics")?.let { a ->
            (0 until a.length()).mapNotNull { (a.opt(it) as? String)?.ifEmpty { null } }
        } ?: emptyList()
        return BrickSettings(
            metrics = metrics,
            hero = optString(sj, "hero"),
            views = stringMap(sj.optJSONObject("views")),
            thresholds = decodeThresholds(sj.optJSONObject("thresholds")),
            title = optString(sj, "title"),
            extra = stringMap(sj.optJSONObject("extra")),
        )
    }

    private fun optString(o: JSONObject, key: String): String? =
        if (o.has(key) && !o.isNull(key)) o.optString(key) else null

    private fun optFinite(o: JSONObject, key: String): Double? =
        if (o.has(key) && !o.isNull(key)) o.optDouble(key).takeIf { it.isFinite() } else null

    private fun decodeThresholds(o: JSONObject?): Map<String, Thresholds> {
        val thresholds = LinkedHashMap<String, Thresholds>()
        if (o == null) return thresholds
        for (k in o.keys()) {
            val t = o.optJSONObject(k) ?: continue
            thresholds[k] = Thresholds(optFinite(t, "warn"), optFinite(t, "alarm"), t.optBoolean("above", true))
        }
        return thresholds
    }

    private fun stringMap(o: JSONObject?): Map<String, String> {
        if (o == null) return emptyMap()
        val m = LinkedHashMap<String, String>()
        for (k in o.keys()) (o.opt(k) as? String)?.let { m[k] = it }
        return m
    }
}
