package com.bydmate.bricks

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

enum class Polar { DAY, NIGHT }

data class SunTimes(val sunrise: LocalTime?, val sunset: LocalTime?, val polar: Polar?)

/** Sunrise/sunset by the "Almanac for Computers" algorithm; no network. */
object Sun {
    const val ZENITH = 90.833

    private fun rad(d: Double) = Math.toRadians(d)
    private fun deg(r: Double) = Math.toDegrees(r)
    private fun validCoords(lat: Double, lon: Double) =
        lat.isFinite() && lon.isFinite() && lat in -90.0..90.0 && lon in -180.0..180.0
    private fun norm(v: Double, m: Double) = ((v % m) + m) % m

    /** All-null for coordinates that are not finite or out of range. */
    fun times(lat: Double, lon: Double, date: LocalDate, zone: ZoneId): SunTimes {
        if (!validCoords(lat, lon)) {
            return SunTimes(null, null, null)
        }
        val rise = event(lat, lon, date, zone, true)
        val set = event(lat, lon, date, zone, false)
        if (rise is Ev.Polar) return SunTimes(null, null, rise.p)
        if (set is Ev.Polar) return SunTimes(null, null, set.p)
        return SunTimes((rise as Ev.At).t, (set as Ev.At).t, null)
    }

    private sealed interface Ev {
        data class At(val t: LocalTime) : Ev
        data class Polar(val p: com.bydmate.bricks.Polar) : Ev
    }

    private fun event(lat: Double, lon: Double, date: LocalDate, zone: ZoneId, rising: Boolean): Ev {
        val lngHour = lon / 15.0
        val t = date.dayOfYear + ((if (rising) 6 else 18) - lngHour) / 24.0
        val m = 0.9856 * t - 3.289
        val l = norm(m + 1.916 * sin(rad(m)) + 0.020 * sin(rad(2 * m)) + 282.634, 360.0)
        var ra = norm(deg(atan(0.91764 * tan(rad(l)))), 360.0)
        ra += floor(l / 90) * 90 - floor(ra / 90) * 90
        ra /= 15.0
        val sinDec = 0.39782 * sin(rad(l))
        val cosDec = sqrt(1 - sinDec * sinDec)
        val cosH = (cos(rad(ZENITH)) - sinDec * sin(rad(lat))) / (cosDec * cos(rad(lat)))
        if (cosH > 1) return Ev.Polar(com.bydmate.bricks.Polar.NIGHT)
        if (cosH < -1) return Ev.Polar(com.bydmate.bricks.Polar.DAY)
        val h = (if (rising) 360 - deg(acos(cosH)) else deg(acos(cosH))) / 15.0
        val tt = h + ra - 0.06571 * t - 6.622
        val ut = norm(tt - lngHour, 24.0)
        val secs = (ut * 3600).toLong()
        val z = date.atStartOfDay(ZoneOffset.UTC).plusSeconds(secs).withZoneSameInstant(zone)
        return Ev.At(z.toLocalTime())
    }
}
