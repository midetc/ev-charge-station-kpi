package ua.kpi.evcharge.domain

import ua.kpi.evcharge.data.ChargingSession
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object SessionCsv {
    private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun build(sessions: List<ChargingSession>, names: Map<Long, String>): String {
        val header = "station,started,state,start_soc,target_soc,energy_kwh,cost_uah"
        val rows = sessions.map { session ->
            listOf(
                names[session.stationId] ?: "Станція ${session.stationId}",
                stamp.format(Date(session.startedAt)),
                SessionState.label(session.state),
                session.startSoc.toString(),
                session.targetSoc.toString(),
                String.format(Locale.US, "%.3f", session.energyKwh),
                String.format(Locale.US, "%.2f", session.costUah)
            ).joinToString(",") { cell(it) }
        }
        return (listOf(header) + rows).joinToString("\n")
    }

    fun cell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.any { it == ',' || it == '"' || it == '\n' }) "\"$escaped\"" else escaped
    }
}
