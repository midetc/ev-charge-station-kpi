package ua.kpi.evcharge.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import ua.kpi.evcharge.catalog.CatalogMerge
import ua.kpi.evcharge.catalog.CatalogSource
import ua.kpi.evcharge.catalog.RemoteStation
import ua.kpi.evcharge.domain.PortRollup
import ua.kpi.evcharge.domain.SessionState
import ua.kpi.evcharge.domain.StationStatus

class StationRepository(
    private val db: AppDatabase,
    private val catalog: CatalogSource
) {
    private val stations = db.stationDao()
    private val sessions = db.sessionDao()
    private val ports = db.portDao()

    fun observeStations(): Flow<List<ChargingStation>> = stations.observeAll()
    fun observeStation(id: Long): Flow<ChargingStation?> = stations.observeById(id)
    fun observeSessions(): Flow<List<ChargingSession>> = sessions.observeAll()
    fun observeActive(): Flow<ChargingSession?> = sessions.observeActive()
    fun observePorts(stationId: Long): Flow<List<ChargePort>> = ports.observeForStation(stationId)
    fun observeAllPorts(): Flow<List<ChargePort>> = ports.observeAll()

    suspend fun getStation(id: Long): ChargingStation? = stations.getById(id)
    suspend fun getActive(): ChargingSession? = sessions.getActive()
    suspend fun getPort(id: Long): ChargePort? = if (id == 0L) null else ports.getById(id)

    suspend fun prepare() {
        if (stations.count() == 0) {
            demoStations().forEach { (station, portList) -> insertWithPorts(station, portList) }
        }
        if (sessions.finishedCount() == 0) {
            seedHistory()
        }
    }

    private suspend fun seedHistory() {
        seedFinished("КПІ, корпус 1", startSoc = 25, targetSoc = 70, energy = 12.4, cost = 110.4, hoursAgo = 26)
        seedFinished("Ocean Plaza", startSoc = 18, targetSoc = 80, energy = 28.6, cost = 440.4, hoursAgo = 8)
        seedFinished("Лівобережна", startSoc = 40, targetSoc = 90, energy = 19.2, cost = 234.2, hoursAgo = 2)
    }

    private suspend fun seedFinished(
        stationName: String,
        startSoc: Int,
        targetSoc: Int,
        energy: Double,
        cost: Double,
        hoursAgo: Int
    ) {
        val station = stations.getByName(stationName) ?: return
        val port = ports.forStation(station.id).firstOrNull { it.status != StationStatus.FAULT }
            ?: ports.forStation(station.id).firstOrNull()
            ?: return
        val started = System.currentTimeMillis() - hoursAgo * 3_600_000L
        sessions.insert(
            ChargingSession(
                stationId = station.id,
                startedAt = started,
                finishedAt = started + 35 * 60_000L,
                startSoc = startSoc,
                targetSoc = targetSoc,
                batteryKwh = 60.0,
                energyKwh = energy,
                costUah = cost,
                avgPowerKw = port.maxPowerKw,
                state = SessionState.DONE,
                portId = port.id
            )
        )
    }

    fun catalogLabel(): String = catalog.name

    suspend fun refreshCatalog(): Int {
        val fresh = CatalogMerge.missing(stations.names().toSet(), catalog.load())
        fresh.forEach { remote ->
            insertWithPorts(remote.toStation(), remote.toPorts())
        }
        return fresh.size
    }

    suspend fun saveStation(station: ChargingStation) {
        if (station.id == 0L) {
            val placed = station.copy(
                latitude = if (station.latitude == 0.0) 50.45 else station.latitude,
                longitude = if (station.longitude == 0.0) 30.52 else station.longitude
            )
            insertWithPorts(
                placed,
                listOf(
                    ChargePort(
                        stationId = 0,
                        name = "Порт 1",
                        connector = placed.connector,
                        maxPowerKw = placed.maxPowerKw,
                        status = StationStatus.FREE
                    )
                )
            )
        } else {
            stations.update(station)
        }
    }

    suspend fun deleteStation(station: ChargingStation) {
        stations.delete(station)
    }

    suspend fun startSession(
        station: ChargingStation,
        port: ChargePort,
        startSoc: Int,
        targetSoc: Int,
        batteryKwh: Double
    ): Long {
        return db.withTransaction {
            val id = sessions.insert(
                ChargingSession(
                    stationId = station.id,
                    startedAt = System.currentTimeMillis(),
                    startSoc = startSoc,
                    targetSoc = targetSoc,
                    batteryKwh = batteryKwh,
                    state = SessionState.ACTIVE,
                    portId = port.id,
                    avgPowerKw = port.maxPowerKw
                )
            )
            ports.update(port.copy(status = StationStatus.CHARGING))
            rewriteStationStatus(station.id)
            id
        }
    }

    suspend fun updateSession(session: ChargingSession) {
        sessions.update(session)
    }

    suspend fun finishSession(session: ChargingSession) {
        db.withTransaction {
            sessions.update(session)
            val port = if (session.portId == 0L) null else ports.getById(session.portId)
            if (port != null && port.status == StationStatus.CHARGING) {
                ports.update(port.copy(status = StationStatus.FREE))
            }
            rewriteStationStatus(session.stationId)
        }
    }

    private suspend fun rewriteStationStatus(stationId: Long) {
        val station = stations.getById(stationId) ?: return
        val all = ports.forStation(stationId)
        stations.update(
            station.copy(
                status = PortRollup.status(all),
                availablePorts = PortRollup.freeCount(all),
                connector = all.firstOrNull()?.connector ?: station.connector,
                maxPowerKw = all.maxOfOrNull { it.maxPowerKw } ?: station.maxPowerKw
            )
        )
    }

    private suspend fun insertWithPorts(station: ChargingStation, portList: List<ChargePort>) {
        val id = stations.insert(
            station.copy(
                status = PortRollup.status(portList),
                availablePorts = PortRollup.freeCount(portList),
                connector = portList.firstOrNull()?.connector ?: station.connector,
                maxPowerKw = portList.maxOfOrNull { it.maxPowerKw } ?: station.maxPowerKw
            )
        )
        portList.forEach { ports.insert(it.copy(stationId = id)) }
    }

    private fun demoStations(): List<Pair<ChargingStation, List<ChargePort>>> {
        return listOf(
            place("КПІ, корпус 1", "Берестейський проспект, 37", 50.4496, 30.4601, 8.90) to listOf(
                port("Порт A", "Type 2", 22.0, StationStatus.FREE),
                port("Порт B", "Type 2", 22.0, StationStatus.FREE)
            ),
            place("Ocean Plaza", "вул. Антоновича, 176", 50.4116, 30.5225, 15.40) to listOf(
                port("Порт A", "CCS", 150.0, StationStatus.BUSY),
                port("Порт B", "CCS", 150.0, StationStatus.FREE)
            ),
            place("Лівобережна", "вул. Микільсько-Слобідська, 2", 50.4514, 30.5983, 12.20) to listOf(
                port("Порт A", "CHAdeMO", 50.0, StationStatus.FREE),
                port("Порт B", "Type 2", 22.0, StationStatus.FREE)
            ),
            place("Академмістечко", "просп. Академіка Палладіна, 16", 50.4648, 30.3552, 7.50) to listOf(
                port("Порт A", "Type 2", 11.0, StationStatus.FAULT)
            )
        )
    }

    private fun place(name: String, address: String, lat: Double, lon: Double, price: Double) = ChargingStation(
        name = name,
        address = address,
        connector = "Type 2",
        maxPowerKw = 22.0,
        pricePerKwh = price,
        status = StationStatus.FREE,
        availablePorts = 1,
        latitude = lat,
        longitude = lon
    )

    private fun port(name: String, connector: String, power: Double, status: String) = ChargePort(
        stationId = 0,
        name = name,
        connector = connector,
        maxPowerKw = power,
        status = status
    )

    private fun RemoteStation.toStation() = ChargingStation(
        name = name,
        address = address,
        connector = ports.firstOrNull()?.connector ?: "CCS",
        maxPowerKw = ports.maxOfOrNull { it.maxPowerKw } ?: 0.0,
        pricePerKwh = pricePerKwh,
        status = StationStatus.FREE,
        availablePorts = ports.size,
        latitude = latitude,
        longitude = longitude
    )

    private fun RemoteStation.toPorts() = ports.map {
        ChargePort(
            stationId = 0,
            name = it.name,
            connector = it.connector,
            maxPowerKw = it.maxPowerKw,
            status = it.status
        )
    }
}
