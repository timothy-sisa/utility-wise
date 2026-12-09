package com.timothysisa.utilitywise.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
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
                .build().also { instance = it }
        }
    }
}

/** Room cannot store a [LocalDate], so we save it as text. */
class DateConverter {
    @TypeConverter fun toText(date: LocalDate): String = date.toString()
    @TypeConverter fun toDate(text: String): LocalDate = LocalDate.parse(text)
}
