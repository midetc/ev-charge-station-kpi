package ua.kpi.evcharge.catalog

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlin.math.round

/**
 * Перетворює відповідь Open Charge Map v3 /poi на станції застосунку.
 * Статуси FREE і FAULT збігаються зі StationStatus у модулі app.
 */
object OcmMapper {
    fun map(json: String): List<RemoteStation> {
        val root = JsonParser.parseString(json)
        if (root.isJsonObject) {
            val message = root.asJsonObject.string("Message")
                ?: root.asJsonObject.string("message")
                ?: "неочікувана відповідь"
            throw CatalogException("Open Charge Map: $message")
        }
        if (!root.isJsonArray) return emptyList()
        return mapArray(root.asJsonArray)
    }

    fun mapArray(array: JsonArray): List<RemoteStation> {
        val parsed = array.mapNotNull { element ->
            if (!element.isJsonObject) null else parseOne(element.asJsonObject)
        }
        return StationNames.disambiguate(parsed)
    }

    private fun parseOne(poi: JsonObject): RemoteStation? {
        val info = poi.getAsJsonObject("AddressInfo") ?: return null
        val title = info.string("Title").orEmpty().trim()
        if (title.isEmpty()) return null
        val latitude = info.double("Latitude") ?: return null
        val longitude = info.double("Longitude") ?: return null
        if (!KyivArea.contains(latitude, longitude)) return null
        val id = poi.double("ID")?.toLong() ?: 0L
        val operational = poi.getAsJsonObject("StatusType")?.boolean("IsOperational") ?: true
        val ports = portsOf(poi.getAsJsonArray("Connections"), operational)
        val address = listOf(info.string("AddressLine1"), info.string("Town"))
            .filter { !it.isNullOrBlank() }
            .joinToString(", ")
            .ifBlank { "Київ" }
        return RemoteStation(
            name = title,
            address = address,
            latitude = latitude,
            longitude = longitude,
            pricePerKwh = priceUah(poi.string("UsageCost")),
            ports = ports.ifEmpty { listOf(defaultPort(operational)) },
            externalKey = "ocm:$id"
        )
    }

    private fun portsOf(connections: JsonArray?, poiOperational: Boolean): List<RemotePort> {
        if (connections == null) return emptyList()
        val ports = mutableListOf<RemotePort>()
        connections.forEach { element ->
            if (!element.isJsonObject) return@forEach
            val connection = element.asJsonObject
            val title = connection.getAsJsonObject("ConnectionType")?.string("Title").orEmpty()
            val connector = connectorOf(title)
            val ownOperational = connection.getAsJsonObject("StatusType")?.boolean("IsOperational")
            val operational = ownOperational ?: poiOperational
            val status = if (operational) "FREE" else "FAULT"
            val power = connection.double("PowerKW")?.takeIf { it > 0.0 } ?: defaultPower(connector)
            val quantity = (connection.double("Quantity")?.toInt() ?: 1).coerceIn(1, 6)
            repeat(quantity) { index ->
                val suffix = if (quantity == 1) "" else " ${index + 1}"
                ports += RemotePort(
                    name = "$connector$suffix",
                    connector = connector,
                    maxPowerKw = round(power * 10.0) / 10.0,
                    status = status
                )
            }
        }
        return ports
    }

    fun connectorOf(title: String): String {
        val text = title.lowercase()
        return when {
            "chademo" in text -> "CHAdeMO"
            "ccs" in text || "combo" in text -> "CCS"
            "type 1" in text || "j1772" in text -> "Type 1"
            "schuko" in text || "domestic" in text -> "Schuko"
            else -> "Type 2"
        }
    }

    fun priceUah(usage: String?): Double {
        if (usage.isNullOrBlank()) return KyivArea.DEFAULT_PRICE_UAH
        val lower = usage.lowercase()
        if ("free" in lower || "безкоштов" in lower) return 0.0
        val number = Regex("""(\d+[.,]?\d*)""").find(usage)?.groupValues?.get(1) ?: return KyivArea.DEFAULT_PRICE_UAH
        val value = number.replace(",", ".").toDoubleOrNull() ?: return KyivArea.DEFAULT_PRICE_UAH
        return if (value in 0.0..200.0) value else KyivArea.DEFAULT_PRICE_UAH
    }

    private fun defaultPort(operational: Boolean) = RemotePort(
        name = "Порт 1",
        connector = "Type 2",
        maxPowerKw = 22.0,
        status = if (operational) "FREE" else "FAULT"
    )

    private fun defaultPower(connector: String) = when (connector) {
        "CCS", "CHAdeMO" -> 50.0
        "Type 1" -> 7.4
        "Schuko" -> 3.6
        else -> 22.0
    }
}

internal fun JsonObject.string(name: String): String? {
    val value = get(name) ?: return null
    if (!value.isJsonPrimitive || value.isJsonNull) return null
    return value.asString
}

internal fun JsonObject.double(name: String): Double? {
    val value = get(name) ?: return null
    if (!value.isJsonPrimitive || value.isJsonNull) return null
    return value.asString.replace(",", ".").toDoubleOrNull()
}

internal fun JsonObject.boolean(name: String): Boolean? {
    val value = get(name) ?: return null
    if (!value.isJsonPrimitive || value.isJsonNull) return null
    return when (value.asString.lowercase()) {
        "true" -> true
        "false" -> false
        else -> null
    }
}
