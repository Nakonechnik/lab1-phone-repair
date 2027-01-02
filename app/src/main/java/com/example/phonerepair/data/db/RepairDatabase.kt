package com.example.phonerepair.data.db

import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

@Database(
    entities = [TicketEntity::class, HandoverEntity::class, CatalogDeviceEntity::class],
    version = 4,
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

val MIGRATION_2_3 = object : Migration(2, 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "ALTER TABLE catalog_devices ADD COLUMN listedAt INTEGER NOT NULL DEFAULT 0"
        )
        connection.execSQL(
            "UPDATE catalog_devices SET listedAt = COALESCE((SELECT MAX(fetchedAt) FROM catalog_devices), 0)"
        )
        supplierIdByName.forEach { (name, id) ->
            connection.execSQL(
                "UPDATE tickets SET catalogId = NULL WHERE catalogId = '$id' AND deviceName != '$name'"
            )
        }
        supplierIdByName.forEach { (name, id) ->
            connection.execSQL(
                "UPDATE tickets SET catalogId = '$id' WHERE deviceName = '$name'"
            )
        }
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "UPDATE catalog_devices SET listedAt = COALESCE((SELECT MAX(listedAt) FROM catalog_devices), 0)"
        )
    }
}
