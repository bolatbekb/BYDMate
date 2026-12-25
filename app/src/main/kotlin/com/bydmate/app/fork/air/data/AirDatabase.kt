package com.bydmate.app.fork.air.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.bydmate.app.demo.DemoMode

/** fork-only database of the outside PM2.5 track; separate from the author's AppDatabase (and its trip points). */
@Database(entities = [AirSample::class], version = AirDatabase.SCHEMA_VERSION, exportSchema = true)
abstract class AirDatabase : RoomDatabase() {
    abstract fun dao(): AirSampleDao

    companion object {
        const val SCHEMA_VERSION = 1
        const val FILE_NAME = "fork_air.db"
        const val DEMO_FILE_NAME = "fork_air_demo.db"

        @Volatile private var instance: AirDatabase? = null

        /** The process's one database; the demo writes its own file, never the real one. */
        fun get(context: Context): AirDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AirDatabase::class.java,
                if (DemoMode.isOn(context)) DEMO_FILE_NAME else FILE_NAME,
            ).build().also { instance = it }
        }
    }
}
