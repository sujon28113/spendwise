package com.example.domain

import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class DebtCalculatorTest {
    private val account = AccountEntity(id = 1, name = "Cash", type = AccountType.CASH, openingBalance = 500.0)
    private val lent = DebtEntity(
        id = 1,
        personId = 1,
        direction = DebtDirection.LENT,
        amount = 100.0,
        date = 1,
        accountId = 1
    )
    private val borrowed = lent.copy(id = 2, direction = DebtDirection.BORROWED)

    @Test
    fun partialAndFullPaymentsTrackRemainingWithoutOverpay() {
        val partial = listOf(DebtPaymentEntity(id = 1, debtId = lent.id, amount = 40.0, date = 2, accountId = 1))
        assertEquals(60.0, DebtCalculator.remainingAmount(lent, partial), 0.0)
        val settled = partial + DebtPaymentEntity(id = 2, debtId = lent.id, amount = 60.0, date = 3, accountId = 1)
        assertEquals(0.0, DebtCalculator.remainingAmount(lent, settled), 0.0)
        assertThrows(IllegalArgumentException::class.java) {
            DebtCalculator.requirePaymentWithinRemaining(lent, partial, 60.01)
        }
    }

    @Test
    fun lentAndBorrowedMovementsAffectOnlyTheirAccountDirection() {
        val payment = DebtPaymentEntity(id = 1, debtId = lent.id, amount = 30.0, date = 2, accountId = 1)
        assertEquals(430.0, balance(listOf(lent), listOf(payment)), 0.0)
        val borrowedPayment = payment.copy(debtId = borrowed.id)
        assertEquals(570.0, balance(listOf(borrowed), listOf(borrowedPayment)), 0.0)
    }

    @Test
    fun disablingBalanceUpdatesPreventsInitialAndPaymentMovements() {
        val debt = lent.copy(affectsBalance = false)
        val payment = DebtPaymentEntity(id = 1, debtId = debt.id, amount = 20.0, date = 2, accountId = 1)
        assertEquals(500.0, balance(listOf(debt), listOf(payment)), 0.0)
    }

    @Test
    fun deletingOrEditingDebtAndPaymentRecalculatesMovementsFromCurrentRecords() {
        val payment = DebtPaymentEntity(id = 1, debtId = lent.id, amount = 30.0, date = 2, accountId = 1)
        assertEquals(430.0, balance(listOf(lent), listOf(payment)), 0.0)
        assertEquals(420.0, balance(listOf(lent.copy(amount = 110.0)), listOf(payment)), 0.0)
        assertEquals(470.0, balance(listOf(lent), emptyList()), 0.0)
        assertEquals(500.0, balance(emptyList(), emptyList()), 0.0)
    }

    @Test
    fun debtPaymentsDoNotChangeIncomeOrExpenseTotals() {
        val transactions = listOf(
            TransactionEntity(type = TransactionType.INCOME, amount = 80.0, title = "Salary", accountId = account.id),
            TransactionEntity(type = TransactionType.EXPENSE, amount = 25.0, title = "Food", accountId = account.id)
        )
        val snapshot = FinanceCalculator.buildSnapshot(
            accounts = listOf(account),
            categories = emptyList(),
            transactions = transactions,
            budgets = emptyList(),
            goals = emptyList(),
            firstDayOfMonth = 1,
            alertT1 = 70,
            alertT2 = 90,
            currency = CurrencyOption.BDT,
            debts = listOf(lent),
            debtPayments = listOf(
                DebtPaymentEntity(id = 1, debtId = lent.id, amount = 50.0, date = 2, accountId = 1)
            )
        )
        assertEquals(80.0, snapshot.monthlyIncome, 0.0)
        assertEquals(25.0, snapshot.monthlyExpense, 0.0)
    }

    private fun balance(debts: List<DebtEntity>, payments: List<DebtPaymentEntity>) =
        FinanceCalculator.calculateAccountBalances(listOf(account), emptyList(), debts, payments).single().balance
}
