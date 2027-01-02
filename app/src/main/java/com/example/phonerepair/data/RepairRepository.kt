package com.example.phonerepair.data

import android.content.Context
import android.os.FileObserver
import androidx.room3.withWriteTransaction
import com.example.phonerepair.data.db.CatalogDeviceEntity
import com.example.phonerepair.data.db.HandoverEntity
import com.example.phonerepair.data.db.RepairDao
import com.example.phonerepair.data.db.RepairDatabase
import com.example.phonerepair.data.db.TicketEntity
import com.example.phonerepair.model.CatalogDevice
import com.example.phonerepair.model.RepairSummary
import com.example.phonerepair.model.RepairTicket
import com.example.phonerepair.model.TicketStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.shareIn
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import android.util.Log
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
    val sort: TicketSort = TicketSort.NUMBER,
    val search: String = ""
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

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RepairRepository @Inject constructor(
    @ApplicationContext context: Context,
    private val api: DeviceApi,
    private val db: RepairDatabase,
    private val dao: RepairDao
) {
    private val externalWrites = databaseWrites(context).shareIn(
        CoroutineScope(SupervisorJob() + Dispatchers.Default),
        SharingStarted.WhileSubscribed(5_000),
        replay = 1
    )

    fun observeTickets(query: TicketQuery): Flow<List<RepairTicket>> = externalWrites.flatMapLatest {
        dao.observeTickets(
            status = query.status?.name,
            warrantyOnly = if (query.warrantyOnly) 1 else 0,
            sortKey = when (query.sort) {
                TicketSort.NUMBER -> "number"
                TicketSort.SEVERITY -> "severity"
                TicketSort.ESTIMATE -> "estimate"
            },
            search = sqlSearchPattern(query.search)
        ).map { tickets -> tickets.map { it.toDomain() } }
    }

    fun observeSummary(): Flow<RepairSummary> = externalWrites.flatMapLatest { dao.observeSummary() }

    fun observeTicket(id: String): Flow<RepairTicket?> = externalWrites.flatMapLatest {
        dao.observeTicket(id).map { it?.toDomain() }
    }

    fun observeHandover(ticketId: String): Flow<HandoverAct?> = externalWrites.flatMapLatest {
        dao.observeHandover(ticketId).map { handover ->
            handover?.let { HandoverAct(it.ticketId, it.issuedAt) }
        }
    }

    fun observeCatalog(): Flow<List<CatalogDevice>> = externalWrites.flatMapLatest {
        dao.observeCatalog().map { devices ->
            devices.map { CatalogDevice(id = it.id, name = it.name, specs = it.specs) }
        }
    }

    fun observeCatalogFetchedAt(): Flow<Long?> = externalWrites.flatMapLatest {
        dao.observeCatalogFetchedAt()
    }

    fun observeCachedDevice(ticketId: String): Flow<CachedDevice?> = externalWrites.flatMapLatest {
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

    suspend fun refreshCatalog(reason: String): RefreshResult {
        Log.i(SERVER_LOG, "catalog request begin reason=$reason")
        val remote = try {
            retryIO { api.devices() }
        } catch (e: CancellationException) {
            Log.i(SERVER_LOG, "catalog request cancelled reason=$reason")
            throw e
        } catch (_: Exception) {
            Log.i(SERVER_LOG, "catalog request end reason=$reason result=server")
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
            Log.i(SERVER_LOG, "catalog request end reason=$reason result=updated")
            RefreshResult.UPDATED
        } catch (e: CancellationException) {
            Log.i(SERVER_LOG, "catalog request cancelled reason=$reason")
            throw e
        } catch (_: Exception) {
            Log.i(SERVER_LOG, "catalog request end reason=$reason result=save")
            RefreshResult.SAVE_FAILED
        }
    }

    suspend fun refreshDevice(ticketId: String): RefreshResult {
        val catalogId = dao.ticket(ticketId)?.catalogId ?: return RefreshResult.NO_LINK
        Log.i(SERVER_LOG, "device request begin ticket=$ticketId")
        val dto = try {
            retryIO { api.device(catalogId) }
        } catch (e: CancellationException) {
            Log.i(SERVER_LOG, "device request cancelled ticket=$ticketId")
            throw e
        } catch (_: Exception) {
            Log.i(SERVER_LOG, "device request end ticket=$ticketId result=server")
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
            Log.i(SERVER_LOG, "device request end ticket=$ticketId result=updated")
            RefreshResult.UPDATED
        } catch (e: CancellationException) {
            Log.i(SERVER_LOG, "device request cancelled ticket=$ticketId")
            throw e
        } catch (_: Exception) {
            Log.i(SERVER_LOG, "device request end ticket=$ticketId result=save")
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

internal const val SERVER_LOG = "RepairServer"

@Suppress("DEPRECATION")
private fun databaseWrites(context: Context): Flow<Unit> = callbackFlow {
    val dir = context.getDatabasePath("repair.db").parentFile
    if (dir == null) {
        awaitClose { }
        return@callbackFlow
    }
    val observer = object : FileObserver(
        dir.absolutePath,
        FileObserver.CLOSE_WRITE or FileObserver.MODIFY or FileObserver.DELETE
    ) {
        override fun onEvent(event: Int, path: String?) {
            if (path == "repair.db" || path == "repair.db-wal") {
                trySend(Unit)
            }
        }
    }
    observer.startWatching()
    awaitClose { observer.stopWatching() }
}.debounce(250).onStart { emit(Unit) }

internal fun sqlSearchPattern(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val escaped = trimmed
        .replace("\\", "\\\\")
        .replace("%", "\\%")
        .replace("_", "\\_")
    return "%$escaped%"
}

private fun CatalogDeviceDto.toSpecs(): String = when (val payload = data) {
    is JsonObject -> payload.entries.joinToString(separator = "\n") { (key, value) ->
        val text = (value as? JsonPrimitive)?.contentOrNull ?: value.toString()
        "$key: $text"
    }
    null -> "Характеристики не указаны"
    else -> payload.toString()
}
