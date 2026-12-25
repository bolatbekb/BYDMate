package com.bydmate.bricks

import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * «До Нового года» (owner 2026-12-25, mockup variant A «Гирлянда»): the days left to the next 1 January and, beside
 * them, the hours, minutes and seconds. The year is automatic: in 2026 it counts to 2027, in 2027 to 2028. All of
 * 1 January is «С Новым годом!»; from 2 January it counts to the next one. Local time of the head unit. fork-local.
 */
object NewYear {
    /** Where the countdown stands at a moment: [happy] all of 1 January; else the time left to [year]'s first second. */
    data class Countdown(val year: Int, val days: Long, val hours: Int, val minutes: Int, val seconds: Int, val happy: Boolean) {
        /** The last day: the hours, minutes and seconds take the place of the days. */
        val lastDay: Boolean get() = !happy && days == 0L
    }

    /** The countdown at [nowMs] in [zone]. */
    fun at(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Countdown {
        val now = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), zone)
        if (now.monthValue == 1 && now.dayOfMonth == 1) return Countdown(now.year, 0, 0, 0, 0, happy = true)
        val target = LocalDate.of(now.year + 1, 1, 1).atStartOfDay(zone)
        val left = Duration.between(now, target).coerceAtLeast(Duration.ZERO)
        val total = left.seconds
        return Countdown(
            year = now.year + 1,
            days = total / DAY_S,
            hours = ((total % DAY_S) / HOUR_S).toInt(),
            minutes = ((total % HOUR_S) / MINUTE_S).toInt(),
            seconds = (total % MINUTE_S).toInt(),
            happy = false,
        )
    }

    /** The tile's sizes: a cell, the short rows and the small box. */
    val SIZES: List<BrickSize> = SizeRule.only(BrickSize.C1x1, BrickSize.C2x1, BrickSize.C3x1, BrickSize.S).sizes

    private const val DAY_S = 86_400L
    private const val HOUR_S = 3_600L
    private const val MINUTE_S = 60L
}
