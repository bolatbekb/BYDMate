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

    fun grid(size: BrickSize): Pair<Int, Int> = when (size) {
        BrickSize.S -> 2 to 1
        BrickSize.C4x2 -> 3 to 1
        BrickSize.M -> 3 to 2
        BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 -> 4 to 3
        BrickSize.C1x1, BrickSize.C1x2 -> 1 to 1
        BrickSize.C2x1 -> 2 to 1
        BrickSize.C3x1 -> 3 to 1
        BrickSize.C5x1 -> 5 to 1
        BrickSize.C3x3 -> 2 to 2
        BrickSize.C3x4 -> 2 to 3
        BrickSize.C4x4 -> 3 to 3
    }

    fun capacity(size: BrickSize): Int = grid(size).let { it.first * it.second }

    fun move(list: List<ButtonRef>, index: Int, delta: Int): List<ButtonRef> {
        val j = index + delta
        if (index !in list.indices || j !in list.indices) return list
        val m = list.toMutableList()
        m.add(j, m.removeAt(index))
        return m
    }
}
