package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DiagnosticSnapshotEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class HondaScanDatabase : RoomDatabase() {
    abstract fun snapshotDao(): DiagnosticSnapshotDao

    companion object {
        @Volatile
        private var instance: HondaScanDatabase? = null

        fun getInstance(context: Context): HondaScanDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HondaScanDatabase::class.java,
                    "honda_scan_otg.db"
                ).build().also { instance = it }
            }
        }
    }
}
