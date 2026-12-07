package com.example.data.local

import androidx.room.withTransaction
import java.util.Calendar

object DatabaseSeeder {

    fun defaultAccounts(): List<AccountEntity> = listOf(
        AccountEntity(name = "Cash", type = AccountType.CASH, openingBalance = 0.0, iconKey = "cash", isDefault = true),
        AccountEntity(name = "bKash", type = AccountType.MFS, openingBalance = 0.0, iconKey = "mfs"),
        AccountEntity(name = "Nagad", type = AccountType.MFS, openingBalance = 0.0, iconKey = "mfs"),
        AccountEntity(name = "Rocket", type = AccountType.MFS, openingBalance = 0.0, iconKey = "mfs"),
        AccountEntity(name = "BRAC Bank", type = AccountType.BANK, openingBalance = 0.0, iconKey = "bank"),
        AccountEntity(name = "Dutch-Bangla Bank", type = AccountType.BANK, openingBalance = 0.0, iconKey = "bank"),
        AccountEntity(name = "Savings Account", type = AccountType.SAVINGS, openingBalance = 0.0, iconKey = "savings")
    )

    fun defaultCategories(): List<CategoryEntity> = listOf(
        // Expense categories
        CategoryEntity(name = "Food and Dining", type = CategoryType.EXPENSE, iconKey = "restaurant", colorIndex = 0, isDefault = true),
        CategoryEntity(name = "Groceries", type = CategoryType.EXPENSE, iconKey = "shopping_basket", colorIndex = 1, isDefault = true),
        CategoryEntity(name = "Transportation", type = CategoryType.EXPENSE, iconKey = "directions_car", colorIndex = 2, isDefault = true),
        CategoryEntity(name = "Rent", type = CategoryType.EXPENSE, iconKey = "home", colorIndex = 3, isDefault = true),
        CategoryEntity(name = "Utilities", type = CategoryType.EXPENSE, iconKey = "bolt", colorIndex = 4, isDefault = true),
        CategoryEntity(name = "Shopping", type = CategoryType.EXPENSE, iconKey = "shopping_bag", colorIndex = 5, isDefault = true),
        CategoryEntity(name = "Education", type = CategoryType.EXPENSE, iconKey = "school", colorIndex = 6, isDefault = true),
        CategoryEntity(name = "Healthcare", type = CategoryType.EXPENSE, iconKey = "local_hospital", colorIndex = 7, isDefault = true),
        CategoryEntity(name = "Entertainment", type = CategoryType.EXPENSE, iconKey = "movie", colorIndex = 8, isDefault = true),
        CategoryEntity(name = "Personal Care", type = CategoryType.EXPENSE, iconKey = "spa", colorIndex = 9, isDefault = true),
        CategoryEntity(name = "Mobile and Internet", type = CategoryType.EXPENSE, iconKey = "wifi", colorIndex = 10, isDefault = true),
        CategoryEntity(name = "Subscriptions", type = CategoryType.EXPENSE, iconKey = "autorenew", colorIndex = 11, isDefault = true),
        CategoryEntity(name = "Family", type = CategoryType.EXPENSE, iconKey = "family_restroom", colorIndex = 12, isDefault = true),
        CategoryEntity(name = "Other", type = CategoryType.EXPENSE, iconKey = "category", colorIndex = 13, isDefault = true),
        // Income categories
        CategoryEntity(name = "Salary", type = CategoryType.INCOME, iconKey = "payments", colorIndex = 1, isDefault = true),
        CategoryEntity(name = "Freelancing", type = CategoryType.INCOME, iconKey = "laptop", colorIndex = 2, isDefault = true),
        CategoryEntity(name = "Business", type = CategoryType.INCOME, iconKey = "store", colorIndex = 3, isDefault = true),
        CategoryEntity(name = "Tuition", type = CategoryType.INCOME, iconKey = "menu_book", colorIndex = 6, isDefault = true),
        CategoryEntity(name = "Allowance", type = CategoryType.INCOME, iconKey = "card_giftcard", colorIndex = 5, isDefault = true),
        CategoryEntity(name = "Investment Income", type = CategoryType.INCOME, iconKey = "trending_up", colorIndex = 4, isDefault = true),
        CategoryEntity(name = "Other", type = CategoryType.INCOME, iconKey = "category", colorIndex = 13, isDefault = true)
    )

    suspend fun ensureDefaultsSeeded(db: SpendWiseDatabase) {
        db.withTransaction {
            if (db.accountDao().getAllAccountsOnce().isEmpty()) {
                db.accountDao().insertAll(defaultAccounts())
            }
            if (db.categoryDao().getAllOnce().isEmpty()) {
                db.categoryDao().insertAll(defaultCategories())
            }
        }
    }

    /**
     * Populates realistic Bangladesh sample financial data ONLY when the user explicitly
     * requests sample data during onboarding or from Settings.
     */
    suspend fun loadSampleData(db: SpendWiseDatabase) {
        db.withTransaction {
            ensureDefaultsSeeded(db)
            if (db.transactionDao().getAllOnce().isNotEmpty()) return@withTransaction

            val accounts = db.accountDao().getAllAccountsOnce()
            val categories = db.categoryDao().getAllOnce()
            fun accId(name: String) = accounts.firstOrNull { it.name == name }?.id ?: accounts.first().id
            fun catId(name: String, type: CategoryType) =
                categories.firstOrNull { it.name == name && it.type == type }?.id

            // Set realistic opening balances
            accounts.forEach { acc ->
                val opening = when (acc.name) {
                    "Cash" -> 6500.0
                    "bKash" -> 12400.0
                    "Nagad" -> 4200.0
                    "BRAC Bank" -> 48000.0
                    "Savings Account" -> 85000.0
                    else -> 0.0
                }
                if (opening > 0) db.accountDao().update(acc.copy(openingBalance = opening))
            }

            val cal = Calendar.getInstance()
            fun daysAgo(days: Int, hour: Int = 12): Long {
                val c = (cal.clone() as Calendar)
                c.add(Calendar.DAY_OF_YEAR, -days)
                c.set(Calendar.HOUR_OF_DAY, hour)
                c.set(Calendar.MINUTE, 15)
                return c.timeInMillis
            }

            fun monthKey(monthsAgo: Int = 0): String {
                val c = (cal.clone() as Calendar)
                c.add(Calendar.MONTH, -monthsAgo)
                return "%04d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
            }

            val sampleTx = listOf(
                TransactionEntity(type = TransactionType.INCOME, amount = 65000.0, title = "Monthly Salary", categoryId = catId("Salary", CategoryType.INCOME), accountId = accId("BRAC Bank"), timestamp = daysAgo(5, 10), notes = "December salary deposit"),
                TransactionEntity(type = TransactionType.INCOME, amount = 18500.0, title = "UI Design Freelance Milestone", categoryId = catId("Freelancing", CategoryType.INCOME), accountId = accId("bKash"), timestamp = daysAgo(12, 16), notes = "Client invoice #104"),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 18000.0, title = "Apartment House Rent", categoryId = catId("Rent", CategoryType.EXPENSE), accountId = accId("BRAC Bank"), timestamp = daysAgo(4, 11)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 4250.0, title = "Weekly Bazar & Groceries", categoryId = catId("Groceries", CategoryType.EXPENSE), accountId = accId("Cash"), timestamp = daysAgo(2, 18), tags = "bazar,essentials"),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 1200.0, title = "Broadband Internet (Link3)", categoryId = catId("Mobile and Internet", CategoryType.EXPENSE), accountId = accId("bKash"), timestamp = daysAgo(3, 14)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 2350.0, title = "DESCO Electricity Bill", categoryId = catId("Utilities", CategoryType.EXPENSE), accountId = accId("Nagad"), timestamp = daysAgo(6, 9)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 680.0, title = "Lunch at Dhanmondi", categoryId = catId("Food and Dining", CategoryType.EXPENSE), accountId = accId("bKash"), timestamp = daysAgo(1, 13)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 450.0, title = "Uber & Metro Rail Commute", categoryId = catId("Transportation", CategoryType.EXPENSE), accountId = accId("Cash"), timestamp = daysAgo(0, 10)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 1450.0, title = "Pharmacy & Checkup", categoryId = catId("Healthcare", CategoryType.EXPENSE), accountId = accId("Cash"), timestamp = daysAgo(8, 19)),
                TransactionEntity(type = TransactionType.TRANSFER, amount = 5000.0, title = "bKash Cash-In from Bank", accountId = accId("BRAC Bank"), toAccountId = accId("bKash"), timestamp = daysAgo(7, 15)),
                // Previous month sample entries for trend comparison
                TransactionEntity(type = TransactionType.INCOME, amount = 65000.0, title = "November Salary", categoryId = catId("Salary", CategoryType.INCOME), accountId = accId("BRAC Bank"), timestamp = daysAgo(35, 10)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 18000.0, title = "Apartment House Rent", categoryId = catId("Rent", CategoryType.EXPENSE), accountId = accId("BRAC Bank"), timestamp = daysAgo(34, 11)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 6200.0, title = "Monthly Bazar & Groceries", categoryId = catId("Groceries", CategoryType.EXPENSE), accountId = accId("Cash"), timestamp = daysAgo(32, 18)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 3400.0, title = "Dining Out & Coffee", categoryId = catId("Food and Dining", CategoryType.EXPENSE), accountId = accId("bKash"), timestamp = daysAgo(29, 20)),
                TransactionEntity(type = TransactionType.EXPENSE, amount = 2800.0, title = "Electricity & Gas", categoryId = catId("Utilities", CategoryType.EXPENSE), accountId = accId("Nagad"), timestamp = daysAgo(36, 9))
            )
            db.transactionDao().insertAll(sampleTx)

            val ym = monthKey(0)
            db.budgetDao().insertAll(
                listOf(
                    BudgetEntity(yearMonth = ym, categoryId = null, allocatedAmount = 45000.0, carryForwardEnabled = true),
                    BudgetEntity(yearMonth = ym, categoryId = catId("Food and Dining", CategoryType.EXPENSE), allocatedAmount = 6000.0),
                    BudgetEntity(yearMonth = ym, categoryId = catId("Groceries", CategoryType.EXPENSE), allocatedAmount = 8000.0),
                    BudgetEntity(yearMonth = ym, categoryId = catId("Transportation", CategoryType.EXPENSE), allocatedAmount = 3500.0),
                    BudgetEntity(yearMonth = ym, categoryId = catId("Utilities", CategoryType.EXPENSE), allocatedAmount = 4000.0)
                )
            )

            db.savingsGoalDao().insertAll(
                listOf(
                    SavingsGoalEntity(name = "Emergency Fund", targetAmount = 150000.0, savedAmount = 85000.0, description = "6 months of essential living expenses", iconKey = "shield"),
                    SavingsGoalEntity(name = "New Laptop", targetAmount = 95000.0, savedAmount = 32000.0, description = "Workstation upgrade for freelancing", iconKey = "laptop")
                )
            )

            val nextWeek = daysAgo(-5, 9)
            db.recurringDao().insertAll(
                listOf(
                    RecurringTransactionEntity(title = "Broadband Internet", type = TransactionType.EXPENSE, amount = 1200.0, categoryId = catId("Mobile and Internet", CategoryType.EXPENSE), accountId = accId("bKash"), frequency = RecurrenceFrequency.MONTHLY, nextDueDate = nextWeek, isSubscription = true),
                    RecurringTransactionEntity(title = "Cloud Storage Plan", type = TransactionType.EXPENSE, amount = 299.0, categoryId = catId("Subscriptions", CategoryType.EXPENSE), accountId = accId("BRAC Bank"), frequency = RecurrenceFrequency.MONTHLY, nextDueDate = daysAgo(-9, 10), isSubscription = true),
                    RecurringTransactionEntity(title = "Monthly Salary", type = TransactionType.INCOME, amount = 65000.0, categoryId = catId("Salary", CategoryType.INCOME), accountId = accId("BRAC Bank"), frequency = RecurrenceFrequency.MONTHLY, nextDueDate = daysAgo(-24, 10), isSubscription = false)
                )
            )

            db.billReminderDao().insertAll(
                listOf(
                    BillReminderEntity(title = "DESCO Electricity", billType = BillType.ELECTRICITY, amount = 2400.0, accountId = accId("Nagad"), dueDate = daysAgo(-4, 10), isRecurringMonthly = true),
                    BillReminderEntity(title = "Titas Gas Bill", billType = BillType.GAS, amount = 1080.0, accountId = accId("bKash"), dueDate = daysAgo(-6, 10), isRecurringMonthly = true)
                )
            )

            db.netWorthItemDao().insertAll(
                listOf(
                    NetWorthItemEntity(name = "BRAC Bank DPS", category = NetWorthCategory.BANK_DEPOSIT, isAsset = true, amount = 120000.0, notes = "Monthly ৳5,000 DPS"),
                    NetWorthItemEntity(name = "Sanchaypatra / Savings Certificate", category = NetWorthCategory.SAVINGS_INVESTMENT, isAsset = true, amount = 100000.0, notes = "Long-term reserve"),
                    NetWorthItemEntity(name = "Bike Installment Remaining", category = NetWorthCategory.LOAN, isAsset = false, amount = 45000.0, notes = "6 installments left")
                )
            )

            db.netWorthSnapshotDao().insertAll(
                listOf(
                    NetWorthSnapshotEntity(yearMonth = monthKey(2), totalAssets = 420000.0, totalLiabilities = 55000.0, netWorth = 365000.0, recordedAt = daysAgo(60, 12)),
                    NetWorthSnapshotEntity(yearMonth = monthKey(1), totalAssets = 445000.0, totalLiabilities = 50000.0, netWorth = 395000.0, recordedAt = daysAgo(30, 12))
                )
            )
        }
    }
}
