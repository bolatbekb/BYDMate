package com.bydmate.app.fork.tank.ui

import com.bydmate.app.fork.ledger.data.TripTankDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The trip details and the trip tracker are not Hilt classes: they reach the tank rows through this. fork-local. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface TripTankEntryPoint {
    fun tripTankDao(): TripTankDao

    /** The fork's trip tracker writes the tank edges through this (LiveTankEdges). */
    fun tripTankRecorder(): com.bydmate.app.fork.tank.TripTankRecorder
}
