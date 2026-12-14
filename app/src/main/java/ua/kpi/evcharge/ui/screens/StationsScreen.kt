package ua.kpi.evcharge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ua.kpi.evcharge.data.ChargingStation
import ua.kpi.evcharge.domain.StationStatus
import ua.kpi.evcharge.ui.EvViewModel
import ua.kpi.evcharge.ui.components.statusColor
import java.util.Locale

@Composable
fun StationsScreen(viewModel: EvViewModel, onOpen: (Long) -> Unit) {
    val stations by viewModel.stations.collectAsState()
    val ports by viewModel.allPortsFlow().collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<ChargingStation?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val shown = stations.filter { station ->
        val needle = query.trim()
        needle.isEmpty() ||
            station.name.contains(needle, true) ||
            station.address.contains(needle, true) ||
            station.connector.contains(needle, true)
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editing = null
                showDialog = true
            }) {
                Text("+", modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Станції", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Оберіть вільний порт. «Оновити каталог» дописує станції з мережі.",
                    color = MaterialTheme.colorScheme.secondary
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Пошук за назвою або адресою") },
                    singleLine = true
                )
                TextButton(onClick = viewModel::refreshCatalog) { Text("Оновити каталог") }
            }
            items(shown, key = { it.id }) { station ->
                val free = ports.count { it.stationId == station.id && it.status == StationStatus.FREE }
                val total = ports.count { it.stationId == station.id }
                StationCard(station, free, total) { onOpen(station.id) }
            }
            if (shown.isEmpty()) {
                item { Text("Нічого не знайдено.") }
            }
        }
    }

    if (showDialog) {
        StationDialog(
            initial = editing,
            onDismiss = { showDialog = false },
            onSave = {
                viewModel.saveStation(it)
                showDialog = false
            }
        )
    }
}

@Composable
private fun StationCard(station: ChargingStation, freePorts: Int, totalPorts: Int, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(station.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(StationStatus.label(station.status), color = statusColor(station.status))
            }
            Text(station.address, style = MaterialTheme.typography.bodyMedium)
            Text(
                "${station.connector} · до ${format(station.maxPowerKw)} кВт · вільно $freePorts з $totalPorts · ${format(station.pricePerKwh)} грн/кВт·год",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

internal fun format(value: Double): String = String.format(Locale.US, "%.1f", value)
