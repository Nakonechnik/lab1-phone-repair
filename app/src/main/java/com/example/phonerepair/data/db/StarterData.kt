package com.example.phonerepair.data.db

import com.example.phonerepair.model.TicketStatus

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
        val severity = (index % 5) + 1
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
            catalogId = if (index % 6 == 5) null else ((index % 13) + 1).toString(),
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

fun starterHandovers(tickets: List<TicketEntity>): List<HandoverEntity> {
    val issuedAt = System.currentTimeMillis() - 86_400_000L
    return tickets
        .filter { it.status == TicketStatus.ISSUED.name }
        .map { ticket -> HandoverEntity(ticketId = ticket.id, issuedAt = issuedAt) }
}
