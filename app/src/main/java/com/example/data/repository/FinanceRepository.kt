package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.domain.DebtCalculator
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class FinanceRepository(private val db: SpendWiseDatabase) {
    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val goalDao = db.savingsGoalDao()
    private val recurringDao = db.recurringDao()
    private val billDao = db.billReminderDao()
    private val netWorthItemDao = db.netWorthItemDao()
    private val netWorthSnapshotDao = db.netWorthSnapshotDao()
    private val debtPersonDao = db.debtPersonDao()
    private val debtDao = db.debtDao()
    private val debtPaymentDao = db.debtPaymentDao()

    val accounts: Flow<List<AccountEntity>> = accountDao.observeAllAccounts()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeAllCategories()
    val transactions: Flow<List<TransactionEntity>> = transactionDao.observeAllTransactions()
    val budgets: Flow<List<BudgetEntity>> = budgetDao.observeAllBudgets()
    val goals: Flow<List<SavingsGoalEntity>> = goalDao.observeAllGoals()
    val recurringTransactions: Flow<List<RecurringTransactionEntity>> = recurringDao.observeAll()
    val billReminders: Flow<List<BillReminderEntity>> = billDao.observeAll()
    val netWorthItems: Flow<List<NetWorthItemEntity>> = netWorthItemDao.observeAll()
    val netWorthSnapshots: Flow<List<NetWorthSnapshotEntity>> = netWorthSnapshotDao.observeAll()
    val debtPeople: Flow<List<DebtPersonEntity>> = debtPersonDao.observeAll()
    val debts: Flow<List<DebtEntity>> = debtDao.observeAll()
    val debtPayments: Flow<List<DebtPaymentEntity>> = debtPaymentDao.observeAll()

    suspend fun initializeDatabase() {
        DatabaseSeeder.ensureDefaultsSeeded(db)
    }

    suspend fun loadSampleData() {
        DatabaseSeeder.loadSampleData(db)
    }

    suspend fun addAccount(account: AccountEntity): Long = accountDao.insert(account)
    suspend fun updateAccount(account: AccountEntity) = accountDao.update(account)
    suspend fun deleteAccount(account: AccountEntity) = accountDao.delete(account)

    suspend fun addCategory(category: CategoryEntity): Long = categoryDao.insert(category)
    suspend fun updateCategory(category: CategoryEntity) = categoryDao.update(category)
    suspend fun deleteCategory(category: CategoryEntity) = categoryDao.delete(category)

    /**
     * Inserts a transaction while protecting against accidental rapid double-submission.
     * Returns null if an identical entry was submitted within the last 3 seconds.
     */
    suspend fun addTransaction(transaction: TransactionEntity): Long? {
        require(transaction.amount > 0.0) { "Amount must be greater than zero." }
        if (transaction.type == TransactionType.TRANSFER) {
            require(transaction.toAccountId != null && transaction.toAccountId != transaction.accountId) {
                "Transfer requires a different destination account."
            }
        }
        val now = System.currentTimeMillis()
        val duplicates = transactionDao.countRecentDuplicate(
            type = transaction.type,
            amount = transaction.amount,
            title = transaction.title.trim(),
            accountId = transaction.accountId,
            createdAt = now
        )
        if (duplicates > 0) return null
        return transactionDao.insert(transaction.copy(title = transaction.title.trim(), createdAt = now))
    }

    suspend fun updateTransaction(transaction: TransactionEntity) {
        require(transaction.amount > 0.0) { "Amount must be greater than zero." }
        if (transaction.type == TransactionType.TRANSFER) {
            require(transaction.toAccountId != null && transaction.toAccountId != transaction.accountId) {
                "Transfer requires a different destination account."
            }
        }
        val existing = transactionDao.getById(transaction.id)
        val preserved = if (existing != null) {
            transaction.copy(
                title = transaction.title.trim(),
                goalId = transaction.goalId ?: existing.goalId,
                recurringId = transaction.recurringId ?: existing.recurringId,
                createdAt = existing.createdAt
            )
        } else {
            transaction.copy(title = transaction.title.trim())
        }
        transactionDao.update(preserved)
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        db.withTransaction {
            // If deleting a goal movement transaction, keep goal savedAmount consistent
            if (transaction.goalId != null) {
                val goal = goalDao.getById(transaction.goalId)
                if (goal != null) {
                    val delta = when (transaction.type) {
                        TransactionType.GOAL_CONTRIBUTION -> -transaction.amount
                        TransactionType.GOAL_WITHDRAWAL -> transaction.amount
                        else -> 0.0
                    }
                    val updated = (goal.savedAmount + delta).coerceAtLeast(0.0)
                    goalDao.update(goal.copy(savedAmount = updated, isCompleted = updated >= goal.targetAmount))
                }
            }
            transactionDao.delete(transaction)
        }
    }

    suspend fun upsertBudget(budget: BudgetEntity): Long = budgetDao.upsert(budget)
    suspend fun deleteBudget(budget: BudgetEntity) = budgetDao.delete(budget)

    suspend fun addGoal(goal: SavingsGoalEntity): Long = goalDao.insert(goal)
    suspend fun updateGoal(goal: SavingsGoalEntity) = goalDao.update(goal)
    suspend fun deleteGoal(goal: SavingsGoalEntity) = goalDao.delete(goal)

    /**
     * Moves money from a financial account into a savings goal without counting
     * the transfer as a new expense or income.
     */
    suspend fun contributeToGoal(goalId: Long, accountId: Long, amount: Double, note: String = "") {
        require(amount > 0.0) { "Contribution must be positive." }
        db.withTransaction {
            val goal = goalDao.getById(goalId) ?: error("Goal not found")
            val newSaved = goal.savedAmount + amount
            goalDao.update(goal.copy(savedAmount = newSaved, isCompleted = newSaved >= goal.targetAmount))
            transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.GOAL_CONTRIBUTION,
                    amount = amount,
                    title = "Goal: ${goal.name}",
                    accountId = accountId,
                    goalId = goalId,
                    timestamp = System.currentTimeMillis(),
                    notes = note.ifBlank { "Contribution toward ${goal.name}" }
                )
            )
        }
    }

    suspend fun withdrawFromGoal(goalId: Long, accountId: Long, amount: Double, note: String = "") {
        require(amount > 0.0) { "Withdrawal must be positive." }
        db.withTransaction {
            val goal = goalDao.getById(goalId) ?: error("Goal not found")
            val actualAmount = amount.coerceAtMost(goal.savedAmount)
            require(actualAmount > 0.0) { "No saved balance to withdraw." }
            val newSaved = (goal.savedAmount - actualAmount).coerceAtLeast(0.0)
            goalDao.update(goal.copy(savedAmount = newSaved, isCompleted = newSaved >= goal.targetAmount))
            transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.GOAL_WITHDRAWAL,
                    amount = actualAmount,
                    title = "Withdraw: ${goal.name}",
                    accountId = accountId,
                    goalId = goalId,
                    timestamp = System.currentTimeMillis(),
                    notes = note.ifBlank { "Withdrawal from ${goal.name}" }
                )
            )
        }
    }

    suspend fun addRecurring(item: RecurringTransactionEntity): Long = recurringDao.insert(item)
    suspend fun updateRecurring(item: RecurringTransactionEntity) = recurringDao.update(item)
    suspend fun deleteRecurring(item: RecurringTransactionEntity) = recurringDao.delete(item)

    suspend fun recordRecurringPayment(item: RecurringTransactionEntity): Boolean {
        return db.withTransaction {
            val now = System.currentTimeMillis()
            val duplicates = transactionDao.countRecentDuplicate(
                type = item.type,
                amount = item.amount,
                title = item.title.trim(),
                accountId = item.accountId,
                createdAt = now
            )
            if (duplicates > 0) return@withTransaction false
            transactionDao.insert(
                TransactionEntity(
                    type = item.type,
                    amount = item.amount,
                    title = item.title.trim(),
                    categoryId = item.categoryId,
                    accountId = item.accountId,
                    timestamp = now,
                    notes = item.notes.ifBlank { "Recurring ${item.frequency.label.lowercase()} entry" },
                    recurringId = item.id,
                    createdAt = now
                )
            )
            val nextDate = computeNextDueDate(item.nextDueDate.coerceAtLeast(now), item.frequency, item.customIntervalDays)
            recurringDao.update(item.copy(lastPaidDate = now, nextDueDate = nextDate))
            true
        }
    }

    suspend fun addBillReminder(bill: BillReminderEntity): Long = billDao.insert(bill)
    suspend fun updateBillReminder(bill: BillReminderEntity) = billDao.update(bill)
    suspend fun deleteBillReminder(bill: BillReminderEntity) = billDao.delete(bill)

    suspend fun markBillPaid(bill: BillReminderEntity, recordExpense: Boolean, accountId: Long?, categoryId: Long?) {
        db.withTransaction {
            if (bill.isPaid) return@withTransaction
            val now = System.currentTimeMillis()
            if (recordExpense && accountId != null) {
                val duplicates = transactionDao.countRecentDuplicate(
                    type = TransactionType.EXPENSE,
                    amount = bill.amount,
                    title = bill.title.trim(),
                    accountId = accountId,
                    createdAt = now
                )
                if (duplicates == 0) {
                    transactionDao.insert(
                        TransactionEntity(
                            type = TransactionType.EXPENSE,
                            amount = bill.amount,
                            title = bill.title.trim(),
                            categoryId = categoryId,
                            accountId = accountId,
                            timestamp = now,
                            notes = "Bill payment (${bill.billType.label})",
                            createdAt = now
                        )
                    )
                }
            }
            billDao.update(bill.copy(isPaid = true, paidAt = now))
            if (bill.isRecurringMonthly) {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = bill.dueDate
                    add(Calendar.MONTH, 1)
                }
                billDao.insert(
                    bill.copy(
                        id = 0,
                        dueDate = cal.timeInMillis,
                        isPaid = false,
                        paidAt = null
                    )
                )
            }
        }
    }

    suspend fun upsertNetWorthItem(item: NetWorthItemEntity): Long {
        val updated = item.copy(name = item.name.trim(), updatedAt = System.currentTimeMillis())
        return if (updated.id == 0L) netWorthItemDao.insert(updated) else {
            netWorthItemDao.update(updated)
            updated.id
        }
    }

    suspend fun deleteNetWorthItem(item: NetWorthItemEntity) = netWorthItemDao.delete(item)

    suspend fun saveDebt(
        debt: DebtEntity,
        personName: String,
        personNote: String = ""
    ): Long = db.withTransaction {
        val name = personName.trim()
        require(name.isNotEmpty()) { "Enter a person's name." }
        require(debt.amount > 0.0) { "Amount must be greater than zero." }
        require(!debt.affectsBalance || debt.accountId != null) {
            "Select an account or turn off account balance updates."
        }
        if (debt.accountId != null) require(accountDao.getById(debt.accountId) != null) { "Select a valid account." }
        val person = debtPersonDao.getById(debt.personId)
            ?: debtPersonDao.findByName(name)
            ?: DebtPersonEntity(name = name, note = personNote.trim()).let {
                it.copy(id = debtPersonDao.insert(it))
            }
        if (person.name != name || person.note != personNote.trim()) {
            debtPersonDao.update(person.copy(name = name, note = personNote.trim()))
        }
        val savedDebt = debt.copy(personId = person.id)
        if (savedDebt.id == 0L) {
            debtDao.insert(savedDebt)
        } else {
            val paid = debtPaymentDao.getForDebt(savedDebt.id).sumOf { it.amount }
            require(savedDebt.amount >= paid) { "Debt amount cannot be less than payments already recorded." }
            debtDao.update(savedDebt)
            savedDebt.id
        }
    }

    suspend fun addDebtPayment(payment: DebtPaymentEntity): Long = db.withTransaction {
        require(payment.amount > 0.0) { "Payment must be greater than zero." }
        val debt = debtDao.getById(payment.debtId) ?: error("Debt not found.")
        DebtCalculator.requirePaymentWithinRemaining(debt, debtPaymentDao.getForDebt(payment.debtId), payment.amount)
        require(accountDao.getById(payment.accountId) != null) { "Select an account." }
        debtPaymentDao.insert(payment)
    }

    suspend fun updateDebtPayment(payment: DebtPaymentEntity) = db.withTransaction {
        require(payment.amount > 0.0) { "Payment must be greater than zero." }
        val existing = debtPaymentDao.getById(payment.id) ?: error("Payment not found.")
        val debt = debtDao.getById(payment.debtId) ?: error("Debt not found.")
        DebtCalculator.requirePaymentWithinRemaining(
            debt,
            debtPaymentDao.getForDebt(payment.debtId),
            payment.amount,
            excludingPaymentId = existing.id
        )
        require(accountDao.getById(payment.accountId) != null) { "Select an account." }
        debtPaymentDao.update(payment)
    }

    suspend fun deleteDebtPayment(payment: DebtPaymentEntity) {
        db.withTransaction { debtPaymentDao.deleteById(payment.id) }
    }

    suspend fun deleteDebt(debt: DebtEntity) {
        db.withTransaction {
            debtPaymentDao.deleteForDebt(debt.id)
            debtDao.deleteById(debt.id)
        }
    }

    suspend fun recordNetWorthSnapshot(yearMonth: String, totalAssets: Double, totalLiabilities: Double) {
        val existing = netWorthSnapshotDao.getForMonth(yearMonth)
        netWorthSnapshotDao.upsert(
            NetWorthSnapshotEntity(
                id = existing?.id ?: 0L,
                yearMonth = yearMonth,
                totalAssets = totalAssets,
                totalLiabilities = totalLiabilities,
                netWorth = totalAssets - totalLiabilities,
                recordedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun getSnapshotData(): DatabaseSnapshot {
        return db.withTransaction {
            DatabaseSnapshot(
                accounts = accountDao.getAllAccountsOnce(),
                categories = categoryDao.getAllOnce(),
                transactions = transactionDao.getAllOnce(),
                budgets = budgetDao.getAllOnce(),
                goals = goalDao.getAllOnce(),
                recurring = recurringDao.getAllOnce(),
                bills = billDao.getAllOnce(),
                netWorthItems = netWorthItemDao.getAllOnce(),
                netWorthSnapshots = netWorthSnapshotDao.getAllOnce(),
                debtPeople = debtPersonDao.getAllOnce(),
                debts = debtDao.getAllOnce(),
                debtPayments = debtPaymentDao.getAllOnce()
            )
        }
    }

    suspend fun restoreSnapshot(snapshot: DatabaseSnapshot) {
        db.withTransaction {
            transactionDao.clearAll()
            budgetDao.clearAll()
            goalDao.clearAll()
            recurringDao.clearAll()
            billDao.clearAll()
            netWorthItemDao.clearAll()
            netWorthSnapshotDao.clearAll()
            debtPaymentDao.clearAll()
            debtDao.clearAll()
            debtPersonDao.clearAll()
            categoryDao.clearAll()
            accountDao.clearAll()

            accountDao.insertAll(snapshot.accounts)
            categoryDao.insertAll(snapshot.categories)
            transactionDao.insertAll(snapshot.transactions)
            budgetDao.insertAll(snapshot.budgets)
            goalDao.insertAll(snapshot.goals)
            recurringDao.insertAll(snapshot.recurring)
            billDao.insertAll(snapshot.bills)
            netWorthItemDao.insertAll(snapshot.netWorthItems)
            netWorthSnapshotDao.insertAll(snapshot.netWorthSnapshots)
            debtPersonDao.insertAll(snapshot.debtPeople)
            debtDao.insertAll(snapshot.debts)
            debtPaymentDao.insertAll(snapshot.debtPayments)
        }
    }

    suspend fun resetAllData() {
        db.withTransaction {
            transactionDao.clearAll()
            budgetDao.clearAll()
            goalDao.clearAll()
            recurringDao.clearAll()
            billDao.clearAll()
            netWorthItemDao.clearAll()
            netWorthSnapshotDao.clearAll()
            debtPaymentDao.clearAll()
            debtDao.clearAll()
            debtPersonDao.clearAll()
            categoryDao.clearAll()
            accountDao.clearAll()
            accountDao.insertAll(DatabaseSeeder.defaultAccounts())
            categoryDao.insertAll(DatabaseSeeder.defaultCategories())
        }
    }

    companion object {
        fun computeNextDueDate(currentMillis: Long, frequency: RecurrenceFrequency, customDays: Int): Long {
            val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
            when (frequency) {
                RecurrenceFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                RecurrenceFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                RecurrenceFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
                RecurrenceFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
                RecurrenceFrequency.CUSTOM_DAYS -> cal.add(Calendar.DAY_OF_YEAR, customDays.coerceAtLeast(1))
            }
            return cal.timeInMillis
        }
    }
}

data class DatabaseSnapshot(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
    val goals: List<SavingsGoalEntity>,
    val recurring: List<RecurringTransactionEntity>,
    val bills: List<BillReminderEntity>,
    val netWorthItems: List<NetWorthItemEntity> = emptyList(),
    val netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
    val debtPeople: List<DebtPersonEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList()
)
