package com.example.ui.screens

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.NetWorthCategory
import com.example.data.local.NetWorthItemEntity
import com.example.domain.CurrencyFormatter
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CleanCard
import com.example.ui.components.CompactRowGroup
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.NetWorthTrendChart
import com.example.ui.theme.LocalSpendWiseColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetWorthScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onSaveItem: (NetWorthItemEntity) -> Unit,
    onDeleteItem: (NetWorthItemEntity) -> Unit,
    onCaptureSnapshot: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val snapshot = state.snapshot ?: return
    val nw = snapshot.netWorthSummary

    var showEditor by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<NetWorthItemEntity?>(null) }
    var defaultIsAsset by remember { mutableStateOf(true) }

    if (showEditor || editingItem != null) {
        NetWorthEditorDialog(
            existing = editingItem,
            defaultIsAsset = defaultIsAsset,
            currencyCode = currency.code,
            onDismiss = { showEditor = false; editingItem = null },
            onSave = { item ->
                onSaveItem(item)
                showEditor = false
                editingItem = null
            }
        )
    }

    val manualAssets = remember(state.netWorthItems) { state.netWorthItems.filter { it.isAsset } }
    val liabilities = remember(state.netWorthItems) { state.netWorthItems.filter { !it.isAsset } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Net Worth Tracker") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = { defaultIsAsset = true; showEditor = true },
                        modifier = Modifier.testTag("networth_add_button")
                    ) { Text("Add") }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Net Worth Card
            item {
                CleanCard(contentPadding = PaddingValues(18.dp)) {
                    Text("Total Net Worth", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = CurrencyFormatter.format(nw.netWorth, currency, showSign = nw.netWorth < 0, hide = hide),
                        style = MaterialTheme.typography.displaySmall,
                        color = if (nw.netWorth >= 0) semantic.positive else semantic.negative
                    )
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = semantic.border)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Total Assets", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(
                                CurrencyFormatter.format(nw.totalAssets, currency, hide = hide),
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.positive
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Liabilities", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(
                                CurrencyFormatter.format(nw.totalLiabilities, currency, hide = hide),
                                style = MaterialTheme.typography.titleMedium,
                                color = semantic.negative
                            )
                        }
                    }
                }
            }

            // Double-counting clarification banner
            item {
                CleanCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Your tracked Cash/Bank/MFS accounts (${CurrencyFormatter.format(nw.linkedAccountBalances, currency, hide = hide)}) and Savings Goals (${CurrencyFormatter.format(nw.goalReserves, currency, hide = hide)}) are automatically included in Assets. Add only external assets (e.g., FDR, DPS, Sanchaypatra, Gold, Property) to avoid double-counting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.mutedText
                        )
                    }
                }
            }

            // Net Worth Trend Chart
            item {
                CleanCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Net Worth History", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = onCaptureSnapshot) { Text("Save Snapshot") }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (state.netWorthSnapshots.size < 2) {
                        Text(
                            text = "Monthly snapshots accumulate automatically as your balances, goals, and assets update.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.mutedText
                        )
                    } else {
                        NetWorthTrendChart(
                            snapshots = state.netWorthSnapshots,
                            currency = currency,
                            hideBalances = hide
                        )
                    }
                }
            }

            // Assets Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Assets", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { defaultIsAsset = true; showEditor = true }) { Text("+ Asset") }
                }
            }

            item {
                CompactRowGroup {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Tracked Accounts & Wallets", style = MaterialTheme.typography.titleSmall)
                            Text("Auto-synced from ledger", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                        }
                        Text(
                            CurrencyFormatter.format(nw.linkedAccountBalances, currency, hide = hide),
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.positive
                        )
                    }
                    HorizontalDivider(color = semantic.border)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Savings Goal Reserves", style = MaterialTheme.typography.titleSmall)
                            Text("Auto-synced from goals", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                        }
                        Text(
                            CurrencyFormatter.format(nw.goalReserves, currency, hide = hide),
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.positive
                        )
                    }
                }
            }

            if (manualAssets.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Savings,
                        title = "No external assets added",
                        subtitle = "Add FDR, DPS, Sanchaypatra, investments, gold, or property values.",
                        actionLabel = "Add Asset",
                        onAction = { defaultIsAsset = true; showEditor = true }
                    )
                }
            } else {
                items(manualAssets, key = { it.id }) { item ->
                    NetWorthItemCard(
                        item = item,
                        currency = currency,
                        hide = hide,
                        onEdit = { editingItem = item },
                        onDelete = { onDeleteItem(item) }
                    )
                }
            }

            // Liabilities Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Liabilities", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { defaultIsAsset = false; showEditor = true }) { Text("+ Liability") }
                }
            }

            if (liabilities.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.CreditCard,
                        title = "No liabilities recorded",
                        subtitle = "Track credit card balances, personal loans, or mortgages for an accurate net worth.",
                        actionLabel = "Add Liability",
                        onAction = { defaultIsAsset = false; showEditor = true }
                    )
                }
            } else {
                items(liabilities, key = { it.id }) { item ->
                    NetWorthItemCard(
                        item = item,
                        currency = currency,
                        hide = hide,
                        onEdit = { editingItem = item },
                        onDelete = { onDeleteItem(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun NetWorthItemCard(
    item: NetWorthItemEntity,
    currency: com.example.data.preferences.CurrencyOption,
    hide: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    CleanCard(onClick = onEdit, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MaterialTheme.typography.titleSmall)
                Text(
                    item.category.label + if (item.notes.isNotBlank()) " · ${item.notes}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText
                )
            }
            Text(
                CurrencyFormatter.format(item.amount, currency, hide = hide),
                style = MaterialTheme.typography.titleSmall,
                color = if (item.isAsset) semantic.positive else semantic.negative
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete item", tint = semantic.mutedText)
            }
        }
    }
}

@Composable
private fun NetWorthEditorDialog(
    existing: NetWorthItemEntity?,
    defaultIsAsset: Boolean,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (NetWorthItemEntity) -> Unit
) {
    var isAsset by remember { mutableStateOf(existing?.isAsset ?: defaultIsAsset) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var amountText by remember {
        mutableStateOf(existing?.amount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    val categoriesForKind = remember(isAsset) {
        NetWorthCategory.entries.filter { it.isAssetDefault == isAsset }
    }
    var category by remember(existing, categoriesForKind) {
        mutableStateOf(
            existing?.category?.takeIf { it.isAssetDefault == isAsset } ?: categoriesForKind.first()
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Net Worth Item" else "Edit Net Worth Item") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = isAsset,
                        onClick = { isAsset = true },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Asset") }
                    SegmentedButton(
                        selected = !isAsset,
                        onClick = { isAsset = false },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Liability") }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Name") },
                    placeholder = { Text(if (isAsset) "e.g., DBBL DPS, Sanchaypatra" else "e.g., Credit Card Balance") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categoriesForKind.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' }; error = null },
                    label = { Text("Current Value ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = LocalSpendWiseColors.current.negative)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (name.isBlank() || amt == null || amt < 0.0) {
                    error = "Enter a valid name and non-negative amount."
                    return@TextButton
                }
                onSave(
                    NetWorthItemEntity(
                        id = existing?.id ?: 0L,
                        name = name.trim(),
                        category = category,
                        isAsset = isAsset,
                        amount = amt,
                        notes = notes.trim()
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
