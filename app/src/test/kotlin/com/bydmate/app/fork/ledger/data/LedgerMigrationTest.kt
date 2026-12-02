package com.bydmate.app.fork.ledger.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class LedgerMigrationTest {

    private val dbName = "ledger-migration-test-1-2.db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LedgerDatabase::class.java,
    )

    @Test
    fun `1 to 2 keeps refuels and expenses and adds an empty trip_tank`() {
        helper.createDatabase(dbName, 1).use { old ->
            old.execSQL(
                "INSERT INTO refuels (id, date, odometer_km, liters, total_cost, price_per_liter, full_tank, " +
                    "missed_before, car_fuel_total_l, tank_percent_before, tank_percent_after, lat, lon, place, " +
                    "note, source, status, import_key) VALUES " +
                    "(7, 1000, 12345.6, 41.5, 90.0, 2.17, 1, 0, 858.0, 20, 95, NULL, NULL, NULL, NULL, " +
                    "'manual', 'confirmed', NULL)"
            )
            old.execSQL(
                "INSERT INTO expense_categories (id, name, builtin_key, color, sort, archived) " +
                    "VALUES (1, 'ТО', 'service', NULL, 0, 0)"
            )
            old.execSQL(
                "INSERT INTO expenses (id, date, odometer_km, category_id, amount, title, note, source, import_key) " +
                    "VALUES (3, 2000, NULL, 1, 150.0, 'oil', NULL, 'manual', NULL)"
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 2, true, LedgerDatabase.MIGRATION_1_2)

        migrated.query("SELECT id, liters, tank_percent_before, tank_percent_after FROM refuels").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(7L, c.getLong(0))
            assertEquals(41.5, c.getDouble(1), 1e-9)
            assertEquals(20, c.getInt(2))
            assertEquals(95, c.getInt(3))
        }
        migrated.query("SELECT id, amount FROM expenses").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals(3L, c.getLong(0))
            assertEquals(150.0, c.getDouble(1), 1e-9)
        }
        migrated.query("SELECT COUNT(*) FROM trip_tank").use { c ->
            c.moveToFirst()
            assertEquals(0, c.getInt(0))
        }
        migrated.close()
    }

    /** The app's own builder must carry the migration: an existing v1 install opens as v2 with its refuels. */
    @Test
    fun `a v1 file opens through build with its refuels and an empty trip_tank`() {
        val name = "ledger-build-v1.db"
        helper.createDatabase(name, 1).use { old ->
            old.execSQL(
                "INSERT INTO refuels (id, date, odometer_km, liters, total_cost, price_per_liter, full_tank, " +
                    "missed_before, car_fuel_total_l, tank_percent_before, tank_percent_after, lat, lon, place, " +
                    "note, source, status, import_key) VALUES " +
                    "(7, 1000, 12345.6, 41.5, 90.0, 2.17, 1, 0, 858.0, 20, 95, NULL, NULL, NULL, NULL, " +
                    "'manual', 'confirmed', NULL)"
            )
        }
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = LedgerDatabase.build(ctx, name)
        try {
            runBlocking {
                assertEquals(41.5, db.refuelDao().getAllAsc().single().liters, 1e-9)
                assertTrue(db.tripTankDao().all().first().isEmpty())
                db.tripTankDao().upsertStart(1L, 64, 858.0)
                assertEquals(64, db.tripTankDao().byTrip(1L)!!.pctStart)
            }
            assertEquals(LedgerDatabase.SCHEMA_VERSION, db.openHelper.writableDatabase.version)
        } finally {
            db.close()
            ctx.deleteDatabase(name)
        }
    }
}
