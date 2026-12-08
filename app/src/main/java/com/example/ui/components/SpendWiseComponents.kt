package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AccountType
import com.example.data.local.BillType
import com.example.data.local.CategoryEntity
import com.example.data.preferences.CurrencyOption
import com.example.domain.CurrencyFormatter
import com.example.ui.theme.CategoryColorPalette
import com.example.ui.theme.UncategorizedChartColor
import com.example.ui.theme.UncategorizedCategoryColor
import com.example.ui.theme.AppTrack
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.NotoSansBengaliFontFamily
import com.example.ui.theme.SpendWiseDimens

@Composable
fun CleanCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: PaddingValues = PaddingValues(SpendWiseDimens.Space16),
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun CompactRowGroup(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun ObsidianFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    dotColor: Color? = null
) {
    val container = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val content = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        modifier = modifier.heightIn(min = SpendWiseDimens.FilterHeight)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = content,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AnimatedProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    heightDp: Int = 8
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = LinearOutSlowInEasing),
        label = "progress_anim"
    )
    LinearProgressIndicator(
        progress = { animated },
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .clip(RoundedCornerShape((heightDp / 2f).dp)),
        color = color,
        trackColor = AppTrack
    )
}

fun buildStyledCurrencyText(
    formatted: String,
    currencySymbol: String,
    baseStyle: androidx.compose.ui.text.TextStyle,
    baseColor: Color
): AnnotatedString = buildAnnotatedString {
    val symIdx = formatted.indexOf(currencySymbol)
    if (symIdx < 0) {
        append(formatted)
        return@buildAnnotatedString
    }
    if (symIdx > 0) {
        append(formatted.substring(0, symIdx))
    }
    withStyle(
        SpanStyle(
            fontSize = baseStyle.fontSize * 0.78f,
            fontWeight = FontWeight.Medium,
            color = baseColor.copy(alpha = 0.80f),
            letterSpacing = 0.sp,
            fontFamily = if (currencySymbol == "৳") NotoSansBengaliFontFamily else baseStyle.fontFamily
        )
    ) {
        append(currencySymbol)
    }
    val afterIdx = symIdx + currencySymbol.length
    if (afterIdx < formatted.length) {
        // Subtle hairline gap between symbol and digits (mr-1 equivalent) without altering CurrencyFormatter
        append("\u2009")
        append(formatted.substring(afterIdx))
    }
}

@Composable
fun StyledCurrencyText(
    formatted: String,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = 1,
    shrinkToFit: Boolean = true
) {
    val textMeasurer = rememberTextMeasurer()
    BoxWithConstraints(modifier = modifier) {
        val maxWidthPx = if (maxWidth == Dp.Infinity) {
            Constraints.Infinity
        } else {
            with(androidx.compose.ui.platform.LocalDensity.current) { maxWidth.roundToPx() }
        }
        val fittedStyle = remember(formatted, currencySymbol, style, color, maxLines, shrinkToFit, maxWidthPx, textMeasurer) {
            var fontSize = style.fontSize
            while (shrinkToFit && maxWidthPx != Constraints.Infinity && fontSize.value > 12f) {
                val candidateStyle = style.copy(fontSize = fontSize)
                val candidate = buildStyledCurrencyText(formatted, currencySymbol, candidateStyle, color)
                val layout = textMeasurer.measure(
                    text = candidate,
                    style = candidateStyle,
                    overflow = TextOverflow.Clip,
                    softWrap = false,
                    maxLines = maxLines,
                    constraints = Constraints(maxWidth = maxWidthPx)
                )
                if (!layout.didOverflowWidth) break
                fontSize = (fontSize.value - 1f).coerceAtLeast(12f).sp
            }
            style.copy(fontSize = fontSize)
        }
        val styled = remember(formatted, currencySymbol, fittedStyle, color) {
            buildStyledCurrencyText(formatted, currencySymbol, fittedStyle, color)
        }
        Text(
            text = styled,
            style = fittedStyle,
            color = color,
            maxLines = maxLines,
            softWrap = false,
            overflow = TextOverflow.Clip
        )
    }
}

@Composable
fun AnimatedCurrencyText(
    amount: Double,
    currency: CurrencyOption,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
    showSign: Boolean = false,
    hide: Boolean = false,
    autoShrinkToFit: Boolean = false
) {
    val animated by animateFloatAsState(
        targetValue = amount.toFloat(),
        animationSpec = tween(durationMillis = 280),
        label = "currency_counter"
    )
    val formatted = CurrencyFormatter.format(animated.toDouble(), currency, showSign = showSign, hide = hide)

    if (autoShrinkToFit) {
        BoxWithConstraints(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val dynamicFontSize = remember(maxWidth, formatted.length, style.fontSize) {
                val baseSp = (maxWidth.value * 0.145f).coerceIn(30f, style.fontSize.value)
                val lengthFactor = when {
                    formatted.length > 14 -> 0.72f
                    formatted.length > 11 -> 0.84f
                    formatted.length > 9 -> 0.92f
                    else -> 1.0f
                }
                (baseSp * lengthFactor).coerceAtLeast(24f).sp
            }
            val effectiveStyle = remember(style, dynamicFontSize) {
                style.copy(
                    fontSize = dynamicFontSize,
                    lineHeight = (dynamicFontSize.value * 1.15f).sp,
                    letterSpacing = (-0.03f * dynamicFontSize.value).sp
                )
            }
            val styled = remember(formatted, currency.symbol, effectiveStyle.fontSize, color) {
                buildStyledCurrencyText(formatted, currency.symbol, effectiveStyle, color)
            }
            Text(
                text = styled,
                style = effectiveStyle,
                color = color,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible
            )
        }
    } else {
        val styled = remember(formatted, currency.symbol, style.fontSize, style.fontFamily, color) {
            buildStyledCurrencyText(formatted, currency.symbol, style, color)
        }
        Text(
            text = styled,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            modifier = modifier
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SpendWiseDimens.Space8),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
            color = LocalSpendWiseColors.current.mutedText
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    CleanCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(SpendWiseDimens.IconCircleSize)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = LocalSpendWiseColors.current.mutedText
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp)
                ) {
                    Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun LoadingStatePanel(
    message: String = "Loading...",
    modifier: Modifier = Modifier
) {
    CleanCard(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = LocalSpendWiseColors.current.mutedText)
        }
    }
}

@Composable
fun ErrorStatePanel(
    message: String,
    actionLabel: String? = null,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = semantic.negativeContainer
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = semantic.negative, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = semantic.negative, modifier = Modifier.weight(1f))
            if (actionLabel != null && onRetry != null) {
                TextButton(onClick = onRetry) { Text(actionLabel, color = semantic.negative) }
            }
        }
    }
}

/**
 * Clean Markdown renderer for AI Financial Assistant responses.
 * Renders headings (#, ##, ###), bold (**text**), italic (*text*), inline code (`code`),
 * bullet lists (- / *), numbered lists (1. ), and neutral currency styling.
 */
@Composable
fun FormattedMarkdownText(
    markdown: String,
    baseColor: Color,
    modifier: Modifier = Modifier
) {
    val lines = remember(markdown) { markdown.replace("\r\n", "\n").split("\n") }
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 15.sp,
        lineHeight = 22.5.sp
    )
    var hasPreviousBlock = false
    var previousWasList = false
    var previousWasHeading = false

    Column(modifier = modifier) {
        lines.forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed == "---" || trimmed == "***") {
                return@forEach
            }
            if (trimmed.isEmpty()) {
                if (hasPreviousBlock) {
                    Spacer(Modifier.height(10.dp))
                    hasPreviousBlock = false
                    previousWasList = false
                    previousWasHeading = false
                }
                return@forEach
            }

            val isListItem = trimmed.startsWith("- ") ||
                trimmed.startsWith("* ") ||
                trimmed.startsWith("• ") ||
                trimmed.matches(Regex("^\\d+\\.\\s+.*"))
            val isHeading = trimmed.startsWith("# ") ||
                trimmed.startsWith("## ") ||
                trimmed.startsWith("### ")
            if (hasPreviousBlock) {
                Spacer(
                    Modifier.height(
                        when {
                            isListItem && previousWasList -> 6.dp
                            isHeading || previousWasHeading -> 12.dp
                            else -> 10.dp
                        }
                    )
                )
            }

            when {
                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("### "), baseColor, baseColor, baseColor, MaterialTheme.colorScheme.surfaceVariant),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp
                        ),
                        color = baseColor,
                    )
                }
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("## "), baseColor, baseColor, baseColor, MaterialTheme.colorScheme.surfaceVariant),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp
                        ),
                        color = baseColor,
                    )
                }
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("# "), baseColor, baseColor, baseColor, MaterialTheme.colorScheme.surfaceVariant),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp
                        ),
                        color = baseColor,
                    )
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ") -> {
                    val body = trimmed.drop(2).trimStart()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = bodyStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
                            color = Color(0xFF8E8E93),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(body, baseColor, baseColor, baseColor, MaterialTheme.colorScheme.surfaceVariant),
                            style = bodyStyle,
                            color = baseColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                trimmed.matches(Regex("^\\d+\\.\\s+.*")) -> {
                    val dotIdx = trimmed.indexOf('.')
                    val prefix = trimmed.substring(0, dotIdx + 1)
                    val body = trimmed.substring(dotIdx + 1).trimStart()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = prefix,
                            style = bodyStyle.copy(fontSize = 12.sp, lineHeight = 18.sp),
                            color = Color(0xFF8E8E93),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = parseInlineMarkdown(body, baseColor, baseColor, baseColor, MaterialTheme.colorScheme.surfaceVariant),
                            style = bodyStyle,
                            color = baseColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                else -> {
                    Text(
                        text = parseInlineMarkdown(trimmed, baseColor, baseColor, baseColor, MaterialTheme.colorScheme.surfaceVariant),
                        style = bodyStyle,
                        color = baseColor
                    )
                }
            }
            hasPreviousBlock = true
            previousWasList = isListItem
            previousWasHeading = isHeading
        }
    }
}

private val INLINE_TOKEN_REGEX = Regex(
    "(\\*\\*[^*]+\\*\\*|`[^`]+`|\\*[^*]+\\*|[-+]?[৳$€£₹][0-9][0-9,]*(?:\\.[0-9]+)?)"
)

private fun parseInlineMarkdown(
    text: String,
    baseColor: Color,
    positiveColor: Color,
    negativeColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in INLINE_TOKEN_REGEX.findAll(text)) {
        if (match.range.first > cursor) {
            append(text.substring(cursor, match.range.first))
        }
        val token = match.value
        when {
            token.startsWith("**") && token.endsWith("**") && token.length > 4 -> {
                val inner = token.substring(2, token.length - 2)
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = Color.White)) {
                    append(parseInlineMarkdown(inner, baseColor, positiveColor, negativeColor, codeBg))
                }
            }
            token.startsWith("`") && token.endsWith("`") && token.length > 2 -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg.copy(alpha = 0.7f))) {
                    append(token.substring(1, token.length - 1))
                }
            }
            token.startsWith("*") && token.endsWith("*") && token.length > 2 -> {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(token.substring(1, token.length - 1))
                }
            }
            token.startsWith("+") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = positiveColor)) {
                    append(token)
                }
            }
            token.startsWith("-") -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = negativeColor)) {
                    append(token)
                }
            }
            else -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = baseColor)) {
                    append(token)
                }
            }
        }
        cursor = match.range.last + 1
    }
    if (cursor < text.length) {
        append(text.substring(cursor))
    }
}

@Composable
fun CategoryIconBadge(
    iconKey: String,
    colorIndex: Int = 0,
    sizeDp: Int = 40,
    category: CategoryEntity? = null,
    categories: List<CategoryEntity> = emptyList(),
    isUncategorized: Boolean = false,
    iconSizeDp: Int = (sizeDp * 0.50f).toInt(),
    iconTint: Color? = null,
    containerColor: Color? = null
) {
    val categoryColor = categoryColorFor(category, categories, colorIndex)
    val backgroundColor = when {
        category != null -> categoryColor.copy(alpha = 0.16f)
        isUncategorized -> UncategorizedCategoryColor
        else -> containerColor ?: MaterialTheme.colorScheme.surfaceVariant
    }
    val tint = when {
        category != null -> categoryColor
        isUncategorized -> Color.White
        else -> iconTint ?: MaterialTheme.colorScheme.onSurface
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = categoryIconForKey(iconKey),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSizeDp.dp)
        )
    }
}

fun categoryColorFor(
    category: CategoryEntity?,
    categories: List<CategoryEntity>,
    fallbackColorIndex: Int = 0
): Color {
    if (category == null) return UncategorizedChartColor

    val paletteIndex = if (category.isDefault) {
        categories.sortedBy { it.id }.indexOfFirst { it.id == category.id }
            .takeIf { it >= 0 } ?: fallbackColorIndex
    } else {
        category.colorIndex
    }
    return CategoryColorPalette[paletteIndex.mod(CategoryColorPalette.size)]
}

fun categoryIconForKey(key: String): ImageVector = when (key) {
    "restaurant" -> Icons.Outlined.Restaurant
    "shopping_basket" -> Icons.Outlined.ShoppingBasket
    "directions_car" -> Icons.Outlined.DirectionsCar
    "home" -> Icons.Outlined.Home
    "bolt" -> Icons.Outlined.Bolt
    "shopping_bag" -> Icons.Outlined.ShoppingBag
    "school" -> Icons.Outlined.School
    "local_hospital" -> Icons.Outlined.LocalHospital
    "movie" -> Icons.Outlined.Movie
    "spa" -> Icons.Outlined.Spa
    "wifi" -> Icons.Outlined.Wifi
    "autorenew" -> Icons.Outlined.Autorenew
    "family_restroom" -> Icons.Outlined.People
    "payments" -> Icons.Outlined.Payments
    "laptop" -> Icons.Outlined.Laptop
    "store" -> Icons.Outlined.Storefront
    "menu_book" -> Icons.Outlined.MenuBook
    "card_giftcard" -> Icons.Outlined.CardGiftcard
    "trending_up" -> Icons.Outlined.TrendingUp
    "shield" -> Icons.Outlined.VerifiedUser
    "target" -> Icons.Outlined.Flag
    "transfer" -> Icons.Outlined.SwapHoriz
    else -> Icons.Outlined.Category
}

fun accountIconForType(type: AccountType): ImageVector = when (type) {
    AccountType.CASH -> Icons.Outlined.Wallet
    AccountType.BANK -> Icons.Outlined.AccountBalance
    AccountType.MFS -> Icons.Outlined.PhoneAndroid
    AccountType.SAVINGS -> Icons.Outlined.Savings
    AccountType.OTHER -> Icons.Outlined.CreditCard
}

fun billIconForType(type: BillType): ImageVector = when (type) {
    BillType.ELECTRICITY -> Icons.Outlined.Bolt
    BillType.GAS -> Icons.Outlined.LocalFireDepartment
    BillType.WATER -> Icons.Outlined.WaterDrop
    BillType.INTERNET -> Icons.Outlined.Wifi
    BillType.MOBILE_RECHARGE -> Icons.Outlined.Smartphone
    BillType.RENT -> Icons.Outlined.Home
    BillType.CREDIT_CARD -> Icons.Outlined.CreditCard
    BillType.OTHER -> Icons.Outlined.ReceiptLong
}
