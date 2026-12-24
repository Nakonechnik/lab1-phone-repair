package com.example.phonerepair.data

import androidx.room3.withWriteTransaction
import com.example.phonerepair.data.db.CatalogDeviceEntity
import com.example.phonerepair.data.db.HandoverEntity
import com.example.phonerepair.data.db.RepairDao
import com.example.phonerepair.data.db.RepairDatabase
import com.example.phonerepair.data.db.TicketEntity
import com.example.phonerepair.model.CatalogDevice
import com.example.phonerepair.model.RepairTicket
import com.example.phonerepair.model.TicketStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

enum class TicketSort {
    NUMBER,
    SEVERITY,
    ESTIMATE
}

data class TicketQuery(
    val status: TicketStatus? = null,
    val warrantyOnly: Boolean = false,
    val sort: TicketSort = TicketSort.NUMBER
)

data class HandoverAct(
    val ticketId: String,
    val issuedAt: Long
)

data class CachedDevice(
    val id: String,
    val name: String,
    val specs: String,
    val fetchedAt: Long
)

enum class RefreshResult {
    UPDATED,
    NO_LINK,
    SERVER_UNAVAILABLE,
    SAVE_FAILED
}

@Singleton
class RepairRepository @Inject constructor(
    private val api: DeviceApi,
    private val db: RepairDatabase,
    private val dao: RepairDao
) {
    fun observeTickets(query: TicketQuery): Flow<List<RepairTicket>> =
        dao.observeTickets(
            status = query.status?.name,
            warrantyOnly = if (query.warrantyOnly) 1 else 0,
            sortKey = when (query.sort) {
                TicketSort.NUMBER -> "number"
                TicketSort.SEVERITY -> "severity"
                TicketSort.ESTIMATE -> "estimate"
            }
        ).map { tickets -> tickets.map { it.toDomain() } }

    fun observeTicket(id: String): Flow<RepairTicket?> =
        dao.observeTicket(id).map { it?.toDomain() }

    fun observeHandover(ticketId: String): Flow<HandoverAct?> =
        dao.observeHandover(ticketId).map { handover ->
            handover?.let { HandoverAct(it.ticketId, it.issuedAt) }
        }

    fun observeCatalog(): Flow<List<CatalogDevice>> =
        dao.observeCatalog().map { devices ->
            devices.map { CatalogDevice(id = it.id, name = it.name, specs = it.specs) }
        }

    fun observeCatalogFetchedAt(): Flow<Long?> = dao.observeCatalogFetchedAt()

    fun observeCachedDevice(ticketId: String): Flow<CachedDevice?> =
        dao.observeDeviceForTicket(ticketId).map { device ->
            device?.let {
                CachedDevice(
                    id = it.id,
                    name = it.name,
                    specs = it.specs,
                    fetchedAt = it.fetchedAt
                )
            }
        }

    suspend fun addTicket(deviceName: String, catalogId: String?) {
        val name = deviceName.trim()
        if (name.isEmpty()) return
        db.withWriteTransaction {
            val serial = (dao.maxTicketSerial() ?: 2400) + 1
            val number = "SC-$serial"
            dao.upsertTicket(
                TicketEntity(
                    id = number,
                    ticketNumber = number,
                    deviceName = name,
                    catalogId = catalogId,
                    status = TicketStatus.NEW.name,
                    severity = 2,
                    diagnosticsDone = false,
                    partsInStock = false,
                    clientApproved = false,
                    isPaid = false,
                    isWarranty = false,
                    estimateRub = 0,
                    clientPhone = ""
                )
            )
        }
    }

    suspend fun removeTicket(id: String) {
        dao.deleteTicket(id)
    }

    suspend fun renameDevice(id: String, deviceName: String) {
        val name = deviceName.trim()
        if (name.isEmpty()) return
        db.withWriteTransaction {
            val ticket = dao.ticket(id)?.toDomain() ?: return@withWriteTransaction
            if (!ticket.canRenameDevice) return@withWriteTransaction
            dao.upsertTicket(ticket.copy(deviceName = name, catalogId = null).toEntity())
        }
    }

    suspend fun updatePhone(id: String, phone: String) {
        db.withWriteTransaction {
            val ticket = dao.ticket(id)?.toDomain() ?: return@withWriteTransaction
            if (!ticket.canEditPhone) return@withWriteTransaction
            dao.upsertTicket(ticket.copy(clientPhone = phone.trim()).toEntity())
        }
    }

    suspend fun startDiagnostics(id: String) = update(id) { ticket ->
        if (!ticket.canStartDiagnostics) ticket
        else ticket.copy(status = TicketStatus.DIAGNOSING)
    }

    suspend fun finishDiagnostics(id: String) = update(id) { ticket ->
        if (!ticket.canFinishDiagnostics) ticket
        else {
            val partsAvailable = ticket.severity <= 2
            ticket.copy(
                diagnosticsDone = true,
                estimateRub = ticket.severity * 2500,
                partsInStock = partsAvailable,
                status = if (partsAvailable) TicketStatus.DIAGNOSING else TicketStatus.WAITING_PARTS
            )
        }
    }

    suspend fun markPartsArrived(id: String) = update(id) { ticket ->
        if (!ticket.canMarkPartsArrived) ticket
        else ticket.copy(partsInStock = true, status = TicketStatus.DIAGNOSING)
    }

    suspend fun approveByClient(id: String) = update(id) { ticket ->
        if (!ticket.canApprove) ticket else ticket.copy(clientApproved = true)
    }

    suspend fun pay(id: String) = update(id) { ticket ->
        if (!ticket.canPay) ticket else ticket.copy(isPaid = true)
    }

    suspend fun toggleWarranty(id: String) = update(id) { ticket ->
        if (!ticket.canToggleWarranty) ticket else ticket.copy(isWarranty = !ticket.isWarranty)
    }

    suspend fun increaseSeverity(id: String) = update(id) { ticket ->
        if (!ticket.canChangeSeverity || ticket.severity >= 5) ticket
        else ticket.copy(severity = ticket.severity + 1)
    }

    suspend fun decreaseSeverity(id: String) = update(id) { ticket ->
        if (!ticket.canChangeSeverity || ticket.severity <= 1) ticket
        else ticket.copy(severity = ticket.severity - 1)
    }

    suspend fun startRepair(id: String) = update(id) { ticket ->
        if (!ticket.canStartRepair) ticket else ticket.copy(status = TicketStatus.REPAIRING)
    }

    suspend fun completeRepair(id: String) = update(id) { ticket ->
        if (!ticket.canCompleteRepair) ticket else ticket.copy(status = TicketStatus.READY)
    }

    suspend fun issueToClient(id: String) {
        db.withWriteTransaction {
            val ticket = dao.ticket(id)?.toDomain() ?: return@withWriteTransaction
            if (!ticket.canIssue) return@withWriteTransaction
            dao.upsertTicket(ticket.copy(status = TicketStatus.ISSUED).toEntity())
            dao.insertHandover(
                HandoverEntity(
                    ticketId = ticket.id,
                    issuedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun reject(id: String) = update(id) { ticket ->
        if (!ticket.canReject) ticket else ticket.copy(status = TicketStatus.REJECTED)
    }

    suspend fun reset(id: String) {
        db.withWriteTransaction {
            val ticket = dao.ticket(id)?.toDomain() ?: return@withWriteTransaction
            dao.deleteHandover(ticket.id)
            dao.upsertTicket(
                RepairTicket(
                    id = ticket.id,
                    ticketNumber = ticket.ticketNumber,
                    deviceName = ticket.deviceName,
                    catalogId = ticket.catalogId,
                    clientPhone = ticket.clientPhone
                ).toEntity()
            )
        }
    }

    suspend fun refreshCatalog(): RefreshResult {
        val remote = try {
            retryIO { api.devices() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return RefreshResult.SERVER_UNAVAILABLE
        }
        return try {
            val listedAt = System.currentTimeMillis()
            db.withWriteTransaction {
                remote.forEach { dto ->
                    dao.upsertCatalogDevice(
                        CatalogDeviceEntity(
                            id = dto.id,
                            name = dto.name,
                            specs = dto.toSpecs(),
                            fetchedAt = listedAt,
                            listedAt = listedAt
                        )
                    )
                }
                val ids = remote.map { it.id }
                if (ids.isEmpty()) {
                    dao.unlistAllCatalogDevices()
                    dao.deleteUnreferencedCatalogDevices()
                } else {
                    dao.unlistCatalogDevicesExcept(ids)
                    dao.deleteCatalogDevicesExcept(ids)
                }
            }
            RefreshResult.UPDATED
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RefreshResult.SAVE_FAILED
        }
    }

    suspend fun refreshDevice(ticketId: String): RefreshResult {
        val catalogId = dao.ticket(ticketId)?.catalogId ?: return RefreshResult.NO_LINK
        val dto = try {
            retryIO { api.device(catalogId) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return RefreshResult.SERVER_UNAVAILABLE
        }
        return try {
            val listedAt = dao.catalogDevice(dto.id)?.listedAt ?: 0L
            dao.upsertCatalogDevice(
                CatalogDeviceEntity(
                    id = dto.id,
                    name = dto.name,
                    specs = dto.toSpecs(),
                    fetchedAt = System.currentTimeMillis(),
                    listedAt = listedAt
                )
            )
            RefreshResult.UPDATED
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            RefreshResult.SAVE_FAILED
        }
    }

    private suspend fun update(id: String, transform: (RepairTicket) -> RepairTicket) {
        db.withWriteTransaction {
            val ticket = dao.ticket(id)?.toDomain() ?: return@withWriteTransaction
            dao.upsertTicket(transform(ticket).toEntity())
        }
    }
}

private fun TicketEntity.toDomain() = RepairTicket(
    id = id,
    ticketNumber = ticketNumber,
    deviceName = deviceName,
    catalogId = catalogId,
    status = TicketStatus.valueOf(status),
    severity = severity,
    diagnosticsDone = diagnosticsDone,
    partsInStock = partsInStock,
    clientApproved = clientApproved,
    isPaid = isPaid,
    isWarranty = isWarranty,
    estimateRub = estimateRub,
    clientPhone = clientPhone
)

private fun RepairTicket.toEntity() = TicketEntity(
    id = id,
    ticketNumber = ticketNumber,
    deviceName = deviceName,
    catalogId = catalogId,
    status = status.name,
    severity = severity,
    diagnosticsDone = diagnosticsDone,
    partsInStock = partsInStock,
    clientApproved = clientApproved,
    isPaid = isPaid,
    isWarranty = isWarranty,
    estimateRub = estimateRub,
    clientPhone = clientPhone
)

private fun CatalogDeviceDto.toSpecs(): String = when (val payload = data) {
    is JsonObject -> payload.entries.joinToString(separator = "\n") { (key, value) ->
        val text = (value as? JsonPrimitive)?.contentOrNull ?: value.toString()
        "$key: $text"
    }
    null -> "Характеристики не указаны"
    else -> payload.toString()
}
