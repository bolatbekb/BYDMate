package com.bydmate.app.ui.home.bricks

import com.bydmate.app.R
import com.bydmate.app.data.local.entity.TripEntity
import com.bydmate.app.fork.bricks.data.tripLite
import com.bydmate.bricks.ClockParts
import com.bydmate.bricks.TripLite
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class BrickKindTest {
    @Test fun kindsPinned() {
        listOf("battery", "climate", "trip", "phev", "range", "charging", "drive", "speedo", "engine", "motors").forEach { assertEquals(it, BrickKind.GROUP, brickKind(it)) }
        assertEquals(BrickKind.DISUS, brickKind("disus"))
        listOf("tyres", "body", "cabin").forEach { assertEquals(it, BrickKind.SCHEMA, brickKind(it)) }
        assertEquals(BrickKind.PERIOD, brickKind("period")); assertEquals(BrickKind.HEALTH, brickKind("health"))
        assertEquals(BrickKind.NAVIGATOR, brickKind("navigator")); assertEquals(BrickKind.PHOTOS, brickKind("photos"))
        assertEquals(BrickKind.MESSAGES, brickKind("messages"))
        assertEquals(BrickKind.CLIMATE_KEYS, brickKind("climateKeys"))
        assertEquals(BrickKind.UNKNOWN, brickKind("nope"))
    }

    @Test fun ownKindsPinned() {
        assertEquals(BrickKind.SINGLE, brickKind("single"))
        assertEquals(BrickKind.PLAYER, brickKind("player"))
        assertEquals(BrickKind.BUTTONS, brickKind("buttons"))
        assertEquals(BrickKind.CLOCK, brickKind("clock"))
        assertEquals(BrickKind.WEATHER, brickKind("weather"))
    }

    private val zone = ZoneId.of("Europe/Moscow")
    private val today = LocalDate.of(2026, 12, 2)
    private fun at(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun eventDayTodayYesterdayDate() {
        assertEquals(EventDay.Today(ClockParts("07", "05", null)), eventDay(at(2, 7, 5), today, zone))
        assertEquals(EventDay.Today(ClockParts("00", "00", null)), eventDay(at(2, 0, 0), today, zone))
        // the system 12-hour setting: «1:30» PM, «12:00» AM
        assertEquals(EventDay.Today(ClockParts("1", "30", true)), eventDay(at(2, 13, 30), today, zone, is24 = false))
        assertEquals(EventDay.Today(ClockParts("12", "00", false)), eventDay(at(2, 0, 0), today, zone, is24 = false))
        assertEquals(EventDay.Yesterday, eventDay(at(1, 23, 59), today, zone))
        assertEquals(EventDay.Date("30.11"), eventDay(ZonedDateTime.of(2026, 11, 30, 12, 0, 0, 0, zone).toInstant().toEpochMilli(), today, zone))
    }

    @Test fun healthStatusNeverOkWhenUnknown() {
        assertEquals(R.string.bricks_health_unknown, healthStatusRes(null))
        assertEquals(R.string.bricks_health_ok, healthStatusRes(0))
        assertEquals(R.string.bricks_health_problems, healthStatusRes(2))
    }

    @Test fun tripLiteKeepsNulls() {
        val t = TripEntity(startTs = 5L, distanceKm = 12.5, kwhConsumed = null, fuelLiters = 1.2, cost = 3.4)
        assertEquals(TripLite(5L, 12.5, null, 1.2, 3.4), tripLite(t))
    }
}
