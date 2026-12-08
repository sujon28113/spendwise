package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.local.TransactionType
import com.example.domain.AnalyticsPeriod
import com.example.domain.CurrencyFormatter
import com.example.domain.FinanceCalculator
import com.example.ui.SpendWiseUiState
import com.example.ui.components.*
import com.example.ui.components.categoryChartColors
import com.example.ui.theme.LocalSpendWiseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val snapshot = state.snapshot ?: return

    var selectedPeriod by remember { mutableStateOf(AnalyticsPeriod.THIS_MONTH) }
    var customStart by remember { mutableStateOf<Long?>(null) }
    var customEnd by remember { mutableStateOf<Long?>(null) }
    var showDateRangePicker by remember { mutableStateOf(false) }

    if (showDateRangePicker) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = pickerState.selectedStartDateMillis
                    val e = pickerState.selectedEndDateMillis
                    if (s != null) {
                        customStart = s
                        customEnd = (e ?: s) + 86_399_999L
                        selectedPeriod = AnalyticsPeriod.CUSTOM
                    }
                    showDateRangePicker = false
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(440.dp))
        }
    }

    val range = remember(selectedPeriod, customStart, customEnd, state.preferences.firstDayOfMonth) {
        FinanceCalculator.rangeForPeriod(
            period = selectedPeriod,
            firstDayOfMonth = state.preferences.firstDayOfMonth,
            customStart = customStart,
            customEnd = customEnd
        )
    }

    val periodTx = remember(state.transactions, range) {
        state.transactions.filter { it.timestamp in range.startMillis..range.endMillis }
    }
    val periodIncome = remember(periodTx) { periodTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount } }
    val periodExpense = remember(periodTx) { periodTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount } }
    val netFlow = periodIncome - periodExpense
    val savingsRate = if (periodIncome > 0) (netFlow / periodIncome) * 100.0 else 0.0
    val daysInRange = max(1, (((range.endMillis - range.startMillis) / 86_400_000L).toInt() + 1))
    val avgDaily = periodExpense / daysInRange.toDouble()

    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val breakdown = remember(periodTx, catMap) { FinanceCalculator.buildCategoryBreakdown(periodTx, catMap) }
    val accountSpending = remember(periodTx, accMap) {
        periodTx.filter { it.type == TransactionType.EXPENSE }
            .groupBy { accMap[it.accountId]?.name ?: "Account" }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Analytics & Trends") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsPeriod.entries.filter { it != AnalyticsPeriod.CUSTOM }.forEach { period ->
                        ObsidianFilterPill(
                            label = period.label,
                            selected = selectedPeriod == period,
                            onClick = { selectedPeriod = period }
                        )
                    }
                    ObsidianFilterPill(
                        label = "Custom",
                        selected = selectedPeriod == AnalyticsPeriod.CUSTOM,
                        leadingIcon = Icons.Outlined.DateRange,
                        onClick = { showDateRangePicker = true }
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${dateFmt.format(Date(range.startMillis))} – ${dateFmt.format(Date(range.endMillis))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.mutedText
                )
            }

            // Key KPI Grid
            item {
                CleanCard(contentPadding = PaddingValues(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(periodIncome, currency, hide = hide), style = MaterialTheme.typography.titleMedium, color = semantic.positive)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expenses", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(periodExpense, currency, hide = hide), style = MaterialTheme.typography.titleMedium, color = semantic.negative)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Net Cash Flow", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(netFlow, currency, showSign = true, hide = hide), style = MaterialTheme.typography.titleMedium)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Savings Rate / Daily Avg", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(
                                "${String.format(Locale.ENGLISH, "%.1f", savingsRate)}% · ${CurrencyFormatter.format(avgDaily, currency, hide = hide)}/d",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                    }
                }
            }

            // Previous-Month Comparison Card
            item {
                CleanCard {
                    Text("Previous-Month Comparison", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("This Cycle", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(snapshot.monthlyExpense, currency, hide = hide), style = MaterialTheme.typography.titleSmall)
                        }
                        Column {
                            Text("Last Cycle", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(snapshot.previousMonthExpense, currency, hide = hide), style = MaterialTheme.typography.titleSmall)
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text("Change", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            val chg = snapshot.expenseChangePercent
                            Text(
                                text = chg?.let { "${if (it >= 0) "+" else "-"}${String.format(Locale.ENGLISH, "%.1f", abs(it))}%" } ?: "N/A",
                                style = MaterialTheme.typography.titleSmall,
                                color = when {
                                    chg == null -> semantic.mutedText
                                    chg > 0 -> semantic.negative
                                    else -> semantic.positive
                                }
                            )
                        }
                    }
                }
            }

            // Monthly Income vs Expense Comparison (Interactive)
            item {
                CleanCard {
                    Text("6-Month Income vs Expenses", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Tap any month bar to inspect figures", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    Spacer(Modifier.height(10.dp))
                    IncomeExpenseComparisonBars(
                        points = snapshot.monthlyTrend,
                        currency = currency,
                        hideBalances = hide
                    )
                }
            }

            // Spending Trend Line (Interactive)
            item {
                CleanCard {
                    Text("Monthly Spending Trend", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    SpendingTrendLineChart(
                        points = snapshot.monthlyTrend,
                        currency = currency,
                        hideBalances = hide
                    )
                }
            }

            // Yearly Overview Card
            item {
                val yr = snapshot.yearlySummary
                CleanCard {
                    Text("Yearly Overview (${yr.year})", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Yearly Income", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(yr.income, currency, hide = hide), style = MaterialTheme.typography.titleSmall, color = semantic.positive)
                        }
                        Column {
                            Text("Yearly Expense", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(yr.expense, currency, hide = hide), style = MaterialTheme.typography.titleSmall, color = semantic.negative)
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text("Net (${yr.savingsRatePercent.toInt()}%)", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            Text(CurrencyFormatter.format(yr.netSavings, currency, showSign = true, hide = hide), style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }

            // Category Distribution & Highest Spending Categories
            item {
                CleanCard {
                    Text("Highest Spending Categories", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    if (breakdown.isEmpty()) {
                        Text("No expenses recorded in this period.", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    } else {
                        MinimalDonutChart(
                            items = breakdown,
                            categories = state.categories,
                            currency = currency,
                            centerLabel = "Spent",
                            centerAmount = periodExpense,
                            hideBalances = hide
                        )
                        Spacer(Modifier.height(16.dp))
                        val categoryColors = categoryChartColors(breakdown)
                        breakdown.forEachIndexed { index, item ->
                            val color = categoryColors[index]
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.categoryName, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${CurrencyFormatter.format(item.amount, currency, hide = hide)} (${(item.percentage * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.mutedText
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                AnimatedProgressBar(
                                    progress = item.percentage,
                                    color = color,
                                    heightDp = 5
                                )
                            }
                        }
                    }
                }
            }

            // Account-wise Balances & Spending
            item {
                CleanCard {
                    Text("Account-Wise Balances & Spending", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    snapshot.accountBalances.filter { !it.account.isArchived || it.balance != 0.0 }.forEach { ab ->
                        val spentOnAcc = accountSpending.firstOrNull { it.first == ab.account.name }?.second ?: 0.0
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(ab.account.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Spent in period: ${CurrencyFormatter.format(spentOnAcc, currency, hide = hide)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.mutedText
                                )
                            }
                            Text(
                                CurrencyFormatter.format(ab.balance, currency, hide = hide),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (ab.balance < 0) semantic.negative else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}
