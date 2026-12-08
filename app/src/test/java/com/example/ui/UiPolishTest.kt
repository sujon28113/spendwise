package com.example.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.preferences.ThemeMode
import com.example.domain.FinancialSnapshot
import com.example.domain.NetWorthSummary
import com.example.domain.YearlySummary
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkPrimary
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.NegativeDark
import com.example.ui.theme.PositiveDark
import com.example.ui.theme.SpendWiseTheme
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UiPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun moreScreenShowsMenuTitlesWithoutTaglineOrDescriptions() {
        composeRule.setContent {
            SpendWiseTheme(themeMode = ThemeMode.DARK) {
                MoreHubScreen(onNavigate = {})
            }
        }

        composeRule.onNodeWithText("More").assertExists()
        composeRule.onNodeWithText("Accounts & Wallets").assertExists()
        composeRule.onNodeWithText("Accounts, analytics, tools & preferences").assertDoesNotExist()
        composeRule.onNodeWithText("Trends, comparisons & category insights").assertDoesNotExist()
    }

    @Test
    fun homePeriodSwitchRemainsWithoutCycleSelector() {
        composeRule.setContent {
            SpendWiseTheme(themeMode = ThemeMode.DARK) {
                HomeDashboardScreen(
                    state = SpendWiseUiState(snapshot = emptySnapshot()),
                    onToggleHideBalances = {},
                    onOpenQuickAdd = {},
                    onOpenAiAssistant = {},
                    onOpenAllTransactions = {},
                    onOpenBudget = {},
                    onOpenAnalytics = {},
                    onInspectTransaction = {}
                )
            }
        }

        composeRule.onNodeWithText("Cycle 2026-12").assertDoesNotExist()
        composeRule.onNodeWithText("Monthly").assertExists()
        composeRule.onNodeWithText("Weekly").assertExists()
    }

    @Test
    fun themeUsesMonochromeDarkPaletteAndMutedWarning() {
        assertEquals(Color(0xFF141414), DarkBackground)
        assertEquals(Color(0xFF1F1F1F), DarkSurface)
        assertEquals(Color(0xFF262626), DarkSurfaceVariant)
        assertEquals(Color(0xFFF5F5F5), DarkPrimary)
        assertEquals(Color(0xFFF5F5F5), PositiveDark)
        assertEquals(Color(0xFFD68187), NegativeDark)
        assertEquals(
            listOf(
                Color(0xFFF5F5F5),
                Color(0xFFD0D0D0),
                Color(0xFFBDBDBD),
                Color(0xFF9E9E9E),
                Color(0xFF8E8E93),
                Color(0xFF757575),
                Color(0xFF616161),
                Color(0xFF444444)
            ),
            ChartPalette
        )
    }

    @Test
    fun adaptiveLauncherIconsUseASeparateMonochromeLayer() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round).forEach { iconResource ->
            val parser = context.resources.getXml(iconResource)
            var background = 0
            var foreground = 0
            var monochrome = 0
            while (parser.next() != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == org.xmlpull.v1.XmlPullParser.START_TAG) {
                    val drawable = parser.getAttributeResourceValue(
                        "http://schemas.android.com/apk/res/android",
                        "drawable",
                        0
                    )
                    when (parser.name) {
                        "background" -> background = drawable
                        "foreground" -> foreground = drawable
                        "monochrome" -> monochrome = drawable
                    }
                }
            }
            parser.close()

            assertEquals(R.drawable.ic_launcher_background, background)
            assertEquals(R.drawable.ic_launcher_foreground, foreground)
            assertEquals(R.drawable.ic_launcher_monochrome, monochrome)
        }
    }

    private fun emptySnapshot() = FinancialSnapshot(
        yearMonth = "2026-12",
        totalBalance = 0.0,
        totalSavingsInGoals = 0.0,
        monthlyIncome = 0.0,
        monthlyExpense = 0.0,
        weeklyIncome = 0.0,
        weeklyExpense = 0.0,
        netMonthlySavings = 0.0,
        savingsRatePercent = 0.0,
        averageDailySpend = 0.0,
        dailyAllowance = null,
        remainingDaysInCycle = 31,
        previousMonthExpense = 0.0,
        expenseChangePercent = null,
        totalBudgetStatus = null,
        categoryBudgets = emptyList(),
        budgetHistory = emptyList(),
        categoryBreakdown = emptyList(),
        weeklyCategoryBreakdown = emptyList(),
        monthlyTrend = emptyList(),
        weeklyTrend = emptyList(),
        yearlySummary = YearlySummary(
            year = 2026,
            income = 0.0,
            expense = 0.0,
            netSavings = 0.0,
            savingsRatePercent = 0.0,
            monthlyPoints = emptyList()
        ),
        netWorthSummary = NetWorthSummary(
            linkedAccountBalances = 0.0,
            goalReserves = 0.0,
            manualAssets = 0.0,
            totalAssets = 0.0,
            totalLiabilities = 0.0,
            netWorth = 0.0
        ),
        accountBalances = emptyList(),
        accountSpending = emptyList(),
        insights = emptyList()
    )
}
