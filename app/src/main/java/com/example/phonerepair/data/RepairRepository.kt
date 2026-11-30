package com.example.phonerepair.data

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.phonerepair.model.CatalogDevice
import com.example.phonerepair.model.DeviceDetails
import com.example.phonerepair.model.DeviceLoadException
import com.example.phonerepair.model.DeviceNotFoundException
import com.example.phonerepair.model.RepairTicket
import com.example.phonerepair.model.TicketStatus
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import retrofit2.HttpException
import java.io.IOException

class RepairRepository(
    private val api: DeviceApi
) {
    var tickets by mutableStateOf(sampleTickets())
        private set

    private var nextNumber = 2413

    fun ticket(id: String): RepairTicket? = tickets.find { it.id == id }

    fun addTicket(deviceName: String, catalogId: String? = null) {
        val name = deviceName.trim()
        if (name.isEmpty()) return
        val number = "SC-$nextNumber"
        nextNumber += 1
        tickets = tickets + RepairTicket(
            id = number,
            ticketNumber = number,
            deviceName = name,
            catalogId = catalogId
        )
    }

    fun renameDevice(id: String, deviceName: String) {
        val name = deviceName.trim()
        if (name.isEmpty()) return
        update(id) { ticket ->
            if (!ticket.canRenameDevice) ticket
            else ticket.copy(deviceName = name, catalogId = null)
        }
    }

    fun removeTicket(id: String) {
        tickets = tickets.filterNot { it.id == id }
    }

    fun startDiagnostics(id: String) = update(id) { ticket ->
        if (!ticket.canStartDiagnostics) ticket
        else ticket.copy(status = TicketStatus.DIAGNOSING)
    }

    fun finishDiagnostics(id: String) = update(id) { ticket ->
        if (!ticket.canFinishDiagnostics) ticket
        else {
            val estimate = ticket.severity * 2500
            val partsAvailable = ticket.severity <= 2
            ticket.copy(
                diagnosticsDone = true,
                estimateRub = estimate,
                partsInStock = partsAvailable,
                status = if (partsAvailable) {
                    TicketStatus.DIAGNOSING
                } else {
                    TicketStatus.WAITING_PARTS
                }
            )
        }
    }

    fun markPartsArrived(id: String) = update(id) { ticket ->
        if (!ticket.canMarkPartsArrived) ticket
        else ticket.copy(
            partsInStock = true,
            status = TicketStatus.DIAGNOSING
        )
    }

    fun approveByClient(id: String) = update(id) { ticket ->
        if (!ticket.canApprove) ticket
        else ticket.copy(clientApproved = true)
    }

    fun pay(id: String) = update(id) { ticket ->
        if (!ticket.canPay) ticket
        else ticket.copy(isPaid = true)
    }

    fun toggleWarranty(id: String) = update(id) { ticket ->
        if (!ticket.canToggleWarranty) ticket
        else ticket.copy(isWarranty = !ticket.isWarranty)
    }

    fun increaseSeverity(id: String) = update(id) { ticket ->
        if (!ticket.canChangeSeverity || ticket.severity >= 5) ticket
        else ticket.copy(severity = ticket.severity + 1)
    }

    fun decreaseSeverity(id: String) = update(id) { ticket ->
        if (!ticket.canChangeSeverity || ticket.severity <= 1) ticket
        else ticket.copy(severity = ticket.severity - 1)
    }

    fun startRepair(id: String) = update(id) { ticket ->
        if (!ticket.canStartRepair) ticket
        else ticket.copy(status = TicketStatus.REPAIRING)
    }

    fun completeRepair(id: String) = update(id) { ticket ->
        if (!ticket.canCompleteRepair) ticket
        else ticket.copy(status = TicketStatus.READY)
    }

    fun issueToClient(id: String) = update(id) { ticket ->
        if (!ticket.canIssue) ticket
        else ticket.copy(status = TicketStatus.ISSUED)
    }

    fun reject(id: String) = update(id) { ticket ->
        if (!ticket.canReject) ticket
        else ticket.copy(status = TicketStatus.REJECTED)
    }

    fun reset(id: String) = update(id) { ticket ->
        RepairTicket(
            id = ticket.id,
            ticketNumber = ticket.ticketNumber,
            deviceName = ticket.deviceName,
            catalogId = ticket.catalogId
        )
    }

    suspend fun loadCatalog(): List<CatalogDevice> = try {
        retryIO { api.devices() }.map { dto ->
            CatalogDevice(id = dto.id, name = dto.name)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw DeviceLoadException(canRetry = true, e)
    } catch (e: HttpException) {
        throw DeviceLoadException(canRetry = e.code() >= 500, e)
    } catch (e: SerializationException) {
        Log.e("RepairRepository", "Catalog response did not match DTO", e)
        throw DeviceLoadException(canRetry = true, e)
    }

    suspend fun deviceDetails(catalogId: String): DeviceDetails = try {
        retryIO { api.device(catalogId) }.toDetails()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw DeviceLoadException(canRetry = true, e)
    } catch (e: HttpException) {
        if (e.code() == 404) throw DeviceNotFoundException()
        throw DeviceLoadException(canRetry = e.code() >= 500, e)
    } catch (e: SerializationException) {
        Log.e("RepairRepository", "Device response did not match DTO: $catalogId", e)
        throw DeviceLoadException(canRetry = true, e)
    }

    private fun update(id: String, transform: (RepairTicket) -> RepairTicket) {
        tickets = tickets.map { ticket ->
            if (ticket.id == id) transform(ticket) else ticket
        }
    }
}

private fun CatalogDeviceDto.toDetails(): DeviceDetails {
    val specs = when (val payload = data) {
        is JsonObject -> payload.entries.joinToString(separator = "\n") { (key, value) ->
            val text = (value as? JsonPrimitive)?.contentOrNull ?: value.toString()
            "$key: $text"
        }
        null -> "Характеристики не указаны"
        else -> payload.toString()
    }
    return DeviceDetails(title = name, specs = specs)
}

fun sampleTickets(): List<RepairTicket> = listOf(
    RepairTicket(
        id = "SC-2401",
        ticketNumber = "SC-2401",
        deviceName = "Google Pixel 6 Pro",
        catalogId = "1",
        status = TicketStatus.NEW,
        severity = 2
    ),
    RepairTicket(
        id = "SC-2402",
        ticketNumber = "SC-2402",
        deviceName = "Apple iPhone 12 Mini, 256GB, Blue",
        catalogId = "2",
        status = TicketStatus.DIAGNOSING,
        severity = 3
    ),
    RepairTicket(
        id = "SC-2403",
        ticketNumber = "SC-2403",
        deviceName = "Apple iPhone 12 Pro Max",
        catalogId = "3",
        status = TicketStatus.DIAGNOSING,
        severity = 2,
        diagnosticsDone = true,
        partsInStock = true,
        estimateRub = 5000
    ),
    RepairTicket(
        id = "SC-2404",
        ticketNumber = "SC-2404",
        deviceName = "Apple iPhone 11, 64GB",
        catalogId = "4",
        status = TicketStatus.WAITING_PARTS,
        severity = 4,
        diagnosticsDone = true,
        estimateRub = 10000
    ),
    RepairTicket(
        id = "SC-2405",
        ticketNumber = "SC-2405",
        deviceName = "Samsung Galaxy Z Fold2",
        catalogId = "5",
        status = TicketStatus.WAITING_PARTS,
        severity = 5,
        diagnosticsDone = true,
        partsInStock = true,
        clientApproved = true,
        estimateRub = 12500
    ),
    RepairTicket(
        id = "SC-2406",
        ticketNumber = "SC-2406",
        deviceName = "Apple AirPods",
        catalogId = "6",
        status = TicketStatus.REPAIRING,
        severity = 3,
        diagnosticsDone = true,
        partsInStock = true,
        clientApproved = true,
        isPaid = true,
        estimateRub = 7500
    ),
    RepairTicket(
        id = "SC-2407",
        ticketNumber = "SC-2407",
        deviceName = "Apple MacBook Pro 16",
        catalogId = "7",
        status = TicketStatus.READY,
        severity = 2,
        diagnosticsDone = true,
        partsInStock = true,
        clientApproved = true,
        isPaid = true,
        estimateRub = 5000
    ),
    RepairTicket(
        id = "SC-2408",
        ticketNumber = "SC-2408",
        deviceName = "Apple Watch Series 8",
        catalogId = "8",
        status = TicketStatus.ISSUED,
        severity = 1,
        diagnosticsDone = true,
        partsInStock = true,
        clientApproved = true,
        isWarranty = true,
        estimateRub = 2500
    ),
    RepairTicket(
        id = "SC-2409",
        ticketNumber = "SC-2409",
        deviceName = "Beats Studio3 Wireless",
        catalogId = "9",
        status = TicketStatus.REJECTED,
        severity = 5,
        diagnosticsDone = true,
        estimateRub = 12500
    ),
    RepairTicket(
        id = "SC-2410",
        ticketNumber = "SC-2410",
        deviceName = "Apple iPad Mini 5th Gen",
        catalogId = "10",
        status = TicketStatus.NEW,
        severity = 1,
        isWarranty = true
    ),
    RepairTicket(
        id = "SC-2411",
        ticketNumber = "SC-2411",
        deviceName = "Apple iPad Mini 5th Gen",
        catalogId = "11",
        status = TicketStatus.DIAGNOSING,
        severity = 2,
        diagnosticsDone = true,
        partsInStock = true,
        estimateRub = 5000
    ),
    RepairTicket(
        id = "SC-2412",
        ticketNumber = "SC-2412",
        deviceName = "Устройство без каталога",
        catalogId = null,
        status = TicketStatus.READY,
        severity = 3,
        diagnosticsDone = true,
        partsInStock = true,
        clientApproved = true,
        isPaid = true,
        estimateRub = 7500
    )
)
