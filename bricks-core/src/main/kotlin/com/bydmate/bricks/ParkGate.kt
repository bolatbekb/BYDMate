package com.bydmate.bricks

object ParkGate {
    const val GEAR_P = 1
    fun canEnter(gear: Int?, speedKmh: Int?): Boolean = gear == GEAR_P || speedKmh == 0
    fun mustLeave(gear: Int?, speedKmh: Int?): Boolean = gear != GEAR_P && speedKmh != null && speedKmh != 0
}
