package ua.kpi.evcharge.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import ua.kpi.evcharge.data.ChargingStation
import ua.kpi.evcharge.domain.StationStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StationDialog(
    initial: ChargingStation?,
    onDismiss: () -> Unit,
    onSave: (ChargingStation) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var address by remember { mutableStateOf(initial?.address.orEmpty()) }
    var connector by remember { mutableStateOf(initial?.connector ?: "CCS") }
    var power by remember { mutableStateOf(initial?.maxPowerKw?.toString() ?: "50") }
    var price by remember { mutableStateOf(initial?.pricePerKwh?.toString() ?: "12.0") }
    var menu by remember { mutableStateOf(false) }
    val connectors = listOf("Type 2", "CCS", "CHAdeMO")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Нова станція" else "Станція") },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Назва") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(address, { address = it }, label = { Text("Адреса") }, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = it }) {
                    OutlinedTextField(
                        value = connector,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Конектор") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menu) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        connectors.forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item) },
                                onClick = {
                                    connector = item
                                    menu = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(power, { power = it }, label = { Text("Потужність, кВт") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(price, { price = it }, label = { Text("Ціна, грн/кВт·год") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    ChargingStation(
                        id = initial?.id ?: 0,
                        name = name.trim(),
                        address = address.trim(),
                        connector = connector,
                        maxPowerKw = power.replace(',', '.').toDoubleOrNull() ?: 0.0,
                        pricePerKwh = price.replace(',', '.').toDoubleOrNull() ?: -1.0,
                        status = initial?.status ?: StationStatus.FREE,
                        availablePorts = initial?.availablePorts ?: 1,
                        latitude = initial?.latitude ?: 50.4501,
                        longitude = initial?.longitude ?: 30.5234
                    )
                )
            }) { Text("Зберегти") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Скасувати") } }
    )
}
