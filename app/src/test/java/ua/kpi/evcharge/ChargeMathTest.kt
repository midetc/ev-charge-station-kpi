package ua.kpi.evcharge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.evcharge.data.ChargingSession
import ua.kpi.evcharge.data.ChargingStation
import ua.kpi.evcharge.domain.ChargeMath
import ua.kpi.evcharge.domain.SessionState
import ua.kpi.evcharge.domain.StationStatus

class ChargeMathTest {
    @Test
    fun energyIsPowerTimesHours() {
        assertEquals(25.0, ChargeMath.energyKwh(50.0, 0.5), 0.001)
    }

    @Test
    fun costIsEnergyTimesTariff() {
        assertEquals(244.0, ChargeMath.costUah(20.0, 12.2), 0.001)
    }

    @Test
    fun dcCurrentUses400Volts() {
        assertEquals(125.0, ChargeMath.currentAmps(50.0, "CCS"), 0.1)
    }

    @Test
    fun sessionDoesNotPassTargetSoc() {
        val station = ChargingStation(
            id = 1,
            name = "Тест",
            address = "Київ",
            connector = "CCS",
            maxPowerKw = 150.0,
            pricePerKwh = 10.0,
            status = StationStatus.CHARGING,
            availablePorts = 1
        )
        val session = ChargingSession(
            stationId = 1,
            startedAt = 0,
            startSoc = 70,
            targetSoc = 80,
            batteryKwh = 60.0,
            state = SessionState.ACTIVE
        )
        val next = ChargeMath.advance(session, station, 3600.0)
        assertTrue(ChargeMath.soc(next) <= 80.0)
        assertEquals(6.0, next.energyKwh, 0.05)
    }
}
