@file:Suppress("MatchingDeclarationName") // the file's unit is the homeLive() accessor, HomeLive is its result

package com.bydmate.app.fork.metrics

import kotlin.math.roundToInt

/**
 * The non-energy live readings a fork home draws (cabin, drive, body), already in display form: a null is
 * "the car did not report it", shown as a dash. Computed once here so every theme reads the same values
 * instead of each repeating `state ?: live` by hand. Temperatures are sentinel-cleaned ([plausibleTempC]).
 */
data class HomeLive(
    val insideTemp: Int?,
    val outsideTemp: Int?,
    val batteryTemp: Int?,
    val speedKmh: Int?,
    val powerKw: Double?,
    val odometerKm: Int?,
    val engineRpm: Int?,
    val compressorKw: Double?,
    val acOn: Boolean?,
    val acAuto: Boolean?,
    val acTemp: Int?,
    val gear: Int?,
    val powerState: Int?,
    val autoPark: Int?,
    val voltage12v: Double?,
    val insulationKohm: Int?,
)

/** Builds [HomeLive] from one moment's inputs. */
fun homeLive(i: MetricInputs): HomeLive {
    val s = i.state
    val l = i.live
    return HomeLive(
        insideTemp = plausibleTempC(s.insideTemp ?: l?.insideTemp),
        outsideTemp = plausibleTempC(s.exteriorTemp ?: l?.exteriorTemp),
        batteryTemp = plausibleTempC(s.avgBatTemp ?: l?.avgBatTemp),
        speedKmh = l?.speed,
        powerKw = l?.power,
        odometerKm = (s.odometer ?: l?.mileage)?.roundToInt(),
        engineRpm = s.engineRpm ?: l?.engineRpm,
        compressorKw = l?.compressorW?.let { it / 1000.0 },
        acOn = l?.acStatus?.let { it == 1 },
        acAuto = l?.acCtrlMode?.let { it == 0 },
        acTemp = l?.acTemp,
        gear = l?.gear,
        powerState = l?.powerState,
        autoPark = l?.autoPark,
        voltage12v = l?.voltage12v,
        insulationKohm = l?.insulationKohm,
    )
}
