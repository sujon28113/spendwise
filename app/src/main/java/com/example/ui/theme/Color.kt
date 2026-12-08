package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Shared design tokens
val AppBackground = Color(0xFF181818)
val AppSurface = Color(0xFF262626)
val AppInset = Color(0xFF141414)
val AppSuggestionSurface = Color(0xFF1F1F1F)
val AppTrack = Color(0xFF343434)
val AppSheetHandle = Color(0xFF4A4A4A)
val PeriodSelected = Color(0xFF2E2E2E)
val AppHairline = Color.White.copy(alpha = 0.08f)
val AppText = Color(0xFFF5F5F5)
val AppSecondaryText = Color(0xFF8E8E93)
val AppGreen = Color(0xFF3DD16F)
val AppAmber = Color(0xFFE6B450)
val AppRed = Color(0xFFE5675B)
val AppViolet = Color(0xFF7C6CF0)
val GoalProgressViolet = Color(0xFF5F5FB4)
val HeroGradientBase = Color(0xFFEBEBEB)
val HeroGradientBlue = Color(0xFFCDE6EA)
val HeroGradientMint = Color(0xFFA8E0CC)
val HeroGradientLime = Color(0xFFD4E0BC)

val LightBackground = AppBackground
val LightSurface = AppSurface
val LightSurfaceVariant = AppInset
val LightPrimary = Color(0xFFF5F5F5)
val LightOnPrimary = Color(0xFF141414)
val LightSecondary = Color(0xFF8E8E93)
val LightOnSurface = Color(0xFFF5F5F5)
val LightOnSurfaceVariant = Color(0xFF8E8E93)
val LightBorder = AppHairline

val DarkBackground = AppBackground
val DarkSurface = AppSurface
val DarkSurfaceVariant = AppInset
val DarkPrimary = AppText
val DarkOnPrimary = Color(0xFF141414)
val DarkPrimaryContainer = AppSurface
val DarkOnPrimaryContainer = AppText
val DarkSecondary = AppSecondaryText
val DarkOnSurface = AppText
val DarkOnSurfaceVariant = AppSecondaryText
val DarkBorder = AppHairline

val FeaturedMintStart = HeroGradientBlue
val FeaturedNeutralMid = HeroGradientMint
val FeaturedLavenderEnd = HeroGradientLime

val PositiveLight = AppGreen
val PositiveContainerLight = AppInset
val NegativeLight = AppRed
val NegativeContainerLight = AppInset
val WarningLight = AppAmber
val WarningContainerLight = AppInset

val PositiveDark = AppGreen
val PositiveDeepDark = AppGreen
val PositiveContainerDark = AppInset
val NegativeDark = AppRed
val NegativeContainerDark = AppInset
val WarningDark = AppAmber
val WarningContainerDark = AppInset

val WalletCashColor = AppText
val WalletBkashColor = AppSecondaryText
val WalletNagadColor = AppSecondaryText

val CategoryColorPalette = listOf(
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
)
val UncategorizedCategoryColor = Color(0xFF141414)
val UncategorizedChartColor = Color(0xFFE6E6E6)

val ChartPalette = listOf(
    Color(0xFFA8E0CC),
    Color(0xFF8B7CF6),
    Color(0xFF9CC3E8),
    Color(0xFFD4E0BC),
    Color(0xFFE6E6E6),
    Color(0xFF5F5FB4),
    Color(0xFF4FA39A),
    Color(0xFF6B6B72)
)
