@file:Suppress("MatchingDeclarationName") // the file holds the ExtraNeed enum plus its extraNeeds() mapping

package com.bydmate.bricks

enum class ExtraNeed { TARIFF, RANGE, CELLS, DTC, ALERTS, LAST_CHARGE, TODAY, CLOCK, COOLANT, FUEL_WEEK, MOTOR_TEMPS } // fork: one motor °C source (MOTOR_TEMPS)

/** Which lazy extra sources the metrics on screen need (Ruling 17). */
fun extraNeeds(keys: Set<String>): Set<ExtraNeed> = keys.mapNotNullTo(HashSet()) {
    when (it) {
        "trip.cost" -> ExtraNeed.TARIFF
        "range.real", "phev.fuelLitres", "phev.fuelToFull" -> ExtraNeed.RANGE
        "bat.diagSpread", "bat.diagProbes" -> ExtraNeed.CELLS
        "health.errors" -> ExtraNeed.DTC
        "health.alerts" -> ExtraNeed.ALERTS
        "charge.soc", "charge.gained", "charge.duration", "charge.cost" -> ExtraNeed.LAST_CHARGE
        "period.todayKm" -> ExtraNeed.TODAY
        "trip.duration", "trip.avgSpeed" -> ExtraNeed.CLOCK
        "phev.coolant" -> ExtraNeed.COOLANT
        "phev.fuelWeek" -> ExtraNeed.FUEL_WEEK
        "drive.motorTempF", "drive.motorTempR", "drive.invTempF", "drive.invTempR" -> ExtraNeed.MOTOR_TEMPS // fork: one motor °C source
        else -> null
    }
}
