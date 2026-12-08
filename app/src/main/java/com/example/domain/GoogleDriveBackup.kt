package com.example.domain

import android.accounts.Account
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.SpendWiseDatabase
import com.example.data.repository.FinanceRepository
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DriveBackupSettings(
    val accountEmail: String? = null,
    val automaticEnabled: Boolean = false,
    val hour: Int = 2,
    val minute: Int = 0,
    val wifiOnly: Boolean = true,
    val lastSuccess: Long? = null,
    val lastSize: Long? = null,
    val failure: String? = null
)

data class RemoteBackup(
    val id: String,
    val name: String,
    val size: Long,
    val modifiedTime: Long
)

object GoogleDriveBackup {
    const val DRIVE_FILE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    const val FOLDER_NAME = "SpendWise Backups"
    private const val EMAIL_SCOPE = "https://www.googleapis.com/auth/userinfo.email"
    private const val USER_INFO_URL = "https://openidconnect.googleapis.com/v1/userinfo"
    private const val PERIODIC_WORK = "spendwise_google_drive_backup"
    private const val IMMEDIATE_WORK = "spendwise_google_drive_backup_now"
    private const val PREFS = "google_drive_backup"
    private const val APP_MARKER_KEY = "spendwise_backup"
    private const val APP_MARKER_VALUE = "v1"

    fun authorizationRequest(
        email: String? = null,
        includeIdentityScopes: Boolean = false
    ): AuthorizationRequest {
        val scopes = buildList {
            add(Scope(DRIVE_FILE_SCOPE))
            if (includeIdentityScopes) {
                add(Scope("openid"))
                add(Scope(EMAIL_SCOPE))
            }
        }
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(scopes)
        if (!email.isNullOrBlank()) {
            builder.setAccount(Account(email, "com.google"))
        }
        return builder.build()
    }

    fun settings(context: Context): DriveBackupSettings {
        val prefs = preferences(context)
        return DriveBackupSettings(
            accountEmail = prefs.getString("account_email", null),
            automaticEnabled = prefs.getBoolean("automatic_enabled", false),
            hour = prefs.getInt("hour", 2),
            minute = prefs.getInt("minute", 0),
            wifiOnly = prefs.getBoolean("wifi_only", true),
            lastSuccess = if (prefs.contains("last_success")) prefs.getLong("last_success", 0) else null,
            lastSize = if (prefs.contains("last_size")) prefs.getLong("last_size", 0) else null,
            failure = prefs.getString("failure", null)
        )
    }

    fun connected(context: Context, email: String) {
        preferences(context).edit()
            .putString("account_email", email)
            .remove("failure")
            .apply()
    }

    fun disconnect(context: Context) {
        preferences(context).edit()
            .remove("account_email")
            .putBoolean("automatic_enabled", false)
            .remove("last_hash")
            .remove("folder_id")
            .apply()
        WorkManager.getInstance(context).cancelUniqueWork(PERIODIC_WORK)
        WorkManager.getInstance(context).cancelUniqueWork(IMMEDIATE_WORK)
    }

    fun revokeAccess(context: Context) {
        val email = settings(context).accountEmail ?: return
        val request = RevokeAccessRequest.builder()
            .setAccount(Account(email, "com.google"))
            .setScopes(listOf(Scope(DRIVE_FILE_SCOPE)))
            .build()
        Tasks.await(Identity.getAuthorizationClient(context).revokeAccess(request))
    }

    fun updateSettings(
        context: Context,
        automaticEnabled: Boolean = settings(context).automaticEnabled,
        hour: Int = settings(context).hour,
        minute: Int = settings(context).minute,
        wifiOnly: Boolean = settings(context).wifiOnly
    ) {
        val prefs = preferences(context)
        prefs.edit()
            .putBoolean("automatic_enabled", automaticEnabled)
            .putInt("hour", hour.coerceIn(0, 23))
            .putInt("minute", minute.coerceIn(0, 59))
            .putBoolean("wifi_only", wifiOnly)
            .apply()
        schedule(context)
    }

    fun schedule(context: Context) {
        val settings = settings(context)
        val manager = WorkManager.getInstance(context)
        if (!settings.automaticEnabled || settings.accountEmail.isNullOrBlank()) {
            manager.cancelUniqueWork(PERIODIC_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val now = Calendar.getInstance()
        val next = DriveBackupRules.nextRunTime(now, settings.hour, settings.minute)
        val initialDelay = next.timeInMillis - now.timeInMillis
        val request = PeriodicWorkRequestBuilder<GoogleDriveBackupWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelay, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setBackoffCriteria(
                androidx.work.BackoffPolicy.EXPONENTIAL,
                androidx.work.WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS
            )
            .build()
        manager.enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun runNow(context: Context) {
        enqueueImmediate(context, userInitiated = true)
    }

    private fun enqueueImmediate(context: Context, userInitiated: Boolean) {
        val settings = settings(context)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .build()
        val request = OneTimeWorkRequestBuilder<GoogleDriveBackupWorker>()
            .setInputData(androidx.work.workDataOf("user_initiated" to userInitiated))
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(IMMEDIATE_WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun runCatchUpIfNeeded(context: Context) {
        val settings = settings(context)
        if (settings.automaticEnabled &&
            !settings.accountEmail.isNullOrBlank() &&
            DriveBackupRules.shouldRunCatchUp(settings.lastSuccess, System.currentTimeMillis())
        ) {
            enqueueImmediate(context, userInitiated = false)
        }
    }

    suspend fun accountEmail(result: AuthorizationResult): String {
        if (result.hasResolution()) {
            throw IOException("Google authorization is not complete")
        }
        val token = result.accessToken?.takeIf { it.isNotBlank() }
            ?: throw IOException("Google authorization did not return an access token")
        return withContext(Dispatchers.IO) {
            val connection = URL(USER_INFO_URL).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = 15_000
                connection.readTimeout = 15_000
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Authorization", listOf("Bearer", token).joinToString(" "))
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Unable to retrieve Google account details")
                }
                val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                accountEmailFromUserInfo(response)
                    ?: throw IOException("Google did not return a verified account email")
            } finally {
                connection.disconnect()
            }
        }
    }

    internal fun accountEmailFromUserInfo(response: String): String? {
        val userInfo = JSONObject(response)
        val email = userInfo.optString("email", "").takeIf { it.isNotBlank() } ?: return null
        return email.takeIf { userInfo.optBoolean("email_verified", false) }
    }

    suspend fun listBackups(context: Context): List<RemoteBackup> {
        val token = accessToken(context)
        return DriveApi(token, context).listBackups()
    }

    suspend fun restore(context: Context, backupId: String): String {
        val token = accessToken(context)
        return DriveApi(token, context).downloadBackup(backupId)
    }

    internal fun upload(context: Context, token: String, name: String, compressed: ByteArray): RemoteBackup =
        DriveApi(token, context).uploadBackup(name, compressed)

    internal fun cleanupRetention(context: Context, token: String) {
        DriveApi(token, context).retentionCleanup()
    }

    internal fun accessToken(context: Context): String {
        val email = settings(context).accountEmail
            ?: throw ReconnectRequiredException("Reconnect needed")
        val result = try {
            Tasks.await(Identity.getAuthorizationClient(context).authorize(authorizationRequest(email)))
        } catch (e: Exception) {
            if (isTransientAuthorizationFailure(e)) throw e
            accessWasRevoked(context)
            throw ReconnectRequiredException("Reconnect needed", e)
        }
        val token = result.accessToken?.takeIf { it.isNotBlank() }
        if (result.hasResolution() || token == null) {
            accessWasRevoked(context)
            throw ReconnectRequiredException("Reconnect needed")
        }
        return token
    }

    private fun isTransientAuthorizationFailure(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is IOException ||
                (current as? ApiException)?.statusCode == CommonStatusCodes.NETWORK_ERROR
            ) return true
            current = current.cause
        }
        return false
    }

    internal fun recordSuccess(context: Context, hash: String, size: Long) {
        preferences(context).edit()
            .putString("last_hash", hash)
            .putLong("last_success", System.currentTimeMillis())
            .putLong("last_size", size)
            .remove("failure")
            .remove("failure_night")
            .remove("failure_nights")
            .remove("quiet_notification_sent")
            .apply()
    }

    internal fun recordUnchangedSuccess(context: Context) {
        preferences(context).edit()
            .putLong("last_success", System.currentTimeMillis())
            .remove("failure")
            .remove("failure_night")
            .remove("failure_nights")
            .remove("quiet_notification_sent")
            .apply()
    }

    internal fun recordFailure(context: Context, message: String, now: Calendar = Calendar.getInstance()) {
        val prefs = preferences(context)
        val night = dayString(now)
        val previousDay = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val previousNight = prefs.getString("failure_night", null)
        val attempts = if (previousNight == night) prefs.getInt("attempts", 0) else 0
        val failureNights = when {
            previousNight == night -> prefs.getInt("failure_nights", 1)
            previousNight == dayString(previousDay) -> prefs.getInt("failure_nights", 0) + 1
            else -> 1
        }
        prefs.edit()
            .putString("failure", message)
            .putString("failure_night", night)
            .putInt("attempts", attempts + 1)
            .putInt("failure_nights", failureNights)
            .apply()
        if (failureNights >= 3 && !prefs.getBoolean("quiet_notification_sent", false)) {
            postFailureNotification(context)
            prefs.edit().putBoolean("quiet_notification_sent", true).apply()
        }
    }

    internal fun attemptsThisNight(context: Context, now: Calendar = Calendar.getInstance()): Int {
        val prefs = preferences(context)
        return if (prefs.getString("failure_night", null) == dayString(now)) prefs.getInt("attempts", 0) else 0
    }

    internal fun accessWasRevoked(context: Context) {
        preferences(context).edit().putString("failure", "Reconnect needed").apply()
    }

    fun recordInteractiveFailure(context: Context, message: String) {
        preferences(context).edit().putString("failure", message).apply()
    }

    private fun postFailureNotification(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel("backup_status", "Backup status", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val lastSuccess = settings(context).lastSuccess?.let {
            java.text.DateFormat.getDateInstance().format(java.util.Date(it))
        } ?: "never"
        manager.notify(
            4602,
            NotificationCompat.Builder(context, "backup_status")
                .setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("Google Drive backup")
                .setContentText("Backup hasn't run since $lastSuccess")
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .build()
        )
    }

    private fun preferences(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    internal fun makeBackupName(now: Date = Date()): String =
        "SpendWise_${SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ROOT).format(now)}.json"

    private fun dayString(calendar: Calendar): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(calendar.time)

    private class DriveApi(private val token: String, private val context: Context) {
        fun listBackups(): List<RemoteBackup> {
            val folder = folderId()
            val query = "'$folder' in parents and trashed=false and appProperties has { key='$APP_MARKER_KEY' and value='$APP_MARKER_VALUE' }"
            return listFiles(query, "id,name,size,modifiedTime", "modifiedTime desc").map { file ->
                RemoteBackup(
                    id = file.getString("id"),
                    name = file.getString("name"),
                    size = file.optLong("size"),
                    modifiedTime = parseDriveTime(file.optString("modifiedTime"))
                )
            }
        }

        fun uploadBackup(name: String, compressed: ByteArray): RemoteBackup {
            val folder = folderId()
            val boundary = "spendwise-${System.nanoTime()}"
            val metadata = JSONObject()
                .put("name", name)
                .put("mimeType", "application/gzip")
                .put("parents", JSONArray().put(folder))
                .put("appProperties", JSONObject().put(APP_MARKER_KEY, APP_MARKER_VALUE))
            val body = ByteArrayOutputStream().apply {
                write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
                write(metadata.toString().toByteArray(Charsets.UTF_8))
                write("\r\n--$boundary\r\nContent-Type: application/gzip\r\n\r\n".toByteArray())
                write(compressed)
                write("\r\n--$boundary--\r\n".toByteArray())
            }.toByteArray()
            val response = request(
                "POST",
                "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,size,modifiedTime",
                body,
                "multipart/related; boundary=$boundary"
            )
            val uploaded = JSONObject(response)
            check(uploaded.optString("name") == name && uploaded.optLong("size") == compressed.size.toLong()) {
                "Drive did not verify the uploaded backup"
            }
            return RemoteBackup(
                uploaded.getString("id"),
                uploaded.getString("name"),
                uploaded.getLong("size"),
                parseDriveTime(uploaded.optString("modifiedTime"))
            )
        }

        fun downloadBackup(id: String): String {
            val compressed = requestBytes("GET", "https://www.googleapis.com/drive/v3/files/${encode(id)}?alt=media")
            return GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }

        fun delete(file: DriveBackupFile) {
            if (file.appCreated) request("DELETE", "https://www.googleapis.com/drive/v3/files/${encode(file.id)}")
        }

        fun retentionCleanup() {
            val folder = folderId()
            val query = "'$folder' in parents and trashed=false and appProperties has { key='$APP_MARKER_KEY' and value='$APP_MARKER_VALUE' }"
            val appFiles = listFiles(query, "id,name,modifiedTime,appProperties", "modifiedTime desc").mapNotNull { file ->
                val props = file.optJSONObject("appProperties")
                if (props?.optString(APP_MARKER_KEY) != APP_MARKER_VALUE ||
                    !file.optString("name").matches(Regex("""SpendWise_\d{4}-\d{2}-\d{2}_\d{4}\.json"""))
                ) null else DriveBackupFile(
                    file.getString("id"),
                    file.getString("name"),
                    parseDriveTime(file.optString("modifiedTime")),
                    appCreated = true
                )
            }
            DriveBackupRules.filesToDelete(appFiles).forEach(::delete)
        }

        private fun listFiles(query: String, fields: String, orderBy: String? = null): List<JSONObject> {
            val result = mutableListOf<JSONObject>()
            var pageToken: String? = null
            do {
                val url = buildString {
                    append("https://www.googleapis.com/drive/v3/files?q=${encode(query)}")
                    append("&pageSize=1000&fields=nextPageToken,files($fields)")
                    if (orderBy != null) append("&orderBy=${encode(orderBy)}")
                    if (pageToken != null) append("&pageToken=${encode(pageToken)}")
                }
                val response = JSONObject(request("GET", url))
                val files = response.optJSONArray("files") ?: JSONArray()
                for (index in 0 until files.length()) result += files.getJSONObject(index)
                pageToken = response.optString("nextPageToken").takeIf { it.isNotBlank() }
            } while (pageToken != null)
            return result
        }

        private fun folderId(): String {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.getString("folder_id", null)?.let { return it }
            val query = "mimeType='application/vnd.google-apps.folder' and trashed=false and appProperties has { key='$APP_MARKER_KEY' and value='folder' }"
            val response = request(
                "GET",
                "https://www.googleapis.com/drive/v3/files?q=${encode(query)}&fields=files(id,name)"
            )
            val existing = JSONObject(response).optJSONArray("files")
            val id = if (existing != null && existing.length() > 0) {
                existing.getJSONObject(0).getString("id")
            } else {
                val body = JSONObject()
                    .put("name", FOLDER_NAME)
                    .put("mimeType", "application/vnd.google-apps.folder")
                    .put("appProperties", JSONObject().put(APP_MARKER_KEY, "folder"))
                JSONObject(request(
                    "POST",
                    "https://www.googleapis.com/drive/v3/files?fields=id",
                    body.toString().toByteArray(Charsets.UTF_8),
                    "application/json"
                )).getString("id")
            }
            prefs.edit().putString("folder_id", id).apply()
            return id
        }

        private fun request(method: String, url: String, body: ByteArray? = null, contentType: String? = null): String {
            val connection = open(method, url, body, contentType)
            val status = connection.responseCode
            if (status !in 200..299) {
                val message = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                connection.disconnect()
                if (DriveBackupRules.isAccessExpired(status)) {
                    GoogleDriveBackup.accessWasRevoked(context)
                    throw ReconnectRequiredException("Reconnect needed")
                }
                error("Google Drive request failed ($status): $message")
            }
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            connection.disconnect()
            return text
        }

        private fun requestBytes(method: String, url: String): ByteArray {
            val connection = open(method, url)
            val status = connection.responseCode
            if (status !in 200..299) {
                val message = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                connection.disconnect()
                if (DriveBackupRules.isAccessExpired(status)) {
                    GoogleDriveBackup.accessWasRevoked(context)
                    throw ReconnectRequiredException("Reconnect needed")
                }
                error("Google Drive request failed ($status): $message")
            }
            val bytes = connection.inputStream.use { it.readBytes() }
            connection.disconnect()
            return bytes
        }

        private fun open(method: String, url: String, body: ByteArray? = null, contentType: String? = null): HttpURLConnection {
            return (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 30_000
                readTimeout = 60_000
                setRequestProperty("Authorization", listOf("Bearer", token).joinToString(" "))
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", contentType ?: "application/json")
                    setFixedLengthStreamingMode(body.size)
                    outputStream.use { it.write(body) }
                }
            }
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())

    private fun parseDriveTime(value: String): Long = runCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(value)?.time ?: 0L
    }.recoverCatching {
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(value)?.time ?: 0L
    }.getOrDefault(0L)
}

class ReconnectRequiredException(message: String, cause: Throwable? = null) : Exception(message, cause)

class GoogleDriveBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val currentNight = Calendar.getInstance()
        val userInitiated = inputData.getBoolean("user_initiated", false)
        if (!userInitiated &&
            GoogleDriveBackup.attemptsThisNight(applicationContext, currentNight) >= DriveBackupRules.MAX_ATTEMPTS_PER_NIGHT
        ) {
            return Result.success()
        }
        val settings = GoogleDriveBackup.settings(applicationContext)
        if (settings.wifiOnly && !isWifiConnected()) return Result.retry()
        try {
            val snapshot = FinanceRepository(SpendWiseDatabase.getInstance(applicationContext)).getSnapshotData()
            val json = ExportAndBackupService.serializeSnapshot(snapshot)
            val hash = DriveBackupRules.contentHash(json)
            val prefs = applicationContext.getSharedPreferences("google_drive_backup", Context.MODE_PRIVATE)
            if (!DriveBackupRules.shouldUpload(prefs.getString("last_hash", null), hash)) {
                GoogleDriveBackup.recordUnchangedSuccess(applicationContext)
                return Result.success()
            }
            val token = GoogleDriveBackup.accessToken(applicationContext)
            val compressed = ByteArrayOutputStream().use { output ->
                GZIPOutputStream(output).use { it.write(json.toByteArray(Charsets.UTF_8)) }
                output.toByteArray()
            }
            val uploaded = GoogleDriveBackup.upload(
                applicationContext,
                token,
                GoogleDriveBackup.makeBackupName(),
                compressed
            )
            check(uploaded.size == compressed.size.toLong()) { "Drive upload was incomplete" }
            GoogleDriveBackup.recordSuccess(applicationContext, hash, compressed.size.toLong())
            runCatching { GoogleDriveBackup.cleanupRetention(applicationContext, token) }
            return Result.success()
        } catch (e: ReconnectRequiredException) {
            GoogleDriveBackup.accessWasRevoked(applicationContext)
            return Result.success()
        } catch (e: Exception) {
            GoogleDriveBackup.recordFailure(applicationContext, e.message ?: "Backup failed", currentNight)
            return if (GoogleDriveBackup.attemptsThisNight(applicationContext, currentNight) < DriveBackupRules.MAX_ATTEMPTS_PER_NIGHT) {
                Result.retry()
            } else Result.success()
        }
    }

    private fun isWifiConnected(): Boolean {
        val manager = applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }
}
