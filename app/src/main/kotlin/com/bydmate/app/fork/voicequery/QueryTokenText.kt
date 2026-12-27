package com.bydmate.app.fork.voicequery

import com.bydmate.app.data.local.entity.ActionDef

// fork: voice query — the text side of the «🎤 запрос» block in editor fields (no Android here).

/** A piece of a field's text: plain words or the [QUERY_TOKEN] block. */
sealed interface QueryPiece {
    data class Text(val text: String) : QueryPiece
    data object Token : QueryPiece
}

/** The field text after an edit and where the cursor goes. */
data class TokenEdit(val text: String, val cursor: Int)

/** Where each [QUERY_TOKEN] stands in [text], left to right, without overlaps. */
internal fun tokenRanges(text: String): List<IntRange> {
    val out = ArrayList<IntRange>()
    var from = 0
    while (true) {
        val i = text.indexOf(QUERY_TOKEN, from)
        if (i < 0) break
        out += i until i + QUERY_TOKEN.length
        from = i + QUERY_TOKEN.length
    }
    return out
}

fun splitTokens(text: String): List<QueryPiece> {
    val out = ArrayList<QueryPiece>()
    var at = 0
    for (r in tokenRanges(text)) {
        if (r.first > at) out += QueryPiece.Text(text.substring(at, r.first))
        out += QueryPiece.Token
        at = r.last + 1
    }
    if (at < text.length) out += QueryPiece.Text(text.substring(at))
    return out
}

/** [text] with the block put at [cursor] (clamped to the text). */
fun insertToken(text: String, cursor: Int): String {
    val c = cursor.coerceIn(0, text.length)
    return text.substring(0, c) + QUERY_TOKEN + text.substring(c)
}

/** [text] without the block that ends right at [cursor]; null when no block ends there. */
fun deleteBefore(text: String, cursor: Int): String? {
    val start = cursor - QUERY_TOKEN.length
    if (start < 0 || cursor > text.length) return null
    if (text.substring(start, cursor) != QUERY_TOKEN) return null
    return text.removeRange(start, cursor)
}

/**
 * The edit [old] → [new] with every block it only partly touched removed whole (Backspace after
 * the block, Delete before it, a selection edge inside it); typing inside a block lands after it.
 * Null when no block was broken, so the edit stands as it is.
 */
fun repairEdit(old: String, new: String): TokenEdit? {
    val min = minOf(old.length, new.length)
    var p = 0
    while (p < min && old[p] == new[p]) p++
    var s = 0
    while (s < min - p && old[old.length - 1 - s] == new[new.length - 1 - s]) s++
    val remStart = p
    val remEnd = old.length - s
    val inserted = new.substring(p, new.length - s)
    val tokens = tokenRanges(old).map { it.first to it.last + 1 }
    if (remStart == remEnd) {
        val host = tokens.firstOrNull { (a, b) -> a < remStart && remStart < b } ?: return null
        // «{» typed right before a block diffs as if typed inside it; the block standing whole after it means it was not.
        if (new.startsWith(inserted + QUERY_TOKEN, host.first)) return null
        val end = host.second
        return TokenEdit(old.substring(0, end) + inserted + old.substring(end), end + inserted.length)
    }
    val broken = tokens.filter { (a, b) ->
        a < remEnd && remStart < b && !(a >= remStart && b <= remEnd)
    }
    if (broken.isEmpty()) return null
    val start = minOf(remStart, broken.minOf { it.first })
    val end = maxOf(remEnd, broken.maxOf { it.second })
    return TokenEdit(old.substring(0, start) + inserted + old.substring(end), start + inserted.length)
}

/** [text] as shown: every block drawn as [label]. */
fun displayText(text: String, label: String): String =
    splitTokens(text).joinToString("") { if (it is QueryPiece.Text) it.text else label }

/** A cursor in [text] → in the shown text; inside a block → after its label. */
fun toDisplay(text: String, offset: Int, labelLength: Int): Int {
    var shift = 0
    for (r in tokenRanges(text)) {
        val a = r.first
        val b = r.last + 1
        when {
            offset >= b -> shift += labelLength - QUERY_TOKEN.length
            offset > a -> return a + shift + labelLength
            else -> break
        }
    }
    return offset + shift
}

/** A cursor in the shown text → in [text]; inside a label → after its block. */
fun toOriginal(text: String, offset: Int, labelLength: Int): Int {
    var shift = 0
    for (r in tokenRanges(text)) {
        val shownStart = r.first + shift
        if (offset <= shownStart) break
        if (offset < shownStart + labelLength) return r.last + 1
        shift += labelLength - QUERY_TOKEN.length
    }
    return (offset - shift).coerceIn(0, text.length)
}

/** A cursor inside a block moved to its end, so typing never splits it. */
fun snapOutside(text: String, offset: Int): Int =
    tokenRanges(text).firstOrNull { offset > it.first && offset <= it.last }?.let { it.last + 1 } ?: offset

/** The sample tail the editor suggests: by the first action holding the block. */
fun defaultExample(actions: List<ActionDef>): String =
    if (actions.firstOrNull { it.payload?.contains(QUERY_TOKEN) == true }?.kind == "youtube") DEFAULT_EXAMPLE_VIDEO
    else DEFAULT_EXAMPLE
