package com.example.phonerepair.data.db

import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteConnection
import com.example.phonerepair.model.TicketStatus
import javax.inject.Inject

internal val supplierIdByName = mapOf(
    "Google Pixel 6 Pro" to "1",
    "Apple iPhone 12 Mini" to "2",
    "Apple iPhone 12 Pro Max" to "3",
    "Apple iPhone 11" to "4",
    "Samsung Galaxy Z Fold2" to "5",
    "Apple AirPods" to "6",
    "Apple MacBook Pro 16" to "7",
    "Apple Watch Series 8" to "8"
)

internal fun supplierCatalogId(deviceName: String): String? = supplierIdByName[deviceName]

private val deviceNames = listOf(
    "Google Pixel 6 Pro",
    "Apple iPhone 12 Mini",
    "Apple iPhone 12 Pro Max",
    "Apple iPhone 11",
    "Samsung Galaxy Z Fold2",
    "Apple AirPods",
    "Apple MacBook Pro 16",
    "Apple Watch Series 8",
    "Beats Studio3 Wireless",
    "Apple iPad Mini",
    "Apple iPad Air",
    "Xiaomi 13",
    "Huawei P50",
    "OnePlus 11",
    "Sony Xperia 5",
    "Nokia G22"
)

fun starterTickets(): List<TicketEntity> {
    val statuses = TicketStatus.entries
    return List(48) { index ->
        val status = statuses[index % statuses.size]
        val baseSeverity = (index % 5) + 1
        val severity = if (status == TicketStatus.WAITING_PARTS && baseSeverity <= 2) {
            baseSeverity + 2
        } else {
            baseSeverity
        }
        val warranty = index % 4 == 0 && status != TicketStatus.REJECTED
        val diagnosticsDone = when (status) {
            TicketStatus.NEW -> false
            TicketStatus.DIAGNOSING -> index % 2 == 1
            else -> true
        }
        val partsInStock = when (status) {
            TicketStatus.NEW, TicketStatus.WAITING_PARTS, TicketStatus.REJECTED -> false
            TicketStatus.DIAGNOSING -> diagnosticsDone
            else -> true
        }
        val clientApproved = status == TicketStatus.REPAIRING ||
            status == TicketStatus.READY ||
            status == TicketStatus.ISSUED
        val paid = clientApproved && !warranty
        val baseName = deviceNames[index % deviceNames.size]
        val deviceName = if (index < deviceNames.size) baseName else "$baseName ${index + 1}"
        TicketEntity(
            id = "SC-${2401 + index}",
            ticketNumber = "SC-${2401 + index}",
            deviceName = deviceName,
            catalogId = supplierCatalogId(deviceName),
            status = status.name,
            severity = severity,
            diagnosticsDone = diagnosticsDone,
            partsInStock = partsInStock,
            clientApproved = clientApproved,
            isPaid = paid,
            isWarranty = warranty,
            estimateRub = if (diagnosticsDone) severity * 2500 else 0,
            clientPhone = if (index % 5 == 0) "+7900${1000000 + index}" else ""
        )
    }
}

fun starterHandovers(tickets: List<TicketEntity>, issuedAt: Long): List<HandoverEntity> =
    tickets
        .filter { it.status == TicketStatus.ISSUED.name }
        .map { ticket -> HandoverEntity(ticketId = ticket.id, issuedAt = issuedAt) }

class StarterDataCallback @Inject constructor() : RoomDatabase.Callback() {
    override suspend fun onCreate(connection: SQLiteConnection) {
        val tickets = starterTickets()
        connection.prepare(
            """
            INSERT INTO tickets (
                id, ticketNumber, deviceName, catalogId, status, severity,
                diagnosticsDone, partsInStock, clientApproved, isPaid, isWarranty,
                estimateRub, clientPhone
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """
        ).use { statement ->
            tickets.forEach { ticket ->
                statement.bindText(1, ticket.id)
                statement.bindText(2, ticket.ticketNumber)
                statement.bindText(3, ticket.deviceName)
                val catalogId = ticket.catalogId
                if (catalogId == null) statement.bindNull(4) else statement.bindText(4, catalogId)
                statement.bindText(5, ticket.status)
                statement.bindLong(6, ticket.severity.toLong())
                statement.bindBoolean(7, ticket.diagnosticsDone)
                statement.bindBoolean(8, ticket.partsInStock)
                statement.bindBoolean(9, ticket.clientApproved)
                statement.bindBoolean(10, ticket.isPaid)
                statement.bindBoolean(11, ticket.isWarranty)
                statement.bindLong(12, ticket.estimateRub.toLong())
                statement.bindText(13, ticket.clientPhone)
                statement.step()
                statement.reset()
                statement.clearBindings()
            }
        }
        val issuedAt = System.currentTimeMillis() - 86_400_000L
        connection.prepare("INSERT INTO handovers (ticketId, issuedAt) VALUES (?, ?)").use { statement ->
            starterHandovers(tickets, issuedAt).forEach { handover ->
                statement.bindText(1, handover.ticketId)
                statement.bindLong(2, handover.issuedAt)
                statement.step()
                statement.reset()
                statement.clearBindings()
            }
        }
    }
}
