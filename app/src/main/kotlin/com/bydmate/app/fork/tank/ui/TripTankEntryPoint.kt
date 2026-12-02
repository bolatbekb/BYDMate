package com.bydmate.app.fork.tank.ui

import com.bydmate.app.fork.ledger.data.TripTankDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The trip details are not a Hilt screen: their tank row reaches the ledger DAO through this. fork-local. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface TripTankEntryPoint {
    fun tripTankDao(): TripTankDao
}
