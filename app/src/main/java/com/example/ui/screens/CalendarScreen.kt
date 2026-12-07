package com.example.ui.screens

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.BillReminderEntity
import com.example.data.local.RecurringTransactionEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.billIconForType
import com.example.ui.theme.LocalSpendWiseColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class DayKey(val year: Int, val month: Int, val day: Int)

private fun dayKeyOf(millis: Long): DayKey {
    val c = Calendar.getInstance().apply { timeInMillis = millis }
    return DayKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onConfirmRecurring: (RecurringTransactionEntity) -> Unit,
    onMarkBillPaid: (Context, BillReminderEntity, Boolean, Long?) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances

    val todayKey = remember { dayKeyOf(System.currentTimeMillis()) }
    var isWeeklyView by remember { mutableStateOf(false) }
    var anchorMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var selectedDay by remember { mutableStateOf(todayKey) }

    val monthTitleFmt = remember { SimpleDateFormat("MMMM yyyy", Locale.ENGLISH) }
    val selectedDateFmt = remember { SimpleDateFormat("EEEE, dd MMM yyyy", Locale.ENGLISH) }
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }

    val txByDay = remember(state.transactions) {
        state.transactions.groupBy { dayKeyOf(it.timestamp) }
    }
    val billsByDay = remember(state.bills) {
        state.bills.filter { !it.isPaid }.groupBy { dayKeyOf(it.dueDate) }
    }
    val recurringByDay = remember(state.recurring) {
        state.recurring.filter { it.isEnabled }.groupBy { dayKeyOf(it.nextDueDate) }
    }

    val selectedCalMillis = remember(selectedDay) {
        Calendar.getInstance().apply {
            set(selectedDay.year, selectedDay.month, selectedDay.day, 12, 0, 0)
        }.timeInMillis
    }

    val dayTransactions = txByDay[selectedDay].orEmpty()
    val dayBills = billsByDay[selectedDay].orEmpty()
    val dayRecurring = recurringByDay[selectedDay].orEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Financial Calendar") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = {
                        anchorMillis = System.currentTimeMillis()
                        selectedDay = todayKey
                    }) {
                        Text("Today")
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = {
                            val c = Calendar.getInstance().apply {
                                timeInMillis = anchorMillis
                                if (isWeeklyView) add(Calendar.WEEK_OF_YEAR, -1) else add(Calendar.MONTH, -1)
                            }
                            anchorMillis = c.timeInMillis
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous")
                        }
                        Text(
                            text = monthTitleFmt.format(Date(anchorMillis)),
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(onClick = {
                            val c = Calendar.getInstance().apply {
                                timeInMillis = anchorMillis
                                if (isWeeklyView) add(Calendar.WEEK_OF_YEAR, 1) else add(Calendar.MONTH, 1)
                            }
                            anchorMillis = c.timeInMillis
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next")
                        }
                    }

                    SingleChoiceSegmentedButtonRow {
                        SegmentedButton(
                            selected = !isWeeklyView,
                            onClick = { isWeeklyView = false },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("calendar_monthly_toggle")
                        ) { Text("Month", style = MaterialTheme.typography.labelMedium) }
                        SegmentedButton(
                            selected = isWeeklyView,
                            onClick = { isWeeklyView = true },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("calendar_weekly_toggle")
                        ) { Text("Week", style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }

            // Calendar Grid
            item {
                CleanCard(contentPadding = PaddingValues(12.dp)) {
                    val weekDays = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
                    Row(modifier = Modifier.fillMaxWidth()) {
                        weekDays.forEach { d ->
                            Text(
                                text = d,
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.mutedText,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    val cells: List<DayKey?> = remember(anchorMillis, isWeeklyView) {
                        if (isWeeklyView) {
                            val c = Calendar.getInstance().apply {
                                timeInMillis = anchorMillis
                                set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
                            }
                            (0 until 7).map {
                                val k = DayKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
                                c.add(Calendar.DAY_OF_YEAR, 1)
                                k
                            }
                        } else {
                            val c = Calendar.getInstance().apply {
                                timeInMillis = anchorMillis
                                set(Calendar.DAY_OF_MONTH, 1)
                            }
                            val leadingBlanks = c.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
                            val daysInMonth = c.getActualMaximum(Calendar.DAY_OF_MONTH)
                            val y = c.get(Calendar.YEAR)
                            val m = c.get(Calendar.MONTH)
                            buildList {
                                repeat(leadingBlanks) { add(null) }
                                for (d in 1..daysInMonth) add(DayKey(y, m, d))
                                while (size % 7 != 0) add(null)
                            }
                        }
                    }

                    cells.chunked(7).forEach { weekRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            weekRow.forEach { day ->
                                if (day == null) {
                                    Box(modifier = Modifier.weight(1f).height(46.dp))
                                } else {
                                    val isSelected = day == selectedDay
                                    val isToday = day == todayKey
                                    val dayTx = txByDay[day].orEmpty()
                                    val dayBill = billsByDay[day].orEmpty()
                                    val dayRec = recurringByDay[day].orEmpty()
                                    val hasIncome = dayTx.any { it.type == TransactionType.INCOME } ||
                                        dayRec.any { it.type == TransactionType.INCOME }
                                    val hasExpenseOrDue = dayTx.any { it.type == TransactionType.EXPENSE } ||
                                        dayBill.isNotEmpty() ||
                                        dayRec.any { it.type == TransactionType.EXPENSE }

                                    Surface(
                                        onClick = { selectedDay = day },
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isToday -> MaterialTheme.colorScheme.surfaceVariant
                                            else -> androidx.compose.ui.graphics.Color.Transparent
                                        },
                                        border = if (isToday && !isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                        modifier = Modifier.weight(1f).height(46.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = day.day.toString(),
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = if (isSelected || isToday) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                if (hasIncome) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else semantic.positive)
                                                    )
                                                }
                                                if (hasExpenseOrDue) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(if (isSelected) MaterialTheme.colorScheme.onPrimary else semantic.negative)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(semantic.positive))
                            Spacer(Modifier.width(6.dp))
                            Text("Income", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(semantic.negative))
                            Spacer(Modifier.width(6.dp))
                            Text("Expenses / Bills / Renewals", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                        }
                    }
                }
            }

            // Selected Day Header
            item {
                Text(
                    text = selectedDateFmt.format(Date(selectedCalMillis)),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (dayBills.isEmpty() && dayRecurring.isEmpty() && dayTransactions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Outlined.EventAvailable,
                        title = "No scheduled bills or entries",
                        subtitle = "Select another highlighted date to inspect bills, subscriptions, or transactions."
                    )
                }
            }

            if (dayBills.isNotEmpty()) {
                item {
                    Text("Upcoming Bills Due", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                }
                items(dayBills, key = { "bill_${it.id}" }) { bill ->
                    CleanCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(billIconForType(bill.billType), contentDescription = null, tint = semantic.warning)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bill.title, style = MaterialTheme.typography.titleSmall)
                                Text(bill.billType.label, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                            }
                            Text(CurrencyFormatter.format(bill.amount, currency, hide = hide), style = MaterialTheme.typography.titleSmall, color = semantic.negative)
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = {
                                    val accId = bill.accountId ?: state.accounts.firstOrNull { !it.isArchived }?.id
                                    onMarkBillPaid(context, bill, true, accId)
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("Pay") }
                        }
                    }
                }
            }

            if (dayRecurring.isNotEmpty()) {
                item {
                    Text("Recurring & Subscriptions Due", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                }
                items(dayRecurring, key = { "rec_${it.id}" }) { rec ->
                    CleanCard {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (rec.isSubscription) Icons.Outlined.Subscriptions else Icons.Outlined.Autorenew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${rec.frequency.label} · ${accMap[rec.accountId]?.name ?: "Account"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.mutedText
                                )
                            }
                            Text(
                                CurrencyFormatter.format(rec.amount, currency, hide = hide),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (rec.type == TransactionType.INCOME) semantic.positive else semantic.negative
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = { onConfirmRecurring(rec) },
                                shape = RoundedCornerShape(8.dp)
                            ) { Text("Record") }
                        }
                    }
                }
            }

            if (dayTransactions.isNotEmpty()) {
                item {
                    Text("Recorded Transactions", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                }
                items(dayTransactions, key = { "tx_${it.id}" }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        category = tx.categoryId?.let { catMap[it] },
                        accountName = accMap[tx.accountId]?.name ?: "Account",
                        toAccountName = tx.toAccountId?.let { accMap[it]?.name },
                        currency = currency,
                        hide = hide,
                        onClick = { onEditTransaction(tx) }
                    )
                }
            }
        }
    }
}
