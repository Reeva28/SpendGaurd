package com.spendguard.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun fromSource(source: PurchaseSource): String = source.name

    @TypeConverter
    fun toSource(value: String): PurchaseSource =
        runCatching { PurchaseSource.valueOf(value) }.getOrDefault(PurchaseSource.MANUAL)
}

@Database(entities = [Purchase::class], version = 2, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun purchaseDao(): PurchaseDao

    companion object {
        /** v1 had a debug screen_captures table (screen-reading build). Purchases are kept. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS screen_captures")
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "spendguard.db",
                ).addMigrations(MIGRATION_1_2)
                    // If a newer test build (e.g. the login/sync build, DB v3) was installed, start fresh instead of crashing.
                    .fallbackToDestructiveMigrationOnDowngrade()
                    .build().also { instance = it }
            }
    }
}
