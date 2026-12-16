package com.example.phonerepair.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [TicketEntity::class, HandoverEntity::class, CatalogDeviceEntity::class],
    version = 2,
    exportSchema = true
)
abstract class RepairDatabase : RoomDatabase() {
    abstract fun repairDao(): RepairDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE tickets ADD COLUMN clientPhone TEXT NOT NULL DEFAULT ''"
        )
    }
}
