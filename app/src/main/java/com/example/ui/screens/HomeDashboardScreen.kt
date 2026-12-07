package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import com.example.domain.*
import com.example.ui.SpendWiseUiState
import com.example.ui.components.*
import com.example.ui.theme.LocalSpendWiseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    state: SpendWiseUiState,
    onToggleHideBalances: (Boolean) -> Unit,
    onOpenQuickAdd: () -> Unit,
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

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 156.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Monthly/Weekly Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "SpendWise",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (showWeekly) "This Week Overview" else "Cycle ${snapshot.yearMonth}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { onToggleHideBalances(!hide) },
                        modifier = Modifier.testTag("toggle_hide_balances")
                    ) {
                        Icon(
                            imageVector = if (hide) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = if (hide) "Show balances" else "Hide balances",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, semantic.border)
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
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
        }

        // Primary Balance & Overview Hero Card
        item {
            CleanCard(
                modifier = Modifier.fillMaxWidth().animateContentSize(),
                contentPadding = PaddingValues(18.dp)
            ) {
                Text(
                    text = "Available Balance",
                    style = MaterialTheme.typography.labelMedium,
                    color = semantic.mutedText
                )
                Spacer(Modifier.height(4.dp))
                AnimatedCurrencyText(
                    amount = snapshot.totalBalance,
                    currency = currency,
                    style = MaterialTheme.typography.displaySmall,
                    hide = hide
                )
                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = semantic.border)
                Spacer(Modifier.height(14.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCell(
                        label = if (showWeekly) "Weekly Income" else "Monthly Income",
                        value = CurrencyFormatter.format(displayIncome, currency, hide = hide),
                        valueColor = semantic.positive,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = if (showWeekly) "Weekly Expenses" else "Monthly Expenses",
                        value = CurrencyFormatter.format(displayExpense, currency, hide = hide),
                        valueColor = semantic.negative,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCell(
                        label = "Goal Savings",
                        value = CurrencyFormatter.format(snapshot.totalSavingsInGoals, currency, hide = hide),
                        valueColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "Remaining Budget",
                        value = snapshot.totalBudgetStatus?.let {
                            CurrencyFormatter.format(it.remaining, currency, hide = hide)
                        } ?: "Not set",
                        valueColor = if ((snapshot.totalBudgetStatus?.remaining ?: 0.0) < 0) semantic.negative else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Dedicated Daily Spending Allowance Card
        item {
            val daily = snapshot.dailyAllowance
            val withinPace = daily != null && snapshot.averageDailySpend <= daily
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenBudget,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Daily Spending Allowance", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        if (daily != null) {
                            Text(
                                text = "${snapshot.remainingDaysInCycle} day(s) left in cycle · Avg spend ${CurrencyFormatter.format(snapshot.averageDailySpend, currency, hide = hide)}/day",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.mutedText
                            )
                        } else {
                            Text(
                                text = "Set a monthly budget to see how much you can safely spend each day.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.mutedText
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    if (daily != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = CurrencyFormatter.format(daily, currency, hide = hide),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (withinPace) semantic.positive else semantic.warning
                            )
                            Text("per day", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                    } else {
                        TextButton(onClick = onOpenBudget) {
                            Text("Set Budget")
                        }
                    }
                }
            }
        }

        // Budget Utilization Card
        item {
            val tb = snapshot.totalBudgetStatus
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenBudget
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Monthly Budget Utilization", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (tb != null) "${(tb.utilizationRatio * 100).toInt()}% used" else "Set budget",
                        style = MaterialTheme.typography.labelMedium,
                        color = when (tb?.alertLevel) {
                            BudgetAlertLevel.EXCEEDED, BudgetAlertLevel.WARNING_2 -> semantic.negative
                            BudgetAlertLevel.WARNING_1 -> semantic.warning
                            else -> semantic.mutedText
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (tb == null) {
                    Text(
                        text = "Define a monthly spending limit to track category budgets and alert thresholds.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                } else {
                    val progressColor = when (tb.alertLevel) {
                        BudgetAlertLevel.EXCEEDED, BudgetAlertLevel.WARNING_2 -> semantic.negative
                        BudgetAlertLevel.WARNING_1 -> semantic.warning
                        BudgetAlertLevel.NORMAL -> semantic.positive
                    }
                    AnimatedProgressBar(
                        progress = tb.utilizationRatio,
                        color = progressColor,
                        heightDp = 8
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${CurrencyFormatter.format(tb.spent, currency, hide = hide)} spent of ${CurrencyFormatter.format(tb.effectiveAllocated, currency, hide = hide)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.mutedText
                        )
                        Text(
                            text = "${CurrencyFormatter.format(tb.remaining, currency, hide = hide)} left",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (tb.remaining < 0) semantic.negative else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Actionable Financial Insights
        if (snapshot.insights.isNotEmpty()) {
            item {
                SectionHeader(title = "Financial Insights")
            }
            item {
                CompactRowGroup {
                    snapshot.insights.forEachIndexed { idx, insight ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (insight.isPositive) Icons.Outlined.TrendingUp else Icons.Outlined.Info,
                                contentDescription = null,
                                tint = if (insight.isPositive) semantic.positive else semantic.warning,
                                modifier = Modifier.size(20.dp).padding(top = 2.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(insight.title, style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(2.dp))
                                Text(insight.detail, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                            }
                        }
                        if (idx < snapshot.insights.lastIndex) {
                            HorizontalDivider(color = semantic.border)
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
                Spacer(Modifier.height(12.dp))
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
                Spacer(Modifier.height(12.dp))
                if (displayBreakdown.isEmpty()) {
                    Text(
                        text = "No expenses recorded in this period yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                } else {
                    MinimalDonutChart(
                        items = displayBreakdown,
                        currency = currency,
                        centerLabel = "Total",
                        centerAmount = displayExpense,
                        hideBalances = hide
                    )
                }
            }
        }

        // Recent Transactions
        item {
            SectionHeader(
                title = "Recent Transactions",
                actionLabel = if (state.transactions.isNotEmpty()) "See all" else null,
                onAction = onOpenAllTransactions
            )
        }

        if (recentTx.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "No transactions yet",
                    subtitle = "Tap + to log your first income, expense, or transfer.",
                    actionLabel = "Add Transaction",
                    onAction = onOpenQuickAdd
                )
            }
        } else {
            items(recentTx, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    category = tx.categoryId?.let { catMap[it] },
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

@Composable
private fun PeriodPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else LocalSpendWiseColors.current.mutedText,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LocalSpendWiseColors.current.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    category: CategoryEntity?,
    accountName: String,
    toAccountName: String? = null,
    currency: CurrencyOption,
    hide: Boolean,
    onClick: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val dateFmt = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.ENGLISH) }
    val amountColor = when (tx.type) {
        TransactionType.INCOME, TransactionType.GOAL_WITHDRAWAL -> semantic.positive
        TransactionType.EXPENSE, TransactionType.GOAL_CONTRIBUTION -> semantic.negative
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
    }
    val signedAmount = when (tx.type) {
        TransactionType.INCOME, TransactionType.GOAL_WITHDRAWAL -> "+${CurrencyFormatter.format(tx.amount, currency, hide = hide)}"
        TransactionType.EXPENSE -> "-${CurrencyFormatter.format(tx.amount, currency, hide = hide)}"
        TransactionType.TRANSFER, TransactionType.GOAL_CONTRIBUTION -> CurrencyFormatter.format(tx.amount, currency, hide = hide)
    }
    val subtitleAcc = if (tx.type == TransactionType.TRANSFER && toAccountName != null) {
        "$accountName → $toAccountName"
    } else accountName

    CleanCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIconBadge(
                iconKey = when (tx.type) {
                    TransactionType.TRANSFER -> "transfer"
                    TransactionType.GOAL_CONTRIBUTION, TransactionType.GOAL_WITHDRAWAL -> "target"
                    else -> category?.iconKey ?: "category"
                },
                colorIndex = category?.colorIndex ?: 0
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$subtitleAcc · ${dateFmt.format(Date(tx.timestamp))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = signedAmount,
                style = MaterialTheme.typography.titleSmall,
                color = amountColor
            )
        }
    }
}
