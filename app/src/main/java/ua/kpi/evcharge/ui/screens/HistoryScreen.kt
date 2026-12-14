package ua.kpi.evcharge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.kpi.evcharge.domain.ChargeMath
import ua.kpi.evcharge.domain.SessionState
import ua.kpi.evcharge.ui.EvViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(viewModel: EvViewModel) {
    val sessions by viewModel.sessions.collectAsState()
    val stations by viewModel.stations.collectAsState()
    val names = stations.associate { it.id to it.name }
    val dateFormat = rememberDateFormat()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Історія", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        if (sessions.isEmpty()) {
            item { Text("Сесій ще немає. Почніть зарядку на вільній станції.") }
        }
        items(sessions, key = { it.id }) { session ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(names[session.stationId] ?: "Станція #${session.stationId}", fontWeight = FontWeight.SemiBold)
                    Text(dateFormat.format(Date(session.startedAt)))
                    Text(
                        "${session.startSoc}% → ${ChargeMath.soc(session).toInt()}% · " +
                            "${format(session.energyKwh)} кВт·год · ${format(session.costUah)} грн"
                    )
                    Text(SessionState.label(session.state), color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun rememberDateFormat(): SimpleDateFormat {
    return androidx.compose.runtime.remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("uk")) }
}
