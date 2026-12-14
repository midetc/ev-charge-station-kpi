package ua.kpi.evcharge.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StationDao {
    @Query("SELECT * FROM stations ORDER BY name")
    fun observeAll(): Flow<List<ChargingStation>>

    @Query("SELECT * FROM stations WHERE id = :id")
    fun observeById(id: Long): Flow<ChargingStation?>

    @Query("SELECT * FROM stations WHERE id = :id")
    suspend fun getById(id: Long): ChargingStation?

    @Query("SELECT COUNT(*) FROM stations")
    suspend fun count(): Int

    @Insert
    suspend fun insert(station: ChargingStation): Long

    @Update
    suspend fun update(station: ChargingStation)

    @Delete
    suspend fun delete(station: ChargingStation)

    @Query("SELECT name FROM stations")
    suspend fun names(): List<String>

    @Query("SELECT * FROM stations WHERE name = :name LIMIT 1")
    suspend fun getByName(name: String): ChargingStation?
}

@Dao
interface PortDao {
    @Query("SELECT * FROM ports WHERE stationId = :stationId ORDER BY id")
    fun observeForStation(stationId: Long): Flow<List<ChargePort>>

    @Query("SELECT * FROM ports")
    fun observeAll(): Flow<List<ChargePort>>

    @Query("SELECT * FROM ports WHERE stationId = :stationId ORDER BY id")
    suspend fun forStation(stationId: Long): List<ChargePort>

    @Query("SELECT * FROM ports WHERE id = :id")
    suspend fun getById(id: Long): ChargePort?

    @Insert
    suspend fun insert(port: ChargePort): Long

    @Update
    suspend fun update(port: ChargePort)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<ChargingSession>>

    @Query("SELECT * FROM sessions WHERE state = 'ACTIVE' LIMIT 1")
    fun observeActive(): Flow<ChargingSession?>

    @Query("SELECT * FROM sessions WHERE state = 'ACTIVE' LIMIT 1")
    suspend fun getActive(): ChargingSession?

    @Query("SELECT COUNT(*) FROM sessions WHERE state != 'ACTIVE'")
    suspend fun finishedCount(): Int

    @Insert
    suspend fun insert(session: ChargingSession): Long

    @Update
    suspend fun update(session: ChargingSession)
}
