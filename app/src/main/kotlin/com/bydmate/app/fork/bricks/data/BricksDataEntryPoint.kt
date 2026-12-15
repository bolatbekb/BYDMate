package com.bydmate.app.fork.bricks.data

import com.bydmate.app.data.autoservice.Pm25Reader
import com.bydmate.app.data.dtc.DtcScanRepository
import com.bydmate.app.data.repository.ChargeRepository
import com.bydmate.app.data.repository.SettingsRepository
import com.bydmate.app.data.repository.TripRepository
import com.bydmate.app.domain.cost.CostCalculator
import com.bydmate.app.fork.alerts.center.AlertCenter
import com.bydmate.app.fork.cells.coolant.CoolantReader
import com.bydmate.app.fork.cells.data.CellRepository
import com.bydmate.app.fork.cells.data.CellsSettings
import com.bydmate.app.fork.cells.motors.MotorTempsSource
import com.bydmate.app.fork.fidprobe.FrontierResolverManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** The existing singletons the bricks only read (Ruling 20): nothing here starts a collection or a scan. */
@EntryPoint
@InstallIn(SingletonComponent::class)
@Suppress("TooManyFunctions") // why: a read-only Hilt entry point exposing existing singletons — one accessor each
interface BricksDataEntryPoint {
    fun costCalculator(): CostCalculator
    fun cellsSettings(): CellsSettings
    fun cellRepository(): CellRepository
    fun dtcScanRepository(): DtcScanRepository
    fun alertCenter(): AlertCenter
    fun chargeRepository(): ChargeRepository
    fun tripRepository(): TripRepository
    fun settingsRepository(): SettingsRepository
    fun coolantReader(): CoolantReader
    fun motorTempsSource(): MotorTempsSource
    fun frontierResolverManager(): FrontierResolverManager
    fun pm25Reader(): Pm25Reader
}
