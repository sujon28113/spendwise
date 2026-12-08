package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class AccountType(val label: String) {
    CASH("Cash"),
    BANK("Bank Account"),
    MFS("Mobile Financial Service"),
    SAVINGS("Savings Account"),
    OTHER("Other")
}

enum class CategoryType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income")
}

enum class TransactionType(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer"),
    GOAL_CONTRIBUTION("Goal Deposit"),
    GOAL_WITHDRAWAL("Goal Withdrawal")
}

enum class RecurrenceFrequency(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    YEARLY("Yearly"),
    CUSTOM_DAYS("Custom Interval")
}

enum class BillType(val label: String) {
    ELECTRICITY("Electricity"),
    GAS("Gas"),
    WATER("Water"),
    INTERNET("Internet"),
    MOBILE_RECHARGE("Mobile Recharge"),
    RENT("Rent"),
    CREDIT_CARD("Credit Card"),
    OTHER("Other")
}

enum class NetWorthCategory(val label: String, val isAssetDefault: Boolean) {
    CASH_RESERVE("Cash Reserve", true),
    BANK_DEPOSIT("Fixed Deposit / DPS", true),
    SAVINGS_INVESTMENT("Savings & Investments", true),
    PROPERTY_GOLD("Property / Gold", true),
    OTHER_ASSET("Other Asset", true),
    LOAN("Loan", false),
    OUTSTANDING_PAYMENT("Outstanding Payment", false),
    PERSONAL_DEBT("Personal Debt", false),
    OTHER_LIABILITY("Other Liability", false)
}

enum class DebtDirection(val label: String) {
    LENT("Lent"),
    BORROWED("Borrowed")
}

class Converters {
    @TypeConverter fun fromAccountType(v: AccountType): String = v.name
    @TypeConverter fun toAccountType(v: String): AccountType = AccountType.valueOf(v)

    @TypeConverter fun fromCategoryType(v: CategoryType): String = v.name
    @TypeConverter fun toCategoryType(v: String): CategoryType = CategoryType.valueOf(v)

    @TypeConverter fun fromTransactionType(v: TransactionType): String = v.name
    @TypeConverter fun toTransactionType(v: String): TransactionType = TransactionType.valueOf(v)

    @TypeConverter fun fromRecurrenceFrequency(v: RecurrenceFrequency): String = v.name
    @TypeConverter fun toRecurrenceFrequency(v: String): RecurrenceFrequency = RecurrenceFrequency.valueOf(v)

    @TypeConverter fun fromBillType(v: BillType): String = v.name
    @TypeConverter fun toBillType(v: String): BillType = BillType.valueOf(v)

    @TypeConverter fun fromNetWorthCategory(v: NetWorthCategory): String = v.name
    @TypeConverter fun toNetWorthCategory(v: String): NetWorthCategory = NetWorthCategory.valueOf(v)
    @TypeConverter fun fromDebtDirection(v: DebtDirection): String = v.name
    @TypeConverter fun toDebtDirection(v: String): DebtDirection = DebtDirection.valueOf(v)
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val openingBalance: Double = 0.0,
    val iconKey: String = "wallet",
    val isDefault: Boolean = false,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: CategoryType,
    val iconKey: String = "tag",
    val colorIndex: Int = 0,
    val isDefault: Boolean = false
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("accountId"),
        Index("toAccountId"),
        Index("categoryId"),
        Index("goalId"),
        Index("timestamp")
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val amount: Double,
    val title: String,
    val categoryId: Long? = null,
    val accountId: Long,
    val toAccountId: Long? = null,
    val goalId: Long? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val notes: String = "",
    val tags: String = "",
    val recurringId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["yearMonth", "categoryId"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val yearMonth: String,
    val categoryId: Long? = null, // null = total monthly budget
    val allocatedAmount: Double,
    val carryForwardEnabled: Boolean = false,
    val carryForwardAmount: Double = 0.0,
    val alertThreshold1: Int = 70,
    val alertThreshold2: Int = 90
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double = 0.0,
    val targetDate: Long? = null,
    val description: String = "",
    val iconKey: String = "target",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recurring_transactions")
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: TransactionType,
    val amount: Double,
    val categoryId: Long? = null,
    val accountId: Long,
    val frequency: RecurrenceFrequency,
    val customIntervalDays: Int = 30,
    val nextDueDate: Long,
    val lastPaidDate: Long? = null,
    val isSubscription: Boolean = false,
    val isEnabled: Boolean = true,
    val autoRecord: Boolean = false,
    val notes: String = ""
)

@Entity(tableName = "bill_reminders")
data class BillReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val billType: BillType,
    val amount: Double,
    val accountId: Long? = null,
    val dueDate: Long,
    val isRecurringMonthly: Boolean = true,
    val isPaid: Boolean = false,
    val paidAt: Long? = null,
    val notifyDaysBefore: Int = 1,
    val notes: String = ""
)

@Entity(tableName = "net_worth_items")
data class NetWorthItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: NetWorthCategory,
    val isAsset: Boolean,
    val amount: Double,
    val notes: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "net_worth_snapshots",
    indices = [Index(value = ["yearMonth"], unique = true)]
)
data class NetWorthSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val yearMonth: String,
    val totalAssets: Double,
    val totalLiabilities: Double,
    val netWorth: Double,
    val recordedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debt_people")
data class DebtPersonEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val note: String = ""
)

@Entity(
    tableName = "debts",
    indices = [Index("personId"), Index("accountId")]
)
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val personId: Long,
    val direction: DebtDirection,
    val amount: Double,
    val date: Long,
    val dueDate: Long? = null,
    val note: String = "",
    val accountId: Long? = null,
    val affectsBalance: Boolean = true
)

@Entity(
    tableName = "debt_payments",
    indices = [Index("debtId"), Index("accountId")]
)
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val debtId: Long,
    val amount: Double,
    val date: Long,
    val accountId: Long,
    val note: String = ""
)
