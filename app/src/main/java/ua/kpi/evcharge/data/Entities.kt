package ua.kpi.evcharge.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "stations")
data class ChargingStation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String,
    val connector: String,
    val maxPowerKw: Double,
    val pricePerKwh: Double,
    val status: String,
    val availablePorts: Int,
    val latitude: Double = 50.4501,
    val longitude: Double = 30.5234
)

@Entity(
    tableName = "ports",
    foreignKeys = [
        ForeignKey(
            entity = ChargingStation::class,
            parentColumns = ["id"],
            childColumns = ["stationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("stationId")]
)
data class ChargePort(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stationId: Long,
    val name: String,
    val connector: String,
    val maxPowerKw: Double,
    val status: String
)

@Entity(
    tableName = "sessions",
    foreignKeys = [
        ForeignKey(
            entity = ChargingStation::class,
            parentColumns = ["id"],
            childColumns = ["stationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("stationId")]
)
data class ChargingSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val stationId: Long,
    val startedAt: Long,
    val finishedAt: Long? = null,
    val startSoc: Int,
    val targetSoc: Int,
    val batteryKwh: Double,
    val energyKwh: Double = 0.0,
    val costUah: Double = 0.0,
    val avgPowerKw: Double = 0.0,
    val state: String,
    val portId: Long = 0
)
