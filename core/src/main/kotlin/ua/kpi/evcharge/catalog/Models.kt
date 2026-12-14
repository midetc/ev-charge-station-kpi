package ua.kpi.evcharge.catalog

data class RemotePort(
    val name: String,
    val connector: String,
    val maxPowerKw: Double,
    val status: String
)

data class RemoteStation(
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val pricePerKwh: Double,
    val ports: List<RemotePort>,
    val externalKey: String = ""
)

interface CatalogSource {
    val name: String
    suspend fun load(): List<RemoteStation>
}

class CatalogException(message: String) : RuntimeException(message)

object CatalogMerge {
    fun missing(localNames: Set<String>, remote: List<RemoteStation>): List<RemoteStation> {
        return remote.filter { it.name.isNotBlank() && it.name !in localNames }
    }
}

object KyivArea {
    const val MIN_LAT = 50.36
    const val MAX_LAT = 50.52
    const val MIN_LON = 30.32
    const val MAX_LON = 30.66
    const val DEFAULT_PRICE_UAH = 13.0

    /** Південно-західний і північно-східний кути, як їх приймає Open Charge Map. */
    const val OCM_BOUNDING_BOX = "($MIN_LAT,$MIN_LON),($MAX_LAT,$MAX_LON)"

    val overpassQuery = """
        [out:json][timeout:25];
        (
          node["amenity"="charging_station"]($MIN_LAT,$MIN_LON,$MAX_LAT,$MAX_LON);
          way["amenity"="charging_station"]($MIN_LAT,$MIN_LON,$MAX_LAT,$MAX_LON);
        );
        out center 30;
    """.trimIndent()

    fun contains(latitude: Double, longitude: Double): Boolean {
        return latitude in (MIN_LAT - 0.02)..(MAX_LAT + 0.02) &&
            longitude in (MIN_LON - 0.02)..(MAX_LON + 0.02)
    }
}

object StationNames {
    fun disambiguate(items: List<RemoteStation>): List<RemoteStation> {
        val counts = items.groupingBy { it.name }.eachCount()
        return items.map { item ->
            if ((counts[item.name] ?: 0) <= 1) item
            else item.copy(name = "${item.name} · ${coord(item.latitude)}, ${coord(item.longitude)}")
        }.sortedBy { it.name }
    }

    private fun coord(value: Double) = String.format(java.util.Locale.US, "%.3f", value)
}
