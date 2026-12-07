package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CompactRowGroup
import com.example.ui.theme.LocalSpendWiseColors

object MoreRoutes {
    const val ANALYTICS = "analytics"
    const val ACCOUNTS = "accounts"
    const val CATEGORIES = "categories"
    const val GOALS = "goals_tab"
    const val CALENDAR = "calendar"
    const val NET_WORTH = "net_worth"
    const val RECURRING = "recurring"
    const val SUBSCRIPTIONS = "subscriptions"
    const val BILLS = "bills"
    const val AI_ASSISTANT = "ai_assistant"
    const val PURCHASE_CALC = "purchase_calculator"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val SECURITY = "settings_security"
    const val BACKUP = "settings_backup"
}

private data class MoreMenuItem(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String
)

@Composable
fun MoreHubScreen(
    state: SpendWiseUiState,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val snapshot = state.snapshot

    val moneyManagementItems = listOf(
        MoreMenuItem(
            MoreRoutes.ACCOUNTS,
            "Accounts & Wallets",
            "${state.accounts.count { !it.isArchived }} active · ${CurrencyFormatter.format(snapshot?.totalBalance ?: 0.0, currency, hide = hide)}",
            Icons.Outlined.AccountBalanceWallet,
            "more_accounts"
        ),
        MoreMenuItem(
            MoreRoutes.CATEGORIES,
            "Categories",
            "${state.categories.size} income & expense categories",
            Icons.Outlined.Category,
            "more_categories"
        ),
        MoreMenuItem(
            MoreRoutes.GOALS,
            "Savings Goals",
            "${state.goals.size} goals · ${CurrencyFormatter.format(snapshot?.totalSavingsInGoals ?: 0.0, currency, hide = hide)} saved",
            Icons.Outlined.Flag,
            "more_goals"
        ),
        MoreMenuItem(
            MoreRoutes.NET_WORTH,
            "Net Worth Tracker",
            "Assets minus liabilities · ${CurrencyFormatter.format(snapshot?.netWorthSummary?.netWorth ?: 0.0, currency, hide = hide)}",
            Icons.Outlined.AccountBalance,
            "more_net_worth"
        )
    )

    val insightsReportsItems = listOf(
        MoreMenuItem(
            MoreRoutes.ANALYTICS,
            "Financial Analytics",
            "Trends, comparisons & category insights",
            Icons.Outlined.Insights,
            "more_analytics"
        ),
        MoreMenuItem(
            MoreRoutes.CALENDAR,
            "Financial Calendar",
            "Monthly & weekly bills, recurring & transactions",
            Icons.Outlined.CalendarMonth,
            "more_calendar"
        ),
        MoreMenuItem(
            MoreRoutes.REPORTS,
            "Monthly & Yearly Reports",
            "Export clean PDF & Excel-ready CSV statements",
            Icons.Outlined.Description,
            "more_reports"
        ),
        MoreMenuItem(
            MoreRoutes.AI_ASSISTANT,
            "AI Financial Assistant",
            "Ask Gemini about your real financial data",
            Icons.Outlined.AutoAwesome,
            "more_ai"
        )
    )

    val paymentsRemindersItems = listOf(
        MoreMenuItem(
            MoreRoutes.RECURRING,
            "Recurring Transactions",
            "${state.recurring.count { it.isEnabled && !it.isSubscription }} active schedules",
            Icons.Outlined.Autorenew,
            "more_recurring"
        ),
        MoreMenuItem(
            MoreRoutes.SUBSCRIPTIONS,
            "Subscriptions",
            "${state.recurring.count { it.isSubscription && it.isEnabled }} active subscriptions",
            Icons.Outlined.Subscriptions,
            "more_subscriptions"
        ),
        MoreMenuItem(
            MoreRoutes.BILLS,
            "Bill Reminders",
            "${state.bills.count { !it.isPaid }} unpaid reminders",
            Icons.Outlined.NotificationsActive,
            "more_bills"
        )
    )

    val toolsPreferencesItems = listOf(
        MoreMenuItem(
            MoreRoutes.PURCHASE_CALC,
            "Purchase Decision Calculator",
            "Test affordability against budget, date & goals",
            Icons.Outlined.Calculate,
            "more_purchase_calc"
        ),
        MoreMenuItem(
            MoreRoutes.SECURITY,
            "Security & App Lock",
            if (state.preferences.appLockEnabled) "App Lock enabled" else "PIN & device authentication",
            Icons.Outlined.Lock,
            "more_security"
        ),
        MoreMenuItem(
            MoreRoutes.BACKUP,
            "Backup & Restore",
            "Encrypted JSON export & local restore",
            Icons.Outlined.CloudDownload,
            "more_backup"
        ),
        MoreMenuItem(
            MoreRoutes.SETTINGS,
            "App Settings",
            "Theme, currency, cycle start day & alerts",
            Icons.Outlined.Settings,
            "more_settings"
        )
    )

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 128.dp + navBottomInset),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column {
                Text("More", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Accounts, analytics, tools & preferences",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText
                )
            }
        }

        item {
            MoreGroupSection(
                title = "Money Management",
                items = moneyManagementItems,
                onNavigate = onNavigate
            )
        }

        item {
            MoreGroupSection(
                title = "Insights & Reports",
                items = insightsReportsItems,
                onNavigate = onNavigate
            )
        }

        item {
            MoreGroupSection(
                title = "Payments & Reminders",
                items = paymentsRemindersItems,
                onNavigate = onNavigate
            )
        }

        item {
            MoreGroupSection(
                title = "Tools & Preferences",
                items = toolsPreferencesItems,
                onNavigate = onNavigate
            )
        }
    }
}

@Composable
private fun MoreGroupSection(
    title: String,
    items: List<MoreMenuItem>,
    onNavigate: (String) -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = semantic.mutedText,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        CompactRowGroup {
            items.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .testTag(item.tag)
                        .clickable { onNavigate(item.route) }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(2.dp))
                        Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = semantic.mutedText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (idx < items.lastIndex) {
                    HorizontalDivider(
                        color = semantic.hairlineDivider,
                        modifier = Modifier.padding(start = 70.dp, end = 18.dp)
                    )
                }
            }
        }
    }
}
