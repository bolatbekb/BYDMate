package com.bydmate.bricks

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

fun newBrickId(taken: Set<String>, typeId: String): String {
    var n = 1
    while ("b-$typeId-$n" in taken) n++
    return "b-$typeId-$n"
}

fun newPageId(taken: Set<String>): String {
    var n = 1
    while ("page-$n" in taken) n++
    return "page-$n"
}

@Suppress("TooManyFunctions") // one codec: encode/decode of layout, page, brick and settings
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
        s.hero2?.let { settings.put("hero2", it) }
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
            if (root.optInt("version", LAYOUT_VERSION) > LAYOUT_VERSION) return null
            val pagesJson = root.optJSONArray("pages") ?: return null
            val st = DecodeState()
            val pages = ArrayList<BrickPage>()
            for (i in 0 until pagesJson.length()) {
                if (pages.size >= Grid.MAX_PAGES) break
                pagesJson.optJSONObject(i)?.let { pages.add(decodePage(it, knownTypes, knownDesigns, st)) }
            }
            if (pages.isEmpty()) return null
            if (st.dropped > 0 && pages.all { it.bricks.isEmpty() }) return null
            BrickLayout(version = LAYOUT_VERSION, pages = pages)
        } catch (@Suppress("SwallowedException") e: JSONException) {
            null // malformed stored layout: the caller falls back to the template
        }
    }

    private class DecodeState {
        val brickIds = HashSet<String>()
        val pageIds = HashSet<String>()
        var dropped = 0
    }

    private fun decodePage(
        pj: JSONObject,
        knownTypes: Set<String>,
        knownDesigns: (String) -> Set<String>,
        st: DecodeState,
    ): BrickPage {
        val rawId = pj.optString("id")
        val id = if (rawId.isBlank() || rawId in st.pageIds) newPageId(st.pageIds) else rawId
        st.pageIds.add(id)
        var page = BrickPage(id, emptyList())
        val arr = pj.optJSONArray("bricks") ?: return page
        for (i in 0 until arr.length()) {
            val bj = arr.optJSONObject(i) ?: continue
            val brick = decodeBrick(bj, page, knownTypes, knownDesigns, st)
            if (brick == null) st.dropped++ else page = page.copy(bricks = page.bricks + brick)
        }
        return page
    }

    private fun decodeBrick(
        bj: JSONObject,
        page: BrickPage,
        knownTypes: Set<String>,
        knownDesigns: (String) -> Set<String>,
        st: DecodeState,
    ): BrickInstance? {
        val type = bj.optString("type")
        if (type !in knownTypes) return null
        val design = bj.optString("design").let {
            if (it in knownDesigns(type)) it else STANDARD_DESIGN
        }
        val rect = CellRect(bj.optInt("col", -1), bj.optInt("row", -1), bj.optInt("w", 0), bj.optInt("h", 0))
        val placed = place(page, rect, allowedSizes(type)) ?: return null
        val rawId = bj.optString("id")
        val id = if (rawId.isBlank() || rawId in st.brickIds) newBrickId(st.brickIds, type) else rawId
        st.brickIds.add(id)
        return BrickInstance(id, type, design, placed, decodeSettings(bj.optJSONObject("settings")))
    }

    /** Keep an allowed-size rect that fits; otherwise snap, at its own top-left first, then first free. */
    private fun place(page: BrickPage, rect: CellRect, allowed: List<BrickSize>): CellRect? {
        if (sizeOf(rect) in allowed && Grid.inBounds(rect) && Grid.canPlace(page, rect)) return rect
        val order = snapOrder(rect.w, rect.h, allowed)
        for (s in order) {
            val r = rect.withSize(s)
            if (Grid.inBounds(r) && Grid.canPlace(page, r)) return r
        }
        for (s in order) Grid.firstFree(page, s.w, s.h)?.let { return it }
        return null
    }

    private fun decodeSettings(sj: JSONObject?): BrickSettings {
        if (sj == null) return BrickSettings()
        val metrics = sj.optJSONArray("metrics")?.let { a ->
            (0 until a.length()).mapNotNull { (a.opt(it) as? String)?.ifEmpty { null } }
        } ?: emptyList()
        return BrickSettings(
            metrics = metrics,
            hero = optString(sj, "hero"),
            hero2 = optString(sj, "hero2"),
            views = stringMap(sj.optJSONObject("views")),
            thresholds = decodeThresholds(sj.optJSONObject("thresholds")),
            title = optString(sj, "title"),
            extra = stringMap(sj.optJSONObject("extra")),
        )
    }

    private fun optString(o: JSONObject, key: String): String? =
        o.opt(key) as? String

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
