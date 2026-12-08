package com.example.domain

import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DriveBackupFile(
    val id: String,
    val name: String,
    val modifiedTime: Long,
    val appCreated: Boolean
)

object DriveBackupRules {
    const val RETENTION_COUNT = 14
    const val MAX_ATTEMPTS_PER_NIGHT = 3

    fun nextRunTime(now: Calendar, hour: Int, minute: Int): Calendar {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!next.after(now)) next.add(Calendar.DAY_OF_YEAR, 1)
        return next
    }

    fun filesToDelete(files: List<DriveBackupFile>): List<DriveBackupFile> =
        files.asSequence()
            .filter { it.appCreated }
            .sortedByDescending { it.modifiedTime }
            .drop(RETENTION_COUNT)
            .toList()

    fun contentHash(serializedSnapshot: String): String {
        val stableContent = org.json.JSONObject(serializedSnapshot).apply {
            remove("exportedAt")
        }.toString()
        return MessageDigest.getInstance("SHA-256")
            .digest(stableContent.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
    }

    fun shouldUpload(previousHash: String?, currentHash: String): Boolean =
        previousHash != currentHash

    fun isAccessExpired(httpStatus: Int): Boolean = httpStatus == 401 || httpStatus == 403

    fun shouldRunCatchUp(lastSuccessfulBackup: Long?, now: Long): Boolean =
        lastSuccessfulBackup == null || now - lastSuccessfulBackup > 36L * 60L * 60L * 1000L

    fun isNewBackupNight(previousNight: String?, now: Long = System.currentTimeMillis()): Boolean =
        previousNight != SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date(now))
}
