package com.bydmate.bricks

sealed interface ButtonRef {
    data class Tab(val route: String) : ButtonRef
    data class App(val pkg: String) : ButtonRef
}

/** The buttons brick's list, stored in settings.extra["buttons"]. */
object Buttons {
    const val EXTRA_KEY = "buttons"

    fun parse(extra: Map<String, String>, tabs: List<String>): List<ButtonRef> {
        val raw = extra[EXTRA_KEY] ?: return tabs.map { ButtonRef.Tab(it) }
        return raw.split(',').mapNotNull { part ->
            val p = part.trim()
            when {
                p.startsWith("tab:") -> p.removePrefix("tab:").takeIf { it in tabs }?.let { ButtonRef.Tab(it) }
                p.startsWith("app:") -> p.removePrefix("app:").takeIf { it.isNotBlank() }?.let { ButtonRef.App(it) }
                else -> null
            }
        }
    }

    fun encode(list: List<ButtonRef>): String = list.joinToString(",") {
        when (it) {
            is ButtonRef.Tab -> "tab:${it.route}"
            is ButtonRef.App -> "app:${it.pkg}"
        }
    }

    /** Keys across × down: a row one per cell; a box one column and one row less, at most 4 × 3. */
    fun grid(size: BrickSize): Pair<Int, Int> =
        if (size.h == 1 || size.w == 1) size.w to 1
        else (size.w - 1).coerceIn(1, MAX_COLS) to (size.h - 1).coerceIn(1, MAX_ROWS)

    private const val MAX_COLS = 4
    private const val MAX_ROWS = 3

    fun capacity(size: BrickSize): Int = grid(size).let { it.first * it.second }

    fun move(list: List<ButtonRef>, index: Int, delta: Int): List<ButtonRef> {
        val j = index + delta
        if (index !in list.indices || j !in list.indices) return list
        val m = list.toMutableList()
        m.add(j, m.removeAt(index))
        return m
    }
}
