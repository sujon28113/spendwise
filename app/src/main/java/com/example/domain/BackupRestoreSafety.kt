package com.example.domain

import com.example.data.repository.DatabaseSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object BackupRestoreSafety {
    suspend fun restoreAfterConfirmation(
        confirmed: Boolean,
        current: DatabaseSnapshot,
        replacement: DatabaseSnapshot,
        safetyCopy: File,
        applyReplacement: suspend (DatabaseSnapshot) -> Unit
    ) {
        if (!confirmed) return
        withContext(Dispatchers.IO) {
            safetyCopy.parentFile?.mkdirs()
            val temporaryFile = File(safetyCopy.parentFile, "${safetyCopy.name}.tmp")
            try {
                FileOutputStream(temporaryFile).use { output ->
                    output.write(ExportAndBackupService.serializeSnapshot(current).toByteArray(Charsets.UTF_8))
                    output.fd.sync()
                }
                check(temporaryFile.renameTo(safetyCopy)) { "Unable to save the local safety copy." }
            } finally {
                temporaryFile.delete()
            }
        }
        applyReplacement(replacement)
    }
}
