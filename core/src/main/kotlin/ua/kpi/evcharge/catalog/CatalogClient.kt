package ua.kpi.evcharge.catalog

import okhttp3.OkHttpClient
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/**
 * Retrofit-клієнт каталогу.
 * Якщо задано ключ Open Charge Map, запит іде туди. Інакше — у Overpass API.
 * Ключ у цей клас передається ззовні і в репозиторій не записується.
 */
class CatalogClient(
    private val ocmKey: String
) : CatalogSource {
    override val name: String
        get() = if (ocmKey.isNotBlank()) "Open Charge Map" else "OpenStreetMap"

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .header("User-Agent", USER_AGENT)
                .build()
            chain.proceed(request)
        }
        .build()

    override suspend fun load(): List<RemoteStation> {
        return if (ocmKey.isNotBlank()) loadOpenChargeMap() else loadOverpass()
    }

    private suspend fun loadOpenChargeMap(): List<RemoteStation> {
        val api = retrofit(OCM_BASE).create(OpenChargeMapApi::class.java)
        try {
            val body = api.poi(
                boundingBox = KyivArea.OCM_BOUNDING_BOX,
                apiKey = ocmKey
            ).string()
            return OcmMapper.map(body)
        } catch (error: CatalogException) {
            throw error
        } catch (error: HttpException) {
            val hint = if (error.code() == 403) {
                " Перевірте OCM_API_KEY поза репозиторієм."
            } else {
                ""
            }
            throw CatalogException("Open Charge Map відповів ${error.code()}.$hint")
        } catch (error: Exception) {
            throw CatalogException("Open Charge Map недоступний: ${error.message ?: "немає мережі"}")
        }
    }

    private suspend fun loadOverpass(): List<RemoteStation> {
        var last = "немає відповіді"
        for (base in OVERPASS_MIRRORS) {
            try {
                val api = retrofit(base).create(OverpassApi::class.java)
                val body = api.interpret(KyivArea.overpassQuery).string()
                if (!body.trimStart().startsWith("{")) {
                    last = "дзеркало повернуло не JSON"
                    continue
                }
                return OverpassMapper.map(body)
            } catch (error: CatalogException) {
                throw error
            } catch (error: Exception) {
                last = error.message ?: error.javaClass.simpleName
            }
        }
        throw CatalogException("OpenStreetMap не відповів: ${last.take(160)}")
    }

    private fun retrofit(baseUrl: String): Retrofit {
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    private interface OpenChargeMapApi {
        @GET("v3/poi/")
        suspend fun poi(
            @Query("output") output: String = "json",
            @Query("boundingbox") boundingBox: String,
            @Query("maxresults") maxResults: Int = 25,
            @Query("compact") compact: Boolean = false,
            @Query("verbose") verbose: Boolean = false,
            @Query("countrycode") countryCode: String = "UA",
            @Header("X-API-Key") apiKey: String
        ): okhttp3.ResponseBody
    }

    private interface OverpassApi {
        @FormUrlEncoded
        @POST("api/interpreter")
        suspend fun interpret(@Field("data") data: String): okhttp3.ResponseBody
    }

    companion object {
        const val USER_AGENT = "EvChargeCoursework/1.0 (KPI TV-33; educational)"
        private const val OCM_BASE = "https://api.openchargemap.io/"
        private val OVERPASS_MIRRORS = listOf(
            "https://overpass.openstreetmap.fr/",
            "https://overpass.kumi.systems/",
            "https://overpass.osm.ch/"
        )
    }
}
