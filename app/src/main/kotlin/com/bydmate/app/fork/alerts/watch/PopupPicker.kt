package com.bydmate.app.fork.alerts.watch

import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.Severity

/**
 * One popup card: the most important new alert and how many other new ones came with it.
 * [marked] is every (key, severity) the picker marked as shown for this card, so a card that could
 * not be shown can be handed back with [PopupPicker.unmark].
 */
data class PopupBatch(
    val top: Alert,
    val more: Int,
    val marked: List<Pair<String, Severity>> = listOf(top.key to top.severity),
)

/**
 * Decides which active alerts pop up over other windows. One popup per (alert key, severity) for the
 * picker's lifetime; an alert that clears and returns at the same level does not pop again, but a
 * rise in severity does. INFO never pops; below [level] never pops (and is not marked as shown).
 * [active] comes most-important first (the center's order). Pure, fork-local.
 */
class PopupPicker {
    private val shown = HashSet<Pair<String, Severity>>()

    fun pick(active: List<Alert>, level: Severity): PopupBatch? {
        val fresh = active.filter {
            it.severity != Severity.INFO && it.severity.ordinal >= level.ordinal && (it.key to it.severity) !in shown
        }
        if (fresh.isEmpty()) return null
        val marked = fresh.map { it.key to it.severity }
        shown.addAll(marked)
        return PopupBatch(fresh.first(), fresh.size - 1, marked)
    }

    /** Forgets [batch]'s marks (its card was not shown), so those alerts can pop again. */
    fun unmark(batch: PopupBatch) {
        shown.removeAll(batch.marked.toSet())
    }
}
