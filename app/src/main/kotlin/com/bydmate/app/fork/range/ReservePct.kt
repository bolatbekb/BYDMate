package com.bydmate.app.fork.range

/**
 * Battery reserve % (the SOC floor a hybrid keeps for the engine): clamped to 0..40, default 18,
 * bad/empty input → default. Fork-owned, pure (unit-tested).
 */
fun parseReservePct(raw: String?): Int {
    val n = raw?.trim()?.replace(',', '.')?.toDoubleOrNull()?.toInt() ?: return 18
    return n.coerceIn(0, 40)
}
