package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.preferences.ThemeMode

object SpendWiseDimens {
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space20 = 20.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space40 = 40.dp
    val ScreenMargin = 24.dp
    val CardRadius = 24.dp
    val SheetTopRadius = 28.dp
    val ButtonHeight = 56.dp
    val CompactButtonHeight = 48.dp
    val FilterHeight = 40.dp
    val SearchHeight = 52.dp
    val IconCircleSize = 40.dp
    val HeaderCircleSize = 48.dp
    val ProgressHeight = 8.dp
    val ListRowHeight = 76.dp
    val CompactListRowHeight = 68.dp
    val SelectedNavHeight = 60.dp
    val BottomNavHeight = 76.dp
    val BottomContentPadding = 92.dp
}

@Immutable
data class SpendWiseColors(
    val positive: Color,
    val positiveDeep: Color,
    val positiveContainer: Color,
    val negative: Color,
    val negativeContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val border: Color,
    val hairlineDivider: Color,
    val mutedText: Color,
    val isDark: Boolean
)

val LocalSpendWiseColors = staticCompositionLocalOf {
    SpendWiseColors(
        positive = PositiveLight,
        positiveDeep = PositiveDeepDark,
        positiveContainer = PositiveContainerLight,
        negative = NegativeLight,
        negativeContainer = NegativeContainerLight,
        warning = WarningLight,
        warningContainer = WarningContainerLight,
        border = LightBorder,
        hairlineDivider = AppHairline,
        mutedText = LightOnSurfaceVariant,
        isDark = false
    )
}

private val LightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightSurfaceVariant,
    onPrimaryContainer = LightPrimary,
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = LightOnSurface,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightBorder,
    outlineVariant = LightBorder,
    error = NegativeLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkBorder,
    outlineVariant = DarkBorder,
    error = NegativeDark,
    onError = DarkOnPrimary
)

val SpendWiseShapes = Shapes(
    small = RoundedCornerShape(SpendWiseDimens.Space12),
    medium = RoundedCornerShape(SpendWiseDimens.Space24),
    large = RoundedCornerShape(SpendWiseDimens.CardRadius),
    extraLarge = RoundedCornerShape(SpendWiseDimens.SheetTopRadius)
)

@Composable
fun SpendWiseTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDark) DarkColorScheme else LightColorScheme
    val semanticColors = if (useDark) {
        SpendWiseColors(
            positive = PositiveDark,
            positiveDeep = PositiveDeepDark,
            positiveContainer = PositiveContainerDark,
            negative = NegativeDark,
            negativeContainer = NegativeContainerDark,
            warning = WarningDark,
            warningContainer = WarningContainerDark,
            border = DarkBorder,
            hairlineDivider = AppHairline,
            mutedText = DarkOnSurfaceVariant,
            isDark = true
        )
    } else {
        SpendWiseColors(
            positive = PositiveLight,
            positiveDeep = PositiveDeepDark,
            positiveContainer = PositiveContainerLight,
            negative = NegativeLight,
            negativeContainer = NegativeContainerLight,
            warning = WarningLight,
            warningContainer = WarningContainerLight,
            border = LightBorder,
            hairlineDivider = AppHairline,
            mutedText = LightOnSurfaceVariant,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalSpendWiseColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SpendWiseTypography,
            shapes = SpendWiseShapes,
            content = content
        )
    }
}
