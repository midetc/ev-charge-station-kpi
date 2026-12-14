package ua.kpi.evcharge.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ChargingStation::class, ChargingSession::class, ChargePort::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun stationDao(): StationDao
    abstract fun sessionDao(): SessionDao
    abstract fun portDao(): PortDao

    companion object {
        fun build(context: Context): AppDatabase {
            return Room.databaseBuilder(context, AppDatabase::class.java, "evcharge.db")
                .fallbackToDestructiveMigration()
                .build()
        }
    }
}
