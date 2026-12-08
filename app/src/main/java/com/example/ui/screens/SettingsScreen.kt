package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.net.Uri
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.example.data.preferences.CurrencyOption
import com.example.data.preferences.ThemeMode
import com.example.domain.DriveBackupSettings
import com.example.domain.GoogleDriveBackup
import com.example.domain.RemoteBackup
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CompactRowGroup
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.theme.LocalSpendWiseColors
import kotlinx.coroutines.launch

private fun formatBackupSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(java.util.Locale.getDefault(), "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SpendWiseUiState,
    initialSection: String? = null,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onCurrency: (String) -> Unit,
    onLanguage: (String) -> Unit,
    onFirstDayOfMonth: (Int) -> Unit,
    onNotifications: (Boolean) -> Unit,
    onHideBalances: (Boolean) -> Unit,
    onAppLockToggle: (Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onExportBackup: (Context, Uri, String?) -> Unit,
    onImportBackup: (Context, Uri, String?) -> Unit,
    onDriveConnected: (String) -> Unit,
    onDriveAuthFailure: (String) -> Unit,
    onDriveDisconnected: () -> Unit,
    onDriveSettings: (Boolean, Int, Int, Boolean) -> Unit,
    onDriveBackupNow: () -> Unit,
    onLoadDriveBackups: () -> Unit,
    onRestoreDriveBackup: (RemoteBackup) -> Unit,
    onRetryDriveBackup: () -> Unit,
    onLoadSampleData: () -> Unit,
    onResetAll: () -> Unit
) {
    val context = LocalContext.current
    val driveAuthorizationScope = rememberCoroutineScope()
    val semantic = LocalSpendWiseColors.current
    val prefs = state.preferences
    val listState = rememberLazyListState()

    LaunchedEffect(initialSection) {
        when (initialSection) {
            "security" -> listState.animateScrollToItem(2)
            "backup" -> listState.animateScrollToItem(3)
        }
    }

    var showPinDialog by remember { mutableStateOf(false) }
    var showBackupPassphraseDialog by remember { mutableStateOf(false) }
    var showRestorePassphraseDialog by remember { mutableStateOf<Uri?>(null) }
    var pendingBackupPassphrase by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var pendingLocalRestore by remember { mutableStateOf<Pair<Uri, String?>?>(null) }
    var showDriveBackups by remember { mutableStateOf(false) }
    var pendingDriveRestore by remember { mutableStateOf<RemoteBackup?>(null) }

    suspend fun saveGoogleDriveAccount(authorization: AuthorizationResult) {
        try {
            onDriveConnected(GoogleDriveBackup.accountEmail(authorization))
        } catch (_: Exception) {
            onDriveAuthFailure("Unable to verify the selected Google account")
        }
    }

    val driveAuthorizationLauncher = rememberLauncherForActivityResult(
        StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val authorization = runCatching {
                Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(result.data)
            }.getOrElse {
                onDriveAuthFailure("Unable to complete Google authorization")
                null
            }
            if (authorization != null) {
                driveAuthorizationScope.launch {
                    saveGoogleDriveAccount(authorization)
                }
            }
        } else if (result.resultCode == Activity.RESULT_CANCELED) {
            onDriveAuthFailure("Google account connection was cancelled")
        } else {
            onDriveAuthFailure("Google authorization failed")
        }
    }

    val backupNotificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        if (state.driveBackup.accountEmail != null) {
            onDriveSettings(true, state.driveBackup.hour, state.driveBackup.minute, state.driveBackup.wifiOnly)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExportBackup(context, uri, pendingBackupPassphrase)
        pendingBackupPassphrase = null
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) showRestorePassphraseDialog = uri
    }

    if (showPinDialog) {
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set App Lock PIN") },
            text = {
                DismissKeyboardOnBack()
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                    label = { Text("4-6 digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(enabled = pin.length >= 4, onClick = {
                    onSetPin(pin)
                    showPinDialog = false
                }) { Text("Save PIN") }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text("Cancel") } }
        )
    }

    if (showBackupPassphraseDialog) {
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBackupPassphraseDialog = false },
            title = { Text("Backup Encryption") },
            text = {
                DismissKeyboardOnBack()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter a passphrase to encrypt this backup with AES-256, or leave blank for standard JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Passphrase (optional)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingBackupPassphrase = pass.takeIf { it.isNotBlank() }
                    showBackupPassphraseDialog = false
                    backupExportLauncher.launch("SpendWise_Backup.json")
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showBackupPassphraseDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRestorePassphraseDialog != null) {
        val uri = showRestorePassphraseDialog!!
        var pass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showRestorePassphraseDialog = null },
            title = { Text("Restore Backup") },
            text = {
                DismissKeyboardOnBack()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "If this backup was encrypted, enter its passphrase below. Restoring replaces current local data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                    OutlinedTextField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = { Text("Passphrase (if encrypted)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingLocalRestore = uri to pass.takeIf { it.isNotBlank() }
                    showRestorePassphraseDialog = null
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showRestorePassphraseDialog = null }) { Text("Cancel") } }
        )
    }

    if (pendingLocalRestore != null) {
        AlertDialog(
            onDismissRequest = { pendingLocalRestore = null },
            title = { Text("Replace current data?") },
            text = { Text("SpendWise will first save a local safety copy, then replace your current data with this backup.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingLocalRestore?.let { (uri, pass) -> onImportBackup(context, uri, pass) }
                    pendingLocalRestore = null
                }) { Text("Save copy and restore") }
            },
            dismissButton = { TextButton(onClick = { pendingLocalRestore = null }) { Text("Cancel") } }
        )
    }

    if (showDriveBackups) {
        AlertDialog(
            onDismissRequest = { showDriveBackups = false },
            title = { Text("Google Drive backups") },
            text = {
                if (state.remoteBackups.isEmpty()) {
                    Text("No backups found. Check your connection and try again.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(state.remoteBackups) { backup ->
                            TextButton(
                                onClick = {
                                    pendingDriveRestore = backup
                                    showDriveBackups = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Text(backup.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(backup.modifiedTime))} · ${formatBackupSize(backup.size)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.mutedText
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showDriveBackups = false }) { Text("Close") } }
        )
    }

    if (pendingDriveRestore != null) {
        AlertDialog(
            onDismissRequest = { pendingDriveRestore = null },
            title = { Text("Replace current data?") },
            text = {
                Text("Restoring ${pendingDriveRestore!!.name} replaces current data. A local safety copy will be saved first.")
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDriveRestore?.let(onRestoreDriveBackup)
                    pendingDriveRestore = null
                }) { Text("Save copy and restore") }
            },
            dismissButton = { TextButton(onClick = { pendingDriveRestore = null }) { Text("Cancel") } }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset All Data?") },
            text = { Text("This permanently deletes all transactions, accounts, budgets, goals, net worth items, and reminders. This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    onResetAll()
                    showResetConfirm = false
                }) { Text("Reset Everything", color = semantic.negative) }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }

    val screenTitle = when (initialSection) {
        "security" -> "Security & App Lock"
        "backup" -> "Backup & Restore"
        else -> "Settings & Security"
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(screenTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Appearance
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    CompactRowGroup {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Theme Mode", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(10.dp))
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                ThemeMode.entries.forEachIndexed { idx, mode ->
                                    SegmentedButton(
                                        selected = prefs.themeMode == mode,
                                        onClick = { onThemeMode(mode) },
                                        shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                                    ) { Text(mode.label) }
                                }
                            }
                        }
                    }
                }
            }

            // Currency, Language & Billing Cycle
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Regional & Budgeting Cycle", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    CompactRowGroup {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Primary Currency", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                CurrencyOption.entries.forEach { opt ->
                                    FilterChip(
                                        selected = prefs.currencyCode == opt.code,
                                        onClick = { onCurrency(opt.code) },
                                        label = { Text("${opt.code} (${opt.symbol})") }
                                    )
                                }
                            }
                            HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 10.dp))
                            Text("Language Style", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = prefs.languageCode == "en", onClick = { onLanguage("en") }, label = { Text("English") })
                                FilterChip(selected = prefs.languageCode == "bn", onClick = { onLanguage("bn") }, label = { Text("English (BD Style)") })
                            }
                            HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 10.dp))
                            Text("First Day of Budgeting Month: Day ${prefs.firstDayOfMonth}", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 5, 10, 15, 20, 25).forEach { day ->
                                    FilterChip(
                                        selected = prefs.firstDayOfMonth == day,
                                        onClick = { onFirstDayOfMonth(day) },
                                        label = { Text("Day $day") }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Security & Privacy
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Privacy & Security", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    CompactRowGroup {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("App Lock", style = MaterialTheme.typography.titleSmall)
                                    Text("Require device auth or PIN on launch", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                                }
                                Switch(checked = prefs.appLockEnabled, onCheckedChange = onAppLockToggle)
                            }
                            TextButton(onClick = { showPinDialog = true }, contentPadding = PaddingValues(0.dp)) {
                                Text("Set Custom App PIN")
                            }
                            HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Mask Balances", style = MaterialTheme.typography.titleSmall)
                                    Text("Hide monetary figures by default", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                                }
                                Switch(checked = prefs.hideBalances, onCheckedChange = onHideBalances)
                            }
                            HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Bill & Goal Notifications", style = MaterialTheme.typography.titleSmall)
                                    Text("Local alerts for due bills and goal milestones", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                                }
                                Switch(checked = prefs.notificationsEnabled, onCheckedChange = onNotifications)
                            }
                        }
                    }
                }
            }

            // Backup, Restore & Data
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backup, Restore & Data", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    CompactRowGroup {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Google Drive backup", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            if (state.driveBackup.accountEmail == null) {
                                Button(
                                    onClick = {
                                        val activity = context as? Activity ?: return@Button
                                        Identity.getAuthorizationClient(activity)
                                            .authorize(
                                                GoogleDriveBackup.authorizationRequest(
                                                    includeIdentityScopes = true
                                                )
                                            )
                                            .addOnSuccessListener { authorization ->
                                                if (authorization.hasResolution()) {
                                                    val pendingIntent = authorization.pendingIntent
                                                    if (pendingIntent != null) {
                                                        driveAuthorizationLauncher.launch(
                                                            IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                                                        )
                                                    } else {
                                                        onDriveAuthFailure("Google authorization could not be started")
                                                    }
                                                } else {
                                                    driveAuthorizationScope.launch {
                                                        saveGoogleDriveAccount(authorization)
                                                    }
                                                }
                                            }
                                            .addOnFailureListener {
                                                onDriveAuthFailure("Google authorization failed")
                                            }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Connect Google account")
                                }
                            } else {
                                Text(
                                    state.driveBackup.accountEmail.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = semantic.mutedText
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Automatic nightly backup", style = MaterialTheme.typography.titleSmall)
                                }
                                Switch(
                                    checked = state.driveBackup.automaticEnabled,
                                    enabled = state.driveBackup.accountEmail != null,
                                    onCheckedChange = { enabled ->
                                        if (!enabled) {
                                            onDriveSettings(false, state.driveBackup.hour, state.driveBackup.minute, state.driveBackup.wifiOnly)
                                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            backupNotificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            onDriveSettings(true, state.driveBackup.hour, state.driveBackup.minute, state.driveBackup.wifiOnly)
                                        }
                                    }
                                )
                            }
                            TextButton(
                                enabled = state.driveBackup.accountEmail != null,
                                onClick = {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute ->
                                            onDriveSettings(
                                                state.driveBackup.automaticEnabled,
                                                hour,
                                                minute,
                                                state.driveBackup.wifiOnly
                                            )
                                        },
                                        state.driveBackup.hour,
                                        state.driveBackup.minute,
                                        false
                                    ).show()
                                },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    "Backup time · ${String.format(java.util.Locale.getDefault(), "%d:%02d %s", ((state.driveBackup.hour + 11) % 12) + 1, state.driveBackup.minute, if (state.driveBackup.hour < 12) "AM" else "PM")}"
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Wi-Fi only", style = MaterialTheme.typography.titleSmall)
                                Switch(
                                    checked = state.driveBackup.wifiOnly,
                                    enabled = state.driveBackup.accountEmail != null,
                                    onCheckedChange = {
                                        onDriveSettings(
                                            state.driveBackup.automaticEnabled,
                                            state.driveBackup.hour,
                                            state.driveBackup.minute,
                                            it
                                        )
                                    }
                                )
                            }
                            val lastBackupText = state.driveBackup.lastSuccess?.let { timestamp ->
                                val date = java.util.Date(timestamp)
                                val today = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(java.util.Date())
                                val savedDay = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.ROOT).format(date)
                                val time = java.text.SimpleDateFormat("h:mm a", java.util.Locale.getDefault()).format(date)
                                val day = if (today == savedDay) "Today" else
                                    java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault()).format(date)
                                "Last backup: $day, $time · ${formatBackupSize(state.driveBackup.lastSize ?: 0L)}"
                            }
                            if (state.driveBackup.failure != null) {
                                Text(
                                    "Last backup failed: ${state.driveBackup.failure}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.negative
                                )
                                TextButton(onClick = onRetryDriveBackup, contentPadding = PaddingValues(0.dp)) {
                                    Text("Retry")
                                }
                            } else {
                                Text(
                                    lastBackupText ?: "No Google Drive backup yet",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.mutedText
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(
                                enabled = state.driveBackup.accountEmail != null,
                                onClick = onDriveBackupNow,
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Back up now")
                            }
                            OutlinedButton(
                                enabled = state.driveBackup.accountEmail != null,
                                onClick = {
                                    onLoadDriveBackups()
                                    showDriveBackups = true
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Restore from Google Drive")
                            }
                            if (state.driveBackup.accountEmail != null) {
                                TextButton(onClick = onDriveDisconnected, contentPadding = PaddingValues(0.dp)) {
                                    Text("Disconnect")
                                }
                            }
                            HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { showBackupPassphraseDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Backup Data")
                                }
                                OutlinedButton(
                                    onClick = { backupImportLauncher.launch(arrayOf("application/json", "*/*")) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Restore Data")
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = onLoadSampleData,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Load Sample Data")
                                }
                                OutlinedButton(
                                    onClick = { showResetConfirm = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Reset All", color = semantic.negative)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
