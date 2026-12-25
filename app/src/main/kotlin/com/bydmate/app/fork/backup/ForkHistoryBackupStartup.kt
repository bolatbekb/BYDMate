package com.bydmate.app.fork.backup

import android.content.Context
import com.bydmate.app.demo.DemoMode
import com.bydmate.app.fork.air.data.AirDatabase
import com.bydmate.app.fork.cells.data.CellsDatabase
import com.bydmate.app.fork.range.RangeTripRecorder
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Hands the cell history's one database (a Hilt singleton) to the backup. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ForkHistoryBackupEntryPoint {
    fun cellsDatabase(): CellsDatabase
}

/** Sets [ForkHistoryBackup.providers] at start-up; nothing in demo mode (the demo's histories never travel). fork-local. */
object ForkHistoryBackupStartup {
    private const val MB = 1024L * 1024

    fun init(context: Context) {
        if (DemoMode.isOn(context)) return
        val app = context.applicationContext
        ForkHistoryBackup.providers = listOf(
            ForkHistoryBackup.Part.Db(
                entry = CellsDatabase.FILE_NAME, fileName = CellsDatabase.FILE_NAME, maxBytes = 512 * MB,
                schema = CellsDatabase.SCHEMA_VERSION, table = "cell_snapshots",
                open = { EntryPointAccessors.fromApplication(app, ForkHistoryBackupEntryPoint::class.java).cellsDatabase() },
            ),
            ForkHistoryBackup.Part.Db(
                entry = AirDatabase.FILE_NAME, fileName = AirDatabase.FILE_NAME, maxBytes = 256 * MB,
                schema = AirDatabase.SCHEMA_VERSION, table = "air_samples",
                open = { AirDatabase.get(app) },
            ),
            ForkHistoryBackup.Part.Plain(entry = RangeTripRecorder.FILE, fileName = RangeTripRecorder.FILE, maxBytes = 8 * MB),
        )
    }
}
