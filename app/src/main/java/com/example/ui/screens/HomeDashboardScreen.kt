package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import com.example.domain.*
import com.example.ui.SpendWiseUiState
import com.example.ui.components.*
import com.example.ui.theme.AppInset
import com.example.ui.theme.AppTrack
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.PeriodSelected
import com.example.ui.theme.SpendWiseDimens
import com.example.ui.theme.SpendWiseMetricStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    state: SpendWiseUiState,
    onToggleHideBalances: (Boolean) -> Unit,
    onOpenQuickAdd: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onOpenAllTransactions: () -> Unit,
    onOpenBudget: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onInspectTransaction: (TransactionEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = state.snapshot ?: return
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val semantic = LocalSpendWiseColors.current
    var showWeekly by remember { mutableStateOf(false) }

    val displayIncome = if (showWeekly) snapshot.weeklyIncome else snapshot.monthlyIncome
    val displayExpense = if (showWeekly) snapshot.weeklyExpense else snapshot.monthlyExpense
    val displayBreakdown = if (showWeekly) snapshot.weeklyCategoryBreakdown else snapshot.categoryBreakdown
    val displayTrend = if (showWeekly) snapshot.weeklyTrend else snapshot.monthlyTrend

    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val recentTx = remember(state.transactions) { state.transactions.take(6) }
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = SpendWiseDimens.ScreenMargin, end = SpendWiseDimens.ScreenMargin, top = SpendWiseDimens.Space16, bottom = SpendWiseDimens.BottomContentPadding + navBottomInset),
        verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space24)
    ) {
        // Minimal top header: balance visibility toggle and monthly/weekly period selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { onToggleHideBalances(!hide) },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .size(SpendWiseDimens.HeaderCircleSize)
                        .testTag("toggle_hide_balances")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (hide) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (hide) "Show balances" else "Hide balances",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = AppInset,
                    modifier = Modifier.height(SpendWiseDimens.CompactButtonHeight)
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PeriodPill(
                            label = "Monthly",
                            selected = !showWeekly,
                            onClick = { showWeekly = false }
                        )
                        PeriodPill(
                            label = "Weekly",
                            selected = showWeekly,
                            onClick = { showWeekly = true }
                        )
                    }
                }
            }
        }

        // Centered Hero Balance + Daily Allowance Pill + Dual Full-Pill Action Buttons
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Available Balance",
                    style = MaterialTheme.typography.labelLarge,
                    color = semantic.mutedText,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(SpendWiseDimens.Space8))
                AnimatedCurrencyText(
                    amount = snapshot.totalBalance,
                    currency = currency,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    hide = hide,
                    autoShrinkToFit = true
                )
                Spacer(Modifier.height(SpendWiseDimens.Space16))

                val daily = snapshot.dailyAllowance
                val allowanceText = remember(daily, currency, hide) {
                    if (daily != null) {
                        "${CurrencyFormatter.format(daily, currency, hide = hide)} / day allowance"
                    } else {
                        "Set monthly budget for daily allowance"
                    }
                }
                Surface(
                    onClick = onOpenBudget,
                    shape = CircleShape,
                    color = AppInset,
                    modifier = Modifier.heightIn(min = SpendWiseDimens.FilterHeight)
                ) {
                    StyledCurrencyText(
                        formatted = allowanceText,
                        currencySymbol = currency.symbol,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (daily != null) MaterialTheme.colorScheme.onSurface else semantic.mutedText,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                Spacer(Modifier.height(SpendWiseDimens.Space32))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onOpenQuickAdd,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(SpendWiseDimens.ButtonHeight)
                            .testTag("home_add_transaction")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Transaction",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )
                    }

                    Button(
                        onClick = onOpenAiAssistant,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        border = androidx.compose.foundation.BorderStroke(1.dp, semantic.hairlineDivider),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(SpendWiseDimens.ButtonHeight)
                            .testTag("home_ask_ai")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = semantic.positive,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Ask AI",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Monthly Budget card
        item {
            val tb = snapshot.totalBudgetStatus
            val budgetText = Color(0xFFF5F5F5)
            val budgetMuted = LocalSpendWiseColors.current.mutedText
            val budgetStatusColor = when (tb?.alertLevel) {
                BudgetAlertLevel.EXCEEDED -> semantic.negative
                BudgetAlertLevel.WARNING_1, BudgetAlertLevel.WARNING_2 -> semantic.warning
                else -> budgetText
            }
            val progressTarget = (tb?.utilizationRatio ?: 0f).coerceIn(0f, 1f)
            val animatedProgress by animateFloatAsState(
                targetValue = progressTarget,
                animationSpec = tween(durationMillis = 600, easing = LinearOutSlowInEasing),
                label = "featured_budget_progress"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(SpendWiseDimens.CardRadius))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF29332D),
                                Color(0xFF262626),
                                Color(0xFF1F1F1F)
                            )
                        )
                    )
                    .clickable(onClick = onOpenBudget)
                    .padding(SpendWiseDimens.Space20)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Monthly Budget",
                            style = MaterialTheme.typography.titleMedium,
                            color = budgetText
                        )
                        Surface(
                            shape = CircleShape,
                            color = AppInset
                        ) {
                            Text(
                                text = if (tb != null) "${(tb.utilizationRatio * 100).toInt()}% used" else "Set limit",
                                style = MaterialTheme.typography.labelMedium,
                                color = budgetMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    if (tb == null) {
                        Text(
                            text = "Tap to define a monthly spending limit and track your daily pace.",
                            style = MaterialTheme.typography.bodySmall,
                            color = budgetMuted
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            StyledCurrencyText(
                                formatted = "${CurrencyFormatter.format(tb.remaining, currency, hide = hide)} left",
                                currencySymbol = currency.symbol,
                                style = MaterialTheme.typography.headlineMedium,
                                color = budgetStatusColor
                            )
                            StyledCurrencyText(
                                formatted = "of ${CurrencyFormatter.format(tb.effectiveAllocated, currency, hide = hide)}",
                                currencySymbol = currency.symbol,
                                style = MaterialTheme.typography.bodySmall,
                                color = budgetMuted
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = budgetStatusColor,
                            trackColor = AppTrack
                        )
                    }
                }
            }
        }

        // Unified Metrics Card: Monthly Income, Monthly Expenses, Goal Savings
        item {
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricCell(
                        label = if (showWeekly) "Weekly Income" else "Monthly Income",
                        value = CurrencyFormatter.format(displayIncome, currency, hide = hide),
                        currencySymbol = currency.symbol,
                        valueColor = semantic.positive,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = if (showWeekly) "Weekly Expenses" else "Monthly Expenses",
                        value = CurrencyFormatter.format(displayExpense, currency, hide = hide),
                        currencySymbol = currency.symbol,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "Goal Savings",
                        value = CurrencyFormatter.format(snapshot.totalSavingsInGoals, currency, hide = hide),
                        currencySymbol = currency.symbol,
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Unified Financial Insights Card
        if (snapshot.insights.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)) {
                    SectionHeader(title = "Financial Insights")
                    CleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            snapshot.insights.forEach { insight ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(SpendWiseDimens.IconCircleSize)
                                            .clip(CircleShape)
                                            .background(
                                                if (insight.isPositive) semantic.positiveContainer else semantic.warningContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (insight.isPositive) Icons.Outlined.TrendingUp else Icons.Outlined.Info,
                                            contentDescription = null,
                                            tint = if (insight.isPositive) semantic.positive else semantic.warning,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            insight.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 2
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            insight.detail,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 13.sp,
                                                lineHeight = 17.55.sp
                                            ),
                                            color = semantic.mutedText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Financial Summary Chart (Weekly vs Monthly dynamically switched)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenAnalytics) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (showWeekly) "Weekly Income vs Expenses" else "Monthly Income vs Expenses",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Analytics →", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                }
                Spacer(Modifier.height(14.dp))
                if (displayTrend.all { it.income == 0.0 && it.expense == 0.0 }) {
                    Text(
                        text = "Record income and expenses to visualize cash flow.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                } else {
                    IncomeExpenseComparisonBars(
                        points = displayTrend,
                        currency = currency,
                        hideBalances = hide
                    )
                }
            }
        }

        // Spending Breakdown Donut
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (showWeekly) "Weekly Spending Breakdown" else "Monthly Spending Breakdown",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(14.dp))
                if (displayBreakdown.isEmpty()) {
                    Text(
                        text = "No expenses recorded in this period yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                } else {
                    MinimalDonutChart(
                        items = displayBreakdown,
                        categories = state.categories,
                        currency = currency,
                        centerLabel = "Total",
                        centerAmount = displayExpense,
                        hideBalances = hide
                    )
                }
            }
        }

        // Recent Transactions inside a unified #18181B container
        item {
            Column(verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)) {
                SectionHeader(
                    title = "Recent Transactions",
                    actionLabel = if (state.transactions.isNotEmpty()) "See all" else null,
                    onAction = onOpenAllTransactions
                )

                if (recentTx.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Outlined.ReceiptLong,
                        title = "No transactions yet",
                        subtitle = "Tap + Transaction above to log your first income, expense, or transfer.",
                        actionLabel = "Add Transaction",
                        onAction = onOpenQuickAdd
                    )
                } else {
                    CompactRowGroup {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            recentTx.forEach { tx ->
                                TransactionRowItem(
                                    tx = tx,
                                    category = tx.categoryId?.let { catMap[it] },
                                    categories = state.categories,
                                    accountName = accMap[tx.accountId]?.name ?: "Account",
                                    toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                                    currency = currency,
                                    hide = hide,
                                    onClick = { onInspectTransaction(tx) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) PeriodSelected else Color.Transparent,
        modifier = Modifier.fillMaxHeight()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 11.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else LocalSpendWiseColors.current.mutedText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    currencySymbol: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        BoxWithConstraints {
            val labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp)
            val labelWidth = rememberTextMeasurer().measure(
                text = label,
                style = labelStyle,
                maxLines = 1,
                softWrap = false
            ).size.width
            val availableWidth = with(LocalDensity.current) { maxWidth.roundToPx() }
            val displayLabel = if (labelWidth <= availableWidth) {
                label
            } else {
                when {
                    label.endsWith("Income") -> "Income"
                    label.endsWith("Expenses") -> "Expenses"
                    label == "Goal Savings" -> "Savings"
                    else -> label
                }
            }
            Text(
                text = displayLabel,
                style = labelStyle,
                color = LocalSpendWiseColors.current.mutedText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
        Spacer(Modifier.height(4.dp))
        StyledCurrencyText(
            formatted = value,
            currencySymbol = currencySymbol,
            style = SpendWiseMetricStyle,
            color = valueColor
        )
    }
}

@Composable
fun TransactionRowItem(
    tx: TransactionEntity,
    category: CategoryEntity?,
    categories: List<CategoryEntity> = emptyList(),
    accountName: String,
    toAccountName: String? = null,
    currency: CurrencyOption,
    hide: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }
    val amountColor = when (tx.type) {
        TransactionType.INCOME, TransactionType.GOAL_WITHDRAWAL -> semantic.positive
        TransactionType.EXPENSE, TransactionType.GOAL_CONTRIBUTION -> MaterialTheme.colorScheme.onSurface
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
    }
    val signedAmount = remember(tx.id, tx.amount, tx.type, currency, hide) {
        when (tx.type) {
            TransactionType.INCOME, TransactionType.GOAL_WITHDRAWAL -> "+${CurrencyFormatter.format(tx.amount, currency, hide = hide)}"
            TransactionType.EXPENSE -> "-${CurrencyFormatter.format(tx.amount, currency, hide = hide)}"
            TransactionType.TRANSFER, TransactionType.GOAL_CONTRIBUTION -> CurrencyFormatter.format(tx.amount, currency, hide = hide)
        }
    }
    val formattedDate = remember(tx.id, tx.timestamp) { dateFmt.format(Date(tx.timestamp)) }
    val subtitleAcc = remember(tx.type, accountName, toAccountName) {
        if (tx.type == TransactionType.TRANSFER && toAccountName != null) {
            "$accountName → $toAccountName"
        } else accountName
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .height(SpendWiseDimens.CompactListRowHeight)
            .padding(horizontal = SpendWiseDimens.Space16),
        verticalAlignment = Alignment.CenterVertically
    ) {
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
            sizeDp = 40
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "$subtitleAcc · $formattedDate",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                ),
                color = semantic.mutedText,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
        Spacer(Modifier.width(8.dp))
        StyledCurrencyText(
            formatted = signedAmount,
            currencySymbol = currency.symbol,
            modifier = Modifier.wrapContentWidth(Alignment.End),
            style = MaterialTheme.typography.titleSmall,
            color = amountColor,
            shrinkToFit = false
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    category: CategoryEntity?,
    categories: List<CategoryEntity> = emptyList(),
    accountName: String,
    toAccountName: String? = null,
    currency: CurrencyOption,
    hide: Boolean,
    onClick: () -> Unit
) {
    CleanCard(
        onClick = onClick,
        contentPadding = PaddingValues(0.dp)
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            TransactionRowItem(
                tx = tx,
                category = category,
                categories = categories,
                accountName = accountName,
                toAccountName = toAccountName,
                currency = currency,
                hide = hide,
                onClick = onClick
            )
        }
    }
}
