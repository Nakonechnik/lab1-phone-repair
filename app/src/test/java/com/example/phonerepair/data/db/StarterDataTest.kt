package com.example.phonerepair.data.db

import com.example.phonerepair.model.TicketStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterDataTest {
    private val tickets = starterTickets()

    @Test
    fun startsWithSeveralDozenUniqueTickets() {
        assertEquals(48, tickets.size)
        assertEquals(tickets.size, tickets.map { it.id }.toSet().size)
    }

    @Test
    fun waitingTicketsReallyNeedParts() {
        tickets.filter { it.status == TicketStatus.WAITING_PARTS.name }.forEach { ticket ->
            assertTrue(ticket.id, ticket.diagnosticsDone)
            assertFalse(ticket.id, ticket.partsInStock)
            assertTrue(ticket.id, ticket.severity > 2)
        }
    }

    @Test
    fun diagnosedTicketsInDiagnosticsHaveParts() {
        tickets
            .filter { it.status == TicketStatus.DIAGNOSING.name && it.diagnosticsDone }
            .forEach { assertTrue(it.id, it.partsInStock) }
    }

    @Test
    fun repairStartedOnlyWhenAllConditionsMet() {
        val started = listOf(TicketStatus.REPAIRING, TicketStatus.READY, TicketStatus.ISSUED).map { it.name }
        tickets.filter { it.status in started }.forEach { ticket ->
            assertTrue(ticket.id, ticket.diagnosticsDone)
            assertTrue(ticket.id, ticket.partsInStock)
            assertTrue(ticket.id, ticket.clientApproved)
            assertTrue(ticket.id, ticket.isPaid || ticket.isWarranty)
        }
    }

    @Test
    fun newTicketsHaveNoEstimate() {
        tickets.filter { it.status == TicketStatus.NEW.name }.forEach { ticket ->
            assertFalse(ticket.id, ticket.diagnosticsDone)
            assertEquals(ticket.id, 0, ticket.estimateRub)
        }
    }

    @Test
    fun warrantyTicketsAreNotPaid() {
        tickets.filter { it.isWarranty }.forEach { assertFalse(it.id, it.isPaid) }
    }

    @Test
    fun catalogLinkUsesTheSameDeviceName() {
        val onePlus = tickets.first { it.id == "SC-2414" }
        assertEquals("OnePlus 11", onePlus.deviceName)
        assertEquals(null, onePlus.catalogId)
        tickets.forEach { ticket ->
            val linkedName = supplierIdByName.entries.firstOrNull { it.value == ticket.catalogId }?.key
            if (ticket.catalogId != null) assertEquals(ticket.id, linkedName, ticket.deviceName)
        }
        assertEquals("1", tickets.first { it.deviceName == "Google Pixel 6 Pro" }.catalogId)
        assertEquals(null, tickets.first { it.deviceName == "Apple iPad Air" }.catalogId)
    }

    @Test
    fun everyIssuedTicketHasHandover() {
        val issued = tickets.filter { it.status == TicketStatus.ISSUED.name }.map { it.id }.toSet()
        val handovers = starterHandovers(tickets, issuedAt = 0L).map { it.ticketId }.toSet()
        assertEquals(issued, handovers)
    }
}
