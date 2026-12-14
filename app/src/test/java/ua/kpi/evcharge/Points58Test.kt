package ua.kpi.evcharge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.evcharge.data.ChargePort
import ua.kpi.evcharge.data.ChargingSession
import ua.kpi.evcharge.domain.PortRollup
import ua.kpi.evcharge.domain.SessionCsv
import ua.kpi.evcharge.domain.SessionState
import ua.kpi.evcharge.domain.StationStatus
import ua.kpi.evcharge.catalog.CatalogMerge
import ua.kpi.evcharge.catalog.RemotePort
import ua.kpi.evcharge.catalog.RemoteStation

class Points58Test {
    @Test
    fun freePortKeepsStationAvailable() {
        val ports = listOf(
            port(StationStatus.BUSY),
            port(StationStatus.FREE)
        )
        assertEquals(StationStatus.FREE, PortRollup.status(ports))
        assertEquals(1, PortRollup.freeCount(ports))
    }

    @Test
    fun allFaultMeansFault() {
        assertEquals(StationStatus.FAULT, PortRollup.status(listOf(port(StationStatus.FAULT))))
    }

    @Test
    fun chargingBeatsFree() {
        val ports = listOf(port(StationStatus.FREE), port(StationStatus.CHARGING))
        assertEquals(StationStatus.CHARGING, PortRollup.status(ports))
    }

    @Test
    fun catalogSkipsStationsAlreadyStored() {
        val remote = listOf(
            remote("Ocean Plaza"),
            remote("ВДНГ")
        )
        val missing = CatalogMerge.missing(setOf("Ocean Plaza"), remote)
        assertEquals(listOf("ВДНГ"), missing.map { it.name })
    }

    @Test
    fun csvQuotesCommaInStationName() {
        val session = ChargingSession(
            stationId = 3,
            startedAt = 0L,
            startSoc = 20,
            targetSoc = 80,
            batteryKwh = 60.0,
            energyKwh = 1.5,
            costUah = 18.3,
            state = SessionState.DONE
        )
        val csv = SessionCsv.build(listOf(session), mapOf(3L to "КПІ, корпус 1"))
        assertTrue(csv.lineSequence().last().startsWith("\"КПІ, корпус 1\""))
        assertEquals("\"a,b\"", SessionCsv.cell("a,b"))
    }

    private fun port(status: String) = ChargePort(
        stationId = 1,
        name = "Порт",
        connector = "CCS",
        maxPowerKw = 50.0,
        status = status
    )

    private fun remote(name: String) = RemoteStation(
        name = name,
        address = "Київ",
        latitude = 50.4,
        longitude = 30.5,
        pricePerKwh = 10.0,
        ports = listOf(RemotePort("Порт A", "CCS", 50.0, "FREE"))
    )
}
