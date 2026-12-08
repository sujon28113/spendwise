package com.example.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.screens.*
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.SpendWiseDimens
import com.example.ui.theme.SpendWiseTheme

private enum class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TRANSACTIONS("transactions", "Transactions", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_transactions"),
    BUDGET("budget", "Budget", Icons.Filled.PieChart, Icons.Outlined.PieChart, "nav_budget"),
    GOALS("goals", "Goals", Icons.Filled.Flag, Icons.Outlined.Flag, "nav_goals"),
    MORE("more", "More", Icons.Filled.GridView, Icons.Outlined.GridView, "nav_more")
}

@Composable
fun SpendWiseApp(
    viewModel: SpendWiseViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearBanner()
        }
    }
    var isUnlocked by remember { mutableStateOf(false) }

    SpendWiseTheme(themeMode = state.preferences.themeMode) {
        if (!state.isLoaded) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.5.dp)
            }
            return@SpendWiseTheme
        }

        if (!state.preferences.onboardingCompleted) {
            OnboardingScreen(
                onStartFresh = { viewModel.completeOnboarding(loadSample = false) },
                onStartWithSampleData = { viewModel.completeOnboarding(loadSample = true) }
            )
            return@SpendWiseTheme
        }

        if (state.preferences.appLockEnabled && !isUnlocked) {
            AppLockOverlay(
                preferences = state.preferences,
                onUnlocked = { isUnlocked = true }
            )
            return@SpendWiseTheme
        }

        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination
        val currentRoute = currentDestination?.route
        val isPrimaryTab = BottomTab.entries.any { it.route == currentRoute }

        var showQuickAdd by remember { mutableStateOf(false) }
        var quickAddInitialType by remember { mutableStateOf<TransactionType?>(null) }
        var editingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
        var inspectingTransaction by remember { mutableStateOf<TransactionEntity?>(null) }
        var pendingDeleteFromDetail by remember { mutableStateOf<TransactionEntity?>(null) }

        if (inspectingTransaction != null) {
            val tx = inspectingTransaction!!
            val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
            val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
            val goalMap = remember(state.goals) { state.goals.associateBy { it.id } }
            TransactionDetailSheet(
                tx = tx,
                category = tx.categoryId?.let { catMap[it] },
                categories = state.categories,
                accountName = accMap[tx.accountId]?.name ?: "Account",
                toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                goalName = tx.goalId?.let { goalMap[it]?.name },
                currency = state.preferences.currency,
                hide = state.preferences.hideBalances,
                onDismiss = { inspectingTransaction = null },
                onEdit = {
                    inspectingTransaction = null
                    editingTransaction = tx
                },
                onDelete = {
                    inspectingTransaction = null
                    pendingDeleteFromDetail = tx
                }
            )
        }

        if (pendingDeleteFromDetail != null) {
            val delTx = pendingDeleteFromDetail!!
            val semantic = LocalSpendWiseColors.current
            AlertDialog(
                onDismissRequest = { pendingDeleteFromDetail = null },
                title = { Text("Delete Transaction?") },
                text = {
                    Text("Remove '${delTx.title}' (${CurrencyFormatter.format(delTx.amount, state.preferences.currency)})? Account balances will be recalculated.")
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.deleteTransaction(delTx)
                        pendingDeleteFromDetail = null
                    }) {
                        Text("Delete", color = semantic.negative)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteFromDetail = null }) { Text("Cancel") }
                }
            )
        }

        if (showQuickAdd || editingTransaction != null) {
            QuickAddTransactionSheet(
                accounts = state.accounts,
                categories = state.categories,
                recentTransactions = state.transactions,
                currency = state.preferences.currency,
                editingTransaction = editingTransaction,
                initialType = quickAddInitialType,
                onDismiss = {
                    showQuickAdd = false
                    quickAddInitialType = null
                    editingTransaction = null
                },
                onSave = { existingId, type, amount, title, catId, accId, toAccId, timestamp, notes, tags ->
                    viewModel.saveTransaction(
                        existingId = existingId,
                        type = type,
                        amount = amount,
                        title = title,
                        categoryId = catId,
                        accountId = accId,
                        toAccountId = toAccId,
                        timestamp = timestamp,
                        notes = notes,
                        tags = tags
                    ) { success ->
                        if (success) {
                            showQuickAdd = false
                            quickAddInitialType = null
                            editingTransaction = null
                        }
                    }
                }
            )
        }

        fun navigateToTab(route: String) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail && isPrimaryTab) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                    ) {
                        Spacer(Modifier.height(12.dp))
                        BottomTab.entries.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = {
                        SnackbarHost(snackbarHostState) { snackbarData ->
                            Snackbar(
                                snackbarData = snackbarData,
                                shape = CircleShape,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    contentWindowInsets = if (isPrimaryTab) {
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    } else {
                        WindowInsets(0, 0, 0, 0)
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = BottomTab.HOME.route,
                            modifier = Modifier
                                .widthIn(max = 840.dp)
                                .align(Alignment.TopCenter)
                                .fillMaxSize(),
                            enterTransition = { fadeIn(animationSpec = tween(200, easing = LinearOutSlowInEasing)) },
                            exitTransition = { fadeOut(animationSpec = tween(180, easing = LinearOutSlowInEasing)) },
                            popEnterTransition = { fadeIn(animationSpec = tween(200, easing = LinearOutSlowInEasing)) },
                            popExitTransition = { fadeOut(animationSpec = tween(180, easing = LinearOutSlowInEasing)) }
                        ) {
                            composable(BottomTab.HOME.route) {
                                HomeDashboardScreen(
                                    state = state,
                                    onToggleHideBalances = viewModel::setHideBalances,
                                    onOpenQuickAdd = {
                                        quickAddInitialType = null
                                        showQuickAdd = true
                                    },
                                    onOpenAiAssistant = {
                                        navController.navigate(MoreRoutes.AI_ASSISTANT) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenAllTransactions = { navigateToTab(BottomTab.TRANSACTIONS.route) },
                                    onOpenBudget = { navigateToTab(BottomTab.BUDGET.route) },
                                    onOpenAnalytics = { navController.navigate(MoreRoutes.ANALYTICS) },
                                    onInspectTransaction = { inspectingTransaction = it }
                                )
                            }
                            composable(BottomTab.TRANSACTIONS.route) {
                                TransactionsScreen(
                                    state = state,
                                    onEditTransaction = { editingTransaction = it },
                                    onDeleteTransaction = viewModel::deleteTransaction,
                                    onQuickAdd = {
                                        quickAddInitialType = null
                                        showQuickAdd = true
                                    }
                                )
                            }
                            composable(BottomTab.BUDGET.route) {
                                BudgetScreen(
                                    state = state,
                                    onSaveBudget = viewModel::saveBudget,
                                    onDeleteBudget = viewModel::deleteBudget
                                )
                            }
                            composable(BottomTab.GOALS.route) {
                                GoalsScreen(
                                    state = state,
                                    onSaveGoal = viewModel::saveGoal,
                                    onDeleteGoal = viewModel::deleteGoal,
                                    onContribute = viewModel::contributeToGoal,
                                    onWithdraw = viewModel::withdrawFromGoal,
                                    onDismissGoalBanner = viewModel::clearGoalBanner
                                )
                            }
                            composable(BottomTab.MORE.route) {
                                MoreHubScreen(
                                    onNavigate = { route ->
                                        if (route == MoreRoutes.GOALS) {
                                            navigateToTab(BottomTab.GOALS.route)
                                        } else {
                                            navController.navigate(route)
                                        }
                                    }
                                )
                            }
                            composable(MoreRoutes.ANALYTICS) {
                                AnalyticsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(MoreRoutes.CALENDAR) {
                                CalendarScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onEditTransaction = { inspectingTransaction = it },
                                    onConfirmRecurring = viewModel::confirmRecurringPayment,
                                    onMarkBillPaid = viewModel::markBillPaid
                                )
                            }
                            composable(MoreRoutes.NET_WORTH) {
                                NetWorthScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveItem = viewModel::saveNetWorthItem,
                                    onDeleteItem = viewModel::deleteNetWorthItem,
                                    onCaptureSnapshot = viewModel::captureNetWorthSnapshot
                                )
                            }
                            composable(MoreRoutes.ACCOUNTS) {
                                AccountsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveAccount = viewModel::saveAccount,
                                    onToggleArchiveAccount = viewModel::toggleArchiveAccount,
                                    onDeleteAccount = viewModel::deleteAccount,
                                    onQuickTransfer = {
                                        quickAddInitialType = TransactionType.TRANSFER
                                        showQuickAdd = true
                                    },
                                    onEditTransaction = { inspectingTransaction = it }
                                )
                            }
                            composable(MoreRoutes.CATEGORIES) {
                                CategoriesScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveCategory = viewModel::saveCategory,
                                    onDeleteCategory = viewModel::deleteCategory
                                )
                            }
                            composable(MoreRoutes.LENDING) {
                                LendBorrowScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveDebt = { debt, personName, note, done ->
                                        viewModel.saveDebt(debt, personName, note, done)
                                    },
                                    onDeleteDebt = viewModel::deleteDebt,
                                    onSavePayment = { payment, done ->
                                        if (payment.id == 0L) viewModel.saveDebtPayment(payment, done)
                                        else viewModel.updateDebtPayment(payment, done)
                                    },
                                    onDeletePayment = viewModel::deleteDebtPayment
                                )
                            }
                            composable(MoreRoutes.RECURRING) {
                                RecurringScreen(
                                    state = state,
                                    initialTab = 0,
                                    onBack = { navController.popBackStack() },
                                    onSaveRecurring = viewModel::saveRecurring,
                                    onDeleteRecurring = viewModel::deleteRecurring,
                                    onConfirmPayment = viewModel::confirmRecurringPayment
                                )
                            }
                            composable(MoreRoutes.SUBSCRIPTIONS) {
                                RecurringScreen(
                                    state = state,
                                    initialTab = 1,
                                    onBack = { navController.popBackStack() },
                                    onSaveRecurring = viewModel::saveRecurring,
                                    onDeleteRecurring = viewModel::deleteRecurring,
                                    onConfirmPayment = viewModel::confirmRecurringPayment
                                )
                            }
                            composable(MoreRoutes.BILLS) {
                                BillsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onSaveBill = viewModel::saveBillReminder,
                                    onDeleteBill = viewModel::deleteBillReminder,
                                    onMarkPaid = viewModel::markBillPaid
                                )
                            }
                            composable(MoreRoutes.AI_ASSISTANT) {
                                AiAssistantScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onToggleConsent = viewModel::setAiConsent,
                                    onAskQuestion = viewModel::askAi,
                                    onClearChat = viewModel::clearAiChat
                                )
                            }
                            composable(MoreRoutes.PURCHASE_CALC) {
                                PurchaseCalculatorScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() }
                                )
                            }
                            composable(MoreRoutes.REPORTS) {
                                ReportsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onExportCsv = viewModel::exportCsv,
                                    onExportPdf = viewModel::exportPdfReport
                                )
                            }
                            composable(MoreRoutes.SETTINGS) {
                                SettingsScreen(
                                    state = state,
                                    initialSection = null,
                                    onBack = { navController.popBackStack() },
                                    onThemeMode = viewModel::setThemeMode,
                                    onCurrency = viewModel::setCurrencyCode,
                                    onLanguage = viewModel::setLanguageCode,
                                    onFirstDayOfMonth = viewModel::setFirstDayOfMonth,
                                    onNotifications = viewModel::setNotificationsEnabled,
                                    onHideBalances = viewModel::setHideBalances,
                                    onAppLockToggle = { enabled -> viewModel.setAppLock(enabled, useDeviceCredential = state.preferences.pinHash.isEmpty()) },
                                    onSetPin = viewModel::setAppPin,
                                    onExportBackup = viewModel::exportBackup,
                                    onImportBackup = viewModel::importBackup,
                                    onDriveConnected = viewModel::connectGoogleDrive,
                                    onDriveAuthFailure = viewModel::googleDriveAuthorizationFailed,
                                    onDriveDisconnected = viewModel::disconnectGoogleDrive,
                                    onDriveSettings = viewModel::setGoogleDriveBackupSettings,
                                    onDriveBackupNow = viewModel::backupToGoogleDriveNow,
                                    onLoadDriveBackups = viewModel::loadGoogleDriveBackups,
                                    onRestoreDriveBackup = viewModel::restoreGoogleDriveBackup,
                                    onRetryDriveBackup = viewModel::retryGoogleDriveBackup,
                                    onLoadSampleData = viewModel::loadSampleDataExplicitly,
                                    onResetAll = viewModel::resetAllData
                                )
                            }
                            composable(MoreRoutes.SECURITY) {
                                SettingsScreen(
                                    state = state,
                                    initialSection = "security",
                                    onBack = { navController.popBackStack() },
                                    onThemeMode = viewModel::setThemeMode,
                                    onCurrency = viewModel::setCurrencyCode,
                                    onLanguage = viewModel::setLanguageCode,
                                    onFirstDayOfMonth = viewModel::setFirstDayOfMonth,
                                    onNotifications = viewModel::setNotificationsEnabled,
                                    onHideBalances = viewModel::setHideBalances,
                                    onAppLockToggle = { enabled -> viewModel.setAppLock(enabled, useDeviceCredential = state.preferences.pinHash.isEmpty()) },
                                    onSetPin = viewModel::setAppPin,
                                    onExportBackup = viewModel::exportBackup,
                                    onImportBackup = viewModel::importBackup,
                                    onDriveConnected = viewModel::connectGoogleDrive,
                                    onDriveAuthFailure = viewModel::googleDriveAuthorizationFailed,
                                    onDriveDisconnected = viewModel::disconnectGoogleDrive,
                                    onDriveSettings = viewModel::setGoogleDriveBackupSettings,
                                    onDriveBackupNow = viewModel::backupToGoogleDriveNow,
                                    onLoadDriveBackups = viewModel::loadGoogleDriveBackups,
                                    onRestoreDriveBackup = viewModel::restoreGoogleDriveBackup,
                                    onRetryDriveBackup = viewModel::retryGoogleDriveBackup,
                                    onLoadSampleData = viewModel::loadSampleDataExplicitly,
                                    onResetAll = viewModel::resetAllData
                                )
                            }
                            composable(MoreRoutes.BACKUP) {
                                SettingsScreen(
                                    state = state,
                                    initialSection = "backup",
                                    onBack = { navController.popBackStack() },
                                    onThemeMode = viewModel::setThemeMode,
                                    onCurrency = viewModel::setCurrencyCode,
                                    onLanguage = viewModel::setLanguageCode,
                                    onFirstDayOfMonth = viewModel::setFirstDayOfMonth,
                                    onNotifications = viewModel::setNotificationsEnabled,
                                    onHideBalances = viewModel::setHideBalances,
                                    onAppLockToggle = { enabled -> viewModel.setAppLock(enabled, useDeviceCredential = state.preferences.pinHash.isEmpty()) },
                                    onSetPin = viewModel::setAppPin,
                                    onExportBackup = viewModel::exportBackup,
                                    onImportBackup = viewModel::importBackup,
                                    onDriveConnected = viewModel::connectGoogleDrive,
                                    onDriveAuthFailure = viewModel::googleDriveAuthorizationFailed,
                                    onDriveDisconnected = viewModel::disconnectGoogleDrive,
                                    onDriveSettings = viewModel::setGoogleDriveBackupSettings,
                                    onDriveBackupNow = viewModel::backupToGoogleDriveNow,
                                    onLoadDriveBackups = viewModel::loadGoogleDriveBackups,
                                    onRestoreDriveBackup = viewModel::restoreGoogleDriveBackup,
                                    onRetryDriveBackup = viewModel::retryGoogleDriveBackup,
                                    onLoadSampleData = viewModel::loadSampleDataExplicitly,
                                    onResetAll = viewModel::resetAllData
                                )
                            }
                        }

                        if (!useRail && isPrimaryTab) {
                            ObsidianBottomBar(
                                tabs = BottomTab.entries,
                                isSelected = { tab ->
                                    currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                },
                                onSelect = { tab -> navigateToTab(tab.route) },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }

                DismissKeyboardOnBack()
            }
        }
    }
}

@Composable
private fun ObsidianBottomBar(
    tabs: List<BottomTab>,
    isSelected: (BottomTab) -> Boolean,
    onSelect: (BottomTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = Color(0xFF141414)
    val pillBg = Color(0xFF2A2A2A)
    val activeColor = Color.White
    val mutedColor = Color(0xFF8E8E93)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(bg)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(SpendWiseDimens.BottomNavHeight)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = isSelected(tab)
                val tabWeight by animateFloatAsState(
                    targetValue = if (selected) 1.4f else 1f,
                    animationSpec = tween(200, easing = LinearOutSlowInEasing),
                    label = "bottom_nav_weight_${tab.route}"
                )
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(tabWeight)
                        .height(SpendWiseDimens.SelectedNavHeight)
                        .then(
                            if (selected) Modifier.requiredWidthIn(min = 104.dp)
                            else if (tab == BottomTab.TRANSACTIONS) Modifier.requiredWidthIn(min = 68.dp)
                            else Modifier
                        )
                        .then(if (selected) Modifier.clip(CircleShape) else Modifier)
                        .background(if (selected) pillBg else Color.Transparent, CircleShape)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSelect(tab) }
                        )
                        .testTag(tab.tag)
                        .padding(horizontal = if (selected) 16.dp else 0.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) activeColor else mutedColor,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = if (selected) activeColor else mutedColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Visible
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .align(Alignment.TopCenter)
                .background(Color.White.copy(alpha = 0.08f))
        )
    }
}
