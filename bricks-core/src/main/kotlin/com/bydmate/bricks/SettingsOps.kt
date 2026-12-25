package com.bydmate.bricks

/** Pure edits of [BrickSettings] for the editor panel. */
object SettingsOps {
    private const val MAX_TITLE = 40

    private fun base(s: BrickSettings, spec: BrickTypeSpec): List<String> = s.metrics.ifEmpty { spec.defaults }

    fun toggle(s: BrickSettings, spec: BrickTypeSpec, key: String): BrickSettings {
        if (spec.fixedParts) return s
        val cur = base(s, spec)
        if (key !in cur) return s.copy(metrics = cur + key)
        if (cur.size <= 1) return s // ruling 17: the last enabled metric stays
        val (hero, hero2) = withoutHero(s, key)
        return s.copy(metrics = cur - key, hero = hero, hero2 = hero2)
    }

    fun move(s: BrickSettings, spec: BrickTypeSpec, key: String, delta: Int): BrickSettings {
        if (spec.fixedParts) return s
        val cur = base(s, spec)
        val i = cur.indexOf(key)
        val j = i + delta
        if (i < 0 || j !in cur.indices || delta == 0) return s
        val m = cur.toMutableList()
        m.add(j, m.removeAt(i))
        return s.copy(metrics = m)
    }

    /**
     * The ★ «Главный» on [key]: up to two main metrics. Off when it is one of them (the second moves up); else the
     * first when there is none, the second when there is one ([shownHero] — what the brick shows first — counts as
     * the first), and a third replaces the second.
     */
    fun toggleHero(s: BrickSettings, key: String, shownHero: String?): BrickSettings {
        if (key == s.hero || key == s.hero2) {
            val (hero, hero2) = withoutHero(s, key)
            return s.copy(hero = hero, hero2 = hero2)
        }
        val first = s.hero ?: shownHero
        return when {
            first == null || first == key -> s.copy(hero = key)
            else -> s.copy(hero = first, hero2 = key)
        }
    }

    /** The two main metrics with [key] taken out (the second moves up). */
    private fun withoutHero(s: BrickSettings, key: String): Pair<String?, String?> = when (key) {
        s.hero -> s.hero2 to null
        s.hero2 -> s.hero to null
        else -> s.hero to s.hero2
    }

    fun setView(s: BrickSettings, key: String, view: String): BrickSettings = s.copy(views = s.views + (key to view))

    fun setThresholds(s: BrickSettings, key: String, t: Thresholds?): BrickSettings =
        if (t == null || (t.warn == null && t.alarm == null)) s.copy(thresholds = s.thresholds - key)
        else s.copy(thresholds = s.thresholds + (key to t))

    fun setTitle(s: BrickSettings, title: String?): BrickSettings =
        s.copy(title = title?.trim()?.take(MAX_TITLE)?.trim()?.ifEmpty { null })

    fun setSingleMetric(s: BrickSettings, key: String): BrickSettings = s.copy(
        metrics = listOf(key),
        hero = null,
        hero2 = null,
        views = s.views.filterKeys { it == key },
        thresholds = s.thresholds.filterKeys { it == key },
    )

    fun parseNumber(text: String): Double? =
        text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
}
