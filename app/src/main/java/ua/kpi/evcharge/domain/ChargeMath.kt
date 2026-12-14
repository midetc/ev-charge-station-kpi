package ua.kpi.evcharge.domain

import ua.kpi.evcharge.data.ChargingSession
import ua.kpi.evcharge.data.ChargingStation
import kotlin.math.sqrt

object ChargeMath {
    const val TAPER_FROM_SOC = 80.0
    const val TAPER_FACTOR = 0.55
    private const val DC_VOLTAGE = 400.0
    private const val AC_VOLTAGE = 400.0
    private const val POWER_FACTOR = 0.95

    fun energyKwh(powerKw: Double, hours: Double): Double = powerKw * hours

    fun costUah(energyKwh: Double, pricePerKwh: Double): Double = energyKwh * pricePerKwh

    fun soc(session: ChargingSession): Double {
        if (session.batteryKwh <= 0.0) return session.startSoc.toDouble()
        return session.startSoc + session.energyKwh / session.batteryKwh * 100.0
    }

    fun deliveredPowerKw(maxPowerKw: Double, socNow: Double): Double {
        val factor = if (socNow >= TAPER_FROM_SOC) TAPER_FACTOR else 1.0
        return maxPowerKw * factor
    }

    /**
     * Для CCS і CHAdeMO струм рахується як для DC-лінії 400 В.
     * Для Type 2 — трифазна мережа 400 В з коефіцієнтом потужності 0,95.
     */
    fun currentAmps(powerKw: Double, connector: String): Double {
        if (powerKw <= 0.0) return 0.0
        return if (connector == "Type 2") {
            powerKw * 1000.0 / (sqrt(3.0) * AC_VOLTAGE * POWER_FACTOR)
        } else {
            powerKw * 1000.0 / DC_VOLTAGE
        }
    }

    fun voltage(connector: String): Double = if (connector == "Type 2") AC_VOLTAGE else DC_VOLTAGE

    fun advance(session: ChargingSession, station: ChargingStation, seconds: Double): ChargingSession {
        return advance(session, station.maxPowerKw, station.pricePerKwh, seconds)
    }

    fun advance(session: ChargingSession, maxPowerKw: Double, pricePerKwh: Double, seconds: Double): ChargingSession {
        val socNow = soc(session)
        if (socNow >= session.targetSoc || seconds <= 0.0) return session
        val power = deliveredPowerKw(maxPowerKw, socNow)
        var energy = session.energyKwh + energyKwh(power, seconds / 3600.0)
        var nextSoc = session.startSoc + energy / session.batteryKwh * 100.0
        if (nextSoc > session.targetSoc) {
            nextSoc = session.targetSoc.toDouble()
            energy = (nextSoc - session.startSoc) / 100.0 * session.batteryKwh
        }
        return session.copy(
            energyKwh = energy,
            costUah = costUah(energy, pricePerKwh),
            avgPowerKw = power
        )
    }

    fun etaMinutes(session: ChargingSession, maxPowerKw: Double): Int {
        val socNow = soc(session)
        val remainKwh = ((session.targetSoc - socNow) / 100.0) * session.batteryKwh
        if (remainKwh <= 0.0) return 0
        val power = deliveredPowerKw(maxPowerKw, socNow).coerceAtLeast(0.1)
        return ((remainKwh / power) * 60.0).toInt().coerceAtLeast(0)
    }

    fun reachedTarget(session: ChargingSession): Boolean = soc(session) >= session.targetSoc - 0.05
}
