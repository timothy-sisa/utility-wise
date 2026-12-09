package com.timothysisa.utilitywise.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate

/** The app database. Use [getInstance] to get the one shared copy. */
@Database(
    entities = [HouseEntity::class, TariffEntity::class, HousemateEntity::class, ReadingEntity::class, BillEntity::class, SplitEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(DateConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun houseDao(): HouseDao
    abstract fun tariffDao(): TariffDao
    abstract fun housemateDao(): HousemateDao
    abstract fun readingDao(): ReadingDao
    abstract fun billDao(): BillDao
    abstract fun splitDao(): SplitDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "utilitywise.db")
                .addCallback(SeedHouses).build().also { instance = it }
        }
    }
}

/** Adds the sample houses, their tariffs and the housemates when the database is first created. */
private object SeedHouses : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        db.execSQL("INSERT INTO houses (id, name, latitude, longitude) VALUES (1, 'Dublin house share', 53.3498, -6.2603), (2, 'Cork family home', 51.8985, -8.4756)")
        db.execSQL("INSERT INTO tariffs (houseId, type, tariff) VALUES (1, 'ELECTRICITY', 0.35), (1, 'GAS', 0.13), (2, 'ELECTRICITY', 0.31), (2, 'GAS', 0.12)")
        db.execSQL("INSERT INTO housemates (id, name) VALUES (1, 'Timothy'), (2, 'Faith'), (3, 'Brian'), (4, 'Wanjiru')")
    }
}

/** Room cannot store a [LocalDate], so we save it as text. */
class DateConverter {
    @TypeConverter fun toText(date: LocalDate): String = date.toString()
    @TypeConverter fun toDate(text: String): LocalDate = LocalDate.parse(text)
}
