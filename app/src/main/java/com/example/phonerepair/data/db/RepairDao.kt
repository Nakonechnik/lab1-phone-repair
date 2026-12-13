package com.example.phonerepair.data.db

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
        ORDER BY
          CASE WHEN :sortKey = 'severity' THEN severity END DESC,
          CASE WHEN :sortKey = 'estimate' THEN estimateRub END DESC,
          ticketNumber ASC
        """
    )
    fun observeTickets(status: String?, warrantyOnly: Int, sortKey: String): Flow<List<TicketEntity>>

    @Query("SELECT COUNT(*) FROM tickets")
    suspend fun ticketCount(): Int

    @Query("SELECT * FROM tickets WHERE id = :id")
    suspend fun ticket(id: String): TicketEntity?

    @Query("SELECT * FROM tickets WHERE id = :id")
    fun observeTicket(id: String): Flow<TicketEntity?>

    @Query("SELECT MAX(CAST(SUBSTR(ticketNumber, 4) AS INTEGER)) FROM tickets")
    suspend fun maxTicketSerial(): Int?

    @Upsert
    suspend fun upsertTicket(ticket: TicketEntity)

    @Insert
    suspend fun insertTickets(tickets: List<TicketEntity>)

    @Query("DELETE FROM tickets WHERE id = :id")
    suspend fun deleteTicket(id: String)

    @Query("SELECT * FROM handovers WHERE ticketId = :ticketId LIMIT 1")
    fun observeHandover(ticketId: String): Flow<HandoverEntity?>

    @Insert
    suspend fun insertHandover(handover: HandoverEntity)

    @Query("DELETE FROM handovers WHERE ticketId = :ticketId")
    suspend fun deleteHandover(ticketId: String)

    @Insert
    suspend fun insertHandovers(handovers: List<HandoverEntity>)

    @Query("SELECT * FROM catalog_devices ORDER BY name COLLATE NOCASE")
    fun observeCatalog(): Flow<List<CatalogDeviceEntity>>

    @Query("SELECT MAX(fetchedAt) FROM catalog_devices")
    fun observeCatalogFetchedAt(): Flow<Long?>

    @Query(
        """
        SELECT c.* FROM catalog_devices c
        INNER JOIN tickets t ON t.catalogId = c.id
        WHERE t.id = :ticketId
        """
    )
    fun observeDeviceForTicket(ticketId: String): Flow<CatalogDeviceEntity?>

    @Query("DELETE FROM catalog_devices")
    suspend fun deleteCatalog()

    @Insert
    suspend fun insertCatalog(devices: List<CatalogDeviceEntity>)

    @Upsert
    suspend fun upsertCatalogDevice(device: CatalogDeviceEntity)
}
