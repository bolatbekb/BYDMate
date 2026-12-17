package com.bydmate.app.fork.air.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query

/** One outside PM2.5 reading during a trip, at the GPS fix it was taken at. fork-local. */
@Entity(tableName = "air_samples", indices = [Index("ts")])
data class AirSample(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Wall-clock time of the reading, ms. */
    val ts: Long,
    val lat: Double,
    val lon: Double,
    /** Horizontal accuracy of the fix, m; null when the fix had none. */
    @ColumnInfo(name = "accuracy_m") val accuracyM: Float? = null,
    /** Outside PM2.5, µg/m³, as the car's sensor gives it (whole numbers). */
    @ColumnInfo(name = "pm25_out") val pm25Out: Int,
)

@Dao
interface AirSampleDao {
    @Insert suspend fun insert(s: AirSample): Long

    @Query("SELECT * FROM air_samples ORDER BY ts")
    suspend fun all(): List<AirSample>

    @Query("SELECT COUNT(*) FROM air_samples")
    suspend fun count(): Int

    @Query("DELETE FROM air_samples")
    suspend fun clear()
}
