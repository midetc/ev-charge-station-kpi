package ua.kpi.evcharge

import android.app.Application
import ua.kpi.evcharge.catalog.CatalogClient
import ua.kpi.evcharge.data.AppDatabase
import ua.kpi.evcharge.data.StationRepository

class EvApp : Application() {
    lateinit var repository: StationRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = StationRepository(
            AppDatabase.build(this),
            CatalogClient(BuildConfig.OCM_API_KEY)
        )
    }
}
