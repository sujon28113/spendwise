package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.NetWorthSnapshotEntity
import com.example.data.local.CategoryEntity
import com.example.data.preferences.CurrencyOption
import com.example.domain.CategoryBreakdownItem
import com.example.domain.CurrencyFormatter
import com.example.domain.MonthlyPoint
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LocalSpendWiseColors
import kotlin.math.max

@Composable
fun MinimalDonutChart(
    items: List<CategoryBreakdownItem>,
    categories: List<CategoryEntity> = emptyList(),
    currency: CurrencyOption,
    centerLabel: String,
    centerAmount: Double,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(550),
        label = "donut_reveal"
    )
    var selectedIdx by remember(items) { mutableStateOf<Int?>(null) }
    val trackColor = MaterialTheme.colorScheme.outline
    val topItems = items.take(5)
    val selectedItem = selectedIdx?.let { items.getOrNull(it) }
    val itemColors = categoryColorsForBreakdown(items, categories)

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(134.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val strokeWidth = 20.dp.toPx()
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth)
                )
                if (items.isNotEmpty()) {
                    var startAngle = -90f
                    items.forEachIndexed { idx, item ->
                        val sweep = (item.percentage * 360f * progress).coerceAtLeast(2f)
                        val color = itemColors[idx]
                        val isSelected = selectedIdx == idx
                        drawArc(
                            color = if (selectedIdx == null || isSelected) color else color.copy(alpha = 0.35f),
                            startAngle = startAngle,
                            sweepAngle = (sweep - 3f).coerceAtLeast(1f),
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        startAngle += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = selectedItem?.categoryName ?: centerLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = LocalSpendWiseColors.current.mutedText,
                    maxLines = 2
                )
                Text(
                    text = if (hideBalances) "${currency.symbol}•••" else CurrencyFormatter.formatCompact(selectedItem?.amount ?: centerAmount, currency),
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            topItems.forEachIndexed { idx, item ->
                val color = itemColors[idx]
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { selectedIdx = if (selectedIdx == idx) null else idx }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(color)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.categoryName,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${(item.percentage * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp),
                        color = LocalSpendWiseColors.current.mutedText
                    )
                }
            }
        }
    }
}

@Composable
fun IncomeExpenseComparisonBars(
    points: List<MonthlyPoint>,
    currency: CurrencyOption? = null,
    hideBalances: Boolean = false,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    val maxVal = max(1.0, points.maxOfOrNull { max(it.income, it.expense) } ?: 1.0)
    val anim by animateFloatAsState(targetValue = 1f, animationSpec = tween(500), label = "bar_reveal")
    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot(color = semantic.positive, label = "Income")
                LegendDot(color = semantic.negative, label = "Expense")
            }
            val selected = selectedIdx?.let { points.getOrNull(it) }
            if (selected != null && currency != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${selected.label}: +${CurrencyFormatter.formatCompact(selected.income, currency)} / -${CurrencyFormatter.formatCompact(selected.expense, currency)}".let {
                            if (hideBalances) "${selected.label}: •••" else it
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty()) {
                            val idx = ((offset.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                            selectedIdx = if (selectedIdx == idx) null else idx
                        }
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val groupWidth = size.width / points.size
            val barWidth = 14.dp.toPx()
            val gap = 4.dp.toPx()
            val chartHeight = size.height - 8.dp.toPx()
            val radius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            val gridColor = Color.White.copy(alpha = 0.08f)
            for (line in 0..3) {
                val y = chartHeight * line / 3f
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
                )
            }

            points.forEachIndexed { idx, pt ->
                val centerX = idx * groupWidth + groupWidth / 2f
                val isSelected = selectedIdx == null || selectedIdx == idx
                val alpha = if (isSelected) 1f else 0.35f
                val incH = ((pt.income / maxVal).toFloat() * chartHeight * anim).coerceAtLeast(6.dp.toPx())
                val expH = ((pt.expense / maxVal).toFloat() * chartHeight * anim).coerceAtLeast(6.dp.toPx())
                val incTop = size.height - incH
                val expTop = size.height - expH

                drawRoundRect(
                    color = semantic.positive.copy(alpha = alpha),
                    topLeft = Offset(centerX - barWidth - gap / 2f, incTop),
                    size = Size(barWidth, incH),
                    cornerRadius = radius
                )
                drawRoundRect(
                    color = semantic.negative.copy(alpha = alpha),
                    topLeft = Offset(centerX + gap / 2f, expTop),
                    size = Size(barWidth, expH),
                    cornerRadius = radius
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedIdx == idx) MaterialTheme.colorScheme.onSurface else semantic.mutedText,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedIdx = if (selectedIdx == idx) null else idx },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun SpendingTrendLineChart(
    points: List<MonthlyPoint>,
    currency: CurrencyOption? = null,
    hideBalances: Boolean = false,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    val muted = semantic.mutedText
    val maxVal = max(1.0, points.maxOfOrNull { it.expense } ?: 1.0)
    val anim by animateFloatAsState(targetValue = 1f, animationSpec = tween(550), label = "trend_line")
    var selectedIdx by remember(points) { mutableStateOf<Int?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        val sel = selectedIdx?.let { points.getOrNull(it) }
        if (sel != null && currency != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Text(
                    text = "${sel.label} (${sel.yearMonth}): ${CurrencyFormatter.format(sel.expense, currency, hide = hideBalances)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        if (points.isNotEmpty()) {
                            val idx = ((offset.x / size.width) * points.size).toInt().coerceIn(0, points.lastIndex)
                            selectedIdx = if (selectedIdx == idx) null else idx
                        }
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val groupWidth = size.width / points.size
            val barWidth = (groupWidth * 0.52f).coerceIn(14.dp.toPx(), 36.dp.toPx())
            val chartHeight = size.height - 8.dp.toPx()
            val radius = CornerRadius(10.dp.toPx(), 10.dp.toPx())

            points.forEachIndexed { idx, pt ->
                val centerX = idx * groupWidth + groupWidth / 2f
                val isSelected = selectedIdx == null || selectedIdx == idx
                val alpha = if (isSelected) 1f else 0.35f
                val barH = ((pt.expense / maxVal).toFloat() * chartHeight * anim).coerceAtLeast(8.dp.toPx())
                val topY = size.height - barH

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            semantic.positive.copy(alpha = alpha),
                            semantic.positiveDeep.copy(alpha = alpha)
                        ),
                        startY = topY,
                        endY = size.height
                    ),
                    topLeft = Offset(centerX - barWidth / 2f, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = radius
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selectedIdx == idx) MaterialTheme.colorScheme.onSurface else muted,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedIdx = if (selectedIdx == idx) null else idx },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun NetWorthTrendChart(
    snapshots: List<NetWorthSnapshotEntity>,
    currency: CurrencyOption,
    hideBalances: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    val visibleSnapshots = snapshots.takeLast(6)
    val minVal = (visibleSnapshots.minOfOrNull { it.netWorth } ?: 0.0).coerceAtMost(0.0)
    val maxVal = max(1.0, visibleSnapshots.maxOfOrNull { it.netWorth } ?: 1.0)
    val span = max(1.0, maxVal - minVal)
    val anim by animateFloatAsState(targetValue = 1f, animationSpec = tween(550), label = "nw_trend")

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            if (visibleSnapshots.isEmpty()) return@Canvas
            val groupWidth = size.width / visibleSnapshots.size
            val barWidth = (groupWidth * 0.52f).coerceIn(14.dp.toPx(), 36.dp.toPx())
            val chartHeight = size.height - 8.dp.toPx()
            val radius = CornerRadius(10.dp.toPx(), 10.dp.toPx())

            visibleSnapshots.forEachIndexed { idx, sn ->
                val centerX = idx * groupWidth + groupWidth / 2f
                val norm = ((sn.netWorth - minVal) / span).toFloat().coerceIn(0f, 1f)
                val barH = (norm * chartHeight * anim).coerceAtLeast(8.dp.toPx())
                val topY = size.height - barH

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(semantic.positive, semantic.positiveDeep),
                        startY = topY,
                        endY = size.height
                    ),
                    topLeft = Offset(centerX - barWidth / 2f, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = radius
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            visibleSnapshots.forEach { sn ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(sn.yearMonth.takeLast(5), style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                    Text(
                        if (hideBalances) "•••" else CurrencyFormatter.formatCompact(sn.netWorth, currency),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = LocalSpendWiseColors.current.mutedText
        )
    }
}

fun categoryChartColors(items: List<CategoryBreakdownItem>): List<Color> {
    fun categoryKey(item: CategoryBreakdownItem) =
        item.categoryId?.let { "id:$it" } ?: "name:${item.categoryName}:${item.colorIndex}"

    val colorByCategory = mutableMapOf<String, Int>()
    val usedColors = mutableSetOf<Int>()
    items.distinctBy(::categoryKey).sortedWith(
        compareBy<CategoryBreakdownItem>(
            { it.colorIndex.mod(ChartPalette.size) },
            { it.categoryName.lowercase() },
            { it.categoryId ?: Long.MIN_VALUE }
        )
    ).forEach { item ->
        var colorIndex = item.colorIndex.mod(ChartPalette.size)
        var attempts = 0
        while (colorIndex in usedColors && attempts < ChartPalette.size) {
            colorIndex = (colorIndex + 1).mod(ChartPalette.size)
            attempts++
        }
        colorByCategory[categoryKey(item)] = colorIndex
        usedColors += colorIndex
    }
    return items.map { item ->
        ChartPalette[colorByCategory[categoryKey(item)] ?: item.colorIndex.mod(ChartPalette.size)]
    }
}

fun categoryColorsForBreakdown(
    items: List<CategoryBreakdownItem>,
    categories: List<CategoryEntity>
): List<Color> {
    val categoriesById = categories.associateBy { it.id }
    return items.map { item ->
        categoryColorFor(
            category = item.categoryId?.let { categoriesById[it] },
            categories = categories,
            fallbackColorIndex = item.colorIndex
        )
    }
}
