package com.example.phonerepair.data.db

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = instrumentation,
        file = instrumentation.targetContext.getDatabasePath("migration-test.db"),
        driver = AndroidSQLiteDriver(),
        databaseClass = RepairDatabase::class
    )

    @Test
    fun ticketsSurviveUpgradeToVersionTwo() = runBlocking {
        helper.createDatabase(1).use { connection ->
            connection.execSQL(
                """
                INSERT INTO tickets (
                    id, ticketNumber, deviceName, catalogId, status, severity,
                    diagnosticsDone, partsInStock, clientApproved, isPaid, isWarranty, estimateRub
                ) VALUES ('SC-9001', 'SC-9001', 'Google Pixel 6 Pro', '1', 'READY', 3, 1, 1, 1, 1, 0, 7500)
                """
            )
            connection.execSQL("INSERT INTO handovers (ticketId, issuedAt) VALUES ('SC-9001', 1000)")
        }

        helper.runMigrationsAndValidate(2, listOf(MIGRATION_1_2)).use { connection ->
            connection.prepare(
                "SELECT deviceName, status, estimateRub, clientPhone FROM tickets WHERE id = 'SC-9001'"
            ).use { statement ->
                statement.step()
                assertEquals("Google Pixel 6 Pro", statement.getText(0))
                assertEquals("READY", statement.getText(1))
                assertEquals(7500L, statement.getLong(2))
                assertEquals("", statement.getText(3))
            }
            connection.prepare("SELECT COUNT(*) FROM handovers").use { statement ->
                statement.step()
                assertEquals(1L, statement.getLong(0))
            }
        }
    }
}
