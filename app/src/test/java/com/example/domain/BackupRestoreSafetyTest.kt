package com.example.domain

import com.example.data.repository.DatabaseSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
class BackupRestoreSafetyTest {
    private fun emptySnapshot() = DatabaseSnapshot(
        accounts = emptyList(),
        categories = emptyList(),
        transactions = emptyList(),
        budgets = emptyList(),
        goals = emptyList(),
        recurring = emptyList(),
        bills = emptyList()
    )

    @Test
    fun restoreDoesNothingWithoutConfirmation() = runBlocking {
        val directory = Files.createTempDirectory("spendwise-restore-test").toFile()
        val safetyCopy = File(directory, "safety.json")
        var applied = false

        BackupRestoreSafety.restoreAfterConfirmation(
            confirmed = false,
            current = emptySnapshot(),
            replacement = emptySnapshot(),
            safetyCopy = safetyCopy
        ) { applied = true }

        assertFalse(safetyCopy.exists())
        assertFalse(applied)
        directory.deleteRecursively()
    }

    @Test
    fun confirmedRestoreWritesSafetyCopyBeforeApplyingReplacement() = runBlocking {
        val directory = Files.createTempDirectory("spendwise-restore-test").toFile()
        val safetyCopy = File(directory, "safety.json")
        var applied = false

        BackupRestoreSafety.restoreAfterConfirmation(
            confirmed = true,
            current = emptySnapshot(),
            replacement = emptySnapshot(),
            safetyCopy = safetyCopy
        ) {
            assertTrue(safetyCopy.exists())
            assertTrue(safetyCopy.readText().contains("\"version\": 3"))
            applied = true
        }

        assertTrue(applied)
        directory.deleteRecursively()
    }
}
