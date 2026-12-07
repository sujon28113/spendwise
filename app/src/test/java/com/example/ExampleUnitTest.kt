package com.example

import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import com.example.domain.BudgetAlertLevel
import com.example.domain.CurrencyFormatter
import com.example.domain.FinanceCalculator
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun openingBalanceAndTransfersAndGoalMovesRespectLedgerRules() {
        val cash = AccountEntity(id = 1, name = "Cash", type = AccountType.CASH, openingBalance = 10000.0)
        val bkash = AccountEntity(id = 2, name = "bKash", type = AccountType.MFS, openingBalance = 2000.0)
        val archived = AccountEntity(id = 3, name = "Old Bank", type = AccountType.BANK, openingBalance = 5000.0, isArchived = true)
        val food = CategoryEntity(id = 1, name = "Food and Dining", type = CategoryType.EXPENSE)
        val salary = CategoryEntity(id = 2, name = "Salary", type = CategoryType.INCOME)
        val now = System.currentTimeMillis()

        val txs = listOf(
            TransactionEntity(id = 1, type = TransactionType.INCOME, amount = 50000.0, title = "Salary", categoryId = 2, accountId = 2, timestamp = now),
            TransactionEntity(id = 2, type = TransactionType.EXPENSE, amount = 1500.0, title = "Lunch", categoryId = 1, accountId = 1, timestamp = now),
            TransactionEntity(id = 3, type = TransactionType.TRANSFER, amount = 3000.0, title = "bKash to Cash", accountId = 2, toAccountId = 1, timestamp = now),
            TransactionEntity(id = 4, type = TransactionType.GOAL_CONTRIBUTION, amount = 5000.0, title = "Emergency Fund", accountId = 2, goalId = 1, timestamp = now),
            TransactionEntity(id = 5, type = TransactionType.GOAL_WITHDRAWAL, amount = 1000.0, title = "Withdraw Goal", accountId = 1, goalId = 1, timestamp = now)
        )

        val snapshot = FinanceCalculator.buildSnapshot(
            accounts = listOf(cash, bkash, archived),
            categories = listOf(food, salary),
            transactions = txs,
            budgets = emptyList(),
            goals = listOf(SavingsGoalEntity(id = 1, name = "Emergency Fund", targetAmount = 100000.0, savedAmount = 4000.0)),
            firstDayOfMonth = 1,
            alertT1 = 70,
            alertT2 = 90,
            currency = CurrencyOption.BDT,
            nowMillis = now
        )

        // Opening balances (17000), transfers, and goal movements never inflate income/expenses
        assertEquals(50000.0, snapshot.monthlyIncome, 0.01)
        assertEquals(1500.0, snapshot.monthlyExpense, 0.01)

        // Cash: 10000 - 1500 + 3000 + 1000 = 12500
        val cashBal = snapshot.accountBalances.first { it.account.id == 1L }.balance
        assertEquals(12500.0, cashBal, 0.01)

        // bKash: 2000 + 50000 - 3000 - 5000 = 44000
        val bkashBal = snapshot.accountBalances.first { it.account.id == 2L }.balance
        assertEquals(44000.0, bkashBal, 0.01)

        // Archived account balance still preserved in consolidated balance: 12500 + 44000 + 5000 = 61500
        assertEquals(61500.0, snapshot.totalBalance, 0.01)
    }

    @Test
    fun netWorthPreventsDoubleCountingOfAccountsAndGoals() {
        val items = listOf(
            NetWorthItemEntity(id = 1, name = "DBBL FDR", category = NetWorthCategory.BANK_DEPOSIT, isAsset = true, amount = 150000.0),
            NetWorthItemEntity(id = 2, name = "Credit Card", category = NetWorthCategory.OUTSTANDING_PAYMENT, isAsset = false, amount = 25000.0)
        )
        val nw = FinanceCalculator.calculateNetWorth(
            totalAccountBalance = 60000.0,
            totalGoalReserves = 40000.0,
            netWorthItems = items
        )
        // Assets = 60k (accounts) + 40k (goal reserves already deducted from accounts) + 150k (FDR) = 250k
        assertEquals(250000.0, nw.totalAssets, 0.01)
        assertEquals(25000.0, nw.totalLiabilities, 0.01)
        assertEquals(225000.0, nw.netWorth, 0.01)
    }

    @Test
    fun budgetRemainingDailyAllowanceAndAlertsAreAccurate() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 16, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val (ym, _) = FinanceCalculator.currentCycleRange(1, now)
        assertEquals("2026-03", ym)

        val acc = AccountEntity(id = 1, name = "Cash", type = AccountType.CASH, openingBalance = 50000.0)
        val food = CategoryEntity(id = 1, name = "Food", type = CategoryType.EXPENSE)
        val txs = listOf(
            TransactionEntity(id = 1, type = TransactionType.EXPENSE, amount = 15000.0, title = "Groceries", categoryId = 1, accountId = 1, timestamp = now)
        )
        val totalBudget = BudgetEntity(id = 1, yearMonth = ym, categoryId = null, allocatedAmount = 30000.0, alertThreshold1 = 70, alertThreshold2 = 90)
        val foodBudget = BudgetEntity(id = 2, yearMonth = ym, categoryId = 1L, allocatedAmount = 18000.0, alertThreshold1 = 70, alertThreshold2 = 90)

        val snapshot = FinanceCalculator.buildSnapshot(
            accounts = listOf(acc),
            categories = listOf(food),
            transactions = txs,
            budgets = listOf(totalBudget, foodBudget),
            goals = emptyList(),
            firstDayOfMonth = 1,
            alertT1 = 70,
            alertT2 = 90,
            currency = CurrencyOption.BDT,
            nowMillis = now
        )

        val tb = snapshot.totalBudgetStatus!!
        assertEquals(15000.0, tb.spent, 0.01)
        assertEquals(15000.0, tb.remaining, 0.01)
        assertEquals(BudgetAlertLevel.NORMAL, tb.alertLevel)
        assertEquals(16, snapshot.remainingDaysInCycle)
        assertEquals(15000.0 / 16.0, snapshot.dailyAllowance!!, 0.01)

        val fb = snapshot.categoryBudgets.first()
        assertEquals(BudgetAlertLevel.WARNING_1, fb.alertLevel) // 15000 / 18000 = 83% (>= 70%)
        assertEquals(1, snapshot.budgetHistory.size)
    }

    @Test
    fun customFirstDayOfMonthSplitsCyclesCorrectly() {
        val beforeBoundary = Calendar.getInstance().apply {
            set(2026, Calendar.APRIL, 4, 23, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val onBoundary = Calendar.getInstance().apply {
            set(2026, Calendar.APRIL, 5, 1, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertEquals("2026-03", FinanceCalculator.currentCycleRange(5, beforeBoundary).first)
        assertEquals("2026-04", FinanceCalculator.currentCycleRange(5, onBoundary).first)
    }

    @Test
    fun goalContributionPlanComputesMonthlyRequirement() {
        val now = 1_700_000_000_000L
        val targetDate = now + (182L * 86_400_000L) // ~6 months
        val plan = FinanceCalculator.calculateGoalContributionPlan(
            targetAmount = 120000.0,
            savedAmount = 30000.0,
            targetDateMillis = targetDate,
            nowMillis = now
        )!!
        assertEquals(90000.0, plan.remainingAmount, 0.01)
        assertEquals(6, plan.monthsRemaining)
        assertEquals(15000.0, plan.requiredMonthlyContribution, 0.01)
    }

    @Test
    fun purchaseDecisionEvaluatesBudgetGoalAndTargetDate() {
        val now = 1_700_000_000_000L
        val targetDate = now + (30L * 86_400_000L) // ~1 month away
        val eval = FinanceCalculator.evaluatePurchase(
            purchaseAmount = 20000.0,
            availableBalance = 40000.0,
            monthlyIncome = 60000.0,
            monthlyExpenses = 45000.0,
            monthlyGoalReserve = 5000.0,
            urgency = "Optional",
            currency = CurrencyOption.BDT,
            remainingMonthlyBudget = 12000.0,
            expectedPurchaseDateMillis = targetDate,
            nowMillis = now
        )
        assertEquals(20000.0, eval.postPurchaseBalance, 0.01)
        assertTrue(eval.exceedsMonthlyBudget)
        assertFalse(eval.fitsBudget)
        assertEquals(2.0, eval.estimatedMonthsToSave!!, 0.01)
        assertTrue(eval.monthsUntilTargetDate!! <= 1.1)
    }

    @Test
    fun emptyDatasetBuildsZeroedSnapshotWithoutNaN() {
        val snapshot = FinanceCalculator.buildSnapshot(
            accounts = emptyList(),
            categories = emptyList(),
            transactions = emptyList(),
            budgets = emptyList(),
            goals = emptyList(),
            netWorthItems = emptyList(),
            firstDayOfMonth = 1,
            alertT1 = 70,
            alertT2 = 90,
            currency = CurrencyOption.BDT
        )
        assertEquals(0.0, snapshot.totalBalance, 0.001)
        assertEquals(0.0, snapshot.monthlyIncome, 0.001)
        assertEquals(0.0, snapshot.monthlyExpense, 0.001)
        assertEquals(0.0, snapshot.savingsRatePercent, 0.001)
        assertNull(snapshot.dailyAllowance)
        assertEquals(0.0, snapshot.netWorthSummary.netWorth, 0.001)
        assertEquals("৳0", CurrencyFormatter.format(0.0, CurrencyOption.BDT))
        assertEquals("-৳1,250", CurrencyFormatter.format(-1250.0, CurrencyOption.BDT))
    }
}
