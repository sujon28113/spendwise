package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.FinanceRepository
import com.example.domain.*
import com.example.notifications.BillNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

data class AiChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis()
)

internal fun applyAiStreamError(
    messages: List<AiChatMessage>,
    assistantMsgId: Long,
    errorMessageId: Long,
    event: AiStreamEvent.Error
): List<AiChatMessage> {
    val partialResponse = event.partialResponse
    if (partialResponse.isNotBlank()) {
        val hasAssistantMessage = messages.any { it.id == assistantMsgId }
        val withPartialResponse = if (hasAssistantMessage) {
            messages.map {
                if (it.id == assistantMsgId) {
                    it.copy(text = partialResponse, isStreaming = false)
                } else {
                    it
                }
            }
        } else {
            messages + AiChatMessage(
                id = assistantMsgId,
                isUser = false,
                text = partialResponse
            )
        }
        return if (withPartialResponse.any { it.id == errorMessageId }) {
            withPartialResponse
        } else {
            withPartialResponse + AiChatMessage(
                id = errorMessageId,
                isUser = false,
                text = event.message,
                isError = true
            )
        }
    }

    return messages.filterNot { it.id == assistantMsgId } + AiChatMessage(
        id = assistantMsgId,
        isUser = false,
        text = event.message,
        isStreaming = false,
        isError = true
    )
}

data class SpendWiseUiState(
    val isLoaded: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val recurring: List<RecurringTransactionEntity> = emptyList(),
    val bills: List<BillReminderEntity> = emptyList(),
    val netWorthItems: List<NetWorthItemEntity> = emptyList(),
    val netWorthSnapshots: List<NetWorthSnapshotEntity> = emptyList(),
    val debtPeople: List<DebtPersonEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val snapshot: FinancialSnapshot? = null,
    val aiMessages: List<AiChatMessage> = emptyList(),
    val isAiThinking: Boolean = false,
    val statusBanner: String? = null,
    val goalCompletedBanner: String? = null,
    val driveBackup: DriveBackupSettings = DriveBackupSettings(),
    val remoteBackups: List<RemoteBackup> = emptyList()
)

class SpendWiseViewModel(application: Application) : AndroidViewModel(application) {

    private val db = SpendWiseDatabase.getInstance(application)
    private val repository = FinanceRepository(db)
    private val prefsRepo = UserPreferencesRepository(application)
    private val aiRepo: AiAssistantRepository = FirebaseAiAssistantRepository()

    private val aiMessagesFlow = MutableStateFlow<List<AiChatMessage>>(emptyList())
    private val aiThinkingFlow = MutableStateFlow(false)
    private val statusBannerFlow = MutableStateFlow<String?>(null)
    private val goalCompletedBannerFlow = MutableStateFlow<String?>(null)
    private val driveBackupFlow = MutableStateFlow(GoogleDriveBackup.settings(application))
    private val remoteBackupsFlow = MutableStateFlow<List<RemoteBackup>>(emptyList())
    private val driveBackupPrefs = application.getSharedPreferences("google_drive_backup", Context.MODE_PRIVATE)
    private val driveBackupPrefsListener =
        android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            driveBackupFlow.value = GoogleDriveBackup.settings(application)
        }

    private data class CoreBundle(
        val prefs: UserPreferences,
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val transactions: List<TransactionEntity>,
        val budgets: List<BudgetEntity>,
        val goals: List<SavingsGoalEntity>,
        val recurring: List<RecurringTransactionEntity>,
        val bills: List<BillReminderEntity>,
        val netWorthItems: List<NetWorthItemEntity>,
        val netWorthSnapshots: List<NetWorthSnapshotEntity>,
        val debtPeople: List<DebtPersonEntity>,
        val debts: List<DebtEntity>,
        val debtPayments: List<DebtPaymentEntity>
    )

    private val coreFlow: Flow<CoreBundle> = combine(
        prefsRepo.preferencesFlow,
        repository.accounts,
        repository.categories,
        repository.transactions,
        repository.budgets
    ) { prefs, accounts, categories, transactions, budgets ->
        CoreBundle(
            prefs = prefs,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            goals = emptyList(),
            recurring = emptyList(),
            bills = emptyList(),
            netWorthItems = emptyList(),
            netWorthSnapshots = emptyList(),
            debtPeople = emptyList(),
            debts = emptyList(),
            debtPayments = emptyList()
        )
    }.combine(
        combine(
            repository.goals,
            repository.recurringTransactions,
            repository.billReminders,
            repository.netWorthItems,
            repository.netWorthSnapshots,
            repository.debtPeople,
            repository.debts,
            repository.debtPayments
        ) { values ->
            values
        }
    ) { bundle, extras ->
        @Suppress("UNCHECKED_CAST")
        bundle.copy(
            goals = extras[0] as List<SavingsGoalEntity>,
            recurring = extras[1] as List<RecurringTransactionEntity>,
            bills = extras[2] as List<BillReminderEntity>,
            netWorthItems = extras[3] as List<NetWorthItemEntity>,
            netWorthSnapshots = extras[4] as List<NetWorthSnapshotEntity>,
            debtPeople = extras[5] as List<DebtPersonEntity>,
            debts = extras[6] as List<DebtEntity>,
            debtPayments = extras[7] as List<DebtPaymentEntity>
        )
    }

    private val baseUiState: StateFlow<SpendWiseUiState> = combine(
        coreFlow,
        aiMessagesFlow,
        aiThinkingFlow,
        statusBannerFlow,
        goalCompletedBannerFlow
    ) { bundle, aiMsgs, aiThinking, banner, goalBanner ->
        val snapshot = FinanceCalculator.buildSnapshot(
            accounts = bundle.accounts,
            categories = bundle.categories,
            transactions = bundle.transactions,
            budgets = bundle.budgets,
            goals = bundle.goals,
            netWorthItems = bundle.netWorthItems,
            firstDayOfMonth = bundle.prefs.firstDayOfMonth,
            alertT1 = bundle.prefs.budgetAlertThreshold1,
            alertT2 = bundle.prefs.budgetAlertThreshold2,
            currency = bundle.prefs.currency,
            debts = bundle.debts,
            debtPayments = bundle.debtPayments
        )
        SpendWiseUiState(
            isLoaded = true,
            preferences = bundle.prefs,
            accounts = bundle.accounts,
            categories = bundle.categories,
            transactions = bundle.transactions,
            budgets = bundle.budgets,
            goals = bundle.goals,
            recurring = bundle.recurring,
            bills = bundle.bills,
            netWorthItems = bundle.netWorthItems,
            netWorthSnapshots = bundle.netWorthSnapshots,
            debtPeople = bundle.debtPeople,
            debts = bundle.debts,
            debtPayments = bundle.debtPayments,
            snapshot = snapshot,
            aiMessages = aiMsgs,
            isAiThinking = aiThinking,
            statusBanner = banner,
            goalCompletedBanner = goalBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SpendWiseUiState()
    )

    val uiState: StateFlow<SpendWiseUiState> = combine(
        baseUiState,
        driveBackupFlow,
        remoteBackupsFlow
    ) { state, driveBackup, remoteBackups ->
        state.copy(driveBackup = driveBackup, remoteBackups = remoteBackups)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SpendWiseUiState(driveBackup = driveBackupFlow.value)
    )

    init {
        driveBackupPrefs.registerOnSharedPreferenceChangeListener(driveBackupPrefsListener)
        GoogleDriveBackup.runCatchUpIfNeeded(application)
        viewModelScope.launch {
            repository.initializeDatabase()
        }
        viewModelScope.launch {
            uiState
                .filter { it.isLoaded && it.snapshot != null }
                .map { state ->
                    val snap = state.snapshot!!
                    val nw = snap.netWorthSummary
                    val existing = state.netWorthSnapshots.firstOrNull { it.yearMonth == snap.yearMonth }
                    Triple(snap.yearMonth, nw, existing)
                }
                .distinctUntilChanged { old, new ->
                    old.first == new.first &&
                        abs(old.second.totalAssets - new.second.totalAssets) < 0.01 &&
                        abs(old.second.totalLiabilities - new.second.totalLiabilities) < 0.01 &&
                        old.third != null
                }
                .collect { (ym, nw, existing) ->
                    val hasActivity = nw.totalAssets > 0.0 || nw.totalLiabilities > 0.0
                    val differsFromSaved = existing == null ||
                        abs(existing.totalAssets - nw.totalAssets) >= 0.01 ||
                        abs(existing.totalLiabilities - nw.totalLiabilities) >= 0.01
                    if ((hasActivity || existing != null) && differsFromSaved) {
                        repository.recordNetWorthSnapshot(ym, nw.totalAssets, nw.totalLiabilities)
                    }
                }
        }
    }

    fun clearBanner() {
        statusBannerFlow.value = null
    }

    fun clearGoalBanner() {
        goalCompletedBannerFlow.value = null
    }

    fun showMessage(message: String) {
        statusBannerFlow.value = message
    }

    // --- Onboarding & Sample Data ---
    fun completeOnboarding(loadSample: Boolean) {
        viewModelScope.launch {
            if (loadSample) {
                repository.loadSampleData()
            }
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun loadSampleDataExplicitly() {
        viewModelScope.launch {
            repository.loadSampleData()
            statusBannerFlow.value = "Sample financial data loaded."
        }
    }

    // --- Transactions ---
    fun saveTransaction(
        existingId: Long? = null,
        type: TransactionType,
        amount: Double,
        title: String,
        categoryId: Long?,
        accountId: Long,
        toAccountId: Long?,
        timestamp: Long,
        notes: String,
        tags: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                if (existingId != null && existingId > 0L) {
                    repository.updateTransaction(
                        TransactionEntity(
                            id = existingId,
                            type = type,
                            amount = amount,
                            title = title,
                            categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                            accountId = accountId,
                            toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                            timestamp = timestamp,
                            notes = notes.trim(),
                            tags = tags.trim()
                        )
                    )
                    statusBannerFlow.value = "Transaction updated."
                    onDone(true)
                } else {
                    val inserted = repository.addTransaction(
                        TransactionEntity(
                            type = type,
                            amount = amount,
                            title = title,
                            categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                            accountId = accountId,
                            toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                            timestamp = timestamp,
                            notes = notes.trim(),
                            tags = tags.trim()
                        )
                    )
                    if (inserted == null) {
                        statusBannerFlow.value = "Duplicate entry prevented."
                        onDone(false)
                    } else {
                        statusBannerFlow.value = "${type.label} saved."
                        onDone(true)
                    }
                }
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to save transaction."
                onDone(false)
            }
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
            statusBannerFlow.value = "Transaction deleted."
        }
    }

    // --- Accounts ---
    fun saveAccount(account: AccountEntity) {
        viewModelScope.launch {
            if (account.id == 0L) {
                repository.addAccount(account)
                statusBannerFlow.value = "${account.name} added."
            } else {
                repository.updateAccount(account)
                statusBannerFlow.value = "${account.name} updated."
            }
        }
    }

    fun toggleArchiveAccount(account: AccountEntity) {
        viewModelScope.launch {
            val next = !account.isArchived
            repository.updateAccount(account.copy(isArchived = next))
            statusBannerFlow.value = if (next) "${account.name} archived." else "${account.name} restored."
        }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch {
            repository.deleteAccount(account)
            statusBannerFlow.value = "${account.name} removed."
        }
    }

    // --- Categories ---
    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch {
            if (category.id == 0L) {
                repository.addCategory(category)
                statusBannerFlow.value = "Category '${category.name}' added."
            } else {
                repository.updateCategory(category)
                statusBannerFlow.value = "Category updated."
            }
        }
    }

    fun deleteCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCategory(category)
            statusBannerFlow.value = "Category deleted."
        }
    }

    // --- Budgets ---
    fun saveBudget(
        categoryId: Long?,
        amount: Double,
        carryForward: Boolean,
        alertT1: Int,
        alertT2: Int
    ) {
        viewModelScope.launch {
            val ym = uiState.value.snapshot?.yearMonth
                ?: FinanceCalculator.currentCycleRange(uiState.value.preferences.firstDayOfMonth).first
            val existing = uiState.value.budgets.firstOrNull { it.yearMonth == ym && it.categoryId == categoryId }
            repository.upsertBudget(
                BudgetEntity(
                    id = existing?.id ?: 0L,
                    yearMonth = ym,
                    categoryId = categoryId,
                    allocatedAmount = amount,
                    carryForwardEnabled = carryForward,
                    carryForwardAmount = existing?.carryForwardAmount ?: 0.0,
                    alertThreshold1 = alertT1,
                    alertThreshold2 = alertT2
                )
            )
            statusBannerFlow.value = "Budget saved."
        }
    }

    fun deleteBudget(budget: BudgetEntity) {
        viewModelScope.launch {
            repository.deleteBudget(budget)
            statusBannerFlow.value = "Budget removed."
        }
    }

    // --- Savings Goals ---
    fun saveGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            if (goal.id == 0L) {
                repository.addGoal(goal)
                statusBannerFlow.value = "Goal '${goal.name}' created."
            } else {
                repository.updateGoal(goal)
                statusBannerFlow.value = "Goal updated."
            }
        }
    }

    fun deleteGoal(goal: SavingsGoalEntity) {
        viewModelScope.launch {
            repository.deleteGoal(goal)
            statusBannerFlow.value = "Goal deleted."
        }
    }

    fun contributeToGoal(goal: SavingsGoalEntity, accountId: Long, amount: Double, note: String = "") {
        viewModelScope.launch {
            try {
                val willComplete = (goal.savedAmount + amount) >= goal.targetAmount && !goal.isCompleted
                repository.contributeToGoal(goal.id, accountId, amount, note)
                if (willComplete) {
                    goalCompletedBannerFlow.value = "${goal.name} target reached!"
                    if (uiState.value.preferences.notificationsEnabled) {
                        val formattedTarget = CurrencyFormatter.format(goal.targetAmount, uiState.value.preferences.currency)
                        BillNotificationHelper.notifyGoalCompleted(getApplication(), goal.id, goal.name, formattedTarget)
                    }
                } else {
                    statusBannerFlow.value = "Added to ${goal.name}."
                }
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to contribute."
            }
        }
    }

    fun withdrawFromGoal(goal: SavingsGoalEntity, accountId: Long, amount: Double, note: String = "") {
        viewModelScope.launch {
            try {
                repository.withdrawFromGoal(goal.id, accountId, amount, note)
                statusBannerFlow.value = "Withdrawn from ${goal.name}."
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to withdraw."
            }
        }
    }

    // --- Recurring & Subscriptions ---
    fun saveRecurring(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            if (item.id == 0L) {
                repository.addRecurring(item)
                statusBannerFlow.value = "Schedule saved."
            } else {
                repository.updateRecurring(item)
                statusBannerFlow.value = "Schedule updated."
            }
        }
    }

    fun deleteRecurring(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            repository.deleteRecurring(item)
            statusBannerFlow.value = "Schedule removed."
        }
    }

    fun confirmRecurringPayment(item: RecurringTransactionEntity) {
        viewModelScope.launch {
            val recorded = repository.recordRecurringPayment(item)
            statusBannerFlow.value = if (recorded) {
                "Recorded '${item.title}' and updated next due date."
            } else {
                "Duplicate payment prevented."
            }
        }
    }

    // --- Bill Reminders ---
    fun saveBillReminder(context: Context, bill: BillReminderEntity) {
        viewModelScope.launch {
            val id = if (bill.id == 0L) repository.addBillReminder(bill) else {
                repository.updateBillReminder(bill)
                bill.id
            }
            if (uiState.value.preferences.notificationsEnabled && !bill.isPaid) {
                val formatted = CurrencyFormatter.format(bill.amount, uiState.value.preferences.currency)
                BillNotificationHelper.scheduleBillReminder(context, bill.copy(id = id), formatted)
            }
            statusBannerFlow.value = "Bill reminder saved."
        }
    }

    fun deleteBillReminder(context: Context, bill: BillReminderEntity) {
        viewModelScope.launch {
            BillNotificationHelper.cancelBillReminder(context, bill.id)
            repository.deleteBillReminder(bill)
            statusBannerFlow.value = "Bill reminder removed."
        }
    }

    fun markBillPaid(context: Context, bill: BillReminderEntity, recordExpense: Boolean, accountId: Long?) {
        viewModelScope.launch {
            BillNotificationHelper.cancelBillReminder(context, bill.id)
            val catId = uiState.value.categories.firstOrNull {
                it.type == CategoryType.EXPENSE && when (bill.billType) {
                    BillType.RENT -> it.name.contains("Rent", true)
                    BillType.INTERNET, BillType.MOBILE_RECHARGE -> it.name.contains("Internet", true)
                    else -> it.name.contains("Utilities", true)
                }
            }?.id
            repository.markBillPaid(bill, recordExpense, accountId, catId)
            statusBannerFlow.value = "Marked '${bill.title}' as paid."
        }
    }

    // --- Net Worth ---
    fun saveNetWorthItem(item: NetWorthItemEntity) {
        viewModelScope.launch {
            repository.upsertNetWorthItem(item)
            statusBannerFlow.value = if (item.isAsset) "Asset '${item.name}' saved." else "Liability '${item.name}' saved."
        }
    }

    fun deleteNetWorthItem(item: NetWorthItemEntity) {
        viewModelScope.launch {
            repository.deleteNetWorthItem(item)
            statusBannerFlow.value = "${item.name} removed."
        }
    }

    fun saveDebt(
        debt: DebtEntity,
        personName: String,
        personNote: String = "",
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.saveDebt(debt, personName, personNote)
                statusBannerFlow.value = "Debt saved."
                onDone(true)
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to save debt."
                onDone(false)
            }
        }
    }

    fun deleteDebt(debt: DebtEntity) {
        viewModelScope.launch {
            try {
                repository.deleteDebt(debt)
                statusBannerFlow.value = "Debt deleted."
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to delete debt."
            }
        }
    }

    fun saveDebtPayment(payment: DebtPaymentEntity, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.addDebtPayment(payment)
                statusBannerFlow.value = "Payment recorded."
                onDone(true)
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to record payment."
                onDone(false)
            }
        }
    }

    fun updateDebtPayment(payment: DebtPaymentEntity, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.updateDebtPayment(payment)
                statusBannerFlow.value = "Payment updated."
                onDone(true)
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to update payment."
                onDone(false)
            }
        }
    }

    fun deleteDebtPayment(payment: DebtPaymentEntity) {
        viewModelScope.launch {
            try {
                repository.deleteDebtPayment(payment)
                statusBannerFlow.value = "Payment removed."
            } catch (e: Exception) {
                statusBannerFlow.value = e.message ?: "Unable to remove payment."
            }
        }
    }

    fun captureNetWorthSnapshot() {
        viewModelScope.launch {
            val snap = uiState.value.snapshot ?: return@launch
            val nw = snap.netWorthSummary
            repository.recordNetWorthSnapshot(snap.yearMonth, nw.totalAssets, nw.totalLiabilities)
            statusBannerFlow.value = "Net worth snapshot updated for ${snap.yearMonth}."
        }
    }

    // --- AI Assistant (Live Gemini Streaming via Firebase AI Logic) ---
    fun askAi(question: String) {
        val trimmed = question.trim()
        if (trimmed.isBlank() || aiThinkingFlow.value) return
        val currentState = uiState.value
        val snapshot = currentState.snapshot ?: return
        val currency = currentState.preferences.currency

        val history = aiMessagesFlow.value
            .filter { !it.isError && !it.isStreaming && it.text.isNotBlank() }
            .map { AiConversationTurn(isUser = it.isUser, text = it.text) }

        val userMsg = AiChatMessage(isUser = true, text = trimmed)
        val assistantMsgId = System.nanoTime() + 1L
        aiMessagesFlow.value = aiMessagesFlow.value + userMsg
        aiThinkingFlow.value = true

        viewModelScope.launch {
            try {
                aiRepo.streamAnswer(
                    question = trimmed,
                    history = history,
                    snapshot = snapshot,
                    recentTransactions = currentState.transactions,
                    goals = currentState.goals,
                    recurring = currentState.recurring,
                    bills = currentState.bills,
                    currency = currency
                ).collect { event ->
                    when (event) {
                        is AiStreamEvent.Loading -> {
                            aiThinkingFlow.value = true
                        }
                        is AiStreamEvent.Streaming -> {
                            val existing = aiMessagesFlow.value.any { it.id == assistantMsgId }
                            aiMessagesFlow.value = if (existing) {
                                aiMessagesFlow.value.map {
                                    if (it.id == assistantMsgId) it.copy(text = event.accumulatedText, isStreaming = true)
                                    else it
                                }
                            } else {
                                aiMessagesFlow.value + AiChatMessage(
                                    id = assistantMsgId,
                                    isUser = false,
                                    text = event.accumulatedText,
                                    isStreaming = true
                                )
                            }
                        }
                        is AiStreamEvent.Success -> {
                            val existing = aiMessagesFlow.value.any { it.id == assistantMsgId }
                            aiMessagesFlow.value = if (existing) {
                                aiMessagesFlow.value.map {
                                    if (it.id == assistantMsgId) it.copy(text = event.fullText, isStreaming = false)
                                    else it
                                }
                            } else {
                                aiMessagesFlow.value + AiChatMessage(
                                    id = assistantMsgId,
                                    isUser = false,
                                    text = event.fullText,
                                    isStreaming = false
                                )
                            }
                            aiThinkingFlow.value = false
                        }
                        is AiStreamEvent.Error -> {
                            aiMessagesFlow.value = applyAiStreamError(
                                messages = aiMessagesFlow.value,
                                assistantMsgId = assistantMsgId,
                                errorMessageId = assistantMsgId xor Long.MIN_VALUE,
                                event = event
                            )
                            aiThinkingFlow.value = false
                        }
                    }
                }
            } finally {
                aiThinkingFlow.value = false
            }
        }
    }

    fun clearAiChat() {
        aiMessagesFlow.value = emptyList()
    }

    // --- Export / Backup / Restore ---
    fun exportCsv(
        context: Context,
        uri: Uri,
        transactionsOverride: List<TransactionEntity>? = null,
        summaryTitle: String? = null,
        incomeTotal: Double? = null,
        expenseTotal: Double? = null
    ) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                val txList = transactionsOverride ?: state.transactions
                withContext(Dispatchers.IO) {
                    ExportAndBackupService.exportCsv(
                        context = context,
                        uri = uri,
                        transactions = txList,
                        accounts = state.accounts,
                        categories = state.categories,
                        currency = state.preferences.currency,
                        summaryTitle = summaryTitle,
                        incomeTotal = incomeTotal,
                        expenseTotal = expenseTotal,
                        netSavings = if (incomeTotal != null && expenseTotal != null) incomeTotal - expenseTotal else null,
                        netWorth = state.snapshot?.netWorthSummary?.netWorth
                    )
                }
                statusBannerFlow.value = "CSV exported successfully."
            } catch (e: Exception) {
                statusBannerFlow.value = "CSV export failed: ${e.message}"
            }
        }
    }

    fun exportPdfReport(
        context: Context,
        uri: Uri,
        periodTitle: String,
        transactionsOverride: List<TransactionEntity>? = null,
        periodIncome: Double? = null,
        periodExpense: Double? = null,
        periodBreakdown: List<CategoryBreakdownItem>? = null,
        isYearlyReport: Boolean = false
    ) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                val snap = state.snapshot ?: return@launch
                withContext(Dispatchers.IO) {
                    ExportAndBackupService.exportMonthlyPdfReport(
                        context = context,
                        uri = uri,
                        periodTitle = periodTitle,
                        snapshot = snap,
                        transactions = transactionsOverride ?: state.transactions,
                        accounts = state.accounts,
                        categories = state.categories,
                        currency = state.preferences.currency,
                        periodIncome = periodIncome ?: snap.monthlyIncome,
                        periodExpense = periodExpense ?: snap.monthlyExpense,
                        periodBreakdown = periodBreakdown ?: snap.categoryBreakdown,
                        isYearlyReport = isYearlyReport
                    )
                }
                statusBannerFlow.value = "PDF report exported."
            } catch (e: Exception) {
                statusBannerFlow.value = "PDF export failed: ${e.message}"
            }
        }
    }

    fun exportBackup(context: Context, uri: Uri, passphrase: String?) {
        viewModelScope.launch {
            try {
                val data = withContext(Dispatchers.IO) { repository.getSnapshotData() }
                withContext(Dispatchers.IO) {
                    ExportAndBackupService.exportJsonBackup(context, uri, data, passphrase)
                }
                statusBannerFlow.value = if (passphrase.isNullOrBlank()) "Backup saved." else "Encrypted backup saved."
            } catch (e: Exception) {
                statusBannerFlow.value = "Backup failed: ${e.message}"
            }
        }
    }

    fun importBackup(context: Context, uri: Uri, passphrase: String?) {
        viewModelScope.launch {
            try {
                val restored = withContext(Dispatchers.IO) {
                    ExportAndBackupService.importJsonBackup(context, uri, passphrase)
                }
                val current = withContext(Dispatchers.IO) { repository.getSnapshotData() }
                BackupRestoreSafety.restoreAfterConfirmation(
                    confirmed = true,
                    current = current,
                    replacement = restored,
                    safetyCopy = safetyCopyFile("manual")
                ) { repository.restoreSnapshot(it) }
                statusBannerFlow.value = "Backup restored (${restored.transactions.size} transactions)."
            } catch (e: Exception) {
                statusBannerFlow.value = "Restore failed: ${e.message}"
            }
        }
    }

    fun connectGoogleDrive(email: String?) {
        GoogleDriveBackup.connected(getApplication(), email)
        GoogleDriveBackup.schedule(getApplication())
        statusBannerFlow.value = "Google Drive connected."
    }

    fun googleDriveAuthorizationFailed(message: String) {
        GoogleDriveBackup.recordInteractiveFailure(getApplication(), message)
    }

    fun disconnectGoogleDrive() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                runCatching { GoogleDriveBackup.revokeAccess(getApplication()) }
                GoogleDriveBackup.disconnect(getApplication())
            }
            remoteBackupsFlow.value = emptyList()
            statusBannerFlow.value = "Google Drive disconnected."
        }
    }

    fun setGoogleDriveBackupSettings(automatic: Boolean, hour: Int, minute: Int, wifiOnly: Boolean) {
        GoogleDriveBackup.updateSettings(getApplication(), automatic, hour, minute, wifiOnly)
    }

    fun backupToGoogleDriveNow() {
        GoogleDriveBackup.runNow(getApplication())
        statusBannerFlow.value = "Google Drive backup started."
    }

    fun retryGoogleDriveBackup() = backupToGoogleDriveNow()

    fun loadGoogleDriveBackups() {
        viewModelScope.launch {
            try {
                remoteBackupsFlow.value = withContext(Dispatchers.IO) {
                    GoogleDriveBackup.listBackups(getApplication())
                }
            } catch (e: Exception) {
                statusBannerFlow.value = if (e is ReconnectRequiredException) {
                    "Reconnect needed"
                } else {
                    "Could not load Google Drive backups: ${e.message}"
                }
            }
        }
    }

    fun restoreGoogleDriveBackup(backup: RemoteBackup) {
        viewModelScope.launch {
            try {
                val restored = withContext(Dispatchers.IO) {
                    ExportAndBackupService.deserializeSnapshot(
                        GoogleDriveBackup.restore(getApplication(), backup.id)
                    )
                }
                val current = withContext(Dispatchers.IO) { repository.getSnapshotData() }
                BackupRestoreSafety.restoreAfterConfirmation(
                    confirmed = true,
                    current = current,
                    replacement = restored,
                    safetyCopy = safetyCopyFile("drive")
                ) { repository.restoreSnapshot(it) }
                statusBannerFlow.value = "Google Drive backup restored (${restored.transactions.size} transactions)."
            } catch (e: Exception) {
                statusBannerFlow.value = "Restore failed: ${e.message}"
            }
        }
    }

    private fun safetyCopyFile(kind: String): File {
        val copies = File(getApplication<Application>().filesDir, "restore-safety-copies")
        return File(copies, "SpendWise_${kind}_before_restore_${System.currentTimeMillis()}.json")
    }

    // --- Settings ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setCurrencyCode(code: String) = viewModelScope.launch { prefsRepo.setCurrencyCode(code) }
    fun setLanguageCode(code: String) = viewModelScope.launch { prefsRepo.setLanguageCode(code) }
    fun setFirstDayOfMonth(day: Int) = viewModelScope.launch { prefsRepo.setFirstDayOfMonth(day) }
    fun setNotificationsEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setNotificationsEnabled(enabled) }
    fun setBudgetAlertThresholds(t1: Int, t2: Int) = viewModelScope.launch { prefsRepo.setBudgetAlertThresholds(t1, t2) }
    fun setAppLock(enabled: Boolean, useDeviceCredential: Boolean = true) = viewModelScope.launch {
        prefsRepo.setAppLock(enabled, useDeviceCredential)
    }
    fun setAppPin(pin: String) = viewModelScope.launch { prefsRepo.setAppPin(pin) }
    fun setHideBalances(hide: Boolean) = viewModelScope.launch { prefsRepo.setHideBalances(hide) }
    fun setAiConsent(consent: Boolean) = viewModelScope.launch { prefsRepo.setAiConsent(consent) }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            prefsRepo.resetPreferences()
            aiMessagesFlow.value = emptyList()
            statusBannerFlow.value = "All financial data reset."
        }
    }

    override fun onCleared() {
        driveBackupPrefs.unregisterOnSharedPreferenceChangeListener(driveBackupPrefsListener)
        super.onCleared()
    }
}
