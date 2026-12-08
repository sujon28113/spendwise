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
import com.example.ui.components.CompactRowGroup
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.SpendWiseDimens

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
    val icon: ImageVector,
    val tag: String
)

@Composable
fun MoreHubScreen(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val moneyManagementItems = listOf(
        MoreMenuItem(
            MoreRoutes.ACCOUNTS,
            "Accounts & Wallets",
            Icons.Outlined.AccountBalanceWallet,
            "more_accounts"
        ),
        MoreMenuItem(
            MoreRoutes.CATEGORIES,
            "Categories",
            Icons.Outlined.Category,
            "more_categories"
        ),
        MoreMenuItem(
            MoreRoutes.GOALS,
            "Savings Goals",
            Icons.Outlined.Flag,
            "more_goals"
        ),
        MoreMenuItem(
            MoreRoutes.NET_WORTH,
            "Net Worth Tracker",
            Icons.Outlined.AccountBalance,
            "more_net_worth"
        )
    )

    val insightsReportsItems = listOf(
        MoreMenuItem(
            MoreRoutes.ANALYTICS,
            "Financial Analytics",
            Icons.Outlined.Insights,
            "more_analytics"
        ),
        MoreMenuItem(
            MoreRoutes.CALENDAR,
            "Financial Calendar",
            Icons.Outlined.CalendarMonth,
            "more_calendar"
        ),
        MoreMenuItem(
            MoreRoutes.REPORTS,
            "Monthly & Yearly Reports",
            Icons.Outlined.Description,
            "more_reports"
        ),
        MoreMenuItem(
            MoreRoutes.AI_ASSISTANT,
            "AI Financial Assistant",
            Icons.Outlined.AutoAwesome,
            "more_ai"
        )
    )

    val paymentsRemindersItems = listOf(
        MoreMenuItem(
            MoreRoutes.RECURRING,
            "Recurring Transactions",
            Icons.Outlined.Autorenew,
            "more_recurring"
        ),
        MoreMenuItem(
            MoreRoutes.SUBSCRIPTIONS,
            "Subscriptions",
            Icons.Outlined.Subscriptions,
            "more_subscriptions"
        ),
        MoreMenuItem(
            MoreRoutes.BILLS,
            "Bill Reminders",
            Icons.Outlined.NotificationsActive,
            "more_bills"
        )
    )

    val toolsPreferencesItems = listOf(
        MoreMenuItem(
            MoreRoutes.PURCHASE_CALC,
            "Purchase Decision Calculator",
            Icons.Outlined.Calculate,
            "more_purchase_calc"
        ),
        MoreMenuItem(
            MoreRoutes.SECURITY,
            "Security & App Lock",
            Icons.Outlined.Lock,
            "more_security"
        ),
        MoreMenuItem(
            MoreRoutes.BACKUP,
            "Backup & Restore",
            Icons.Outlined.CloudDownload,
            "more_backup"
        ),
        MoreMenuItem(
            MoreRoutes.SETTINGS,
            "App Settings",
            Icons.Outlined.Settings,
            "more_settings"
        )
    )

    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = SpendWiseDimens.ScreenMargin, end = SpendWiseDimens.ScreenMargin, top = SpendWiseDimens.Space16, bottom = 128.dp + navBottomInset),
        verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space24)
    ) {
        item {
            Text("More", style = MaterialTheme.typography.headlineSmall)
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
    Column(verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = semantic.mutedText,
            modifier = Modifier.padding(horizontal = SpendWiseDimens.Space8)
        )
        CompactRowGroup {
            items.forEach { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SpendWiseDimens.CompactListRowHeight)
                        .testTag(item.tag)
                        .clickable { onNavigate(item.route) }
                        .padding(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(SpendWiseDimens.IconCircleSize)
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
                    Spacer(Modifier.width(SpendWiseDimens.Space12))
                    Text(
                        item.title,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = semantic.mutedText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
