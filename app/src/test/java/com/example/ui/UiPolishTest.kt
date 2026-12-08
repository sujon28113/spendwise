package com.example.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.local.CategoryType
import com.example.data.local.DebtDirection
import com.example.data.local.DebtEntity
import com.example.data.local.DebtPersonEntity
import com.example.data.preferences.ThemeMode
import com.example.domain.CategoryBreakdownItem
import com.example.domain.FinancialSnapshot
import com.example.domain.NetWorthSummary
import com.example.domain.YearlySummary
import com.example.ui.components.categoryChartColors
import com.example.ui.components.categoryColorsForBreakdown
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LendBorrowScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.MoreRoutes
import com.example.ui.screens.decimalInput
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkPrimary
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.DarkSurfaceVariant
import com.example.ui.theme.AppHairline
import com.example.ui.theme.AppGreen
import com.example.ui.theme.AppRed
import com.example.ui.theme.AppAmber
import com.example.ui.theme.AppTrack
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.CategoryColorPalette
import com.example.ui.theme.GoalProgressViolet
import com.example.ui.theme.HeroGradientBase
import com.example.ui.theme.HeroGradientBlue
import com.example.ui.theme.HeroGradientLime
import com.example.ui.theme.HeroGradientMint
import com.example.ui.theme.NegativeDark
import com.example.ui.theme.PositiveDark
import com.example.ui.theme.SpendWiseTheme
import com.example.ui.theme.SpendWiseDimens
import com.example.ui.theme.SpendWiseTypography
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
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("more_lending"))
        composeRule.onNodeWithText("Lend & Borrow").assertExists()
        composeRule.onNodeWithText("Accounts, analytics, tools & preferences").assertDoesNotExist()
        composeRule.onNodeWithText("Trends, comparisons & category insights").assertDoesNotExist()
    }

    @Test
    fun lendBorrowScreensFitCompactWidthAndLargeFontScale() {
        val person = DebtPersonEntity(id = 1L, name = "Samin")
        val debt = DebtEntity(
            id = 1L,
            personId = person.id,
            direction = DebtDirection.LENT,
            amount = 10_000.0,
            date = System.currentTimeMillis()
        )
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.3f)) {
                SpendWiseTheme(themeMode = ThemeMode.DARK) {
                    Box(Modifier.width(360.dp).height(800.dp)) {
                        LendBorrowScreen(
                            state = SpendWiseUiState(debtPeople = listOf(person), debts = listOf(debt)),
                            onBack = {},
                            onSaveDebt = { _, _, _, done -> done(true) },
                            onDeleteDebt = {},
                            onSavePayment = { _, done -> done(true) },
                            onDeletePayment = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithText("Lend & Borrow").assertExists()
        composeRule.onNodeWithText("৳10,000").assertExists()
        composeRule.onNodeWithText("৳10.0k").assertDoesNotExist()
        composeRule.onNodeWithText("Samin").performClick()
        composeRule.onNodeWithText("Receive").assertExists()
        composeRule.onNodeWithText("Details").performClick()
        composeRule.onNodeWithText("History").assertExists()
        composeRule.onNodeWithText("With Samin").assertDoesNotExist()
    }

    @Test
    fun debtAmountInputAllowsOnlyDigitsAndOneDecimalPoint() {
        assertEquals("123.45", decimalInput("৳ 1,23.4.5-"))
        assertEquals("1234", decimalInput("12 34"))
    }

    @Test
    fun moreScreenShowsRecurringBillsAndOneSettingsEntry() {
        var destination: String? = null
        composeRule.setContent {
            SpendWiseTheme(themeMode = ThemeMode.DARK) {
                MoreHubScreen(onNavigate = { destination = it })
            }
        }

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("more_recurring"))
        composeRule.onNodeWithTag("more_recurring").assertExists()
        composeRule.onNodeWithTag("more_bills").assertExists()
        composeRule.onNodeWithTag("more_subscriptions").assertDoesNotExist()
        composeRule.onNodeWithTag("more_security").assertDoesNotExist()
        composeRule.onNodeWithTag("more_backup").assertDoesNotExist()

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("more_lending"))
        composeRule.onNodeWithTag("more_lending").assertExists()
        composeRule.onNodeWithTag("more_lending").performClick()
        assertEquals(MoreRoutes.LENDING, destination)

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("more_settings"))
        composeRule.onNodeWithText("Purchase Decision Calculator").assertExists()
        composeRule.onNodeWithTag("more_settings").performClick()
        assertEquals("settings", destination)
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
    fun themeUsesDarkNeutralSurfacesAndSemanticAccents() {
        assertEquals(Color(0xFF181818), DarkBackground)
        assertEquals(Color(0xFF262626), DarkSurface)
        assertEquals(Color(0xFF141414), DarkSurfaceVariant)
        assertEquals(Color(0xFFF5F5F5), DarkPrimary)
        assertEquals(Color(0xFF3DD16F), PositiveDark)
        assertEquals(Color(0xFFE5675B), NegativeDark)
        assertEquals(Color(0xFFE6B450), AppAmber)
        assertEquals(Color(0xFF343434), AppTrack)
        assertEquals(Color(0xFF3DD16F), AppGreen)
        assertEquals(Color(0xFFE5675B), AppRed)
        assertEquals(Color.White.copy(alpha = 0.08f), AppHairline)
        assertEquals(Color(0xFF5F5FB4), GoalProgressViolet)
        assertEquals(Color(0xFFEBEBEB), HeroGradientBase)
        assertEquals(Color(0xFFCDE6EA), HeroGradientBlue)
        assertEquals(Color(0xFFA8E0CC), HeroGradientMint)
        assertEquals(Color(0xFFD4E0BC), HeroGradientLime)
        assertEquals(
            listOf(
                Color(0xFFA8E0CC),
                Color(0xFFB7A8F5),
                Color(0xFF9CC3E8),
                Color(0xFFD4E0BC),
                Color(0xFFF2B58A),
                Color(0xFFE8A0BF),
                Color(0xFFEAD28A),
                Color(0xFF86D0D8),
                Color(0xFFE6E6E6),
                Color(0xFF8B9CF0)
            ),
            CategoryColorPalette
        )
        assertEquals(
            listOf(
                Color(0xFFA8E0CC),
                Color(0xFF8B7CF6),
                Color(0xFF9CC3E8),
                Color(0xFFD4E0BC),
                Color(0xFFE6E6E6),
                Color(0xFF5F5FB4),
                Color(0xFF4FA39A),
                Color(0xFF6B6B72)
            ),
            ChartPalette
        )
        assertEquals(44f, SpendWiseTypography.displayLarge.fontSize.value, 0f)
        assertEquals(26f, SpendWiseTypography.headlineSmall.fontSize.value, 0f)
        assertEquals(13f, SpendWiseTypography.bodySmall.fontSize.value, 0f)
        assertEquals(12f, SpendWiseTypography.labelSmall.fontSize.value, 0f)
    }

    @Test
    fun transactionAndNavigationDimensionsMatchTheUpdatedLayout() {
        assertEquals(68f, SpendWiseDimens.CompactListRowHeight.value, 0f)
        assertEquals(60f, SpendWiseDimens.SelectedNavHeight.value, 0f)
        assertEquals(76f, SpendWiseDimens.BottomNavHeight.value, 0f)
        assertEquals(92f, SpendWiseDimens.BottomContentPadding.value, 0f)
    }

    @Test
    fun categoryColorsStayStableAndAvoidCollisionsWithinAChart() {
        val categories = listOf(
            CategoryBreakdownItem(1, "Zed", "category", 0, 100.0, 0.5f),
            CategoryBreakdownItem(2, "Alpha", "category", 8, 100.0, 0.5f)
        )
        val colorsByName = categories.zip(categoryChartColors(categories)).associate { it.first.categoryName to it.second }
        val reversedColorsByName = categories.reversed()
            .zip(categoryChartColors(categories.reversed()))
            .associate { it.first.categoryName to it.second }

        assertEquals(colorsByName, reversedColorsByName)
        org.junit.Assert.assertNotEquals(colorsByName["Zed"], colorsByName["Alpha"])
    }

    @Test
    fun categoryColorsUseStableIdOrderAndPreserveCustomCategoryColors() {
        val later = CategoryEntity(id = 8, name = "Later", type = CategoryType.EXPENSE, isDefault = true)
        val earlier = CategoryEntity(id = 2, name = "Earlier", type = CategoryType.EXPENSE, isDefault = true)
        val custom = CategoryEntity(
            id = 12,
            name = "Custom",
            type = CategoryType.EXPENSE,
            colorIndex = 3,
            isDefault = false
        )
        val categories = listOf(later, custom, earlier)
        val breakdown = listOf(
            CategoryBreakdownItem(8, "Later", "category", 0, 40.0, 0.4f),
            CategoryBreakdownItem(2, "Earlier", "category", 0, 50.0, 0.5f),
            CategoryBreakdownItem(12, "Custom", "category", 0, 10.0, 0.1f)
        )

        assertEquals(
            listOf(CategoryColorPalette[1], CategoryColorPalette[0], CategoryColorPalette[3]),
            categoryColorsForBreakdown(breakdown, categories)
        )
        assertEquals(
            categoryColorsForBreakdown(breakdown, categories),
            categoryColorsForBreakdown(breakdown.reversed(), categories).reversed()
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
