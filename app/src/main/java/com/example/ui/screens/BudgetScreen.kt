package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BudgetEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryType
import com.example.domain.BudgetAlertLevel
import com.example.domain.BudgetStatus
import com.example.domain.CurrencyFormatter
import com.example.ui.SpendWiseUiState
import com.example.ui.components.*
import com.example.ui.theme.AppText
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.SpendWiseDimens
import kotlin.math.abs

@Composable
fun BudgetScreen(
    state: SpendWiseUiState,
    onSaveBudget: (categoryId: Long?, amount: Double, carryForward: Boolean, t1: Int, t2: Int) -> Unit,
    onDeleteBudget: (BudgetEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = state.snapshot ?: return
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val semantic = LocalSpendWiseColors.current
    val expenseCategories = remember(state.categories) {
        state.categories.filter { it.type == CategoryType.EXPENSE }
    }

    var showBudgetDialog by remember { mutableStateOf(false) }
    var editingCategoryId by remember { mutableStateOf<Long?>(null) }
    var isEditingExistingCategory by remember { mutableStateOf(false) }
    var editingInitialAmount by remember { mutableStateOf("") }
    var editingCarryForward by remember { mutableStateOf(false) }
    var editingT1 by remember { mutableStateOf(state.preferences.budgetAlertThreshold1.toString()) }
    var editingT2 by remember { mutableStateOf(state.preferences.budgetAlertThreshold2.toString()) }
    var isTotalMode by remember { mutableStateOf(true) }

    var editingBudgetStatus by remember { mutableStateOf<BudgetStatus?>(null) }

    fun openEditor(status: BudgetStatus?, totalMode: Boolean) {
        isTotalMode = totalMode
        editingBudgetStatus = status
        isEditingExistingCategory = !totalMode && status != null
        editingCategoryId = if (totalMode) null else (status?.budget?.categoryId ?: expenseCategories.firstOrNull()?.id)
        editingInitialAmount = status?.budget?.allocatedAmount?.let {
            if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
        } ?: ""
        editingCarryForward = status?.budget?.carryForwardEnabled ?: false
        editingT1 = (status?.budget?.alertThreshold1 ?: state.preferences.budgetAlertThreshold1).toString()
        editingT2 = (status?.budget?.alertThreshold2 ?: state.preferences.budgetAlertThreshold2).toString()
        showBudgetDialog = true
    }

    if (showBudgetDialog) {
        BudgetEditorDialog(
            isTotalMode = isTotalMode,
            lockCategory = isEditingExistingCategory,
            categories = expenseCategories,
            initialCategoryId = editingCategoryId,
            initialAmount = editingInitialAmount,
            initialCarryForward = editingCarryForward,
            initialT1 = editingT1,
            initialT2 = editingT2,
            currencyCode = currency.code,
            onDismiss = { showBudgetDialog = false },
            onDelete = if (isEditingExistingCategory && editingBudgetStatus != null) {
                {
                    onDeleteBudget(editingBudgetStatus!!.budget)
                    showBudgetDialog = false
                }
            } else null,
            onSave = { catId, amount, carry, t1, t2 ->
                onSaveBudget(if (isTotalMode) null else catId, amount, carry, t1, t2)
                showBudgetDialog = false
            }
        )
    }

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
                Text("Monthly Budget", style = MaterialTheme.typography.headlineSmall)
                Button(
                    onClick = { openEditor(null, totalMode = false) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space12),
                    modifier = Modifier
                        .height(SpendWiseDimens.CompactButtonHeight)
                        .testTag("add_category_budget_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Category", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Overall Monthly Total Budget Card
        item {
            val tb = snapshot.totalBudgetStatus
            CleanCard(contentPadding = PaddingValues(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total Monthly Limit", style = MaterialTheme.typography.titleMedium)
                    Surface(
                        onClick = { openEditor(tb, totalMode = true) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(1.dp, semantic.hairlineDivider)
                    ) {
                        Text(
                            text = if (tb == null) "Set Limit" else "Edit",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
                if (tb == null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Set an overall monthly budget to unlock your daily spending allowance, remaining budget, and threshold alerts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                } else {
                    val pct = (tb.utilizationRatio * 100).toInt()
                    val statusColor = when (tb.alertLevel) {
                        BudgetAlertLevel.EXCEEDED -> semantic.negative
                        BudgetAlertLevel.WARNING_2 -> semantic.warning
                        BudgetAlertLevel.WARNING_1 -> semantic.warning
                        BudgetAlertLevel.NORMAL -> AppText
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        StyledCurrencyText(
                            formatted = CurrencyFormatter.format(tb.spent, currency, hide = hide),
                            currencySymbol = currency.symbol,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StyledCurrencyText(
                            formatted = "of ${CurrencyFormatter.format(tb.effectiveAllocated, currency, hide = hide)} ($pct%)",
                            currencySymbol = currency.symbol,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AnimatedProgressBar(
                        progress = tb.utilizationRatio,
                        color = statusColor,
                        heightDp = 8
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Remaining", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            StyledCurrencyText(
                                formatted = if (tb.remaining >= 0) {
                                    CurrencyFormatter.format(tb.remaining, currency, hide = hide)
                                } else {
                                    "-${CurrencyFormatter.format(abs(tb.remaining), currency, hide = hide)}"
                                },
                                currencySymbol = currency.symbol,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (tb.remaining < 0) semantic.negative else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Daily Allowance", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            StyledCurrencyText(
                                formatted = CurrencyFormatter.format(snapshot.dailyAllowance ?: 0.0, currency, hide = hide) + "/day",
                                currencySymbol = currency.symbol,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Days Left", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(
                                text = "${snapshot.remainingDaysInCycle}d",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                    if (tb.alertLevel != BudgetAlertLevel.NORMAL) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (tb.alertLevel == BudgetAlertLevel.EXCEEDED) semantic.negativeContainer else semantic.warningContainer
                        ) {
                            Text(
                                text = when (tb.alertLevel) {
                                    BudgetAlertLevel.EXCEEDED -> "Alert: Monthly budget exceeded (100%+)."
                                    BudgetAlertLevel.WARNING_2 -> "Alert: Approaching limit (${tb.budget.alertThreshold2}% threshold reached)."
                                    BudgetAlertLevel.WARNING_1 -> "Notice: ${tb.budget.alertThreshold1}% of monthly budget used."
                                    else -> ""
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (tb.alertLevel == BudgetAlertLevel.EXCEEDED) semantic.negative else semantic.warning,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(title = "Category Budgets")
        }

        if (snapshot.categoryBudgets.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.PieChart,
                    title = "No category budgets yet",
                    subtitle = "Create category limits for Food, Groceries, Transport, or Utilities.",
                    actionLabel = "Add Category Budget",
                    onAction = { openEditor(null, totalMode = false) }
                )
            }
        } else {
            items(snapshot.categoryBudgets, key = { it.budget.id }) { item ->
                val color = when (item.alertLevel) {
                    BudgetAlertLevel.EXCEEDED -> semantic.negative
                    BudgetAlertLevel.WARNING_2 -> semantic.warning
                    BudgetAlertLevel.WARNING_1 -> semantic.warning
                    BudgetAlertLevel.NORMAL -> AppText
                }
                CleanCard(
                    onClick = { openEditor(item, totalMode = false) },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryIconBadge(
                            iconKey = item.iconKey,
                            colorIndex = item.budget.categoryId?.let { categoryId ->
                                state.categories.firstOrNull { it.id == categoryId }?.colorIndex
                            } ?: 0,
                            category = item.budget.categoryId?.let { categoryId ->
                                state.categories.firstOrNull { it.id == categoryId }
                            },
                            categories = state.categories,
                            sizeDp = 40
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(item.categoryName, style = MaterialTheme.typography.titleMedium)
                                if (item.budget.carryForwardEnabled) {
                                    Text("· Carry-forward", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                                }
                            }
                            StyledCurrencyText(
                                formatted = "${CurrencyFormatter.format(item.spent, currency, hide = hide)} / ${CurrencyFormatter.format(item.effectiveAllocated, currency, hide = hide)}",
                                currencySymbol = currency.symbol,
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.mutedText
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${(item.utilizationRatio * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall,
                                color = color
                            )
                            StyledCurrencyText(
                                formatted = if (item.remaining >= 0) {
                                    "${CurrencyFormatter.format(item.remaining, currency, hide = hide)} left"
                                } else {
                                    "Over ${CurrencyFormatter.format(abs(item.remaining), currency, hide = hide)}"
                                },
                                currencySymbol = currency.symbol,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.remaining < 0) semantic.negative else semantic.mutedText
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    AnimatedProgressBar(
                        progress = item.utilizationRatio,
                        color = color,
                        heightDp = SpendWiseDimens.ProgressHeight.value.toInt()
                    )
                }
            }
        }

        // Historical Budget Performance
        if (snapshot.budgetHistory.isNotEmpty()) {
            item {
                Spacer(Modifier.height(SpendWiseDimens.Space4))
                SectionHeader(title = "Historical Budget Performance")
            }
            item {
                CompactRowGroup {
                    snapshot.budgetHistory.take(6).forEachIndexed { idx, h ->
                        val ratioColor = when {
                            h.remaining < 0 || h.utilizationRatio >= 1f -> semantic.negative
                            h.utilizationRatio >= 0.75f -> semantic.warning
                            else -> AppText
                        }
                        Column(
                            modifier = Modifier.padding(SpendWiseDimens.Space16),
                            verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space8)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Cycle ${h.yearMonth}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${(h.utilizationRatio * 100).toInt()}% used",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ratioColor
                                )
                            }
                            AnimatedProgressBar(
                                progress = h.utilizationRatio,
                                color = ratioColor,
                                heightDp = SpendWiseDimens.ProgressHeight.value.toInt()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "Spent ${CurrencyFormatter.format(h.spent, currency, hide = hide)} / ${CurrencyFormatter.format(h.allocated, currency, hide = hide)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.mutedText
                                )
                                Text(
                                    text = if (h.remaining >= 0) "${CurrencyFormatter.format(h.remaining, currency, hide = hide)} saved" else "Over ${CurrencyFormatter.format(abs(h.remaining), currency, hide = hide)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ratioColor
                                )
                            }
                        }
                        if (idx < snapshot.budgetHistory.take(6).lastIndex) {
                            Spacer(Modifier.height(SpendWiseDimens.Space8))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetEditorDialog(
    isTotalMode: Boolean,
    lockCategory: Boolean,
    categories: List<CategoryEntity>,
    initialCategoryId: Long?,
    initialAmount: String,
    initialCarryForward: Boolean,
    initialT1: String,
    initialT2: String,
    currencyCode: String,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onSave: (Long?, Double, Boolean, Int, Int) -> Unit
) {
    var selectedCatId by remember { mutableStateOf(initialCategoryId) }
    var amountText by remember { mutableStateOf(initialAmount) }
    var carryForward by remember { mutableStateOf(initialCarryForward) }
    var t1Text by remember { mutableStateOf(initialT1) }
    var t2Text by remember { mutableStateOf(initialT2) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isTotalMode) "Monthly Total Budget" else "Category Budget") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isTotalMode) {
                    val selectedName = categories.firstOrNull { it.id == selectedCatId }?.name ?: "Select Category"
                    Box {
                        OutlinedButton(
                            onClick = { if (!lockCategory) dropdownExpanded = true },
                            enabled = !lockCategory,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(selectedName, modifier = Modifier.weight(1f))
                            if (!lockCategory) {
                                Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
                            }
                        }
                        DropdownMenu(expanded = dropdownExpanded, onDismissRequest = { dropdownExpanded = false }) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.name) },
                                    onClick = { selectedCatId = cat.id; dropdownExpanded = false }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Budget Limit ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = t1Text,
                        onValueChange = { t1Text = it.filter(Char::isDigit) },
                        label = { Text("Alert 1 %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = t2Text,
                        onValueChange = { t2Text = it.filter(Char::isDigit) },
                        label = { Text("Alert 2 %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Carry forward unused amount", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = carryForward, onCheckedChange = { carryForward = it })
                }
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = LocalSpendWiseColors.current.negative)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (amt == null || amt <= 0.0) {
                    error = "Enter a valid budget amount."
                    return@TextButton
                }
                val t1 = (t1Text.toIntOrNull() ?: 70).coerceIn(10, 95)
                val t2 = (t2Text.toIntOrNull() ?: 90).coerceIn(t1 + 5, 100)
                onSave(selectedCatId, amt, carryForward, t1, t2)
            }) { Text("Save") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Delete", color = LocalSpendWiseColors.current.negative)
                    }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
