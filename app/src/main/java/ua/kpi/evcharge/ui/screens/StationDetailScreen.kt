package ua.kpi.evcharge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ua.kpi.evcharge.data.ChargePort
import ua.kpi.evcharge.domain.ChargeMath
import ua.kpi.evcharge.domain.StationStatus
import ua.kpi.evcharge.ui.EvViewModel
import ua.kpi.evcharge.ui.components.PowerChart
import ua.kpi.evcharge.ui.components.statusColor

@Composable
fun StationDetailScreen(stationId: Long, viewModel: EvViewModel, onBack: () -> Unit) {
    val station by viewModel.stationFlow(stationId).collectAsState(initial = null)
    val active by viewModel.active.collectAsState()
    val history by viewModel.powerHistory.collectAsState()
    val current = station ?: return

    var startSoc by remember { mutableStateOf("20") }
    var targetSoc by remember { mutableStateOf("80") }
    var battery by remember { mutableStateOf("60") }
    val ports by viewModel.portsFlow(stationId).collectAsState(initial = emptyList())
    var selectedPortId by remember(stationId) { mutableStateOf<Long?>(null) }
    val selected = ports.firstOrNull { it.id == selectedPortId } ?: ports.firstOrNull { it.status == StationStatus.FREE }
    val mine = active?.takeIf { it.stationId == stationId }
    val livePort = ports.firstOrNull { it.id == mine?.portId }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(current.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(current.address)
        Text("${current.connector} · до ${format(current.maxPowerKw)} кВт · ${format(current.pricePerKwh)} грн/кВт·год")
        Text("Статус: ${StationStatus.label(current.status)}")

        if (mine != null) {
            val soc = ChargeMath.soc(mine)
            val connector = livePort?.connector ?: current.connector
            val cap = livePort?.maxPowerKw ?: current.maxPowerKw
            val amps = ChargeMath.currentAmps(mine.avgPowerKw, connector)
            val minutes = ((System.currentTimeMillis() - mine.startedAt) / 60000).toInt()
            Text("${soc.toInt()}%", fontSize = 48.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            LinearProgressIndicator(
                progress = { (soc / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth()
            )
            Text("Ціль ${mine.targetSoc}% · ${livePort?.name ?: "порт"} · залишилось близько ${ChargeMath.etaMinutes(mine, cap)} хв")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("Потужність", "${format(mine.avgPowerKw)} кВт")
                Metric("Струм", "${format(amps)} А")
                Metric("Напруга", "${ChargeMath.voltage(connector).toInt()} В")
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("Енергія", "${format(mine.energyKwh)} кВт·год")
                Metric("Вартість", "${format(mine.costUah)} грн")
                Metric("Час", "$minutes хв")
            }
            Text("Потужність сесії, кВт")
            PowerChart(history)
            Button(onClick = viewModel::stopCharge, modifier = Modifier.fillMaxWidth()) {
                Text("Зупинити")
            }
        } else {
            Text("Порти", fontWeight = FontWeight.SemiBold)
            if (ports.isEmpty()) {
                Text("У цієї станції ще немає портів.")
            }
            ports.forEach { item ->
                PortRow(item, selected = item.id == selected?.id) {
                    selectedPortId = item.id
                }
            }
            Text("Параметри сесії", fontWeight = FontWeight.SemiBold)
            OutlinedTextField(startSoc, { startSoc = it }, label = { Text("Початковий SOC, %") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(targetSoc, { targetSoc = it }, label = { Text("Цільовий SOC, %") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(battery, { battery = it }, label = { Text("Ємність батареї, кВт·год") }, modifier = Modifier.fillMaxWidth())
            val port = selected
            val canStart = port != null && port.status == StationStatus.FREE && active == null
            Button(
                onClick = {
                    if (port == null) return@Button
                    viewModel.startCharge(
                        current,
                        port,
                        startSoc.toIntOrNull() ?: -1,
                        targetSoc.toIntOrNull() ?: -1,
                        battery.replace(',', '.').toDoubleOrNull() ?: 0.0
                    )
                },
                enabled = canStart,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (port == null) "Немає порту" else "Почати на ${port.name}") }
            if (!canStart) {
                val why = when {
                    active != null -> "Спочатку завершіть іншу сесію"
                    port == null -> "Оберіть порт"
                    port.status == StationStatus.BUSY -> "Цей порт зайнятий"
                    port.status == StationStatus.FAULT -> "Цей порт несправний"
                    port.status == StationStatus.CHARGING -> "Цей порт уже заряджає"
                    else -> "Порт зараз недоступний"
                }
                Text(why, color = MaterialTheme.colorScheme.error)
            }
        }

        if (mine == null && current.status != StationStatus.CHARGING) {
            OutlinedButton(
                onClick = {
                    viewModel.deleteStation(current)
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Видалити станцію") }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Назад") }
    }
}

@Composable
private fun PortRow(port: ChargePort, selected: Boolean, onClick: () -> Unit) {
    val mark = if (selected) "●" else "○"
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$mark ${port.name} · ${port.connector} · ${format(port.maxPowerKw)} кВт")
            Text(StationStatus.label(port.status), color = statusColor(port.status))
        }
    }
}

@Composable
private fun Metric(title: String, value: String) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
