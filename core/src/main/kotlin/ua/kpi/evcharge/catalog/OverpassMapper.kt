package ua.kpi.evcharge.catalog

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlin.math.round
import kotlin.math.sqrt

/**
 * Перетворює відповідь Overpass API на станції.
 * Розетки беруться з тегів socket:*, якщо їх немає — з capacity.
 */
object OverpassMapper {
    fun map(json: String): List<RemoteStation> {
        val root = JsonParser.parseString(json)
        if (!root.isJsonObject) throw CatalogException("OpenStreetMap повернув не об'єкт JSON")
        val elements = root.asJsonObject.getAsJsonArray("elements") ?: return emptyList()
        val parsed = elements.mapNotNull { element ->
            if (!element.isJsonObject) null else parseOne(element.asJsonObject)
        }
        return StationNames.disambiguate(parsed)
    }

    private fun parseOne(element: JsonObject): RemoteStation? {
        val tagsObject = element.getAsJsonObject("tags") ?: return null
        val tags = tagsObject.entrySet()
            .filter { it.value.isJsonPrimitive }
            .associate { it.key to it.value.asString }
        if (tags["amenity"] != "charging_station") return null
        val geo = coordinates(element) ?: return null
        if (!KyivArea.contains(geo.first, geo.second)) return null
        val type = element.string("type") ?: "node"
        val id = element.double("id")?.toLong() ?: return null
        val status = statusOf(tags)
        val ports = portsOf(tags, status)
        val baseName = tags["name:uk"] ?: tags["name"] ?: tags["brand"] ?: tags["operator"]
            ?: "Станція OSM $id"
        val street = listOfNotNull(tags["addr:street"], tags["addr:housenumber"])
            .joinToString(" ")
            .trim()
        val address = listOf(street, tags["addr:city"] ?: "Київ")
            .filter { it.isNotBlank() }
            .joinToString(", ")
        return RemoteStation(
            name = baseName.trim(),
            address = address,
            latitude = geo.first,
            longitude = geo.second,
            pricePerKwh = priceOf(tags),
            ports = ports,
            externalKey = "osm:$type/$id"
        )
    }

    private fun coordinates(element: JsonObject): Pair<Double, Double>? {
        val lat = element.double("lat")
        val lon = element.double("lon")
        if (lat != null && lon != null) return lat to lon
        val center = element.getAsJsonObject("center") ?: return null
        val centerLat = center.double("lat") ?: return null
        val centerLon = center.double("lon") ?: return null
        return centerLat to centerLon
    }

    private fun portsOf(tags: Map<String, String>, status: String): List<RemotePort> {
        val sockets = tags.keys
            .filter { it.startsWith("socket:") && it.count { char -> char == ':' } == 1 }
            .sorted()
        if (sockets.isEmpty()) {
            val count = tags["capacity"]?.toIntOrNull()?.coerceIn(1, 6) ?: 1
            return List(count) { index ->
                RemotePort("Порт ${index + 1}", "Type 2", 22.0, status)
            }
        }
        val ports = mutableListOf<RemotePort>()
        sockets.forEach { key ->
            val socket = key.removePrefix("socket:")
            val connector = connectorOf(socket)
            val quantity = tags[key]?.toIntOrNull()?.coerceIn(1, 6) ?: 1
            val power = powerKw(tags, socket, connector)
            repeat(quantity) { index ->
                val suffix = if (quantity == 1) "" else " ${index + 1}"
                ports += RemotePort("$connector$suffix", connector, power, status)
            }
        }
        return ports
    }

    fun powerKw(tags: Map<String, String>, socket: String, connector: String): Double {
        val declared = tags["socket:$socket:output"]?.replace(",", ".")?.toDoubleOrNull()
        if (declared != null && declared in 1.0..400.0) return round(declared * 10.0) / 10.0
        val voltage = tags["socket:$socket:voltage"]?.toDoubleOrNull()
        val currentRaw = tags["socket:$socket:current"]
        val computed = if (voltage != null && currentRaw != null) kilowatts(voltage, currentRaw) else null
        val power = computed?.takeIf { it in 1.0..400.0 } ?: defaultPower(connector)
        return round(power * 10.0) / 10.0
    }

    fun kilowatts(voltage: Double, currentRaw: String): Double? {
        val threePhase = currentRaw.trim().startsWith("3") && currentRaw.lowercase().contains("x")
        val amps = currentRaw.lowercase().substringAfter("x").replace(",", ".").toDoubleOrNull() ?: return null
        return if (threePhase) sqrt(3.0) * voltage * amps / 1000.0 else voltage * amps / 1000.0
    }

    fun connectorOf(socket: String): String = when (socket) {
        "type2" -> "Type 2"
        "type2_combo", "type1_combo", "ccs" -> "CCS"
        "chademo" -> "CHAdeMO"
        "type1" -> "Type 1"
        "schuko" -> "Schuko"
        else -> "Type 2"
    }

    private fun defaultPower(connector: String) = when (connector) {
        "CCS", "CHAdeMO" -> 50.0
        "Type 1" -> 7.4
        "Schuko" -> 3.6
        else -> 22.0
    }

    private fun statusOf(tags: Map<String, String>): String {
        val access = tags["access"]?.lowercase()
        if (access == "no" || tags["disused"] == "yes" || "abandoned" in tags) return "FAULT"
        return "FREE"
    }

    private fun priceOf(tags: Map<String, String>): Double {
        return if (tags["fee"]?.lowercase() == "no") 0.0 else KyivArea.DEFAULT_PRICE_UAH
    }
}
