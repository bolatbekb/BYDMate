package com.bydmate.bricks

data class EditSession(
    val original: BrickLayout,
    val current: BrickLayout,
    val page: Int = 0,
    val arrangeUndo: BrickLayout? = null,
) {
    /** A failed edit ([next] null) or one that changes nothing keeps the session, the arrange undo included. */
    fun apply(next: BrickLayout?): EditSession =
        if (next == null || next == current) this else copy(current = next, arrangeUndo = null)

    fun arrange(): EditSession {
        val next = EditOps.arrange(current, page)
        return if (next == current) this else copy(current = next, arrangeUndo = current)
    }

    fun undoArrange(): EditSession =
        if (arrangeUndo == null) this else copy(current = arrangeUndo, arrangeUndo = null)

    fun onPage(i: Int): EditSession = copy(page = i.coerceIn(0, maxOf(0, current.pages.lastIndex)))

    val canUndoArrange: Boolean get() = arrangeUndo != null
    val changed: Boolean get() = current != original

    fun finish(): BrickLayout? = if (changed) current else null
}
