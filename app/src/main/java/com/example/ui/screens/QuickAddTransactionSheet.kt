package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.components.accountIconForType
import com.example.ui.theme.LocalSpendWiseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddTransactionSheet(
    accounts: List<AccountEntity>,
    categories: List<CategoryEntity>,
    recentTransactions: List<TransactionEntity>,
    currency: CurrencyOption,
    editingTransaction: TransactionEntity? = null,
    initialType: TransactionType? = null,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        type: TransactionType,
        amount: Double,
        title: String,
        categoryId: Long?,
        accountId: Long,
        toAccountId: Long?,
        timestamp: Long,
        notes: String,
        tags: String
    ) -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val availableAccounts = remember(accounts, editingTransaction) {
        accounts.filter {
            !it.isArchived || it.id == editingTransaction?.accountId || it.id == editingTransaction?.toAccountId
        }
    }

    var txType by remember(editingTransaction, initialType) {
        mutableStateOf(
            when (editingTransaction?.type ?: initialType) {
                TransactionType.INCOME -> TransactionType.INCOME
                TransactionType.TRANSFER -> TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            }
        )
    }
    var amountText by remember(editingTransaction) {
        mutableStateOf(
            editingTransaction?.amount?.let {
                if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
            } ?: ""
        )
    }
    var titleText by remember(editingTransaction) { mutableStateOf(editingTransaction?.title ?: "") }
    var notesText by remember(editingTransaction) { mutableStateOf(editingTransaction?.notes ?: "") }
    var tagsText by remember(editingTransaction) { mutableStateOf(editingTransaction?.tags ?: "") }

    val recentAccountIds = remember(recentTransactions, availableAccounts) {
        val validIds = availableAccounts.map { it.id }.toSet()
        recentTransactions
            .map { it.accountId }
            .filter { it in validIds }
            .distinct()
            .take(3)
    }

    val defaultAccId = remember(availableAccounts, recentTransactions, editingTransaction) {
        editingTransaction?.accountId
            ?: recentAccountIds.firstOrNull()
            ?: availableAccounts.firstOrNull()?.id
            ?: 0L
    }
    var selectedAccountId by remember(defaultAccId) { mutableStateOf(defaultAccId) }
    var selectedToAccountId by remember(availableAccounts, editingTransaction) {
        mutableStateOf(
            editingTransaction?.toAccountId
                ?: availableAccounts.firstOrNull { it.id != defaultAccId }?.id
                ?: defaultAccId
        )
    }

    val filteredCategories = remember(categories, txType) {
        val targetType = if (txType == TransactionType.INCOME) CategoryType.INCOME else CategoryType.EXPENSE
        categories.filter { it.type == targetType }
    }

    val recentCategoryIds = remember(recentTransactions, txType) {
        recentTransactions
            .filter { it.type == txType && it.categoryId != null }
            .mapNotNull { it.categoryId }
            .distinct()
            .take(4)
    }

    var selectedCategoryId by remember(editingTransaction, filteredCategories) {
        mutableStateOf(
            editingTransaction?.categoryId
                ?: recentCategoryIds.firstOrNull()
                ?: filteredCategories.firstOrNull()?.id
        )
    }

    LaunchedEffect(txType) {
        if (txType != TransactionType.TRANSFER) {
            if (filteredCategories.none { it.id == selectedCategoryId }) {
                selectedCategoryId = recentCategoryIds.firstOrNull() ?: filteredCategories.firstOrNull()?.id
            }
        }
    }

    var selectedTimestamp by remember(editingTransaction) {
        mutableStateOf(editingTransaction?.timestamp ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { picked ->
                        selectedTimestamp = picked
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        DismissKeyboardOnBack()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (editingTransaction != null) "Edit Transaction" else "Quick Add Transaction",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Type Selector
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
                options.forEachIndexed { idx, option ->
                    SegmentedButton(
                        selected = txType == option,
                        onClick = { txType = option; validationError = null },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size),
                        modifier = Modifier.testTag("tx_type_${option.name.lowercase()}")
                    ) {
                        Text(option.label, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Large Numeric Amount Input
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    if (filtered.count { it == '.' } <= 1) {
                        amountText = filtered
                        validationError = null
                    }
                },
                label = { Text("Amount (${currency.code})") },
                prefix = {
                    Text(
                        text = "${currency.symbol} ",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Medium
                ),
                placeholder = { Text("0") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_amount_input")
            )

            // Description / Title
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it; validationError = null },
                label = { Text("Description") },
                placeholder = {
                    Text(
                        when (txType) {
                            TransactionType.EXPENSE -> "e.g., Lunch, Bazar, Rickshaw"
                            TransactionType.INCOME -> "e.g., Salary, Freelance project"
                            else -> "e.g., Cash-In to bKash"
                        }
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tx_title_input")
            )

            // Payment Account Selector (Recently used accounts prioritized)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (recentAccountIds.isNotEmpty() && availableAccounts.size > 3 && txType != TransactionType.TRANSFER) {
                    Text(
                        text = "Recent Payment Accounts",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.mutedText
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentAccountIds.mapNotNull { id -> availableAccounts.firstOrNull { it.id == id } }
                            .forEach { acc ->
                                AssistChip(
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text(acc.name) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = accountIconForType(acc.type),
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    shape = CircleShape,
                                    border = null,
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = if (selectedAccountId == acc.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        labelColor = if (selectedAccountId == acc.id) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        leadingIconContentColor = if (selectedAccountId == acc.id) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                    }
                }
                Text(
                    text = if (txType == TransactionType.TRANSFER) "From Account" else "Payment Account",
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.mutedText
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableAccounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = accountIconForType(acc.type),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }
            }

            if (txType == TransactionType.TRANSFER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "To Account",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.mutedText
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableAccounts.filter { it.id != selectedAccountId }.forEach { acc ->
                            FilterChip(
                                selected = selectedToAccountId == acc.id,
                                onClick = { selectedToAccountId = acc.id },
                                label = { Text(acc.name) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = accountIconForType(acc.type),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            } else {
                // Recent Categories + Category Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (recentCategoryIds.isNotEmpty()) {
                        Text(
                            text = "Recent Categories",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.mutedText
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            recentCategoryIds.mapNotNull { id -> filteredCategories.firstOrNull { it.id == id } }
                                .forEach { cat ->
                                    AssistChip(
                                        onClick = { selectedCategoryId = cat.id },
                                        label = { Text(cat.name) },
                                        leadingIcon = {
                                            CategoryIconBadge(
                                                iconKey = cat.iconKey,
                                                colorIndex = cat.colorIndex,
                                                category = cat,
                                                categories = categories,
                                                sizeDp = 24,
                                                iconSizeDp = 16
                                            )
                                        },
                                        shape = CircleShape,
                                        border = null,
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = if (selectedCategoryId == cat.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            labelColor = if (selectedCategoryId == cat.id) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            leadingIconContentColor = if (selectedCategoryId == cat.id) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                }
                        }
                    }

                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.mutedText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) },
                                leadingIcon = {
                                    CategoryIconBadge(
                                        iconKey = cat.iconKey,
                                        colorIndex = cat.colorIndex,
                                        category = cat,
                                        categories = categories,
                                        sizeDp = 24,
                                        iconSizeDp = 16
                                    )
                                },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            }

            // Date Row + Optional Notes/Tags
            val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
            Button(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Date: ${dateFmt.format(Date(selectedTimestamp))}")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = notesText,
                    onValueChange = { notesText = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags") },
                    placeholder = { Text("e.g. bazar") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(0.8f)
                )
            }

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.negative
                )
            }

            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0.0) {
                        validationError = "Please enter a valid positive amount."
                        return@Button
                    }
                    if (availableAccounts.isEmpty()) {
                        validationError = "Please create or restore an account first."
                        return@Button
                    }
                    if (txType == TransactionType.TRANSFER && (selectedToAccountId == selectedAccountId || availableAccounts.size < 2)) {
                        validationError = "Choose two different accounts for a transfer."
                        return@Button
                    }
                    val resolvedTitle = titleText.trim().ifBlank {
                        if (txType == TransactionType.TRANSFER) {
                            val from = availableAccounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Account"
                            val to = availableAccounts.firstOrNull { it.id == selectedToAccountId }?.name ?: "Account"
                            "Transfer: $from → $to"
                        } else {
                            filteredCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: txType.label
                        }
                    }
                    onSave(
                        editingTransaction?.id,
                        txType,
                        amount,
                        resolvedTitle,
                        if (txType == TransactionType.TRANSFER) null else selectedCategoryId,
                        selectedAccountId,
                        if (txType == TransactionType.TRANSFER) selectedToAccountId else null,
                        selectedTimestamp,
                        notesText,
                        tagsText
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("tx_save_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(if (editingTransaction != null) "Save Changes" else "Save Transaction")
            }
        }
    }
}
