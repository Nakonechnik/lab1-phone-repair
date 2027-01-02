package com.example.phonerepair.data.db

import com.example.phonerepair.model.RepairSummary
import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RepairDao {
    @Query(
        """
        SELECT * FROM tickets
        WHERE (:status IS NULL OR status = :status)
          AND (:warrantyOnly = 0 OR isWarranty = 1)
          AND (
            :search = ''
            OR deviceName LIKE :search ESCAPE '\'
            OR ticketNumber LIKE :search ESCAPE '\'
            OR clientPhone LIKE :search ESCAPE '\'
          )
        ORDER BY
          CASE WHEN :sortKey = 'severity' THEN severity END DESC,
          CASE WHEN :sortKey = 'estimate' THEN estimateRub END DESC,
          ticketNumber ASC
        """
    )
    fun observeTickets(
        status: String?,
        warrantyOnly: Int,
        sortKey: String,
        search: String
    ): Flow<List<TicketEntity>>

    @Query(
        """
        SELECT
          COALESCE(SUM(CASE WHEN status NOT IN ('ISSUED', 'REJECTED') THEN 1 ELSE 0 END), 0) AS activeCount,
          COALESCE(SUM(CASE WHEN status = 'READY' THEN 1 ELSE 0 END), 0) AS readyCount,
          COALESCE(SUM(CASE WHEN status NOT IN ('ISSUED', 'REJECTED') THEN estimateRub ELSE 0 END), 0) AS activeEstimateRub
        FROM tickets
        """
    )
    fun observeSummary(): Flow<RepairSummary>

    @Query("SELECT * FROM tickets WHERE id = :id")
    suspend fun ticket(id: String): TicketEntity?

    @Query("SELECT * FROM tickets WHERE id = :id")
    fun observeTicket(id: String): Flow<TicketEntity?>

    @Query("SELECT MAX(CAST(SUBSTR(ticketNumber, 4) AS INTEGER)) FROM tickets")
    suspend fun maxTicketSerial(): Int?

    @Upsert
    suspend fun upsertTicket(ticket: TicketEntity)

    @Query("DELETE FROM tickets WHERE id = :id")
    suspend fun deleteTicket(id: String)

    @Query("SELECT * FROM handovers WHERE ticketId = :ticketId LIMIT 1")
    fun observeHandover(ticketId: String): Flow<HandoverEntity?>

    @Insert
    suspend fun insertHandover(handover: HandoverEntity)

    @Query("DELETE FROM handovers WHERE ticketId = :ticketId")
    suspend fun deleteHandover(ticketId: String)

    @Query("SELECT * FROM catalog_devices WHERE id = :id")
    suspend fun catalogDevice(id: String): CatalogDeviceEntity?

    @Query(
        """
        SELECT * FROM catalog_devices
        WHERE listedAt > 0
          AND listedAt = (SELECT MAX(listedAt) FROM catalog_devices)
        ORDER BY name COLLATE NOCASE, id ASC
        """
    )
    fun observeCatalog(): Flow<List<CatalogDeviceEntity>>

    @Query("SELECT MAX(listedAt) FROM catalog_devices WHERE listedAt > 0")
    fun observeCatalogFetchedAt(): Flow<Long?>

    @Query(
        """
        SELECT c.* FROM catalog_devices c
        INNER JOIN tickets t ON t.catalogId = c.id
        WHERE t.id = :ticketId
        """
    )
    fun observeDeviceForTicket(ticketId: String): Flow<CatalogDeviceEntity?>

    @Query("UPDATE catalog_devices SET listedAt = 0 WHERE id NOT IN (:listedIds)")
    suspend fun unlistCatalogDevicesExcept(listedIds: List<String>)

    @Query("UPDATE catalog_devices SET listedAt = 0")
    suspend fun unlistAllCatalogDevices()

    @Query(
        """
        DELETE FROM catalog_devices
        WHERE id NOT IN (:listedIds)
          AND id NOT IN (SELECT catalogId FROM tickets WHERE catalogId IS NOT NULL)
        """
    )
    suspend fun deleteCatalogDevicesExcept(listedIds: List<String>)

    @Query(
        """
        DELETE FROM catalog_devices
        WHERE id NOT IN (SELECT catalogId FROM tickets WHERE catalogId IS NOT NULL)
        """
    )
    suspend fun deleteUnreferencedCatalogDevices()

    @Upsert
    suspend fun upsertCatalogDevice(device: CatalogDeviceEntity)
}
