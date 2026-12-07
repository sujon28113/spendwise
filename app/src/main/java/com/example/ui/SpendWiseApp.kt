package com.example.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
import com.example.ui.screens.*
import com.example.ui.theme.LocalSpendWiseColors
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
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = if (isPrimaryTab) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
                    floatingActionButton = {
                        if (isPrimaryTab) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (currentRoute == BottomTab.HOME.route) {
                                    val semantic = LocalSpendWiseColors.current
                                    val interactionSource = remember { MutableInteractionSource() }
                                    val isPressed by interactionSource.collectIsPressedAsState()
                                    val scale by animateFloatAsState(
                                        targetValue = if (isPressed) 0.94f else 1f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "ask_ai_fab_scale"
                                    )
                                    Surface(
                                        onClick = {
                                            navController.navigate(MoreRoutes.AI_ASSISTANT) {
                                                launchSingleTop = true
                                            }
                                        },
                                        interactionSource = interactionSource,
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        border = BorderStroke(1.dp, semantic.positive.copy(alpha = 0.45f)),
                                        shadowElevation = 6.dp,
                                        modifier = Modifier
                                            .scale(scale)
                                            .heightIn(min = 48.dp)
                                            .semantics { contentDescription = "Open AI Financial Assistant" }
                                            .testTag("fab_ask_ai")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AutoAwesome,
                                                contentDescription = null,
                                                tint = semantic.positive,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Ask AI",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                FloatingActionButton(
                                    onClick = {
                                        quickAddInitialType = null
                                        showQuickAdd = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.testTag("fab_add_transaction")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = "Add Transaction")
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!useRail && isPrimaryTab) {
                            Column {
                                HorizontalDivider(color = LocalSpendWiseColors.current.border, thickness = 1.dp)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    BottomTab.entries.forEach { tab ->
                                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { navigateToTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1
                                                )
                                            },
                                            modifier = Modifier.testTag(tab.tag)
                                        )
                                    }
                                }
                            }
                        }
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
                            enterTransition = {
                                fadeIn(animationSpec = tween(180)) +
                                    slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(220)) { it / 16 }
                            },
                            exitTransition = {
                                fadeOut(animationSpec = tween(150))
                            },
                            popEnterTransition = {
                                fadeIn(animationSpec = tween(180))
                            },
                            popExitTransition = {
                                fadeOut(animationSpec = tween(150)) +
                                    slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(200)) { it / 16 }
                            }
                        ) {
                            composable(BottomTab.HOME.route) {
                                HomeDashboardScreen(
                                    state = state,
                                    onToggleHideBalances = viewModel::setHideBalances,
                                    onOpenQuickAdd = {
                                        quickAddInitialType = null
                                        showQuickAdd = true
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
                                    state = state,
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
                                    onLoadSampleData = viewModel::loadSampleDataExplicitly,
                                    onResetAll = viewModel::resetAllData
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
