package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import com.example.data.local.*
import com.example.domain.AccountWithBalance
import com.example.domain.CurrencyFormatter
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CleanCard
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.components.accountIconForType
import com.example.ui.theme.LocalSpendWiseColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onSaveAccount: (AccountEntity) -> Unit,
    onToggleArchiveAccount: (AccountEntity) -> Unit,
    onDeleteAccount: (AccountEntity) -> Unit,
    onQuickTransfer: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit
) {
    val snapshot = state.snapshot ?: return
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val semantic = LocalSpendWiseColors.current

    var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var selectedAccountHistory by remember { mutableStateOf<AccountWithBalance?>(null) }

    BackHandler(enabled = selectedAccountHistory != null) {
        selectedAccountHistory = null
    }

    if (showCreate || editingAccount != null) {
        AccountEditorDialog(
            existing = editingAccount,
            currencyCode = currency.code,
            onDismiss = { showCreate = false; editingAccount = null },
            onSave = { acc ->
                onSaveAccount(acc)
                showCreate = false
                editingAccount = null
            }
        )
    }

    if (selectedAccountHistory != null) {
        val accBal = selectedAccountHistory!!
        val accTx = remember(state.transactions, accBal.account.id) {
            state.transactions.filter { it.accountId == accBal.account.id || it.toAccountId == accBal.account.id }
        }
        val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
        val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(accBal.account.name) },
                    navigationIcon = {
                        IconButton(onClick = { selectedAccountHistory = null }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        TextButton(onClick = { onToggleArchiveAccount(accBal.account); selectedAccountHistory = null }) {
                            Text(if (accBal.account.isArchived) "Restore" else "Archive")
                        }
                    }
                )
            }
        ) { pad ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(pad),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    CleanCard {
                        Text(accBal.account.type.label, style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            CurrencyFormatter.format(accBal.balance, currency, hide = hide),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            "Opening balance: ${CurrencyFormatter.format(accBal.account.openingBalance, currency, hide = hide)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.mutedText
                        )
                    }
                }
                if (accTx.isEmpty()) {
                    item {
                        Text(
                            "No transactions recorded for this account yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = semantic.mutedText
                        )
                    }
                } else {
                    items(accTx, key = { it.id }) { tx ->
                        TransactionRowCard(
                            tx = tx,
                            category = tx.categoryId?.let { catMap[it] },
                            categories = state.categories,
                            accountName = accMap[tx.accountId]?.name ?: "",
                            toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                            currency = currency,
                            hide = hide,
                            onClick = { onEditTransaction(tx) }
                        )
                    }
                }
            }
        }
        return
    }

    val activeAccounts = remember(snapshot.accountBalances) { snapshot.accountBalances.filter { !it.account.isArchived } }
    val archivedAccounts = remember(snapshot.accountBalances) { snapshot.accountBalances.filter { it.account.isArchived } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Accounts & Wallets") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (activeAccounts.size >= 2) {
                        TextButton(
                            onClick = onQuickTransfer,
                            modifier = Modifier.testTag("accounts_transfer_button")
                        ) {
                            Icon(Icons.Outlined.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Transfer")
                        }
                    }
                    TextButton(onClick = { showCreate = true }, modifier = Modifier.testTag("accounts_add_button")) {
                        Text("Add")
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                CleanCard {
                    Text("Consolidated Balance", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        CurrencyFormatter.format(snapshot.totalBalance, currency, hide = hide),
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        "Opening balances are never counted as income. Transfers between accounts never inflate income or expenses.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                }
            }
            items(activeAccounts, key = { it.account.id }) { item ->
                AccountRowCard(
                    item = item,
                    currency = currency,
                    hide = hide,
                    onClick = { selectedAccountHistory = item },
                    onEdit = { editingAccount = item.account },
                    onToggleArchive = { onToggleArchiveAccount(item.account) },
                    onDelete = { onDeleteAccount(item.account) }
                )
            }
            if (archivedAccounts.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Archived Accounts", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                }
                items(archivedAccounts, key = { it.account.id }) { item ->
                    AccountRowCard(
                        item = item,
                        currency = currency,
                        hide = hide,
                        onClick = { selectedAccountHistory = item },
                        onEdit = { editingAccount = item.account },
                        onToggleArchive = { onToggleArchiveAccount(item.account) },
                        onDelete = { onDeleteAccount(item.account) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountRowCard(
    item: AccountWithBalance,
    currency: com.example.data.preferences.CurrencyOption,
    hide: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    CleanCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = accountIconForType(item.account.type),
                contentDescription = null,
                tint = if (item.account.isArchived) semantic.mutedText else MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.account.name + if (item.account.isArchived) " (Archived)" else "",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "${item.account.type.label} · ${item.transactionCount} txns",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText
                )
            }
            Text(
                CurrencyFormatter.format(item.balance, currency, hide = hide),
                style = MaterialTheme.typography.titleSmall,
                color = if (item.balance < 0) semantic.negative else MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onEdit) {
                Icon(Icons.Outlined.Edit, contentDescription = "Edit account", tint = semantic.mutedText)
            }
            if (!item.account.isDefault && item.transactionCount == 0) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete account", tint = semantic.mutedText)
                }
            } else {
                IconButton(onClick = onToggleArchive) {
                    Icon(
                        imageVector = if (item.account.isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                        contentDescription = if (item.account.isArchived) "Restore account" else "Archive account",
                        tint = semantic.mutedText
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    existing: AccountEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (AccountEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: AccountType.BANK) }
    var openingText by remember {
        mutableStateOf(existing?.openingBalance?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "0")
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Account" else "Edit Account") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Account Name") },
                    placeholder = { Text("e.g., BRAC Bank, bKash, Nagad, Cash") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccountType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = { type = t },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = openingText,
                    onValueChange = { openingText = it.filter { c -> c.isDigit() || c == '.' }; error = null },
                    label = { Text("Opening Balance ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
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
                if (name.isBlank()) { error = "Account name required."; return@TextButton }
                val opening = openingText.toDoubleOrNull() ?: 0.0
                onSave(
                    AccountEntity(
                        id = existing?.id ?: 0L,
                        name = name.trim(),
                        type = type,
                        openingBalance = opening,
                        iconKey = type.name.lowercase(),
                        isDefault = existing?.isDefault ?: false,
                        isArchived = existing?.isArchived ?: false,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (CategoryEntity) -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    var selectedType by remember { mutableStateOf(CategoryType.EXPENSE) }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }

    val filtered = remember(state.categories, selectedType) {
        state.categories.filter { it.type == selectedType }
    }

    if (showCreate || editing != null) {
        CategoryEditorDialog(
            existing = editing,
            defaultType = selectedType,
            categories = state.categories,
            onDismiss = { showCreate = false; editing = null },
            onSave = { cat ->
                onSaveCategory(cat)
                showCreate = false
                editing = null
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Categories") },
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
        Column(modifier = Modifier.fillMaxSize().padding(pad).padding(horizontal = 16.dp)) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                CategoryType.entries.forEachIndexed { idx, t ->
                    SegmentedButton(
                        selected = selectedType == t,
                        onClick = { selectedType = t },
                        shape = SegmentedButtonDefaults.itemShape(idx, CategoryType.entries.size)
                    ) { Text(t.label) }
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { cat ->
                    CleanCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            CategoryIconBadge(
                                iconKey = cat.iconKey,
                                colorIndex = cat.colorIndex,
                                category = cat,
                                categories = state.categories
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(cat.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { editing = cat }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit category", tint = semantic.mutedText)
                            }
                            IconButton(onClick = { onDeleteCategory(cat) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete category", tint = semantic.mutedText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    existing: CategoryEntity?,
    defaultType: CategoryType,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var type by remember { mutableStateOf(existing?.type ?: defaultType) }
    var iconKey by remember { mutableStateOf(existing?.iconKey ?: "category") }
    var colorIndex by remember { mutableStateOf(existing?.colorIndex ?: 0) }

    val icons = listOf("restaurant", "shopping_basket", "directions_car", "home", "bolt", "shopping_bag", "school", "local_hospital", "movie", "wifi", "payments", "laptop", "category")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Category" else "Edit Category") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                Text("Icon", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    icons.forEachIndexed { idx, key ->
                        FilterChip(
                            selected = iconKey == key,
                            onClick = { iconKey = key; colorIndex = idx },
                            label = {
                                CategoryIconBadge(
                                    iconKey = key,
                                    colorIndex = idx,
                                    category = CategoryEntity(
                                        id = existing?.id ?: 0L,
                                        name = name,
                                        type = type,
                                        iconKey = key,
                                        colorIndex = idx,
                                        isDefault = existing?.isDefault ?: false
                                    ),
                                    categories = categories,
                                    sizeDp = 24,
                                    iconSizeDp = 18
                                )
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        CategoryEntity(
                            id = existing?.id ?: 0L,
                            name = name.trim(),
                            type = type,
                            iconKey = iconKey,
                            colorIndex = colorIndex,
                            isDefault = existing?.isDefault ?: false
                        )
                    )
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
