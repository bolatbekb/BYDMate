package com.bydmate.app.fork.alerts.watch

import android.content.Context

/** The popup over other windows; filled in by the popup task. fork-local. */
object AlertPopup {
    /** Shows [batch]; returns whether a card was actually shown (false: no permission or no window). */
    @Suppress("UNUSED_PARAMETER")
    suspend fun show(context: Context, batch: PopupBatch): Boolean = false
}
