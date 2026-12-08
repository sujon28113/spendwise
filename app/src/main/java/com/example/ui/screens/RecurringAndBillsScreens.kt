package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.*
import com.example.domain.CurrencyFormatter
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CleanCard
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.billIconForType
import com.example.ui.theme.LocalSpendWiseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(
    state: SpendWiseUiState,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onSaveRecurring: (RecurringTransactionEntity) -> Unit,
    onDeleteRecurring: (RecurringTransactionEntity) -> Unit,
    onConfirmPayment: (RecurringTransactionEntity) -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    var tabIndex by remember(initialTab) { mutableStateOf(initialTab) } // 0 = All Recurring, 1 = Subscriptions
    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<RecurringTransactionEntity?>(null) }

    val displayed = remember(state.recurring, tabIndex) {
        if (tabIndex == 1) state.recurring.filter { it.isSubscription } else state.recurring
    }

    val monthlySubTotal = remember(state.recurring) {
        state.recurring.filter { it.isSubscription && it.isEnabled }.sumOf {
            when (it.frequency) {
                RecurrenceFrequency.DAILY -> it.amount * 30
                RecurrenceFrequency.WEEKLY -> it.amount * 4.33
                RecurrenceFrequency.MONTHLY -> it.amount
                RecurrenceFrequency.YEARLY -> it.amount / 12.0
                RecurrenceFrequency.CUSTOM_DAYS -> it.amount * (30.0 / it.customIntervalDays.coerceAtLeast(1))
            }
        }
    }

    if (showEditor || editingItem != null) {
        RecurringEditorDialog(
            existing = editingItem,
            accounts = state.accounts.filter { !it.isArchived },
            categories = state.categories,
            defaultIsSub = tabIndex == 1,
            currencyCode = currency.code,
            onDismiss = { showEditor = false; editingItem = null },
            onSave = { item ->
                onSaveRecurring(item)
                showEditor = false
                editingItem = null
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (tabIndex == 1) "Subscriptions" else "Recurring & Subscriptions") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { showEditor = true }) { Text("Add") }
                }
            )
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                listOf("All Schedules", "Subscriptions").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, 2)
                    ) { Text(label) }
                }
            }

            if (tabIndex == 1 && state.recurring.any { it.isSubscription }) {
                CleanCard(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Text("Estimated Monthly Subscription Cost", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    Text(CurrencyFormatter.format(monthlySubTotal, currency, hide = hide), style = MaterialTheme.typography.headlineSmall)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (displayed.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Autorenew,
                            title = if (tabIndex == 1) "No subscriptions tracked" else "No recurring schedules",
                            subtitle = "Track rent, salary, internet bills, or streaming subscriptions without auto-charging unless you confirm.",
                            actionLabel = "Add Schedule",
                            onAction = { showEditor = true }
                        )
                    }
                } else {
                    items(displayed, key = { it.id }) { item ->
                        CleanCard(onClick = { editingItem = item }) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${item.frequency.label} · ${accMap[item.accountId]?.name ?: "Account"} · Next: ${dateFmt.format(Date(item.nextDueDate))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = semantic.mutedText
                                    )
                                    if (item.lastPaidDate != null) {
                                        Text(
                                            "Last recorded: ${dateFmt.format(Date(item.lastPaidDate))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.mutedText
                                        )
                                    }
                                }
                                Text(
                                    CurrencyFormatter.format(item.amount, currency, hide = hide),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (item.type == TransactionType.INCOME) semantic.positive else semantic.negative
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = item.isEnabled,
                                        onCheckedChange = { onSaveRecurring(item.copy(isEnabled = it)) }
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (item.isEnabled) "Active" else "Paused", style = MaterialTheme.typography.labelSmall)
                                }
                                Row {
                                    TextButton(onClick = { onDeleteRecurring(item) }) {
                                        Text("Delete", color = semantic.negative)
                                    }
                                    FilledTonalButton(
                                        onClick = { onConfirmPayment(item) },
                                        enabled = item.isEnabled,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Record Now")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecurringEditorDialog(
    existing: RecurringTransactionEntity?,
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    defaultIsSub: Boolean,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (RecurringTransactionEntity) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember {
        mutableStateOf(existing?.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var type by remember { mutableStateOf(existing?.type ?: TransactionType.EXPENSE) }
    var frequency by remember { mutableStateOf(existing?.frequency ?: RecurrenceFrequency.MONTHLY) }
    var customDaysText by remember { mutableStateOf((existing?.customIntervalDays ?: 30).toString()) }
    var accountId by remember { mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id ?: 0L) }
    var isSub by remember { mutableStateOf(existing?.isSubscription ?: defaultIsSub) }
    var autoRecord by remember { mutableStateOf(existing?.autoRecord ?: false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Recurring Schedule" else "Edit Schedule") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RecurrenceFrequency.entries.forEach { f ->
                        FilterChip(selected = frequency == f, onClick = { frequency = f }, label = { Text(f.label) })
                    }
                }
                if (frequency == RecurrenceFrequency.CUSTOM_DAYS) {
                    OutlinedTextField(
                        value = customDaysText,
                        onValueChange = { customDaysText = it.filter(Char::isDigit) },
                        label = { Text("Repeat every N days") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(selected = accountId == acc.id, onClick = { accountId = acc.id }, label = { Text(acc.name) })
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Mark as Subscription", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = isSub, onCheckedChange = { isSub = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Auto-record without prompt", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = autoRecord, onCheckedChange = { autoRecord = it })
                }
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, color = LocalSpendWiseColors.current.negative)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (title.isBlank() || amt == null || amt <= 0.0 || accounts.isEmpty()) {
                    error = "Enter a valid title and positive amount."
                    return@TextButton
                }
                val catId = categories.firstOrNull {
                    it.type == if (type == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
                }?.id
                onSave(
                    RecurringTransactionEntity(
                        id = existing?.id ?: 0L,
                        title = title.trim(),
                        type = type,
                        amount = amt,
                        categoryId = existing?.categoryId ?: catId,
                        accountId = accountId,
                        frequency = frequency,
                        customIntervalDays = customDaysText.toIntOrNull()?.coerceAtLeast(1) ?: 30,
                        nextDueDate = existing?.nextDueDate ?: (System.currentTimeMillis() + 7L * 86_400_000L),
                        lastPaidDate = existing?.lastPaidDate,
                        isSubscription = isSub,
                        isEnabled = existing?.isEnabled ?: true,
                        autoRecord = autoRecord
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onSaveBill: (Context, BillReminderEntity) -> Unit,
    onDeleteBill: (Context, BillReminderEntity) -> Unit,
    onMarkPaid: (Context, BillReminderEntity, Boolean, Long?) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    var showCreate by remember { mutableStateOf(false) }
    var payPromptBill by remember { mutableStateOf<BillReminderEntity?>(null) }

    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val needsNotifPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED

    if (showCreate) {
        BillEditorDialog(
            accounts = state.accounts.filter { !it.isArchived },
            currencyCode = currency.code,
            onDismiss = { showCreate = false },
            onSave = { bill ->
                onSaveBill(context, bill)
                showCreate = false
            }
        )
    }

    if (payPromptBill != null) {
        val bill = payPromptBill!!
        var selectedAccId by remember { mutableStateOf(bill.accountId ?: state.accounts.firstOrNull { !it.isArchived }?.id) }
        var logExpense by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { payPromptBill = null },
            title = { Text("Mark '${bill.title}' Paid") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Record expense in ledger", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = logExpense, onCheckedChange = { logExpense = it })
                    }
                    if (logExpense) {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.accounts.filter { !it.isArchived }.forEach { acc ->
                                FilterChip(selected = selectedAccId == acc.id, onClick = { selectedAccId = acc.id }, label = { Text(acc.name) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onMarkPaid(context, bill, logExpense, selectedAccId)
                    payPromptBill = null
                }) { Text("Confirm Paid") }
            },
            dismissButton = { TextButton(onClick = { payPromptBill = null }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bill Reminders") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { showCreate = true }) { Text("Add") }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (needsNotifPermission && state.preferences.notificationsEnabled) {
                item {
                    CleanCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = semantic.warning)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Enable notification permission to receive bill due alerts.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }) { Text("Allow") }
                        }
                    }
                }
            }

            if (state.bills.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.NotificationsActive,
                        title = "No bill reminders yet",
                        subtitle = "Track DESCO/DPDC electricity, Titas gas, WASA water, broadband, and credit card due dates.",
                        actionLabel = "Add Bill Reminder",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(state.bills, key = { it.id }) { bill ->
                    CleanCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(billIconForType(bill.billType), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${bill.billType.label} · Due ${dateFmt.format(Date(bill.dueDate))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!bill.isPaid && bill.dueDate < System.currentTimeMillis()) semantic.negative else semantic.mutedText
                                )
                            }
                            Text(CurrencyFormatter.format(bill.amount, currency, hide = hide), style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (bill.isPaid) "Paid" else if (bill.isRecurringMonthly) "Monthly reminder" else "One-time",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bill.isPaid) semantic.positive else semantic.mutedText
                            )
                            Row {
                                TextButton(onClick = { onDeleteBill(context, bill) }) { Text("Delete", color = semantic.negative) }
                                if (!bill.isPaid) {
                                    FilledTonalButton(onClick = { payPromptBill = bill }, shape = RoundedCornerShape(10.dp)) {
                                        Text("Mark Paid")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BillEditorDialog(
    accounts: List<AccountEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (BillReminderEntity) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var billType by remember { mutableStateOf(BillType.ELECTRICITY) }
    var amountText by remember { mutableStateOf("") }
    var daysUntilDue by remember { mutableStateOf("5") }
    var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var recurring by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Bill Reminder") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Bill Name") }, placeholder = { Text("e.g., DESCO Electricity") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BillType.entries.forEach { t ->
                        FilterChip(selected = billType == t, onClick = { billType = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Estimated Amount ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = daysUntilDue,
                    onValueChange = { daysUntilDue = it.filter(Char::isDigit) },
                    label = { Text("Days from today until due") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Repeat monthly", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }
                if (error != null) Text(error!!, style = MaterialTheme.typography.bodySmall, color = LocalSpendWiseColors.current.negative)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (title.isBlank() || amt == null || amt <= 0.0) {
                    error = "Enter a valid bill name and amount."
                    return@TextButton
                }
                val days = daysUntilDue.toIntOrNull()?.coerceAtLeast(0) ?: 3
                onSave(
                    BillReminderEntity(
                        title = title.trim(),
                        billType = billType,
                        amount = amt,
                        accountId = accountId,
                        dueDate = System.currentTimeMillis() + days * 86_400_000L,
                        isRecurringMonthly = recurring
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
