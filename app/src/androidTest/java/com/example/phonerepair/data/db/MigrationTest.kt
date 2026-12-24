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

    @Test
    fun catalogAndTicketSurviveUpgradeToVersionThree() = runBlocking {
        helper.createDatabase(2).use { connection ->
            connection.execSQL(
                """
                INSERT INTO tickets (
                    id, ticketNumber, deviceName, catalogId, status, severity,
                    diagnosticsDone, partsInStock, clientApproved, isPaid, isWarranty,
                    estimateRub, clientPhone
                ) VALUES ('SC-2414', 'SC-2414', 'OnePlus 11', '1', 'NEW', 2, 0, 0, 0, 0, 0, 0, '')
                """
            )
            connection.execSQL(
                """
                INSERT INTO catalog_devices (id, name, specs, fetchedAt)
                VALUES ('1', 'Google Pixel 6 Pro', 'color: Cloudy White', 5000)
                """
            )
            connection.execSQL(
                """
                INSERT INTO catalog_devices (id, name, specs, fetchedAt)
                VALUES ('13', 'Apple iPad Air', 'Capacity: 256 GB', 9000)
                """
            )
        }

        helper.runMigrationsAndValidate(3, listOf(MIGRATION_2_3)).use { connection ->
            connection.prepare(
                """
                SELECT deviceName, clientPhone, CASE WHEN catalogId IS NULL THEN 1 ELSE 0 END
                FROM tickets WHERE id = 'SC-2414'
                """
            ).use { statement ->
                statement.step()
                assertEquals("OnePlus 11", statement.getText(0))
                assertEquals("", statement.getText(1))
                assertEquals(1L, statement.getLong(2))
            }
            connection.prepare("SELECT specs, fetchedAt, listedAt FROM catalog_devices WHERE id = '1'")
                .use { statement ->
                    statement.step()
                    assertEquals("color: Cloudy White", statement.getText(0))
                    assertEquals(5000L, statement.getLong(1))
                    assertEquals(9000L, statement.getLong(2))
                }
            connection.prepare("SELECT listedAt FROM catalog_devices WHERE id = '13'")
                .use { statement ->
                    statement.step()
                    assertEquals(9000L, statement.getLong(0))
                }
        }
    }

    @Test
    fun savedCatalogStaysVisibleAfterUpgradeToVersionFour() = runBlocking {
        helper.createDatabase(3).use { connection ->
            connection.execSQL(
                """
                INSERT INTO catalog_devices (id, name, specs, fetchedAt, listedAt)
                VALUES ('1', 'Google Pixel 6 Pro', 'color: Cloudy White', 5000, 5000)
                """
            )
            connection.execSQL(
                """
                INSERT INTO catalog_devices (id, name, specs, fetchedAt, listedAt)
                VALUES ('13', 'Apple iPad Air', 'Capacity: 256 GB', 9000, 9000)
                """
            )
        }

        helper.runMigrationsAndValidate(4, listOf(MIGRATION_3_4)).use { connection ->
            connection.prepare("SELECT COUNT(*) FROM catalog_devices WHERE listedAt = 9000")
                .use { statement ->
                    statement.step()
                    assertEquals(2L, statement.getLong(0))
                }
            connection.prepare("SELECT specs FROM catalog_devices WHERE id = '13'")
                .use { statement ->
                    statement.step()
                    assertEquals("Capacity: 256 GB", statement.getText(0))
                }
        }
    }
}
