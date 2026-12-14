package ua.kpi.evcharge.server

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.kpi.evcharge.catalog.CatalogSource
import ua.kpi.evcharge.catalog.RemotePort
import ua.kpi.evcharge.catalog.RemoteStation
import java.nio.file.Files

class CatalogServerTest {
    @Test
    fun refreshReplacesThePreviousSnapshot() {
        val file = Files.createTempFile("catalog", ".db").toFile()
        file.delete()
        CatalogDb(file.path).use { database ->
            assertTrue(database.list().isEmpty())
            database.replaceAll(listOf(station("Ocean Plaza")), "Тест")
            assertEquals("CCS", database.list().single().ports.single().connector)
            database.replaceAll(listOf(station("Академмістечко"), station("Лівобережна")), "Тест")
            assertEquals(listOf("Академмістечко", "Лівобережна"), database.list().map { it.name })
        }
    }

    @Test
    fun httpRefreshWritesStationsFromTheInjectedSource() = testApplication {
        val file = Files.createTempFile("catalog-http", ".db").toFile()
        file.delete()
        val database = CatalogDb(file.path)
        val source = object : CatalogSource {
            override val name = "Тест"
            override suspend fun load() = listOf(station("Ionity"))
        }
        application { catalogModule(database, source) }

        val health = client.get("/api/health")
        assertEquals(HttpStatusCode.OK, health.status)
        assertTrue(health.bodyAsText().contains("Тест"))

        val refreshed = client.post("/api/stations/refresh")
        assertEquals(HttpStatusCode.OK, refreshed.status)
        assertTrue(refreshed.bodyAsText().contains("\"stored\":1"))

        val stations = client.get("/api/stations")
        assertEquals(HttpStatusCode.OK, stations.status)
        assertTrue(stations.bodyAsText().contains("Ionity"))
        database.close()
    }

    private fun station(name: String) = RemoteStation(
        name = name,
        address = "Київ",
        latitude = 50.45,
        longitude = 30.52,
        pricePerKwh = 13.0,
        ports = listOf(RemotePort("Порт 1", "CCS", 50.0, "FREE")),
        externalKey = "test:$name"
    )
}
