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
                val pj = pagesJson.optJSONObject(i) ?: continue
                pages.add(decodePage(pj, knownTypes, knownDesigns))
            }
            if (pages.all { it.bricks.isEmpty() }) return null
            BrickLayout(version = version, pages = pages)
        } catch (e: JSONException) {
            null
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
            val bj = arr.optJSONObject(i) ?: continue
            val type = bj.optString("type")
            if (type !in knownTypes) continue
            val design = bj.optString("design").let {
                if (it in knownDesigns(type)) it else STANDARD_DESIGN
            }
            val rect = CellRect(bj.optInt("col", -1), bj.optInt("row", -1), bj.optInt("w", 0), bj.optInt("h", 0))
            if (!Grid.inBounds(rect) || !Grid.canPlace(page, rect)) continue
            val brick = BrickInstance(bj.optString("id"), type, design, rect, decodeSettings(bj.optJSONObject("settings")))
            page = page.copy(bricks = page.bricks + brick)
        }
        return page
    }

    private fun decodeSettings(sj: JSONObject?): BrickSettings {
        if (sj == null) return BrickSettings()
        val metrics = sj.optJSONArray("metrics")?.let { a ->
            (0 until a.length()).mapNotNull { (a.opt(it) as? String)?.ifEmpty { null } }
        } ?: emptyList()
        val thresholds = LinkedHashMap<String, Thresholds>()
        sj.optJSONObject("thresholds")?.let { o ->
            for (k in o.keys()) {
                val t = o.optJSONObject(k) ?: continue
                thresholds[k] = Thresholds(
                    warn = if (t.has("warn") && !t.isNull("warn")) t.optDouble("warn").takeIf { it.isFinite() } else null,
                    alarm = if (t.has("alarm") && !t.isNull("alarm")) t.optDouble("alarm").takeIf { it.isFinite() } else null,
                    above = t.optBoolean("above", true),
                )
            }
        }
        return BrickSettings(
            metrics = metrics,
            hero = if (sj.has("hero") && !sj.isNull("hero")) sj.optString("hero") else null,
            views = stringMap(sj.optJSONObject("views")),
            thresholds = thresholds,
            title = if (sj.has("title") && !sj.isNull("title")) sj.optString("title") else null,
            extra = stringMap(sj.optJSONObject("extra")),
        )
    }

    private fun stringMap(o: JSONObject?): Map<String, String> {
        if (o == null) return emptyMap()
        val m = LinkedHashMap<String, String>()
        for (k in o.keys()) (o.opt(k) as? String)?.let { m[k] = it }
        return m
    }
}
