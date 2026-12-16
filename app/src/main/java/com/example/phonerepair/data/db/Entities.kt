package com.example.phonerepair.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

@Entity(
    tableName = "tickets",
    indices = [Index("status"), Index("isWarranty"), Index("severity"), Index("estimateRub")]
)
data class TicketEntity(
    @PrimaryKey val id: String,
    val ticketNumber: String,
    val deviceName: String,
    val catalogId: String?,
    val status: String,
    val severity: Int,
    val diagnosticsDone: Boolean,
    val partsInStock: Boolean,
    val clientApproved: Boolean,
    val isPaid: Boolean,
    val isWarranty: Boolean,
    val estimateRub: Int,
    @ColumnInfo(defaultValue = "''") val clientPhone: String = ""
)

@Entity(
    tableName = "handovers",
    foreignKeys = [
        ForeignKey(
            entity = TicketEntity::class,
            parentColumns = ["id"],
            childColumns = ["ticketId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("ticketId")]
)
data class HandoverEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ticketId: String,
    val issuedAt: Long
)

@Entity(tableName = "catalog_devices")
data class CatalogDeviceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val specs: String,
    val fetchedAt: Long,
    @ColumnInfo(defaultValue = "0") val listedAt: Long = 0
)
