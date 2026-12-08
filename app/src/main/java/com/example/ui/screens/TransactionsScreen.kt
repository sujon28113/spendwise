package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import com.example.domain.AnalyticsPeriod
import com.example.domain.CurrencyFormatter
import com.example.domain.FinanceCalculator
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CategoryIconBadge
import com.example.ui.components.CleanCard
import com.example.ui.components.CompactRowGroup
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ObsidianFilterPill
import com.example.ui.components.StyledCurrencyText
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.SpendWiseDimens
import com.example.ui.theme.SpendWiseMetricStyle
import com.example.ui.theme.WalletBkashColor
import com.example.ui.theme.WalletCashColor
import com.example.ui.theme.WalletNagadColor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TransactionSort(val label: String) {
    DATE_DESC("Newest"),
    DATE_ASC("Oldest"),
    AMOUNT_DESC("Highest"),
    AMOUNT_ASC("Lowest")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    state: SpendWiseUiState,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (TransactionEntity) -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances

    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var accountFilterId by remember { mutableStateOf<Long?>(null) }
    var categoryFilterId by remember { mutableStateOf<Long?>(null) }
    var datePeriodFilter by remember { mutableStateOf<AnalyticsPeriod?>(null) }
    var customStartMillis by remember { mutableStateOf<Long?>(null) }
    var customEndMillis by remember { mutableStateOf<Long?>(null) }
    var showCustomDateDialog by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(TransactionSort.DATE_DESC) }
    var inspectingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<TransactionEntity?>(null) }

    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val goalMap = remember(state.goals) { state.goals.associateBy { it.id } }

    if (showCustomDateDialog) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = customStartMillis,
            initialSelectedEndDateMillis = customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showCustomDateDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = rangeState.selectedStartDateMillis
                    val e = rangeState.selectedEndDateMillis
                    if (s != null) {
                        customStartMillis = s
                        customEndMillis = (e ?: s) + 86_399_999L
                        datePeriodFilter = AnalyticsPeriod.CUSTOM
                    }
                    showCustomDateDialog = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDateDialog = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(420.dp))
        }
    }

    if (inspectingTx != null) {
        val tx = inspectingTx!!
        TransactionDetailSheet(
            tx = tx,
            category = tx.categoryId?.let { catMap[it] },
            categories = state.categories,
            accountName = accMap[tx.accountId]?.name ?: "Account",
            toAccountName = tx.toAccountId?.let { accMap[it]?.name },
            goalName = tx.goalId?.let { goalMap[it]?.name },
            currency = currency,
            hide = hide,
            onDismiss = { inspectingTx = null },
            onEdit = {
                inspectingTx = null
                onEditTransaction(tx)
            },
            onDelete = {
                inspectingTx = null
                pendingDelete = tx
            }
        )
    }

    val filtered = remember(
        state.transactions, searchQuery, typeFilter, accountFilterId, categoryFilterId,
        datePeriodFilter, customStartMillis, customEndMillis, sortOption, state.preferences.firstDayOfMonth
    ) {
        val range = datePeriodFilter?.let {
            FinanceCalculator.rangeForPeriod(
                period = it,
                firstDayOfMonth = state.preferences.firstDayOfMonth,
                customStart = customStartMillis,
                customEnd = customEndMillis
            )
        }
        val q = searchQuery.trim().lowercase()
        val list = state.transactions.filter { tx ->
            val matchQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.notes.lowercase().contains(q) ||
                tx.tags.lowercase().contains(q) ||
                (catMap[tx.categoryId]?.name?.lowercase()?.contains(q) == true) ||
                (accMap[tx.accountId]?.name?.lowercase()?.contains(q) == true)
            val matchType = typeFilter == null || tx.type == typeFilter
            val matchAccount = accountFilterId == null || tx.accountId == accountFilterId || tx.toAccountId == accountFilterId
            val matchCategory = categoryFilterId == null || tx.categoryId == categoryFilterId
            val matchDate = range == null || tx.timestamp in range.startMillis..range.endMillis
            matchQuery && matchType && matchAccount && matchCategory && matchDate
        }
        when (sortOption) {
            TransactionSort.DATE_DESC -> list.sortedByDescending { it.timestamp }
            TransactionSort.DATE_ASC -> list.sortedBy { it.timestamp }
            TransactionSort.AMOUNT_DESC -> list.sortedByDescending { it.amount }
            TransactionSort.AMOUNT_ASC -> list.sortedBy { it.amount }
        }
    }

    val filteredIncome = remember(filtered) {
        filtered.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val filteredExpense = remember(filtered) {
        filtered.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }

    val dateHeaderFmt = remember { SimpleDateFormat("EEE, dd MMM yyyy", Locale.ENGLISH) }
    val grouped = remember(filtered) {
        filtered.groupBy { tx -> dayBucketLabel(tx.timestamp, dateHeaderFmt) }
    }

    if (pendingDelete != null) {
        val delTx = pendingDelete!!
        val extra = if (delTx.goalId != null) " Linked goal balance will also be adjusted." else ""
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Transaction?") },
            text = { Text("Remove '${delTx.title}' (${CurrencyFormatter.format(delTx.amount, currency)})? Account balances will be recalculated.$extra") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteTransaction(delTx)
                    pendingDelete = null
                }) {
                    Text("Delete", color = semantic.negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    val hasFilters = searchQuery.isNotEmpty() || typeFilter != null || accountFilterId != null ||
        categoryFilterId != null || datePeriodFilter != null

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = SpendWiseDimens.ScreenMargin, end = SpendWiseDimens.ScreenMargin, top = SpendWiseDimens.Space16, bottom = SpendWiseDimens.BottomContentPadding + navBottomInset),
        verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Transactions", style = MaterialTheme.typography.headlineSmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hasFilters) {
                        TextButton(onClick = {
                            searchQuery = ""
                            typeFilter = null
                            accountFilterId = null
                            categoryFilterId = null
                            datePeriodFilter = null
                        }) {
                            Text("Reset", color = semantic.mutedText)
                        }
                    }
                    Button(
                        onClick = onQuickAdd,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(SpendWiseDimens.CompactButtonHeight)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Borderless Full-Pill Search
        item {
            TextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        "Search transactions",
                        color = semantic.mutedText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = semantic.mutedText)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = semantic.mutedText)
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SpendWiseDimens.SearchHeight)
                    .testTag("transactions_search_input")
            )
        }

        // Filters Row 1: Type + Period (including Custom)
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ObsidianFilterPill(
                        label = "All Types",
                        selected = typeFilter == null,
                        onClick = { typeFilter = null }
                    )
                    listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER).forEach { t ->
                        ObsidianFilterPill(
                            label = t.label,
                            selected = typeFilter == t,
                            onClick = { typeFilter = if (typeFilter == t) null else t }
                        )
                    }
                    listOf(
                        AnalyticsPeriod.THIS_WEEK,
                        AnalyticsPeriod.THIS_MONTH,
                        AnalyticsPeriod.LAST_MONTH,
                        AnalyticsPeriod.THIS_YEAR
                    ).forEach { p ->
                        ObsidianFilterPill(
                            label = p.label,
                            selected = datePeriodFilter == p,
                            onClick = { datePeriodFilter = if (datePeriodFilter == p) null else p }
                        )
                    }
                    ObsidianFilterPill(
                        label = "Custom",
                        selected = datePeriodFilter == AnalyticsPeriod.CUSTOM,
                        leadingIcon = Icons.Outlined.DateRange,
                        onClick = { showCustomDateDialog = true }
                    )
                }
                FilterRowFade(Modifier.align(Alignment.CenterEnd))
            }
        }

        // Filters Row 2: Sort + Accounts (Cash, bKash, Nagad, etc.) + Categories
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ObsidianFilterPill(
                        label = "Sort: ${sortOption.label}",
                        selected = false,
                        leadingIcon = Icons.Outlined.Sort,
                        onClick = {
                            val nextIdx = (sortOption.ordinal + 1) % TransactionSort.entries.size
                            sortOption = TransactionSort.entries[nextIdx]
                        }
                    )
                    state.accounts.forEach { acc ->
                        val dotColor = when (acc.name.trim().lowercase()) {
                            "cash" -> WalletCashColor
                            "bkash" -> WalletBkashColor
                            "nagad" -> WalletNagadColor
                            else -> null
                        }
                        ObsidianFilterPill(
                            label = acc.name,
                            selected = accountFilterId == acc.id,
                            dotColor = dotColor,
                            onClick = { accountFilterId = if (accountFilterId == acc.id) null else acc.id }
                        )
                    }
                    state.categories.forEach { cat ->
                        ObsidianFilterPill(
                            label = cat.name,
                            selected = categoryFilterId == cat.id,
                            onClick = { categoryFilterId = if (categoryFilterId == cat.id) null else cat.id }
                        )
                    }
                }
                FilterRowFade(Modifier.align(Alignment.CenterEnd))
            }
        }

        // Filtered Summary Card
        item {
            CleanCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Income", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        Spacer(Modifier.height(2.dp))
                        StyledCurrencyText(
                            formatted = CurrencyFormatter.format(filteredIncome, currency, hide = hide),
                            currencySymbol = currency.symbol,
                            style = SpendWiseMetricStyle,
                            color = semantic.positive
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Expenses", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        Spacer(Modifier.height(2.dp))
                        StyledCurrencyText(
                            formatted = CurrencyFormatter.format(filteredExpense, currency, hide = hide),
                            currencySymbol = currency.symbol,
                            style = SpendWiseMetricStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Net Cash Flow", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        Spacer(Modifier.height(2.dp))
                        val net = filteredIncome - filteredExpense
                        StyledCurrencyText(
                            formatted = CurrencyFormatter.format(net, currency, showSign = true, hide = hide),
                            currencySymbol = currency.symbol,
                            style = SpendWiseMetricStyle,
                            color = if (net > 0) semantic.positive else if (net < 0) semantic.negative else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.ReceiptLong,
                    title = if (state.transactions.isEmpty()) "No transactions recorded" else "No matching transactions",
                    subtitle = if (state.transactions.isEmpty()) {
                        "Your financial ledger is clean. Tap + Add to record an entry."
                    } else {
                        "Try clearing one of your active search or filter pills."
                    },
                    actionLabel = if (state.transactions.isEmpty()) "Add Transaction" else "Reset Filters",
                    onAction = {
                        if (state.transactions.isEmpty()) onQuickAdd()
                        else {
                            searchQuery = ""
                            typeFilter = null
                            accountFilterId = null
                            categoryFilterId = null
                            datePeriodFilter = null
                        }
                    }
                )
            }
        } else {
            grouped.forEach { (dayLabel, dayItems) ->
                item(key = "day_group_$dayLabel") {
                    Column(
                        modifier = Modifier.padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.mutedText,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                        CompactRowGroup {
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                dayItems.forEach { tx ->
                                    TransactionRowItem(
                                        tx = tx,
                                        category = tx.categoryId?.let { catMap[it] },
                                        categories = state.categories,
                                        accountName = accMap[tx.accountId]?.name ?: "Account",
                                        toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                                        currency = currency,
                                        hide = hide,
                                        onClick = { inspectingTx = tx }
                                    )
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
private fun FilterRowFade(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .width(24.dp)
            .height(40.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, MaterialTheme.colorScheme.background)
                )
            )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailSheet(
    tx: TransactionEntity,
    category: CategoryEntity?,
    categories: List<CategoryEntity> = emptyList(),
    accountName: String,
    toAccountName: String?,
    goalName: String?,
    currency: CurrencyOption,
    hide: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val fullDateFmt = remember { SimpleDateFormat("EEEE, dd MMM yyyy · hh:mm a", Locale.ENGLISH) }
    val amountColor = when (tx.type) {
        TransactionType.INCOME, TransactionType.GOAL_WITHDRAWAL -> semantic.positive
        TransactionType.EXPENSE, TransactionType.GOAL_CONTRIBUTION -> MaterialTheme.colorScheme.onSurface
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
    }
    val signedText = when (tx.type) {
        TransactionType.INCOME, TransactionType.GOAL_WITHDRAWAL -> "+${CurrencyFormatter.format(tx.amount, currency, hide = hide)}"
        TransactionType.EXPENSE -> "-${CurrencyFormatter.format(tx.amount, currency, hide = hide)}"
        TransactionType.TRANSFER, TransactionType.GOAL_CONTRIBUTION -> CurrencyFormatter.format(tx.amount, currency, hide = hide)
    }
    val isGoalLinked = tx.type == TransactionType.GOAL_CONTRIBUTION || tx.type == TransactionType.GOAL_WITHDRAWAL

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CategoryIconBadge(
                    iconKey = when (tx.type) {
                        TransactionType.TRANSFER -> "transfer"
                        TransactionType.GOAL_CONTRIBUTION, TransactionType.GOAL_WITHDRAWAL -> "target"
                        else -> category?.iconKey ?: "category"
                    },
                    colorIndex = category?.colorIndex ?: 0,
                    category = category,
                    categories = categories,
                    isUncategorized = category == null,
                    sizeDp = 44
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(tx.title, style = MaterialTheme.typography.titleLarge)
                    Text(tx.type.label, style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                }
            }

            Text(
                text = signedText,
                style = MaterialTheme.typography.displaySmall,
                color = amountColor
            )

            CleanCard(contentPadding = PaddingValues(14.dp)) {
                DetailLine("Date & Time", fullDateFmt.format(Date(tx.timestamp)))
                if (tx.type == TransactionType.TRANSFER && toAccountName != null) {
                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailLine("Transfer Route", "$accountName → $toAccountName")
                } else {
                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailLine("Account", accountName)
                }
                if (category != null) {
                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailLine("Category", category.name)
                }
                if (goalName != null) {
                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailLine("Savings Goal", goalName)
                }
                if (tx.notes.isNotBlank()) {
                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailLine("Notes", tx.notes)
                }
                if (tx.tags.isNotBlank()) {
                    HorizontalDivider(color = semantic.border, modifier = Modifier.padding(vertical = 8.dp))
                    DetailLine("Tags", tx.tags)
                }
            }

            if (isGoalLinked) {
                Text(
                    text = "Goal movements automatically update your goal reserve and account balance. Deleting this entry will reverse both.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isGoalLinked) {
                    Button(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("tx_detail_edit"),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
                Button(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("tx_detail_delete"),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = semantic.negative
                    )
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = semantic.negative, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete", color = semantic.negative)
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = LocalSpendWiseColors.current.mutedText)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun dayBucketLabel(timestamp: Long, fmt: SimpleDateFormat): String {
    val nowCal = Calendar.getInstance()
    val txCal = Calendar.getInstance().apply { timeInMillis = timestamp }
    val sameYear = nowCal.get(Calendar.YEAR) == txCal.get(Calendar.YEAR)
    val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - txCal.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Today"
        sameYear && dayDiff == 1 -> "Yesterday"
        else -> fmt.format(Date(timestamp))
    }
}
