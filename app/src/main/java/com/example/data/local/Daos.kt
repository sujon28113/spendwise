package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY isDefault DESC, id ASC")
    fun observeActiveAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY isArchived ASC, isDefault DESC, id ASC")
    fun observeAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY id ASC")
    suspend fun getAllAccountsOnce(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>): List<Long>

    @Update
    suspend fun update(account: AccountEntity)

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("DELETE FROM accounts")
    suspend fun clearAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY type ASC, isDefault DESC, name ASC")
    fun observeAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY id ASC")
    suspend fun getAllOnce(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun clearAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    suspend fun getAllOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query(
        "SELECT COUNT(*) FROM transactions WHERE type = :type AND amount = :amount AND title = :title " +
            "AND accountId = :accountId AND ABS(createdAt - :createdAt) < 3000"
    )
    suspend fun countRecentDuplicate(
        type: TransactionType,
        amount: Double,
        title: String,
        accountId: Long,
        createdAt: Long
    ): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>): List<Long>

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clearAll()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY yearMonth DESC, categoryId ASC")
    fun observeAllBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE yearMonth = :yearMonth ORDER BY categoryId ASC")
    fun observeBudgetsForMonth(yearMonth: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllOnce(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(budgets: List<BudgetEntity>)

    @Delete
    suspend fun delete(budget: BudgetEntity)

    @Query("DELETE FROM budgets")
    suspend fun clearAll()
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals ORDER BY isCompleted ASC, createdAt DESC")
    fun observeAllGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :id")
    suspend fun getById(id: Long): SavingsGoalEntity?

    @Query("SELECT * FROM savings_goals")
    suspend fun getAllOnce(): List<SavingsGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: SavingsGoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(goals: List<SavingsGoalEntity>)

    @Update
    suspend fun update(goal: SavingsGoalEntity)

    @Delete
    suspend fun delete(goal: SavingsGoalEntity)

    @Query("DELETE FROM savings_goals")
    suspend fun clearAll()
}

@Dao
interface RecurringTransactionDao {
    @Query("SELECT * FROM recurring_transactions ORDER BY isEnabled DESC, nextDueDate ASC")
    fun observeAll(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions")
    suspend fun getAllOnce(): List<RecurringTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecurringTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RecurringTransactionEntity>)

    @Update
    suspend fun update(item: RecurringTransactionEntity)

    @Delete
    suspend fun delete(item: RecurringTransactionEntity)

    @Query("DELETE FROM recurring_transactions")
    suspend fun clearAll()
}

@Dao
interface BillReminderDao {
    @Query("SELECT * FROM bill_reminders ORDER BY isPaid ASC, dueDate ASC")
    fun observeAll(): Flow<List<BillReminderEntity>>

    @Query("SELECT * FROM bill_reminders")
    suspend fun getAllOnce(): List<BillReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bill: BillReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bills: List<BillReminderEntity>)

    @Update
    suspend fun update(bill: BillReminderEntity)

    @Delete
    suspend fun delete(bill: BillReminderEntity)

    @Query("DELETE FROM bill_reminders")
    suspend fun clearAll()
}

@Dao
interface NetWorthItemDao {
    @Query("SELECT * FROM net_worth_items ORDER BY isAsset DESC, updatedAt DESC")
    fun observeAll(): Flow<List<NetWorthItemEntity>>

    @Query("SELECT * FROM net_worth_items ORDER BY id ASC")
    suspend fun getAllOnce(): List<NetWorthItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: NetWorthItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NetWorthItemEntity>)

    @Update
    suspend fun update(item: NetWorthItemEntity)

    @Delete
    suspend fun delete(item: NetWorthItemEntity)

    @Query("DELETE FROM net_worth_items")
    suspend fun clearAll()
}

@Dao
interface NetWorthSnapshotDao {
    @Query("SELECT * FROM net_worth_snapshots ORDER BY yearMonth ASC")
    fun observeAll(): Flow<List<NetWorthSnapshotEntity>>

    @Query("SELECT * FROM net_worth_snapshots ORDER BY yearMonth ASC")
    suspend fun getAllOnce(): List<NetWorthSnapshotEntity>

    @Query("SELECT * FROM net_worth_snapshots WHERE yearMonth = :yearMonth LIMIT 1")
    suspend fun getForMonth(yearMonth: String): NetWorthSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(snapshot: NetWorthSnapshotEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(snapshots: List<NetWorthSnapshotEntity>)

    @Query("DELETE FROM net_worth_snapshots")
    suspend fun clearAll()
}

@Dao
interface DebtPersonDao {
    @Query("SELECT * FROM debt_people ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<DebtPersonEntity>>

    @Query("SELECT * FROM debt_people ORDER BY id ASC")
    suspend fun getAllOnce(): List<DebtPersonEntity>

    @Query("SELECT * FROM debt_people WHERE id = :id")
    suspend fun getById(id: Long): DebtPersonEntity?

    @Query("SELECT * FROM debt_people WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): DebtPersonEntity?

    @Insert
    suspend fun insert(person: DebtPersonEntity): Long

    @Update
    suspend fun update(person: DebtPersonEntity)

    @Query("DELETE FROM debt_people WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert
    suspend fun insertAll(people: List<DebtPersonEntity>)

    @Query("DELETE FROM debt_people")
    suspend fun clearAll()
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts ORDER BY id ASC")
    suspend fun getAllOnce(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id")
    suspend fun getById(id: Long): DebtEntity?

    @Insert
    suspend fun insert(debt: DebtEntity): Long

    @Update
    suspend fun update(debt: DebtEntity)

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Insert
    suspend fun insertAll(debts: List<DebtEntity>)

    @Query("DELETE FROM debts")
    suspend fun clearAll()
}

@Dao
interface DebtPaymentDao {
    @Query("SELECT * FROM debt_payments ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments ORDER BY id ASC")
    suspend fun getAllOnce(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY date ASC, id ASC")
    suspend fun getForDebt(debtId: Long): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE id = :id")
    suspend fun getById(id: Long): DebtPaymentEntity?

    @Insert
    suspend fun insert(payment: DebtPaymentEntity): Long

    @Update
    suspend fun update(payment: DebtPaymentEntity)

    @Query("DELETE FROM debt_payments WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM debt_payments WHERE debtId = :debtId")
    suspend fun deleteForDebt(debtId: Long)

    @Insert
    suspend fun insertAll(payments: List<DebtPaymentEntity>)

    @Query("DELETE FROM debt_payments")
    suspend fun clearAll()
}
