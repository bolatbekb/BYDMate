package com.bydmate.app.fork.ledger.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import java.io.File

/**
 * A ledger file exactly as a v1 build left it: the tables, indices and identity hash of the
 * exported `1.json` schema (a test asset), `user_version = 1`.
 */
object LedgerV1File {
    fun create(context: Context, file: File, seed: (SQLiteDatabase) -> Unit = {}): File {
        file.parentFile?.mkdirs()
        listOf("", "-journal", "-wal", "-shm").forEach { File(file.path + it).delete() }
        val schema = context.assets.open("com.bydmate.app.fork.ledger.data.LedgerDatabase/1.json")
            .bufferedReader().use { JSONObject(it.readText()) }.getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val e = entities.getJSONObject(i)
                val table = e.getString("tableName")
                db.execSQL(e.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = e.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            seed(db)
            db.version = 1
        }
        return file
    }

    /** One confirmed refuel row in v1 columns. */
    fun insertRefuel(db: SQLiteDatabase, id: Long, liters: Double) {
        db.execSQL(
            "INSERT INTO refuels (id, date, odometer_km, liters, total_cost, price_per_liter, full_tank, " +
                "missed_before, car_fuel_total_l, tank_percent_before, tank_percent_after, lat, lon, place, " +
                "note, source, status, import_key) VALUES " +
                "($id, 1000, 12345.6, $liters, 90.0, 2.17, 1, 0, 858.0, 20, 95, NULL, NULL, NULL, NULL, " +
                "'manual', 'confirmed', NULL)"
        )
    }
}
