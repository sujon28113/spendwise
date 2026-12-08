package com.example.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class DriveBackupRulesTest {
    @Test
    fun nextRunTimeUsesConfiguredLocalTimeAndMovesToTomorrowAfterTimePasses() {
        val now = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 8, 1, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val next = DriveBackupRules.nextRunTime(now, 2, 0)
        assertEquals(2026, next.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, next.get(Calendar.MONTH))
        assertEquals(8, next.get(Calendar.DAY_OF_MONTH))
        assertEquals(2, next.get(Calendar.HOUR_OF_DAY))

        val onTime = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.DECEMBER, 8, 2, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val tomorrow = DriveBackupRules.nextRunTime(onTime, 2, 0)
        assertEquals(9, tomorrow.get(Calendar.DAY_OF_MONTH))
        assertEquals(2, tomorrow.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun retentionKeepsFourteenAndNeverDeletesFilesNotMarkedAsAppCreated() {
        val files = (1L..16L).map {
            DriveBackupFile("id$it", "backup$it.json", it, appCreated = true)
        } + DriveBackupFile("shared", "other.json", 100, appCreated = false)

        assertEquals(listOf("id2", "id1"), DriveBackupRules.filesToDelete(files).map { it.id })
        assertFalse(DriveBackupRules.filesToDelete(files).any { it.id == "shared" })
    }

    @Test
    fun contentHashIgnoresExportTimestampButChangesWithData() {
        val first = """{"version":3,"exportedAt":1,"accounts":[]}"""
        val sameData = """{"version":3,"exportedAt":2,"accounts":[]}"""
        val changedData = """{"version":3,"exportedAt":3,"accounts":[1]}"""

        assertEquals(DriveBackupRules.contentHash(first), DriveBackupRules.contentHash(sameData))
        assertFalse(DriveBackupRules.contentHash(first) == DriveBackupRules.contentHash(changedData))
        assertFalse(
            DriveBackupRules.shouldUpload(
                DriveBackupRules.contentHash(first),
                DriveBackupRules.contentHash(sameData)
            )
        )
        assertTrue(
            DriveBackupRules.shouldUpload(
                DriveBackupRules.contentHash(first),
                DriveBackupRules.contentHash(changedData)
            )
        )
    }

    @Test
    fun authorizationFailuresAreRecognizedAndCatchUpThresholdIsThirtySixHours() {
        assertTrue(DriveBackupRules.isAccessExpired(401))
        assertTrue(DriveBackupRules.isAccessExpired(403))
        assertFalse(DriveBackupRules.isAccessExpired(500))
        assertTrue(DriveBackupRules.shouldRunCatchUp(0L, 36L * 60 * 60 * 1000 + 1))
        assertFalse(DriveBackupRules.shouldRunCatchUp(0L, 36L * 60 * 60 * 1000))
    }
}
