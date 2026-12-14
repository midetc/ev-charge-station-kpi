package ua.kpi.evcharge.server

import io.ktor.serialization.gson.gson
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import ua.kpi.evcharge.catalog.CatalogClient
import ua.kpi.evcharge.catalog.CatalogSource
import java.io.File
import java.util.Properties

fun main() {
    val key = ApiKeyFile.load()
    val source = CatalogClient(key)
    val databasePath = System.getenv("CATALOG_DB") ?: "data/catalog.db"
    File(databasePath).parentFile?.mkdirs()
    val database = CatalogDb(databasePath)
    val where = if (key.isBlank()) "ключ OCM не задано, джерело OpenStreetMap" else "ключ OCM прочитано поза репозиторієм"
    println("Сервер каталогу на http://127.0.0.1:8080 ($where)")
    embeddedServer(Netty, port = 8080, host = "127.0.0.1") {
        catalogModule(database, source)
    }.start(wait = true)
}

fun Application.catalogModule(database: CatalogDb, source: CatalogSource) {
    install(ContentNegotiation) {
        gson()
    }
    routing {
        get("/api/health") {
            call.respond(mapOf("status" to "ok", "source" to source.name))
        }
        get("/api/stations") {
            call.respond(database.list())
        }
        post("/api/stations/refresh") {
            val loaded = source.load()
            val stored = database.replaceAll(loaded, source.name)
            call.respond(
                mapOf(
                    "source" to source.name,
                    "received" to loaded.size,
                    "stored" to stored
                )
            )
        }
    }
}

object ApiKeyFile {
    fun load(): String {
        System.getenv("OCM_API_KEY")?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        listOf(File("local.properties"), File("server/local.properties")).forEach { file ->
            if (!file.exists()) return@forEach
            val properties = Properties()
            file.inputStream().use { properties.load(it) }
            val value = properties.getProperty("OCM_API_KEY")?.trim().orEmpty()
            if (value.isNotEmpty() && !value.startsWith("вставте")) return value
        }
        return ""
    }
}
