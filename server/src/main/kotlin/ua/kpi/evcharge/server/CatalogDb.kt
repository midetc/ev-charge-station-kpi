package ua.kpi.evcharge.server

import ua.kpi.evcharge.catalog.RemotePort
import ua.kpi.evcharge.catalog.RemoteStation
import java.sql.Connection
import java.sql.DriverManager

data class StoredStation(
    val externalKey: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val pricePerKwh: Double,
    val source: String,
    val ports: List<RemotePort>
)

/**
 * Кеш каталогу в SQLite. Оновлення замінює попередній знімок однією транзакцією.
 */
class CatalogDb(path: String) : AutoCloseable {
    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite:$path").also { jdbc ->
        jdbc.createStatement().use { it.execute("PRAGMA foreign_keys = ON") }
    }

    init {
        connection.createStatement().use { statement ->
            statement.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS stations (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    external_key TEXT NOT NULL UNIQUE,
                    name TEXT NOT NULL,
                    address TEXT NOT NULL,
                    latitude REAL NOT NULL,
                    longitude REAL NOT NULL,
                    price_per_kwh REAL NOT NULL,
                    source TEXT NOT NULL
                )
                """.trimIndent()
            )
            statement.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS ports (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    station_id INTEGER NOT NULL REFERENCES stations(id) ON DELETE CASCADE,
                    name TEXT NOT NULL,
                    connector TEXT NOT NULL,
                    max_power_kw REAL NOT NULL,
                    status TEXT NOT NULL
                )
                """.trimIndent()
            )
        }
    }

    fun replaceAll(stations: List<RemoteStation>, source: String): Int = synchronized(connection) {
        connection.autoCommit = false
        try {
            connection.createStatement().use { statement ->
                statement.executeUpdate("DELETE FROM ports")
                statement.executeUpdate("DELETE FROM stations")
            }
            val insertStation = connection.prepareStatement(
                """
                INSERT INTO stations(external_key, name, address, latitude, longitude, price_per_kwh, source)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                java.sql.Statement.RETURN_GENERATED_KEYS
            )
            val insertPort = connection.prepareStatement(
                """
                INSERT INTO ports(station_id, name, connector, max_power_kw, status)
                VALUES (?, ?, ?, ?, ?)
                """.trimIndent()
            )
            stations.forEach { station ->
                insertStation.setString(1, station.externalKey.ifBlank { station.name })
                insertStation.setString(2, station.name)
                insertStation.setString(3, station.address)
                insertStation.setDouble(4, station.latitude)
                insertStation.setDouble(5, station.longitude)
                insertStation.setDouble(6, station.pricePerKwh)
                insertStation.setString(7, source)
                insertStation.executeUpdate()
                val keys = insertStation.generatedKeys
                keys.next()
                val stationId = keys.getLong(1)
                keys.close()
                station.ports.forEach { port ->
                    insertPort.setLong(1, stationId)
                    insertPort.setString(2, port.name)
                    insertPort.setString(3, port.connector)
                    insertPort.setDouble(4, port.maxPowerKw)
                    insertPort.setString(5, port.status)
                    insertPort.executeUpdate()
                }
            }
            insertStation.close()
            insertPort.close()
            connection.commit()
            stations.size
        } catch (error: Exception) {
            connection.rollback()
            throw error
        } finally {
            connection.autoCommit = true
        }
    }

    fun list(): List<StoredStation> = synchronized(connection) {
        val stations = mutableListOf<StoredStation>()
        connection.createStatement().use { statement ->
            val rows = statement.executeQuery("SELECT id, external_key, name, address, latitude, longitude, price_per_kwh, source FROM stations ORDER BY name")
            while (rows.next()) {
                val id = rows.getLong("id")
                stations += StoredStation(
                    externalKey = rows.getString("external_key"),
                    name = rows.getString("name"),
                    address = rows.getString("address"),
                    latitude = rows.getDouble("latitude"),
                    longitude = rows.getDouble("longitude"),
                    pricePerKwh = rows.getDouble("price_per_kwh"),
                    source = rows.getString("source"),
                    ports = portsOf(id)
                )
            }
            rows.close()
        }
        stations
    }

    private fun portsOf(stationId: Long): List<RemotePort> {
        val ports = mutableListOf<RemotePort>()
        val query = connection.prepareStatement(
            "SELECT name, connector, max_power_kw, status FROM ports WHERE station_id = ? ORDER BY id"
        )
        query.setLong(1, stationId)
        val rows = query.executeQuery()
        while (rows.next()) {
            ports += RemotePort(
                name = rows.getString("name"),
                connector = rows.getString("connector"),
                maxPowerKw = rows.getDouble("max_power_kw"),
                status = rows.getString("status")
            )
        }
        rows.close()
        query.close()
        return ports
    }

    override fun close() {
        connection.close()
    }
}
