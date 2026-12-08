package com.example.domain

import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max

enum class AnalyticsPeriod(val label: String) {
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    LAST_3_MONTHS("Last 3 Months"),
    LAST_6_MONTHS("Last 6 Months"),
    THIS_YEAR("This Year"),
    CUSTOM("Custom")
}

data class DateRange(val startMillis: Long, val endMillis: Long)

data class AccountWithBalance(
    val account: AccountEntity,
    val balance: Double,
    val transactionCount: Int
)

data class CategoryBreakdownItem(
    val categoryId: Long?,
    val categoryName: String,
    val iconKey: String,
    val colorIndex: Int,
    val amount: Double,
    val percentage: Float
)

data class MonthlyPoint(
    val yearMonth: String,
    val label: String,
    val income: Double,
    val expense: Double
)

data class BudgetStatus(
    val budget: BudgetEntity,
    val categoryName: String,
    val iconKey: String,
    val effectiveAllocated: Double,
    val spent: Double,
    val remaining: Double,
    val utilizationRatio: Float,
    val alertLevel: BudgetAlertLevel
)

enum class BudgetAlertLevel { NORMAL, WARNING_1, WARNING_2, EXCEEDED }

data class MonthlyBudgetHistoryItem(
    val yearMonth: String,
    val allocated: Double,
    val spent: Double,
    val remaining: Double,
    val utilizationRatio: Float
)

data class GoalContributionPlan(
    val remainingAmount: Double,
    val monthsRemaining: Int,
    val requiredMonthlyContribution: Double
)

data class NetWorthSummary(
    val linkedAccountBalances: Double,
    val goalReserves: Double,
    val manualAssets: Double,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double
)

data class YearlySummary(
    val year: Int,
    val income: Double,
    val expense: Double,
    val netSavings: Double,
    val savingsRatePercent: Double,
    val monthlyPoints: List<MonthlyPoint>
)

data class FinancialInsight(
    val title: String,
    val detail: String,
    val isPositive: Boolean
)

data class FinancialSnapshot(
    val yearMonth: String,
    val totalBalance: Double,
    val totalSavingsInGoals: Double,
    val monthlyIncome: Double,
    val monthlyExpense: Double,
    val weeklyIncome: Double,
    val weeklyExpense: Double,
    val netMonthlySavings: Double,
    val savingsRatePercent: Double,
    val averageDailySpend: Double,
    val dailyAllowance: Double?,
    val remainingDaysInCycle: Int,
    val previousMonthExpense: Double,
    val expenseChangePercent: Double?,
    val totalBudgetStatus: BudgetStatus?,
    val categoryBudgets: List<BudgetStatus>,
    val budgetHistory: List<MonthlyBudgetHistoryItem>,
    val categoryBreakdown: List<CategoryBreakdownItem>,
    val weeklyCategoryBreakdown: List<CategoryBreakdownItem>,
    val monthlyTrend: List<MonthlyPoint>,
    val weeklyTrend: List<MonthlyPoint>,
    val yearlySummary: YearlySummary,
    val netWorthSummary: NetWorthSummary,
    val accountBalances: List<AccountWithBalance>,
    val accountSpending: List<Pair<String, Double>>,
    val insights: List<FinancialInsight>
)

data class PurchaseEvaluation(
    val purchaseAmount: Double,
    val postPurchaseBalance: Double,
    val monthlySurplusBefore: Double,
    val monthlySurplusAfter: Double,
    val remainingBudgetBefore: Double?,
    val remainingBudgetAfter: Double?,
    val exceedsMonthlyBudget: Boolean,
    val fitsBudget: Boolean,
    val fitsComfortably: Boolean,
    val estimatedMonthsToSave: Double?,
    val monthsUntilTargetDate: Double?,
    val goalImpactSummary: String,
    val recommendation: String,
    val reasons: List<String>
)

object CurrencyFormatter {
    private val enLocale = Locale.ENGLISH

    fun format(amount: Double, currency: CurrencyOption, showSign: Boolean = false, hide: Boolean = false): String {
        if (hide) return "${currency.symbol}••••"
        val absAmount = abs(amount)
        val hasDecimals = (absAmount * 100).toLong() % 100L != 0L
        val pattern = if (hasDecimals) "#,##0.00" else "#,##0"
        val symbols = DecimalFormatSymbols(enLocale)
        val formatted = DecimalFormat(pattern, symbols).format(absAmount)
        val prefix = when {
            amount < 0 -> "-"
            showSign && amount > 0 -> "+"
            else -> ""
        }
        return "$prefix${currency.symbol}$formatted"
    }

    fun formatCompact(amount: Double, currency: CurrencyOption): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 10_000_000 -> "$sign${currency.symbol}${String.format(enLocale, "%.1fCr", absVal / 10_000_000)}"
            absVal >= 100_000 -> "$sign${currency.symbol}${String.format(enLocale, "%.1fL", absVal / 100_000)}"
            absVal >= 1_000 -> "$sign${currency.symbol}${String.format(enLocale, "%.1fk", absVal / 1_000)}"
            else -> format(amount, currency)
        }
    }
}

object FinanceCalculator {

    fun currentCycleRange(firstDayOfMonth: Int, nowMillis: Long = System.currentTimeMillis()): Pair<String, DateRange> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val start = (cal.clone() as Calendar).apply {
            if (day < firstDayOfMonth) add(Calendar.MONTH, -1)
            set(Calendar.DAY_OF_MONTH, firstDayOfMonth.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        val ym = "%04d-%02d".format(start.get(Calendar.YEAR), start.get(Calendar.MONTH) + 1)
        return ym to DateRange(start.timeInMillis, end.timeInMillis)
    }

    fun previousCycleRange(firstDayOfMonth: Int, nowMillis: Long = System.currentTimeMillis()): Pair<String, DateRange> {
        val (_, current) = currentCycleRange(firstDayOfMonth, nowMillis)
        val prevEnd = current.startMillis - 1L
        return currentCycleRange(firstDayOfMonth, prevEnd)
    }

    fun cycleRangeForYearMonth(yearMonth: String, firstDayOfMonth: Int): DateRange? {
        val parts = yearMonth.split("-")
        if (parts.size != 2) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull()?.minus(1) ?: return null
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, y)
            set(Calendar.MONTH, m)
            set(Calendar.DAY_OF_MONTH, firstDayOfMonth.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return DateRange(start.timeInMillis, end.timeInMillis)
    }

    fun rangeForPeriod(
        period: AnalyticsPeriod,
        firstDayOfMonth: Int,
        customStart: Long? = null,
        customEnd: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): DateRange {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (period) {
            AnalyticsPeriod.THIS_WEEK -> {
                val start = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val end = (start.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 7)
                    add(Calendar.MILLISECOND, -1)
                }
                DateRange(start.timeInMillis, end.timeInMillis)
            }
            AnalyticsPeriod.THIS_MONTH -> currentCycleRange(firstDayOfMonth, nowMillis).second
            AnalyticsPeriod.LAST_MONTH -> previousCycleRange(firstDayOfMonth, nowMillis).second
            AnalyticsPeriod.LAST_3_MONTHS -> {
                val cur = currentCycleRange(firstDayOfMonth, nowMillis).second
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = cur.startMillis
                    add(Calendar.MONTH, -2)
                }
                DateRange(startCal.timeInMillis, cur.endMillis)
            }
            AnalyticsPeriod.LAST_6_MONTHS -> {
                val cur = currentCycleRange(firstDayOfMonth, nowMillis).second
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = cur.startMillis
                    add(Calendar.MONTH, -5)
                }
                DateRange(startCal.timeInMillis, cur.endMillis)
            }
            AnalyticsPeriod.THIS_YEAR -> {
                val start = (cal.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val end = (start.clone() as Calendar).apply {
                    add(Calendar.YEAR, 1)
                    add(Calendar.MILLISECOND, -1)
                }
                DateRange(start.timeInMillis, end.timeInMillis)
            }
            AnalyticsPeriod.CUSTOM -> {
                val s = customStart ?: (nowMillis - 30L * 86_400_000L)
                val e = customEnd ?: nowMillis
                DateRange(minOf(s, e), maxOf(s, e))
            }
        }
    }

    fun calculateAccountBalances(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        debts: List<DebtEntity> = emptyList(),
        debtPayments: List<DebtPaymentEntity> = emptyList()
    ): List<AccountWithBalance> {
        val debtById = debts.associateBy { it.id }
        return accounts.map { acc ->
            var bal = acc.openingBalance
            var count = 0
            for (tx in transactions) {
                if (tx.accountId == acc.id) {
                    count++
                    when (tx.type) {
                        TransactionType.INCOME -> bal += tx.amount
                        TransactionType.EXPENSE -> bal -= tx.amount
                        TransactionType.TRANSFER -> bal -= tx.amount
                        TransactionType.GOAL_CONTRIBUTION -> bal -= tx.amount
                        TransactionType.GOAL_WITHDRAWAL -> bal += tx.amount
                    }
                } else if (tx.type == TransactionType.TRANSFER && tx.toAccountId == acc.id) {
                    count++
                    bal += tx.amount
                }
            }
            debts.filter { it.affectsBalance && it.accountId == acc.id }.forEach { debt ->
                bal += if (debt.direction == DebtDirection.LENT) -debt.amount else debt.amount
            }
            debtPayments.filter { it.accountId == acc.id }.forEach { payment ->
                val debt = debtById[payment.debtId] ?: return@forEach
                if (!debt.affectsBalance) return@forEach
                bal += if (debt.direction == DebtDirection.LENT) payment.amount else -payment.amount
            }
            AccountWithBalance(acc, bal, count)
        }
    }

    fun calculateGoalContributionPlan(
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): GoalContributionPlan? {
        val remaining = (targetAmount - savedAmount).coerceAtLeast(0.0)
        if (targetDateMillis == null) return null
        val diffMillis = (targetDateMillis - nowMillis).coerceAtLeast(0L)
        val months = max(1, ceil(diffMillis / (30.4375 * 86_400_000.0)).toInt())
        val monthly = remaining / months.toDouble()
        return GoalContributionPlan(
            remainingAmount = remaining,
            monthsRemaining = months,
            requiredMonthlyContribution = monthly
        )
    }

    fun calculateNetWorth(
        totalAccountBalance: Double,
        totalGoalReserves: Double,
        netWorthItems: List<NetWorthItemEntity>
    ): NetWorthSummary {
        val manualAssets = netWorthItems.filter { it.isAsset }.sumOf { it.amount }
        val totalLiabilities = netWorthItems.filter { !it.isAsset }.sumOf { it.amount }
        val totalAssets = totalAccountBalance + totalGoalReserves + manualAssets
        return NetWorthSummary(
            linkedAccountBalances = totalAccountBalance,
            goalReserves = totalGoalReserves,
            manualAssets = manualAssets,
            totalAssets = totalAssets,
            totalLiabilities = totalLiabilities,
            netWorth = totalAssets - totalLiabilities
        )
    }

    fun buildSnapshot(
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        transactions: List<TransactionEntity>,
        budgets: List<BudgetEntity>,
        goals: List<SavingsGoalEntity>,
        netWorthItems: List<NetWorthItemEntity> = emptyList(),
        firstDayOfMonth: Int,
        alertT1: Int,
        alertT2: Int,
        currency: CurrencyOption,
        debts: List<DebtEntity> = emptyList(),
        debtPayments: List<DebtPaymentEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): FinancialSnapshot {
        val (ym, monthRange) = currentCycleRange(firstDayOfMonth, nowMillis)
        val (prevYm, prevRange) = previousCycleRange(firstDayOfMonth, nowMillis)
        val weekRange = rangeForPeriod(AnalyticsPeriod.THIS_WEEK, firstDayOfMonth, nowMillis = nowMillis)

        val accountBalances = calculateAccountBalances(accounts, transactions, debts, debtPayments)
        val totalBalance = accountBalances.sumOf { it.balance }
        val totalGoalsSaved = goals.sumOf { it.savedAmount }

        val monthTx = transactions.filter { it.timestamp in monthRange.startMillis..monthRange.endMillis }
        val prevMonthTx = transactions.filter { it.timestamp in prevRange.startMillis..prevRange.endMillis }
        val weekTx = transactions.filter { it.timestamp in weekRange.startMillis..weekRange.endMillis }

        val monthlyIncome = monthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val monthlyExpense = monthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val weeklyIncome = weekTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val weeklyExpense = weekTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val prevMonthExpense = prevMonthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

        val netSavings = monthlyIncome - monthlyExpense
        val savingsRate = if (monthlyIncome > 0) (netSavings / monthlyIncome) * 100.0 else 0.0

        val elapsedDays = max(1, (((nowMillis - monthRange.startMillis) / 86_400_000L).toInt() + 1))
        val remainingDays = max(1, (((monthRange.endMillis - nowMillis) / 86_400_000L).toInt() + 1))
        val avgDaily = monthlyExpense / elapsedDays.toDouble()

        val expenseChange = if (prevMonthExpense > 0) {
            ((monthlyExpense - prevMonthExpense) / prevMonthExpense) * 100.0
        } else null

        val catMap = categories.associateBy { it.id }
        val monthBreakdown = buildCategoryBreakdown(monthTx, catMap)
        val weekBreakdown = buildCategoryBreakdown(weekTx, catMap)

        val monthBudgets = budgets.filter { it.yearMonth == ym }
        val prevBudgets = budgets.filter { it.yearMonth == prevYm }

        fun buildBudgetStatus(b: BudgetEntity): BudgetStatus {
            val prevSame = prevBudgets.firstOrNull { it.categoryId == b.categoryId }
            val carryForward = if (b.carryForwardEnabled && prevSame != null) {
                val prevSpent = if (b.categoryId == null) {
                    prevMonthExpense
                } else {
                    prevMonthTx.filter { it.type == TransactionType.EXPENSE && it.categoryId == b.categoryId }
                        .sumOf { it.amount }
                }
                (prevSame.allocatedAmount - prevSpent).coerceAtLeast(0.0)
            } else b.carryForwardAmount

            val effectiveAllocated = b.allocatedAmount + carryForward
            val spent = if (b.categoryId == null) {
                monthlyExpense
            } else {
                monthTx.filter { it.type == TransactionType.EXPENSE && it.categoryId == b.categoryId }
                    .sumOf { it.amount }
            }
            val remaining = effectiveAllocated - spent
            val ratio = if (effectiveAllocated > 0) (spent / effectiveAllocated).toFloat() else 0f
            val pct = ratio * 100f
            val t1 = b.alertThreshold1.takeIf { it > 0 } ?: alertT1
            val t2 = b.alertThreshold2.takeIf { it > 0 } ?: alertT2
            val alertLevel = when {
                pct >= 100f -> BudgetAlertLevel.EXCEEDED
                pct >= t2 -> BudgetAlertLevel.WARNING_2
                pct >= t1 -> BudgetAlertLevel.WARNING_1
                else -> BudgetAlertLevel.NORMAL
            }
            val cat = b.categoryId?.let { catMap[it] }
            return BudgetStatus(
                budget = b,
                categoryName = cat?.name ?: "Monthly Total Budget",
                iconKey = cat?.iconKey ?: "pie_chart",
                effectiveAllocated = effectiveAllocated,
                spent = spent,
                remaining = remaining,
                utilizationRatio = ratio,
                alertLevel = alertLevel
            )
        }

        val totalBudgetStatus = monthBudgets.firstOrNull { it.categoryId == null }?.let(::buildBudgetStatus)
        val categoryBudgets = monthBudgets.filter { it.categoryId != null }.map(::buildBudgetStatus)
        val dailyAllowance = totalBudgetStatus?.let {
            (it.remaining / remainingDays.toDouble()).coerceAtLeast(0.0)
        }

        val budgetHistory = buildBudgetHistory(budgets, transactions, firstDayOfMonth)
        val monthlyTrend = buildMonthlyTrend(transactions, firstDayOfMonth, 6, nowMillis)
        val weeklyTrend = buildWeeklyTrend(transactions, weekRange.startMillis)
        val yearlySummary = buildYearlySummary(transactions, Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.YEAR))
        val netWorthSummary = calculateNetWorth(totalBalance, totalGoalsSaved, netWorthItems)

        val accMap = accounts.associateBy { it.id }
        val accountSpending = monthTx
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { accMap[it.accountId]?.name ?: "Account" }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .toList()
            .sortedByDescending { it.second }

        val insights = generateRealInsights(
            monthlyIncome = monthlyIncome,
            monthlyExpense = monthlyExpense,
            prevMonthExpense = prevMonthExpense,
            netSavings = netSavings,
            avgDaily = avgDaily,
            dailyAllowance = dailyAllowance,
            totalBudgetStatus = totalBudgetStatus,
            categoryBudgets = categoryBudgets,
            monthBreakdown = monthBreakdown,
            currency = currency
        )

        return FinancialSnapshot(
            yearMonth = ym,
            totalBalance = totalBalance,
            totalSavingsInGoals = totalGoalsSaved,
            monthlyIncome = monthlyIncome,
            monthlyExpense = monthlyExpense,
            weeklyIncome = weeklyIncome,
            weeklyExpense = weeklyExpense,
            netMonthlySavings = netSavings,
            savingsRatePercent = savingsRate,
            averageDailySpend = avgDaily,
            dailyAllowance = dailyAllowance,
            remainingDaysInCycle = remainingDays,
            previousMonthExpense = prevMonthExpense,
            expenseChangePercent = expenseChange,
            totalBudgetStatus = totalBudgetStatus,
            categoryBudgets = categoryBudgets,
            budgetHistory = budgetHistory,
            categoryBreakdown = monthBreakdown,
            weeklyCategoryBreakdown = weekBreakdown,
            monthlyTrend = monthlyTrend,
            weeklyTrend = weeklyTrend,
            yearlySummary = yearlySummary,
            netWorthSummary = netWorthSummary,
            accountBalances = accountBalances,
            accountSpending = accountSpending,
            insights = insights
        )
    }

    fun buildBudgetHistory(
        budgets: List<BudgetEntity>,
        transactions: List<TransactionEntity>,
        firstDayOfMonth: Int
    ): List<MonthlyBudgetHistoryItem> {
        val totalBudgets = budgets.filter { it.categoryId == null }.sortedByDescending { it.yearMonth }
        return totalBudgets.mapNotNull { b ->
            val range = cycleRangeForYearMonth(b.yearMonth, firstDayOfMonth) ?: return@mapNotNull null
            val spent = transactions.filter {
                it.type == TransactionType.EXPENSE && it.timestamp in range.startMillis..range.endMillis
            }.sumOf { it.amount }
            val allocated = b.allocatedAmount + b.carryForwardAmount
            val ratio = if (allocated > 0) (spent / allocated).toFloat() else 0f
            MonthlyBudgetHistoryItem(
                yearMonth = b.yearMonth,
                allocated = allocated,
                spent = spent,
                remaining = allocated - spent,
                utilizationRatio = ratio
            )
        }
    }

    fun buildCategoryBreakdown(
        txs: List<TransactionEntity>,
        catMap: Map<Long, CategoryEntity>
    ): List<CategoryBreakdownItem> {
        val expenses = txs.filter { it.type == TransactionType.EXPENSE }
        val total = expenses.sumOf { it.amount }
        if (total <= 0.0) return emptyList()
        return expenses.groupBy { it.categoryId }
            .map { (catId, list) ->
                val sum = list.sumOf { it.amount }
                val cat = catId?.let { catMap[it] }
                CategoryBreakdownItem(
                    categoryId = catId,
                    categoryName = cat?.name ?: "Uncategorized",
                    iconKey = cat?.iconKey ?: "category",
                    colorIndex = cat?.colorIndex ?: 0,
                    amount = sum,
                    percentage = (sum / total).toFloat()
                )
            }
            .sortedByDescending { it.amount }
    }

    fun buildMonthlyTrend(
        transactions: List<TransactionEntity>,
        firstDayOfMonth: Int,
        monthCount: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MonthlyPoint> {
        val labelFormat = SimpleDateFormat("MMM", Locale.ENGLISH)
        val points = mutableListOf<MonthlyPoint>()
        val baseCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        for (i in (monthCount - 1) downTo 0) {
            val probe = (baseCal.clone() as Calendar).apply { add(Calendar.MONTH, -i) }
            val (ym, range) = currentCycleRange(firstDayOfMonth, probe.timeInMillis)
            val slice = transactions.filter { it.timestamp in range.startMillis..range.endMillis }
            val inc = slice.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val exp = slice.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            points.add(
                MonthlyPoint(
                    yearMonth = ym,
                    label = labelFormat.format(Date(range.startMillis)),
                    income = inc,
                    expense = exp
                )
            )
        }
        return points
    }

    fun buildWeeklyTrend(
        transactions: List<TransactionEntity>,
        weekStartMillis: Long
    ): List<MonthlyPoint> {
        val dayFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        return (0 until 7).map { offset ->
            val start = weekStartMillis + offset * 86_400_000L
            val end = start + 86_399_999L
            val slice = transactions.filter { it.timestamp in start..end }
            MonthlyPoint(
                yearMonth = keyFmt.format(Date(start)),
                label = dayFmt.format(Date(start)),
                income = slice.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                expense = slice.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }
    }

    fun buildYearlySummary(
        transactions: List<TransactionEntity>,
        year: Int
    ): YearlySummary {
        val monthFmt = SimpleDateFormat("MMM", Locale.ENGLISH)
        val cal = Calendar.getInstance()
        val points = (0 until 12).map { m ->
            cal.set(year, m, 1, 0, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            cal.add(Calendar.MILLISECOND, -1)
            val end = cal.timeInMillis
            val slice = transactions.filter { it.timestamp in start..end }
            val inc = slice.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val exp = slice.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
            MonthlyPoint(
                yearMonth = "%04d-%02d".format(year, m + 1),
                label = monthFmt.format(Date(start)),
                income = inc,
                expense = exp
            )
        }
        val totalInc = points.sumOf { it.income }
        val totalExp = points.sumOf { it.expense }
        val net = totalInc - totalExp
        val rate = if (totalInc > 0) (net / totalInc) * 100.0 else 0.0
        return YearlySummary(
            year = year,
            income = totalInc,
            expense = totalExp,
            netSavings = net,
            savingsRatePercent = rate,
            monthlyPoints = points
        )
    }

    private fun generateRealInsights(
        monthlyIncome: Double,
        monthlyExpense: Double,
        prevMonthExpense: Double,
        netSavings: Double,
        avgDaily: Double,
        dailyAllowance: Double?,
        totalBudgetStatus: BudgetStatus?,
        categoryBudgets: List<BudgetStatus>,
        monthBreakdown: List<CategoryBreakdownItem>,
        currency: CurrencyOption
    ): List<FinancialInsight> {
        val list = mutableListOf<FinancialInsight>()

        if (monthlyIncome == 0.0 && monthlyExpense == 0.0) {
            return list
        }

        if (prevMonthExpense > 0 && monthlyExpense > 0) {
            val pct = ((monthlyExpense - prevMonthExpense) / prevMonthExpense) * 100.0
            val rounded = abs(pct).toInt()
            if (pct > 5) {
                list += FinancialInsight(
                    title = "Spending is up $rounded% vs last month",
                    detail = "You have spent ${CurrencyFormatter.format(monthlyExpense, currency)} compared to ${CurrencyFormatter.format(prevMonthExpense, currency)} last cycle.",
                    isPositive = false
                )
            } else if (pct < -5) {
                list += FinancialInsight(
                    title = "Spending is down $rounded% vs last month",
                    detail = "Great restraint — expenses are lower than last cycle's ${CurrencyFormatter.format(prevMonthExpense, currency)}.",
                    isPositive = true
                )
            }
        }

        val urgentCategory = categoryBudgets
            .filter { it.utilizationRatio >= 0.7f }
            .maxByOrNull { it.utilizationRatio }
        if (urgentCategory != null) {
            val pct = (urgentCategory.utilizationRatio * 100).toInt()
            list += FinancialInsight(
                title = "${urgentCategory.categoryName} is at $pct% of budget",
                detail = if (urgentCategory.remaining >= 0) {
                    "${CurrencyFormatter.format(urgentCategory.remaining, currency)} remaining in this category."
                } else {
                    "Exceeded limit by ${CurrencyFormatter.format(abs(urgentCategory.remaining), currency)}."
                },
                isPositive = false
            )
        }

        if (netSavings > 0) {
            list += FinancialInsight(
                title = "Net savings this month: ${CurrencyFormatter.format(netSavings, currency)}",
                detail = if (monthlyIncome > 0) {
                    "You are saving ${((netSavings / monthlyIncome) * 100).toInt()}% of this month's income."
                } else "Positive cash flow recorded.",
                isPositive = true
            )
        }

        if (dailyAllowance != null && totalBudgetStatus != null) {
            val within = avgDaily <= dailyAllowance
            list += FinancialInsight(
                title = if (within) "Daily spend is within budget" else "Daily spend exceeds target pace",
                detail = "Average ${CurrencyFormatter.format(avgDaily, currency)}/day vs ${CurrencyFormatter.format(dailyAllowance, currency)}/day allowance.",
                isPositive = within
            )
        } else if (monthBreakdown.isNotEmpty()) {
            val top = monthBreakdown.first()
            list += FinancialInsight(
                title = "Top category: ${top.categoryName}",
                detail = "${(top.percentage * 100).toInt()}% of monthly spending (${CurrencyFormatter.format(top.amount, currency)}).",
                isPositive = true
            )
        }

        return list.take(4)
    }

    fun evaluatePurchase(
        purchaseAmount: Double,
        availableBalance: Double,
        monthlyIncome: Double,
        monthlyExpenses: Double,
        monthlyGoalReserve: Double,
        urgency: String,
        currency: CurrencyOption,
        remainingMonthlyBudget: Double? = null,
        expectedPurchaseDateMillis: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): PurchaseEvaluation {
        val postBalance = availableBalance - purchaseAmount
        val monthlySurplusBefore = monthlyIncome - monthlyExpenses - monthlyGoalReserve
        val monthlySurplusAfter = monthlySurplusBefore - purchaseAmount
        val budgetAfter = remainingMonthlyBudget?.let { it - purchaseAmount }
        val exceedsBudget = budgetAfter != null && budgetAfter < 0

        val fitsBalance = postBalance >= 0
        val fitsBudget = fitsBalance && monthlySurplusAfter >= 0 && !exceedsBudget
        val fitsComfortably = fitsBudget && postBalance >= (monthlyExpenses * 0.25)

        val saveRate = monthlySurplusBefore.coerceAtLeast(0.0)
        val monthsToSave = if (saveRate > 0) ceil((purchaseAmount / saveRate) * 10.0) / 10.0 else null
        val monthsUntilTarget = expectedPurchaseDateMillis?.let { target ->
            ((target - nowMillis).coerceAtLeast(0L) / (30.4375 * 86_400_000.0)).let {
                ceil(it * 10.0) / 10.0
            }
        }

        val goalImpact = when {
            monthlyGoalReserve <= 0 -> "No active monthly goal reserve configured."
            monthlySurplusAfter >= 0 -> "Active savings goal reserve (${CurrencyFormatter.format(monthlyGoalReserve, currency)}/mo) stays intact."
            else -> {
                val delayMonths = ceil(purchaseAmount / monthlyGoalReserve).toInt().coerceAtLeast(1)
                "Funding this from cash flow could pause or delay your goal contributions by ~$delayMonths month(s)."
            }
        }

        val reasons = mutableListOf<String>()
        if (!fitsBalance) {
            reasons += "Exceeds available balance by ${CurrencyFormatter.format(abs(postBalance), currency)}."
        } else {
            reasons += "Leaves ${CurrencyFormatter.format(postBalance, currency)} in available liquid balance."
        }
        if (remainingMonthlyBudget != null && budgetAfter != null) {
            if (budgetAfter < 0) {
                reasons += "Exceeds your remaining monthly budget by ${CurrencyFormatter.format(abs(budgetAfter), currency)}."
            } else {
                reasons += "Keeps ${CurrencyFormatter.format(budgetAfter, currency)} in remaining monthly budget."
            }
        }
        if (monthlySurplusBefore <= 0) {
            reasons += "Current monthly income does not cover expenses and goal commitments."
        } else if (monthlySurplusAfter < 0) {
            reasons += "Uses 100% of this month's net savings surplus and reduces reserves by ${CurrencyFormatter.format(abs(monthlySurplusAfter), currency)}."
        } else {
            reasons += "Preserves ${CurrencyFormatter.format(monthlySurplusAfter, currency)} in monthly net savings."
        }
        reasons += goalImpact
        if (monthsUntilTarget != null && monthsToSave != null) {
            reasons += if (monthsToSave <= monthsUntilTarget) {
                "On track for your target date (~${monthsUntilTarget} mo away; ~${monthsToSave} mo needed to save)."
            } else {
                "Target date (~${monthsUntilTarget} mo) arrives sooner than the ~${monthsToSave} mo needed to save from monthly surplus."
            }
        }

        val recommendation = when {
            !fitsBalance -> "Hold off — liquid balance cannot cover this without borrowing or draining savings goals."
            fitsComfortably -> "Fits comfortably within your balance, monthly budget, cash flow, and savings cushion."
            fitsBudget -> "Affordable now, though it narrows your post-purchase safety buffer ($urgency priority)."
            exceedsBudget && monthlySurplusAfter >= 0 -> "Balance and surplus can cover it, but it pushes past this cycle's budget limit."
            else -> if (monthsToSave != null) {
                "Consider saving ${CurrencyFormatter.format(saveRate, currency)}/mo for ~$monthsToSave month(s) before buying."
            } else {
                "Not recommended from current monthly cash flow; trim discretionary expenses first."
            }
        }

        return PurchaseEvaluation(
            purchaseAmount = purchaseAmount,
            postPurchaseBalance = postBalance,
            monthlySurplusBefore = monthlySurplusBefore,
            monthlySurplusAfter = monthlySurplusAfter,
            remainingBudgetBefore = remainingMonthlyBudget,
            remainingBudgetAfter = budgetAfter,
            exceedsMonthlyBudget = exceedsBudget,
            fitsBudget = fitsBudget,
            fitsComfortably = fitsComfortably,
            estimatedMonthsToSave = monthsToSave,
            monthsUntilTargetDate = monthsUntilTarget,
            goalImpactSummary = goalImpact,
            recommendation = recommendation,
            reasons = reasons
        )
    }
}
