package ua.kpi.evcharge.domain

import ua.kpi.evcharge.data.ChargePort

object PortRollup {
    fun status(ports: List<ChargePort>): String {
        if (ports.isEmpty()) return StationStatus.FREE
        if (ports.any { it.status == StationStatus.CHARGING }) return StationStatus.CHARGING
        if (ports.any { it.status == StationStatus.FREE }) return StationStatus.FREE
        if (ports.all { it.status == StationStatus.FAULT }) return StationStatus.FAULT
        return StationStatus.BUSY
    }

    fun freeCount(ports: List<ChargePort>): Int = ports.count { it.status == StationStatus.FREE }
}
