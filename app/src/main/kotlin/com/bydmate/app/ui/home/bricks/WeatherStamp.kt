package com.bydmate.app.ui.home.bricks

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** When a report was fetched, in the local zone, and whether that is the same calendar day as now. */
internal class WxStamp(val at: LocalDateTime, val today: Boolean)

internal fun wxStamp(fetchedAtMs: Long, nowMs: Long, zone: ZoneId): WxStamp {
    val at = LocalDateTime.ofInstant(Instant.ofEpochMilli(fetchedAtMs), zone)
    val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMs), zone)
    return WxStamp(at, at.toLocalDate() == now.toLocalDate())
}

/** «1 дек» / «Dec 1» style short date in the locale. */
internal fun wxDayText(at: LocalDateTime, locale: Locale): String =
    DateTimeFormatter.ofPattern("d MMM", locale).format(at)

/** «14:05», or «1 дек 14:05» when the fetch was not today; [time] is the already formatted clock. */
internal fun wxUpdatedText(stamp: WxStamp, time: String, locale: Locale): String =
    if (stamp.today) time else "${wxDayText(stamp.at, locale)} $time"
