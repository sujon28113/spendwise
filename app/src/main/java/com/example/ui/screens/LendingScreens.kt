package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import com.example.data.local.*
import com.example.domain.CurrencyFormatter
import com.example.domain.DebtCalculator
import com.example.ui.SpendWiseUiState
import com.example.ui.components.AnimatedProgressBar
import com.example.ui.components.CleanCard
import com.example.ui.components.DismissKeyboardOnBack
import com.example.ui.components.ObsidianFilterPill
import com.example.ui.components.SpendWiseBottomSheet
import com.example.ui.theme.AppBackground
import com.example.ui.theme.AppAmber
import com.example.ui.theme.AppGreen
import com.example.ui.theme.AppHairline
import com.example.ui.theme.AppInset
import com.example.ui.theme.AppRed
import com.example.ui.theme.AppSurface
import com.example.ui.theme.AppSuggestionSurface
import com.example.ui.theme.AppText
import com.example.ui.theme.CategoryColorPalette
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.SpendWiseDimens
import com.example.ui.theme.SpendWiseMetricStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private enum class DebtFilter { ALL, LENT, BORROWED, SETTLED }
private val debtDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

private fun remainingAmount(debt: DebtEntity, payments: List<DebtPaymentEntity>) =
    DebtCalculator.remainingAmount(debt, payments)

private fun overdueDays(dueDate: Long?): Long {
    if (dueDate == null) return 0L
    fun dayStart(millis: Long) = Calendar.getInstance().apply {
        timeInMillis = millis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return ((dayStart(System.currentTimeMillis()) - dayStart(dueDate)) / 86_400_000L).coerceAtLeast(0L)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LendBorrowScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onSaveDebt: (DebtEntity, String, String, (Boolean) -> Unit) -> Unit,
    onDeleteDebt: (DebtEntity) -> Unit,
    onSavePayment: (DebtPaymentEntity, (Boolean) -> Unit) -> Unit,
    onDeletePayment: (DebtPaymentEntity) -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    var filter by remember { mutableStateOf(DebtFilter.ALL) }
    var selectedPerson by remember { mutableStateOf<DebtPersonEntity?>(null) }
    var selectedDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var addingDebt by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var payingDebt by remember { mutableStateOf<DebtEntity?>(null) }
    var editingPayment by remember { mutableStateOf<DebtPaymentEntity?>(null) }
    var deleteDebtConfirm by remember { mutableStateOf<DebtEntity?>(null) }
    var deletePaymentConfirm by remember { mutableStateOf<DebtPaymentEntity?>(null) }
    val personMap = remember(state.debtPeople) { state.debtPeople.associateBy { it.id } }

    BackHandler(enabled = selectedDebt != null || selectedPerson != null) {
        if (selectedDebt != null) selectedDebt = null else selectedPerson = null
    }

    if (addingDebt || editingDebt != null) {
        DebtEditorSheet(
            accounts = state.snapshot?.accountBalances.orEmpty().map { it.account to it.balance },
            people = state.debtPeople,
            existing = editingDebt,
            currency = currency,
            onDismiss = { addingDebt = false; editingDebt = null },
            onSave = { debt, name, note, done ->
                onSaveDebt(debt, name, note) { success ->
                    if (success) {
                        addingDebt = false
                        editingDebt = null
                    }
                    done(success)
                }
            }

            @Composable
            private fun AmountQuickChip(label: String, onClick: () -> Unit) {
                Surface(
                    onClick = onClick,
                    modifier = Modifier.height(40.dp),
                    shape = CircleShape,
                    color = AppInset,
                    border = BorderStroke(1.dp, AppHairline)
                ) {
                    Box(
                        Modifier.padding(horizontal = SpendWiseDimens.Space16),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp), color = AppText)
                    }
                }
            }

            @Composable
            private fun BalanceWarning(
                accountName: String,
                balanceAfter: Double,
                currency: com.example.data.preferences.CurrencyOption
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = AppAmber.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(SpendWiseDimens.Space16)
                ) {
                    Text(
                        "$accountName will go to ${formatSignedBalance(balanceAfter, currency)}",
                        modifier = Modifier.padding(SpendWiseDimens.Space12),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = AppAmber
                    )
                }
            }
        )
    }
    if (payingDebt != null || editingPayment != null) {
        val debt = payingDebt ?: state.debts.firstOrNull { it.id == editingPayment?.debtId }
        if (debt != null) {
            DebtPaymentSheet(
                debt = debt,
                payments = state.debtPayments,
                accounts = state.snapshot?.accountBalances.orEmpty().map { it.account to it.balance },
                currency = currency,
                existing = editingPayment,
                onDismiss = { payingDebt = null; editingPayment = null },
                onSave = { payment, done ->
                    onSavePayment(payment) { success ->
                        if (success) {
                            payingDebt = null
                            editingPayment = null
                        }
                        done(success)
                    }
                }
            )
        }
    }
    if (deleteDebtConfirm != null) {
        AlertDialog(
            onDismissRequest = { deleteDebtConfirm = null },
            title = { Text("Delete debt?") },
            text = { Text("This also removes its payment history and reverses linked account balance changes.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteDebt(deleteDebtConfirm!!)
                    selectedDebt = null
                    deleteDebtConfirm = null
                }) { Text("Delete", color = semantic.negative) }
            },
            dismissButton = { TextButton(onClick = { deleteDebtConfirm = null }) { Text("Cancel") } }
        )
    }
    if (deletePaymentConfirm != null) {
        AlertDialog(
            onDismissRequest = { deletePaymentConfirm = null },
            title = { Text("Delete payment?") },
            text = { Text("The payment will be removed and its account balance effect reversed.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePayment(deletePaymentConfirm!!)
                    deletePaymentConfirm = null
                }) { Text("Delete", color = semantic.negative) }
            },
            dismissButton = { TextButton(onClick = { deletePaymentConfirm = null }) { Text("Cancel") } }
        )
    }

    Scaffold(
        containerColor = AppBackground,
        topBar = {
            val isHome = selectedPerson == null && selectedDebt == null
            val title = selectedDebt?.let { "Debt details" } ?: selectedPerson?.name ?: "Lend & Borrow"
            val back = {
                when {
                    selectedDebt != null -> selectedDebt = null
                    selectedPerson != null -> selectedPerson = null
                    else -> onBack()
                }
            }
            Column(
                Modifier.fillMaxWidth().background(AppBackground).windowInsetsPadding(WindowInsets.statusBars)
            ) {
                Box(
                    Modifier.fillMaxWidth().height(SpendWiseDimens.CompactButtonHeight).padding(horizontal = SpendWiseDimens.ScreenMargin)
                ) {
                    Surface(
                        onClick = back,
                        modifier = Modifier.size(SpendWiseDimens.HeaderCircleSize).align(Alignment.CenterStart),
                        shape = CircleShape,
                        color = AppSurface
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = AppText)
                        }
                    }
                    Text(
                        text = title,
                        modifier = if (isHome) Modifier.align(Alignment.CenterStart).fillMaxWidth()
                            .padding(
                                start = SpendWiseDimens.HeaderCircleSize + SpendWiseDimens.Space12,
                                end = SpendWiseDimens.HeaderCircleSize * 2
                            )
                        else Modifier.align(Alignment.Center)
                            .padding(horizontal = SpendWiseDimens.HeaderCircleSize + SpendWiseDimens.Space16),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = if (isHome) 26.sp else 20.sp),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isHome) {
                        Button(
                            onClick = { addingDebt = true },
                            modifier = Modifier.height(SpendWiseDimens.CompactButtonHeight).align(Alignment.CenterEnd),
                            contentPadding = PaddingValues(horizontal = SpendWiseDimens.Space12),
                            shape = CircleShape
                        ) {
                            Text("+ Add", style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp))
                        }
                    }
                }
            }
        }
    ) { padding ->
        when {
            selectedDebt != null -> {
                val debt = state.debts.firstOrNull { it.id == selectedDebt!!.id }
                if (debt != null) {
                    DebtDetails(
                        debt = debt,
                        payments = state.debtPayments.filter { it.debtId == debt.id },
                        accounts = state.accounts.associateBy { it.id },
                        currency = currency,
                        onEdit = { editingDebt = debt },
                        onDelete = { deleteDebtConfirm = debt },
                        onEditPayment = { editingPayment = it },
                        onDeletePayment = { deletePaymentConfirm = it },
                        modifier = Modifier.padding(padding)
                    )
                }
            }
            selectedPerson != null -> {
                val person = selectedPerson!!
                val personDebts = state.debts.filter { it.personId == person.id }
                PersonDebts(
                    person = person,
                    debts = personDebts,
                    payments = state.debtPayments,
                    currency = currency,
                    onSelectDebt = { selectedDebt = it },
                    onPay = { payingDebt = it },
                    modifier = Modifier.padding(padding)
                )
            }
            else -> {
                val openDebts = state.debts.filter { remainingAmount(it, state.debtPayments) > 0.0 }
                val lentOpen = openDebts.filter { it.direction == DebtDirection.LENT }
                val borrowedOpen = openDebts.filter { it.direction == DebtDirection.BORROWED }
                val filteredDebts = when (filter) {
                    DebtFilter.ALL -> state.debts
                    DebtFilter.LENT -> state.debts.filter { it.direction == DebtDirection.LENT && remainingAmount(it, state.debtPayments) > 0.0 }
                    DebtFilter.BORROWED -> state.debts.filter { it.direction == DebtDirection.BORROWED && remainingAmount(it, state.debtPayments) > 0.0 }
                    DebtFilter.SETTLED -> state.debts.filter { remainingAmount(it, state.debtPayments) == 0.0 }
                }
                val people = filteredDebts.mapNotNull { personMap[it.personId] }.distinctBy { it.id }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(vertical = SpendWiseDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space16)
                ) {
                    item {
                        CleanCard(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = SpendWiseDimens.Space16)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                SummaryColumn("They owe me", lentOpen.sumOf { remainingAmount(it, state.debtPayments) }, currency, semantic.positive, Modifier.weight(1f))
                                SummaryColumn("I owe", borrowedOpen.sumOf { remainingAmount(it, state.debtPayments) }, currency, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                val net = lentOpen.sumOf { remainingAmount(it, state.debtPayments) } -
                                    borrowedOpen.sumOf { remainingAmount(it, state.debtPayments) }
                                SummaryColumn("Net", net, currency, if (net >= 0) semantic.positive else semantic.negative, Modifier.weight(1f))
                            }
                        }
                    }
                    item {
                        LazyRow(
                            modifier = Modifier.fillParentMaxWidth(),
                            contentPadding = PaddingValues(horizontal = SpendWiseDimens.ScreenMargin),
                            horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space8)
                        ) {
                            items(
                                listOf(
                                    DebtFilter.ALL to "All",
                                    DebtFilter.LENT to "They owe me",
                                    DebtFilter.BORROWED to "I owe",
                                    DebtFilter.SETTLED to "Settled"
                                )
                            ) { (value, label) ->
                                ObsidianFilterPill(label, selected = filter == value, onClick = { filter = value })
                            }
                        }
                    }
                    if (people.isEmpty()) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin)
                                    .padding(vertical = SpendWiseDimens.Space40),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    Modifier.size(SpendWiseDimens.IconCircleSize)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Outlined.SwapHoriz, null, modifier = Modifier.size(SpendWiseDimens.Space20), tint = semantic.mutedText)
                                }
                                Spacer(Modifier.height(SpendWiseDimens.Space12))
                                Text("Keep track of money you lend and borrow.", color = semantic.mutedText)
                                Spacer(Modifier.height(SpendWiseDimens.Space16))
                                Button(onClick = { addingDebt = true }, shape = CircleShape, modifier = Modifier.height(SpendWiseDimens.CompactButtonHeight)) { Text("+ Add") }
                            }
                        }
                    } else {
                        if (filter == DebtFilter.ALL || filter == DebtFilter.LENT) {
                            val grouped = groupPeople(people, filteredDebts, DebtDirection.LENT, state.debtPayments)
                            if (grouped.isNotEmpty()) {
                                item {
                                    Text(
                                        "They owe me",
                                        modifier = Modifier.padding(horizontal = SpendWiseDimens.ScreenMargin),
                                        color = semantic.mutedText,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)
                                    )
                                }
                            }
                            item {
                                if (grouped.isNotEmpty()) CleanCard(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin),
                                    contentPadding = PaddingValues(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space4)
                                ) { PersonGroup(grouped, state.debtPayments, currency, true, onPerson = { selectedPerson = it }) }
                            }
                        }
                        if (filter == DebtFilter.ALL || filter == DebtFilter.BORROWED) {
                            val grouped = groupPeople(people, filteredDebts, DebtDirection.BORROWED, state.debtPayments)
                            if (grouped.isNotEmpty()) {
                                item {
                                    Text(
                                        "I owe",
                                        modifier = Modifier.padding(horizontal = SpendWiseDimens.ScreenMargin),
                                        color = semantic.mutedText,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)
                                    )
                                }
                            }
                            item {
                                if (grouped.isNotEmpty()) CleanCard(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin),
                                    contentPadding = PaddingValues(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space4)
                                ) { PersonGroup(grouped, state.debtPayments, currency, false, onPerson = { selectedPerson = it }) }
                            }
                        }
                        if (filter == DebtFilter.SETTLED) {
                            item {
                                CleanCard(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin),
                                    contentPadding = PaddingValues(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space4)
                                ) {
                                    PersonGroup(
                                        groupPeople(people, filteredDebts, null, state.debtPayments),
                                        state.debtPayments,
                                        currency,
                                        true,
                                        onPerson = { selectedPerson = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryColumn(
    label: String,
    value: Double,
    currency: com.example.data.preferences.CurrencyOption,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(end = SpendWiseDimens.Space4)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = LocalSpendWiseColors.current.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            CurrencyFormatter.format(value, currency),
            style = SpendWiseMetricStyle,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun groupPeople(
    people: List<DebtPersonEntity>,
    debts: List<DebtEntity>,
    direction: DebtDirection?,
    payments: List<DebtPaymentEntity>
) = people.mapNotNull { person ->
    val own = debts.filter { it.personId == person.id && (direction == null || it.direction == direction) }
    if (own.isEmpty()) null else person to own
}

@Composable
private fun PersonGroup(
    grouped: List<Pair<DebtPersonEntity, List<DebtEntity>>>,
    payments: List<DebtPaymentEntity>,
    currency: com.example.data.preferences.CurrencyOption,
    lent: Boolean,
    onPerson: (DebtPersonEntity) -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    Column {
        grouped.forEachIndexed { index, (person, debts) ->
            Row(
                Modifier.fillMaxWidth().height(SpendWiseDimens.CompactListRowHeight).clip(RoundedCornerShape(SpendWiseDimens.Space12))
                    .clickable { onPerson(person) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                val paletteColor = CategoryColorPalette[(person.id % CategoryColorPalette.size).toInt()]
                Box(
                    Modifier.size(SpendWiseDimens.IconCircleSize).clip(CircleShape).background(paletteColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(person.name.take(1).uppercase(), color = paletteColor, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(SpendWiseDimens.Space12))
                Column(Modifier.weight(1f)) {
                    Text(person.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val open = debts.filter { remainingAmount(it, payments) > 0.0 }
                    val nearest = open.mapNotNull { it.dueDate }.minOrNull()
                    val overdueDebts = open.filter { overdueDays(it.dueDate) > 0L }
                    val overdue = overdueDebts.isNotEmpty()
                    Text(
                        when {
                            overdue -> {
                                val oldest = overdueDebts.maxBy { overdueDays(it.dueDate) }
                                val days = overdueDays(oldest.dueDate)
                                "Overdue · $days days"
                            }
                            nearest != null -> "${open.size} open · next due ${debtDateFormat.format(Date(nearest))}"
                            else -> "${open.size} open"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) semantic.negative else semantic.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(SpendWiseDimens.Space8))
                Text(
                    CurrencyFormatter.format(debts.sumOf { remainingAmount(it, payments) }, currency),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (lent) semantic.positive else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            if (index != grouped.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }
    }
}

@Composable
private fun PersonDebts(
    person: DebtPersonEntity,
    debts: List<DebtEntity>,
    payments: List<DebtPaymentEntity>,
    currency: com.example.data.preferences.CurrencyOption,
    onSelectDebt: (DebtEntity) -> Unit,
    onPay: (DebtEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(SpendWiseDimens.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space16)
    ) {
        item {
            CleanCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    SummaryColumn("They owe me", debts.filter { it.direction == DebtDirection.LENT }.sumOf { remainingAmount(it, payments) }, currency, semantic.positive, Modifier.weight(1f))
                    SummaryColumn("I owe", debts.filter { it.direction == DebtDirection.BORROWED }.sumOf { remainingAmount(it, payments) }, currency, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                }
            }
        }
        items(debts.sortedBy { remainingAmount(it, payments) == 0.0 }) { debt ->
            DebtCard(
                debt = debt,
                payments = payments,
                currency = currency,
                onClick = { onSelectDebt(debt) },
                onPay = { onPay(debt) }
            )
        }
        if (debts.isEmpty()) item { Text("No debts recorded for ${person.name}.", color = semantic.mutedText) }
    }
}

@Composable
private fun DebtCard(
    debt: DebtEntity,
    payments: List<DebtPaymentEntity>,
    currency: com.example.data.preferences.CurrencyOption,
    onClick: () -> Unit,
    onPay: () -> Unit,
    showDetailsButton: Boolean = true
) {
    val semantic = LocalSpendWiseColors.current
    val remaining = remainingAmount(debt, payments)
    val settled = remaining == 0.0
    val paid = DebtCalculator.paidAmount(debt, payments)
    val overdue = overdueDays(debt.dueDate) > 0L && !settled
    val status = when {
        settled -> "Settled"
        overdue -> "Overdue"
        else -> "Open"
    }
    val progress by animateFloatAsState(
        targetValue = if (debt.amount > 0) (1.0 - remaining / debt.amount).toFloat() else 1f,
        label = "debt payment progress"
    )
    CleanCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        containerColor = if (settled) AppSurface.copy(alpha = 0.55f) else AppSurface,
        contentPadding = PaddingValues(SpendWiseDimens.Space16)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = if (debt.direction == DebtDirection.LENT) AppGreen.copy(alpha = 0.16f) else AppInset
            ) {
                Text(
                    if (debt.direction == DebtDirection.LENT) "Lent" else "Borrowed",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (debt.direction == DebtDirection.LENT) AppGreen else MaterialTheme.colorScheme.onSurface
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    status,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        settled -> semantic.positive
                        overdue -> semantic.negative
                        else -> semantic.mutedText
                    }
                )
                if (settled) {
                    Spacer(Modifier.width(SpendWiseDimens.Space4))
                    Icon(Icons.Outlined.Check, "Settled", tint = semantic.positive, modifier = Modifier.size(16.dp))
                }
            }
        }
        Text(
            CurrencyFormatter.format(remaining, currency),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
        Spacer(Modifier.height(SpendWiseDimens.Space4))
        Text(
            buildString {
                append(if (debt.direction == DebtDirection.LENT) "Lent " else "Borrowed ")
                append(debtDateFormat.format(Date(debt.date)))
                debt.dueDate?.let { append(" · due ${debtDateFormat.format(Date(it))}") }
            },
            color = semantic.mutedText,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(SpendWiseDimens.Space16))
        AnimatedProgressBar(
            progress = progress,
            color = AppText,
            modifier = Modifier.fillMaxWidth(),
            heightDp = 8
        )
        Spacer(Modifier.height(SpendWiseDimens.Space8))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                "${CurrencyFormatter.format(paid, currency)} ${if (debt.direction == DebtDirection.LENT) "received" else "paid"}",
                color = semantic.mutedText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1
            )
            Text(
                "of ${CurrencyFormatter.format(debt.amount, currency)}",
                color = semantic.mutedText,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(SpendWiseDimens.Space16))
        if (!settled) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)) {
                Button(
                    onClick = onPay,
                    modifier = Modifier.weight(1f).height(SpendWiseDimens.CompactButtonHeight),
                    shape = CircleShape
                ) {
                    Text(if (debt.direction == DebtDirection.LENT) "Receive" else "Pay")
                }
                if (showDetailsButton) {
                    Button(
                        onClick = onClick,
                        modifier = Modifier.weight(1f).height(SpendWiseDimens.CompactButtonHeight),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, AppHairline),
                        colors = ButtonDefaults.buttonColors(containerColor = AppInset, contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Text("Details")
                    }
                }
            }
        } else if (showDetailsButton) {
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().height(SpendWiseDimens.CompactButtonHeight),
                shape = CircleShape,
                border = BorderStroke(1.dp, AppHairline),
                colors = ButtonDefaults.buttonColors(containerColor = AppInset, contentColor = MaterialTheme.colorScheme.onSurface)
            ) {
                Text("Details")
            }
        }
    }
}

@Composable
private fun DebtDetails(
    debt: DebtEntity,
    payments: List<DebtPaymentEntity>,
    accounts: Map<Long, AccountEntity>,
    currency: com.example.data.preferences.CurrencyOption,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onEditPayment: (DebtPaymentEntity) -> Unit,
    onDeletePayment: (DebtPaymentEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(SpendWiseDimens.ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space16)
    ) {
        item {
            DebtCard(debt, payments, currency, onClick = {}, onPay = {}, showDetailsButton = false)
            Text(
                "History",
                color = semantic.mutedText,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                modifier = Modifier.padding(top = SpendWiseDimens.Space8)
            )
        }
        item {
            CleanCard {
                HistoryRow(
                    title = if (debt.direction == DebtDirection.LENT) "Lent" else "Borrowed",
                    subtitle = "${debt.accountId?.let { accounts[it]?.name } ?: "No account"} · ${debtDateFormat.format(Date(debt.date))}",
                    amount = debt.amount,
                    incoming = debt.direction == DebtDirection.BORROWED,
                    currency = currency
                )
                payments.sortedBy { it.date }.forEach { payment ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HistoryRow(
                            title = if (debt.direction == DebtDirection.LENT) "Received" else "Paid",
                            subtitle = "${accounts[payment.accountId]?.name ?: "Account"} · ${debtDateFormat.format(Date(payment.date))}",
                            amount = payment.amount,
                            incoming = debt.direction == DebtDirection.LENT,
                            currency = currency,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { onEditPayment(payment) }) { Icon(Icons.Outlined.Edit, "Edit payment") }
                        IconButton(onClick = { onDeletePayment(payment) }) { Icon(Icons.Outlined.Delete, "Delete payment") }
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(SpendWiseDimens.ButtonHeight),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, AppHairline),
                    colors = ButtonDefaults.buttonColors(containerColor = AppInset, contentColor = MaterialTheme.colorScheme.onSurface)
                ) { Text("Edit") }
                Button(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f).height(SpendWiseDimens.ButtonHeight),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, AppHairline),
                    colors = ButtonDefaults.buttonColors(containerColor = AppInset, contentColor = AppRed)
                ) { Text("Delete", color = AppRed) }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    title: String,
    subtitle: String,
    amount: Double,
    incoming: Boolean,
    currency: com.example.data.preferences.CurrencyOption,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    Row(modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(SpendWiseDimens.IconCircleSize).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(if (incoming) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward, null, tint = if (incoming) semantic.positive else MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.width(SpendWiseDimens.Space12))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            "${if (incoming) "+" else "−"}${CurrencyFormatter.format(amount, currency)}",
            style = MaterialTheme.typography.titleMedium,
            color = if (incoming) semantic.positive else MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun LendingTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    singleLine: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(SpendWiseDimens.Space16)
    Box(
        modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(shape)
            .background(AppInset)
            .border(
                BorderStroke(if (focused) 1.5.dp else 1.dp, if (focused) AppText.copy(alpha = 0.4f) else AppHairline),
                shape
            )
            .padding(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space12),
        contentAlignment = Alignment.CenterStart
    ) {
        if (value.isEmpty()) {
            Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = LocalSpendWiseColors.current.mutedText)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = singleLine,
            keyboardOptions = keyboardOptions,
            interactionSource = interactionSource,
            textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp)
        )
    }
}

@Composable
private fun LendingAmountField(
    value: String,
    currencySymbol: String,
    onValueChange: (String) -> Unit
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Amount", style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp), color = LocalSpendWiseColors.current.mutedText)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(currencySymbol, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 28.sp), color = LocalSpendWiseColors.current.mutedText)
            CompositionLocalProvider(
                LocalTextSelectionColors provides TextSelectionColors(
                    handleColor = Color.Transparent,
                    backgroundColor = AppText.copy(alpha = 0.2f)
                )
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.widthIn(min = 100.dp, max = 260.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    visualTransformation = ThousandsSeparatorTransformation,
                    cursorBrush = SolidColor(AppText),
                    textStyle = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
            }
        }
    }
}

@Composable
private fun LendingSegmentedControl(
    selected: DebtDirection,
    onSelect: (DebtDirection) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(AppInset).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        DebtDirection.entries.forEach { option ->
            val isSelected = selected == option
            Surface(
                onClick = { onSelect(option) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                shape = CircleShape,
                color = if (isSelected) AppSurface else Color.Transparent
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        if (option == DebtDirection.LENT) "They owe me" else "I owe them",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) AppText else LocalSpendWiseColors.current.mutedText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DebtEditorSheet(
    accounts: List<Pair<AccountEntity, Double>>,
    people: List<DebtPersonEntity>,
    existing: DebtEntity?,
    currency: com.example.data.preferences.CurrencyOption,
    onDismiss: () -> Unit,
    onSave: (DebtEntity, String, String, (Boolean) -> Unit) -> Unit
) {
    var direction by remember(existing) { mutableStateOf(existing?.direction ?: DebtDirection.LENT) }
    var personName by remember(existing, people) { mutableStateOf(people.firstOrNull { it.id == existing?.personId }?.name.orEmpty()) }
    var amountText by remember(existing) { mutableStateOf(existing?.amount?.let(::amountInput).orEmpty()) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var selectedDate by remember(existing) { mutableLongStateOf(existing?.date ?: System.currentTimeMillis()) }
    var dueDate by remember(existing) { mutableStateOf(existing?.dueDate) }
    var accountId by remember(existing, accounts) {
        mutableLongStateOf(existing?.accountId ?: accounts.firstOrNull()?.first?.id ?: 0L)
    }
    var affectsBalance by remember(existing) { mutableStateOf(existing?.affectsBalance ?: true) }
    var showPeople by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val amount = amountText.toDoubleOrNull() ?: 0.0
    val selectedBalance = accounts.firstOrNull { it.first.id == accountId }?.second ?: 0.0
    val balanceAfter = debtBalanceAfter(direction, affectsBalance, selectedBalance, amount, isPayment = false)
    val showBalanceWarning = existing == null && accountId != 0L &&
        shouldWarnForDebtOutflow(direction, affectsBalance, balanceAfter, isPayment = false)
    SpendWiseBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppSurface
    ) {
        DismissKeyboardOnBack()
        Column(
            Modifier.fillMaxWidth().fillMaxHeight()
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(horizontal = SpendWiseDimens.ScreenMargin)
                    .padding(bottom = SpendWiseDimens.ButtonHeight + SpendWiseDimens.Space24),
                verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)
            ) {
                Text(
                    if (existing == null) "Add debt" else "Edit debt",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                LendingSegmentedControl(selected = direction, onSelect = { direction = it })
                Column(verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space8)) {
                    LendingTextField(
                        value = personName,
                        onValueChange = { personName = it; showPeople = true },
                        placeholder = "Person"
                    )
                    val matchingPeople = people.filter { it.name.contains(personName, true) }.take(5)
                    if (showPeople && matchingPeople.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = AppSuggestionSurface,
                            shape = RoundedCornerShape(SpendWiseDimens.Space16)
                        ) {
                            Column {
                                matchingPeople.forEach { person ->
                                    Text(
                                        person.name,
                                        modifier = Modifier.fillMaxWidth().clickable {
                                            personName = person.name
                                            showPeople = false
                                        }.padding(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space12),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
                LendingAmountField(amountText, currency.symbol) { amountText = decimalInput(it) }
                LendingDateField("Date", selectedDate) { selectedDate = it ?: System.currentTimeMillis() }
                LendingDateField("Due date (optional)", dueDate) { dueDate = it }
                AccountPicker(accounts, accountId, if (direction == DebtDirection.LENT) "Taken from" else "Received into", currency) {
                    accountId = it
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = affectsBalance, onCheckedChange = { affectsBalance = it })
                    Spacer(Modifier.width(SpendWiseDimens.Space8))
                    Text("Update account balance")
                }
                if (showBalanceWarning) {
                    BalanceWarning(
                        accountName = accounts.firstOrNull { it.first.id == accountId }?.first?.name ?: "Account",
                        balanceAfter = balanceAfter,
                        currency = currency
                    )
                }
                LendingTextField(value = note, onValueChange = { note = it }, placeholder = "Note (optional)", singleLine = false)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (personName.isBlank() || amount == null || amount <= 0.0 || (affectsBalance && accountId == 0L)) {
                        error = "Enter a person's name, an amount above zero, and an account when updating balances."
                    } else {
                        saving = true
                        val person = people.firstOrNull { it.name.equals(personName.trim(), true) }
                        val debt = DebtEntity(
                            id = existing?.id ?: 0L,
                            personId = person?.id ?: existing?.personId ?: 0L,
                            direction = direction,
                            amount = amount,
                            date = selectedDate,
                            dueDate = dueDate,
                            note = note.trim(),
                            accountId = accountId.takeIf { it != 0L },
                            affectsBalance = affectsBalance
                        )
                        onSave(debt, personName, person?.note.orEmpty()) { success ->
                            saving = false
                            if (!success) error = "Could not save this debt."
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin).padding(bottom = SpendWiseDimens.Space16)
                    .height(SpendWiseDimens.ButtonHeight),
                shape = CircleShape
            ) { Text(if (saving) "Saving…" else "Save") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DebtPaymentSheet(
    debt: DebtEntity,
    payments: List<DebtPaymentEntity>,
    accounts: List<Pair<AccountEntity, Double>>,
    currency: com.example.data.preferences.CurrencyOption,
    existing: DebtPaymentEntity?,
    onDismiss: () -> Unit,
    onSave: (DebtPaymentEntity, (Boolean) -> Unit) -> Unit
) {
    val remaining = remainingAmount(debt, payments) + (existing?.amount ?: 0.0)
    var amountText by remember(debt, existing) { mutableStateOf(amountInput(existing?.amount ?: remaining)) }
    val lastPaymentAccountId = payments.maxByOrNull { it.date }?.accountId
    var accountId by remember(existing, accounts, lastPaymentAccountId) {
        mutableLongStateOf(existing?.accountId ?: lastPaymentAccountId ?: accounts.firstOrNull()?.first?.id ?: 0L)
    }
    var date by remember(existing) { mutableLongStateOf(existing?.date ?: System.currentTimeMillis()) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val amount = amountText.toDoubleOrNull() ?: 0.0
    val selectedBalance = accounts.firstOrNull { it.first.id == accountId }?.second ?: 0.0
    val previousPaymentAdjustment = if (existing?.accountId == accountId && debt.affectsBalance) {
        if (debt.direction == DebtDirection.LENT) -existing.amount else existing.amount
    } else {
        0.0
    }
    val startingBalance = selectedBalance + previousPaymentAdjustment
    val balanceAfter = debtBalanceAfter(debt.direction, debt.affectsBalance, startingBalance, amount, isPayment = true)
    val showBalanceWarning = shouldWarnForDebtOutflow(
        debt.direction,
        debt.affectsBalance,
        balanceAfter,
        isPayment = true
    )
    val remainingAfter = remaining - amount
    SpendWiseBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppSurface
    ) {
        DismissKeyboardOnBack()
        Column(
            Modifier.fillMaxWidth().fillMaxHeight()
        ) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())
                    .padding(horizontal = SpendWiseDimens.ScreenMargin)
                    .padding(bottom = SpendWiseDimens.ButtonHeight + SpendWiseDimens.Space24),
                verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space4)) {
                    Text(
                        when {
                            existing != null -> "Edit payment"
                            debt.direction == DebtDirection.LENT -> "Receive payment"
                            else -> "Make payment"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Remaining ${CurrencyFormatter.format(remaining, currency)}",
                        color = LocalSpendWiseColors.current.mutedText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp)
                    )
                }
                LendingAmountField(amountText, currency.symbol) {
                    amountText = decimalInput(it)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space8, Alignment.CenterHorizontally)
                ) {
                    AmountQuickChip("Full") { amountText = amountInput(remaining) }
                    AmountQuickChip("Half") { amountText = amountInput(remaining / 2.0) }
                }
                AccountPicker(accounts, accountId, if (debt.direction == DebtDirection.LENT) "Received into" else "Paid from", currency) {
                    accountId = it
                }
                Row(horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)) {
                    val balanceColor = if (debt.direction == DebtDirection.BORROWED && balanceAfter < 0.0) {
                        AppAmber
                    } else {
                        LocalSpendWiseColors.current.mutedText
                    }
                    Text(
                        "${accounts.firstOrNull { it.first.id == accountId }?.first?.name ?: "Account"} after: ${formatSignedBalance(balanceAfter, currency)}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = balanceColor
                    )
                    Text(
                        "Remaining after: ${formatSignedBalance(remainingAfter, currency)}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                        color = LocalSpendWiseColors.current.mutedText
                    )
                }
                if (showBalanceWarning) {
                    BalanceWarning(
                        accountName = accounts.firstOrNull { it.first.id == accountId }?.first?.name ?: "Account",
                        balanceAfter = balanceAfter,
                        currency = currency
                    )
                }
                LendingDateField("Date", date) { date = it ?: System.currentTimeMillis() }
                LendingTextField(value = note, onValueChange = { note = it }, placeholder = "Note (optional)", singleLine = false)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0.0 || amount > remaining || accountId == 0L) {
                        error = "Enter a payment up to the remaining amount and select an account."
                    } else {
                        saving = true
                        error = null
                        onSave(
                            DebtPaymentEntity(
                                id = existing?.id ?: 0L,
                                debtId = debt.id,
                                amount = amount,
                                date = date,
                                accountId = accountId,
                                note = note.trim()
                            )
                        ) { success ->
                            saving = false
                            if (!success) error = "Could not record this payment."
                        }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin).padding(bottom = SpendWiseDimens.Space16)
                    .height(SpendWiseDimens.ButtonHeight),
                shape = CircleShape
            ) {
                Text(
                    if (saving) "Saving…" else paymentActionLabel(debt.direction, amount, currency)
                )
            }
        }
    }
}

internal fun decimalInput(raw: String): String {
    val filtered = raw.filter { it in '0'..'9' || it == '.' }
    val dot = filtered.indexOf('.')
    return if (dot < 0) filtered else filtered.substring(0, dot + 1) + filtered.substring(dot + 1).replace(".", "").take(2)
}

internal fun amountInput(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

internal fun debtBalanceAfter(
    direction: DebtDirection,
    affectsBalance: Boolean,
    startingBalance: Double,
    amount: Double,
    isPayment: Boolean
): Double {
    if (!affectsBalance) return startingBalance
    val decreasesBalance = if (isPayment) direction == DebtDirection.BORROWED else direction == DebtDirection.LENT
    return startingBalance + if (decreasesBalance) -amount else amount
}

internal fun shouldWarnForDebtOutflow(
    direction: DebtDirection,
    affectsBalance: Boolean,
    balanceAfter: Double,
    isPayment: Boolean
): Boolean {
    val moneyLeavesAccount = if (isPayment) direction == DebtDirection.BORROWED else direction == DebtDirection.LENT
    return affectsBalance && moneyLeavesAccount && balanceAfter < 0.0
}

internal fun paymentActionLabel(
    direction: DebtDirection,
    amount: Double,
    currency: com.example.data.preferences.CurrencyOption
): String = "${if (direction == DebtDirection.LENT) "Receive" else "Pay"} ${CurrencyFormatter.format(amount, currency)}"

private fun formatSignedBalance(balance: Double, currency: com.example.data.preferences.CurrencyOption): String =
    if (balance < 0.0) "−${CurrencyFormatter.format(-balance, currency)}" else CurrencyFormatter.format(balance, currency)

private val ThousandsSeparatorTransformation = VisualTransformation { text ->
    val source = text.text
    val integerLength = source.indexOf('.').let { if (it < 0) source.length else it }
    val separatorPositions = (1 until integerLength).filter { (integerLength - it) % 3 == 0 }
    val transformed = buildString {
        source.forEachIndexed { index, char ->
            if (index in separatorPositions) append(',')
            append(char)
        }
    }
    val offsetMapping = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int {
            val safeOffset = offset.coerceIn(0, source.length)
            return safeOffset + separatorPositions.count { it <= safeOffset }
        }

        override fun transformedToOriginal(offset: Int): Int =
            (0..source.length).lastOrNull { originalToTransformed(it) <= offset }
                ?: 0
    }
    TransformedText(AnnotatedString(transformed), offsetMapping)
}

@Composable
private fun AccountPicker(
    accounts: List<Pair<AccountEntity, Double>>,
    selectedId: Long,
    label: String,
    currency: com.example.data.preferences.CurrencyOption,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.firstOrNull { it.first.id == selectedId }
    Box {
        Surface(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(SpendWiseDimens.Space16),
            color = AppInset,
            border = BorderStroke(1.dp, AppHairline)
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.Space16),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = LocalSpendWiseColors.current.mutedText)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            selected?.first?.name ?: "Select account",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        selected?.let {
                            Spacer(Modifier.width(SpendWiseDimens.Space4))
                            Text(
                                formatSignedBalance(it.second, currency),
                                maxLines = 1,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = LocalSpendWiseColors.current.mutedText
                            )
                        }
                    }
                }
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = LocalSpendWiseColors.current.mutedText)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { (account, balance) ->
                DropdownMenuItem(
                    text = { Text("${account.name} · ${formatSignedBalance(balance, currency)}") },
                    onClick = { onSelect(account.id); expanded = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LendingDateField(label: String, date: Long?, onDate: (Long?) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    Surface(
        onClick = { showPicker = true },
        modifier = Modifier.fillMaxWidth().height(56.dp),
        shape = RoundedCornerShape(SpendWiseDimens.Space16),
        color = AppInset,
        border = BorderStroke(1.dp, AppHairline)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.Space16),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp), color = LocalSpendWiseColors.current.mutedText)
                Text(
                    date?.let { debtDateFormat.format(Date(it)) } ?: "Not set",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = LocalSpendWiseColors.current.mutedText)
        }
    }
    if (showPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date ?: System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let(onDate)
                    showPicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                Row {
                    if (label.contains("optional")) TextButton(onClick = { onDate(null); showPicker = false }) { Text("Clear") }
                    TextButton(onClick = { showPicker = false }) { Text("Cancel") }
                }
            }
        ) { DatePicker(state = pickerState) }
    }
}
