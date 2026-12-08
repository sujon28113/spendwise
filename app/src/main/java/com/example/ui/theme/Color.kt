package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Shared design tokens
val AppBackground = Color(0xFF181818)
val AppSurface = Color(0xFF262626)
val AppInset = Color(0xFF141414)
val AppTrack = Color(0xFF343434)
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

val ChartPalette = listOf(
    Color(0xFF7C6CF0),
    Color(0xFF5AA9E6),
    Color(0xFF4FC9B0),
    Color(0xFFE6B450),
    Color(0xFFE58BB8),
    Color(0xFFF0885A),
    Color(0xFFA3C96B),
    Color(0xFF9AA5B1)
)
