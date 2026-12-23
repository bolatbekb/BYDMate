package com.bydmate.bricks

enum class ClockStyle(val id: String) {
    LINE("line"), STACKED("stacked"), ANALOG("analog"), DOTS("dots"), GRAPHITE("graphite");

    companion object {
        const val EXTRA_KEY = "style"
        fun of(extra: Map<String, String>): ClockStyle = entries.firstOrNull { it.id == extra[EXTRA_KEY] } ?: LINE
    }
}

val ClockStyle.analog: Boolean get() = this == ClockStyle.ANALOG || this == ClockStyle.DOTS

data class ClockParts(val hours: String, val minutes: String, val pm: Boolean?)

fun clockParts(hour: Int, minute: Int, is24: Boolean): ClockParts {
    val mm = minute.toString().padStart(2, '0')
    if (is24) return ClockParts(hour.toString().padStart(2, '0'), mm, null)
    val h12 = (hour % 12).let { if (it == 0) 12 else it }
    return ClockParts(h12.toString(), mm, hour >= 12)
}

data class ClockShow(val date: Boolean, val sun: Boolean, val secondHand: Boolean)

fun clockShow(size: BrickSize): ClockShow = when (size) {
    BrickSize.C1x1, BrickSize.C1x2 -> ClockShow(date = false, sun = false, secondHand = false)
    BrickSize.C2x1, BrickSize.C3x1, BrickSize.C5x1 -> ClockShow(date = true, sun = false, secondHand = false)
    BrickSize.S, BrickSize.C4x2, BrickSize.C3x3, BrickSize.M, BrickSize.C3x4, BrickSize.C4x4, BrickSize.L, BrickSize.C12x6, BrickSize.C6x6, BrickSize.C4x6, BrickSize.C5x6, BrickSize.C7x6, BrickSize.C8x6 ->
        ClockShow(date = true, sun = true, secondHand = true)
}
