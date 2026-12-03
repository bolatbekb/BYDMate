package com.bydmate.app.fork.alerts.watch

import com.bydmate.app.fork.alerts.model.Alert
import com.bydmate.app.fork.alerts.model.Severity

/** One popup card: the most important new alert and how many other new ones came with it. */
data class PopupBatch(val top: Alert, val more: Int)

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
        fresh.forEach { shown.add(it.key to it.severity) }
        return PopupBatch(fresh.first(), fresh.size - 1)
    }
}
