package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.preferences.CurrencyOption
import com.example.data.preferences.ThemeMode
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CompactRowGroup
import com.example.ui.theme.LocalSpendWiseColors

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
    onLoadSampleData: () -> Unit,
    onResetAll: () -> Unit
) {
    val context = LocalContext.current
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
                    onImportBackup(context, uri, pass.takeIf { it.isNotBlank() })
                    showRestorePassphraseDialog = null
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { showRestorePassphraseDialog = null }) { Text("Cancel") } }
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
