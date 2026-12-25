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

/** A row adds the date; a box adds the sun and the second hand. */
fun clockShow(size: BrickSize): ClockShow = when (size.form) {
    SizeForm.CELL, SizeForm.COLUMN -> ClockShow(date = false, sun = false, secondHand = false)
    SizeForm.ROW -> ClockShow(date = true, sun = false, secondHand = false)
    SizeForm.BOX, SizeForm.PAGE -> ClockShow(date = true, sun = true, secondHand = true)
}
