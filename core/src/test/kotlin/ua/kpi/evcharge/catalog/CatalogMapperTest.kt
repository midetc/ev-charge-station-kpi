package ua.kpi.evcharge.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogMapperTest {
    @Test
    fun openChargeMapBuildsPortsAndSkipsBlankTitle() {
        val stations = OcmMapper.map(OCM_FIXTURE)
        assertEquals(listOf("Yasno Хрещатик"), stations.map { it.name })
        val station = stations.single()
        assertEquals("ocm:501", station.externalKey)
        assertEquals(13.5, station.pricePerKwh, 0.001)
        assertEquals(listOf("CCS", "Type 2 1", "Type 2 2"), station.ports.map { it.name })
        assertEquals("FREE", station.ports[0].status)
        assertEquals("FAULT", station.ports[1].status)
        assertEquals(50.0, station.ports[0].maxPowerKw, 0.001)
    }

    @Test
    fun openChargeMapReadsFreeTariffAndConnectorKeywords() {
        assertEquals(0.0, OcmMapper.priceUah("Free of charge"), 0.001)
        assertEquals(13.0, OcmMapper.priceUah(null), 0.001)
        assertEquals("CHAdeMO", OcmMapper.connectorOf("CHAdeMO"))
        assertEquals("CCS", OcmMapper.connectorOf("CCS (Type 2)"))
        assertEquals("Type 2", OcmMapper.connectorOf("IEC 62196-2 Type 2"))
    }

    @Test
    fun overpassUsesSocketsVoltageAndDuplicateNames() {
        val stations = OverpassMapper.map(OVERPASS_FIXTURE)
        val ionity = stations.filter { it.name.startsWith("Ionity") }
        assertEquals(2, ionity.size)
        assertTrue(ionity.all { it.name.contains("·") })
        val complex = stations.single { it.name == "Complex-K" }
        assertEquals("osm:node/8917149689", complex.externalKey)
        val chademo = complex.ports.single { it.connector == "CHAdeMO" }
        assertEquals(60.0, chademo.maxPowerKw, 0.05)
        val type2 = complex.ports.single { it.connector == "Type 2" }
        assertEquals(22.2, type2.maxPowerKw, 0.1)
        val unnamed = stations.single { it.externalKey == "osm:node/3999392585" }
        assertEquals("Станція OSM 3999392585", unnamed.name)
        assertEquals(2, unnamed.ports.size)
        assertEquals(0.0, stations.single { it.externalKey == "osm:way/10" }.pricePerKwh, 0.001)
        assertEquals("FAULT", stations.single { it.externalKey == "osm:node/11" }.ports[0].status)
    }

    @Test
    fun threePhaseCurrentMatchesType2Formula() {
        val power = OverpassMapper.kilowatts(400.0, "3x32")
        assertEquals(22.17, power ?: 0.0, 0.05)
    }

    @Test
    fun mergeKeepsOnlyNewNames() {
        val remote = listOf(
            station("Ocean Plaza"),
            station("ВДНГ")
        )
        val missing = CatalogMerge.missing(setOf("Ocean Plaza"), remote)
        assertEquals(listOf("ВДНГ"), missing.map { it.name })
    }

    private fun station(name: String) = RemoteStation(
        name = name,
        address = "Київ",
        latitude = 50.45,
        longitude = 30.52,
        pricePerKwh = 13.0,
        ports = listOf(RemotePort("Порт 1", "CCS", 50.0, "FREE"))
    )

    companion object {
        private val OCM_FIXTURE = """
            [
              {
                "ID": 501,
                "UsageCost": "13,5 грн/кВт·год",
                "AddressInfo": {
                  "Title": "Yasno Хрещатик",
                  "AddressLine1": "вул. Хрещатик, 1",
                  "Town": "Київ",
                  "Latitude": 50.447,
                  "Longitude": 30.522
                },
                "Connections": [
                  {
                    "PowerKW": 50,
                    "Quantity": 1,
                    "StatusType": {"IsOperational": true},
                    "ConnectionType": {"Title": "CCS (Type 2)"}
                  },
                  {
                    "PowerKW": 22,
                    "Quantity": 2,
                    "StatusType": {"IsOperational": false},
                    "ConnectionType": {"Title": "Type 2 (Socket Only)"}
                  }
                ]
              },
              {
                "ID": 502,
                "AddressInfo": {"Title": "  ", "Latitude": 50.45, "Longitude": 30.5},
                "Connections": []
              }
            ]
        """.trimIndent()

        private val OVERPASS_FIXTURE = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 2923147311,
                  "lat": 50.4143444,
                  "lon": 30.521691,
                  "tags": {"amenity": "charging_station", "name": "Ionity", "name:uk": "Ionity", "fee": "yes"}
                },
                {
                  "type": "node",
                  "id": 7843751817,
                  "lat": 50.4501,
                  "lon": 30.50,
                  "tags": {"amenity": "charging_station", "name:uk": "Ionity", "capacity": "1"}
                },
                {
                  "type": "node",
                  "id": 8917149689,
                  "lat": 50.46,
                  "lon": 30.44,
                  "tags": {
                    "amenity": "charging_station",
                    "name:uk": "Complex-K",
                    "socket:chademo": "1",
                    "socket:chademo:current": "150",
                    "socket:chademo:voltage": "400",
                    "socket:type2": "1",
                    "socket:type2:current": "3x32",
                    "socket:type2:voltage": "400",
                    "socket:type2_combo": "1",
                    "socket:type2_combo:current": "150",
                    "socket:type2_combo:voltage": "400"
                  }
                },
                {
                  "type": "node",
                  "id": 3999392585,
                  "lat": 50.438068,
                  "lon": 30.3876688,
                  "tags": {"amenity": "charging_station", "capacity": "2"}
                },
                {
                  "type": "way",
                  "id": 10,
                  "center": {"lat": 50.42, "lon": 30.48},
                  "tags": {"amenity": "charging_station", "name": "Парк", "fee": "no"}
                },
                {
                  "type": "node",
                  "id": 11,
                  "lat": 50.40,
                  "lon": 30.40,
                  "tags": {"amenity": "charging_station", "name": "Закрита", "access": "no"}
                },
                {
                  "type": "node",
                  "id": 12,
                  "lat": 49.0,
                  "lon": 30.5,
                  "tags": {"amenity": "charging_station", "name": "Поза Києвом"}
                }
              ]
            }
        """.trimIndent()
    }
}
