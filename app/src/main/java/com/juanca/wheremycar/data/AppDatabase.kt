package com.juanca.wheremycar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [MarkedRadio::class, DisconnectionEvent::class],
    version = 2,
    exportSchema = false,
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun markedRadioDao(): MarkedRadioDao
    abstract fun disconnectionEventDao(): DisconnectionEventDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        /**
         * v1 → v2: columna `recovered` (eventos aproximados recuperados por la
         * reconciliación on-launch). ALTER TABLE con DEFAULT 0: los eventos del
         * usuario se conservan intactos y `@ColumnInfo(defaultValue = "0")` los
         * valida igual en instalaciones nuevas.
         */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE disconnection_events " +
                        "ADD COLUMN recovered INTEGER NOT NULL DEFAULT 0",
                )
            }
        }

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wheresmycar.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build().also { instance = it }
            }
    }
}
