package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.*
import com.example.domain.CurrencyFormatter
import com.example.domain.DebtCalculator
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CleanCard
import com.example.ui.theme.CategoryColorPalette
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.SpendWiseDimens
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

@OptIn(ExperimentalMaterial3Api::class)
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
        topBar = {
            val title: @Composable () -> Unit = {
                Text(
                    selectedDebt?.let { "Debt details" } ?: selectedPerson?.name ?: "Lend & Borrow",
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val back: @Composable () -> Unit = {
                IconButton(onClick = {
                    when {
                    selectedDebt != null -> selectedDebt = null
                    selectedPerson != null -> selectedPerson = null
                    else -> onBack()
                    }
                }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            }
            val add: @Composable () -> Unit = {
                if (selectedPerson == null && selectedDebt == null) {
                    Button(onClick = { addingDebt = true }, shape = CircleShape, modifier = Modifier.height(SpendWiseDimens.CompactButtonHeight)) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Text("Add")
                    }
                }
            }
            if (selectedPerson != null || selectedDebt != null) {
                CenterAlignedTopAppBar(title = title, navigationIcon = back)
            } else {
                TopAppBar(
                    title = title,
                    navigationIcon = back,
                    actions = { add() }
                )
            }
        }
    ) { padding ->
        when {
            selectedDebt != null -> {
                val debt = state.debts.firstOrNull { it.id == selectedDebt!!.id }
                if (debt != null) {
                    DebtDetails(
                        debt = debt,
                        personName = personMap[debt.personId]?.name.orEmpty(),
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
                    contentPadding = PaddingValues(horizontal = SpendWiseDimens.ScreenMargin, vertical = SpendWiseDimens.Space16),
                    verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space16)
                ) {
                    item {
                        CleanCard {
                            Row(Modifier.fillMaxWidth()) {
                                SummaryColumn("They owe me", lentOpen.sumOf { remainingAmount(it, state.debtPayments) }, currency, semantic.positive, Modifier.weight(1f))
                                SummaryColumn("I owe", borrowedOpen.sumOf { remainingAmount(it, state.debtPayments) }, currency, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                val net = lentOpen.sumOf { remainingAmount(it, state.debtPayments) } -
                                    borrowedOpen.sumOf { remainingAmount(it, state.debtPayments) }
                                SummaryColumn("Net", net, currency, if (net >= 0) semantic.positive else semantic.negative, Modifier.weight(1f))
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space8)) {
                            listOf("All", "They owe me", "I owe", "Settled").forEachIndexed { index, label ->
                                val value = DebtFilter.entries[index]
                                FilterChip(
                                    selected = filter == value,
                                    onClick = { filter = value },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }
                    if (people.isEmpty()) {
                        item {
                            Column(
                                Modifier.fillMaxWidth().padding(vertical = SpendWiseDimens.Space40),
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
                                Button(onClick = { addingDebt = true }, shape = CircleShape) { Text("+ Add") }
                            }
                        }
                    } else {
                        if (filter == DebtFilter.ALL || filter == DebtFilter.LENT) {
                            val grouped = groupPeople(people, filteredDebts, DebtDirection.LENT, state.debtPayments)
                            if (grouped.isNotEmpty()) item { Text("They owe me", color = semantic.mutedText, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)) }
                            item {
                                if (grouped.isNotEmpty()) CleanCard { PersonGroup(grouped, state.debtPayments, currency, true, onPerson = { selectedPerson = it }) }
                            }
                        }
                        if (filter == DebtFilter.ALL || filter == DebtFilter.BORROWED) {
                            val grouped = groupPeople(people, filteredDebts, DebtDirection.BORROWED, state.debtPayments)
                            if (grouped.isNotEmpty()) item { Text("I owe", color = semantic.mutedText, style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp)) }
                            item {
                                if (grouped.isNotEmpty()) CleanCard { PersonGroup(grouped, state.debtPayments, currency, false, onPerson = { selectedPerson = it }) }
                            }
                        }
                        if (filter == DebtFilter.SETTLED) {
                            item { CleanCard { PersonGroup(groupPeople(people, filteredDebts, null, state.debtPayments), state.debtPayments, currency, true, onPerson = { selectedPerson = it }) } }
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
            CurrencyFormatter.formatCompact(value, currency),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            color = color,
            maxLines = 1,
            softWrap = false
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
                    .clickable { onPerson(person) }.padding(horizontal = SpendWiseDimens.Space4),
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
                    CurrencyFormatter.formatCompact(debts.sumOf { remainingAmount(it, payments) }, currency),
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
    onPay: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val remaining = remainingAmount(debt, payments)
    val settled = remaining == 0.0
    val paid = DebtCalculator.paidAmount(debt, payments)
    val overdue = overdueDays(debt.dueDate) > 0L && !settled
    val status = when {
        settled -> "Settled"
        overdue -> "Overdue"
        paid > 0.0 -> "Partly paid"
        else -> "Open"
    }
    val progress by animateFloatAsState(
        targetValue = if (debt.amount > 0) (1.0 - remaining / debt.amount).toFloat() else 1f,
        label = "debt payment progress"
    )
    CleanCard(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        containerColor = if (settled) MaterialTheme.colorScheme.surface.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            AssistChip(onClick = {}, label = { Text(if (debt.direction == DebtDirection.LENT) "Lent" else "Borrowed") })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(status, style = MaterialTheme.typography.labelSmall, color = if (overdue) semantic.negative else semantic.mutedText)
                if (settled) Icon(Icons.Outlined.Check, "Settled", tint = semantic.positive)
                else {
                    Spacer(Modifier.width(SpendWiseDimens.Space8))
                    Text(CurrencyFormatter.format(remaining, currency), style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Text(debtDateFormat.format(Date(debt.date)) + if (debt.note.isNotBlank()) " · ${debt.note}" else "", color = semantic.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("of ${CurrencyFormatter.format(debt.amount, currency)}", color = semantic.mutedText, style = MaterialTheme.typography.bodySmall)
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().height(SpendWiseDimens.ProgressHeight).clip(CircleShape),
            color = semantic.positive,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        debt.dueDate?.let {
            Text("Due ${debtDateFormat.format(Date(it))}", color = if (overdue) semantic.negative else semantic.mutedText, style = MaterialTheme.typography.bodySmall)
        }
        if (!settled) {
            Button(onClick = onPay, modifier = Modifier.fillMaxWidth().height(SpendWiseDimens.CompactButtonHeight), shape = CircleShape) {
                Text(if (debt.direction == DebtDirection.LENT) "Receive" else "Pay")
            }
        }
        TextButton(onClick = onClick, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Details") }
    }
}

@Composable
private fun DebtDetails(
    debt: DebtEntity,
    personName: String,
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
            DebtCard(debt, payments, currency, onClick = {}, onPay = {})
            Text("With $personName", color = semantic.mutedText, modifier = Modifier.padding(top = SpendWiseDimens.Space8))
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
                OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f), shape = CircleShape) { Text("Edit") }
                OutlinedButton(onClick = onDelete, modifier = Modifier.weight(1f), shape = CircleShape) { Text("Delete", color = semantic.negative) }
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
    Row(modifier.fillMaxWidth().heightIn(min = SpendWiseDimens.CompactButtonHeight), verticalAlignment = Alignment.CenterVertically) {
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var amountText by remember(existing) { mutableStateOf(existing?.amount?.toString().orEmpty()) }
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
    ModalBottomSheet(onDismissRequest = onDismiss, shape = RoundedCornerShape(topStart = SpendWiseDimens.SheetTopRadius, topEnd = SpendWiseDimens.SheetTopRadius)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin).padding(bottom = SpendWiseDimens.Space24),
            verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space16)
        ) {
            Text(if (existing == null) "Add debt" else "Edit debt", style = MaterialTheme.typography.headlineSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                DebtDirection.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = direction == option,
                        onClick = { direction = option },
                        shape = SegmentedButtonDefaults.itemShape(index, DebtDirection.entries.size)
                    ) { Text(if (option == DebtDirection.LENT) "They owe me" else "I owe them", maxLines = 1) }
                }
            }
            ExposedDropdownMenuBox(expanded = showPeople, onExpandedChange = { showPeople = it }) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it; showPeople = true },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                    label = { Text("Person") },
                    singleLine = true
                )
                ExposedDropdownMenu(expanded = showPeople, onDismissRequest = { showPeople = false }) {
                    people.filter { it.name.contains(personName, true) }.forEach { person ->
                        DropdownMenuItem(text = { Text(person.name) }, onClick = { personName = person.name; showPeople = false })
                    }
                }
            }
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { char -> char.isDigit() || char == '.' } },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Amount (${currency.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall
            )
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
            OutlinedTextField(value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Note (optional)") })
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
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
                modifier = Modifier.fillMaxWidth().height(SpendWiseDimens.ButtonHeight),
                shape = CircleShape
            ) { Text(if (saving) "Saving…" else "Save") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    var amountText by remember(debt, existing) { mutableStateOf((existing?.amount ?: remaining).toString()) }
    val lastPaymentAccountId = payments.maxByOrNull { it.date }?.accountId
    var accountId by remember(existing, accounts, lastPaymentAccountId) {
        mutableLongStateOf(existing?.accountId ?: lastPaymentAccountId ?: accounts.firstOrNull()?.first?.id ?: 0L)
    }
    var date by remember(existing) { mutableLongStateOf(existing?.date ?: System.currentTimeMillis()) }
    var note by remember(existing) { mutableStateOf(existing?.note.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var lowBalanceWarning by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, shape = RoundedCornerShape(topStart = SpendWiseDimens.SheetTopRadius, topEnd = SpendWiseDimens.SheetTopRadius)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = SpendWiseDimens.ScreenMargin).padding(bottom = SpendWiseDimens.Space24),
            verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space16)
        ) {
            Text(
                when {
                    existing != null -> "Edit payment"
                    debt.direction == DebtDirection.LENT -> "Receive payment"
                    else -> "Make payment"
                },
                style = MaterialTheme.typography.headlineSmall
            )
            Text("Remaining ${CurrencyFormatter.format(remaining, currency)}", color = LocalSpendWiseColors.current.mutedText)
            OutlinedTextField(
                value = amountText,
                onValueChange = {
                    amountText = it.filter { char -> char.isDigit() || char == '.' }
                    lowBalanceWarning = false
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Amount (${currency.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space8)) {
                AssistChip(onClick = { amountText = remaining.toString(); lowBalanceWarning = false }, label = { Text("Full") })
                AssistChip(onClick = { amountText = (remaining / 2.0).toString(); lowBalanceWarning = false }, label = { Text("Half") })
            }
            AccountPicker(accounts, accountId, if (debt.direction == DebtDirection.LENT) "Received into" else "Paid from", currency) {
                accountId = it
                lowBalanceWarning = false
            }
            LendingDateField("Date", date) { date = it ?: System.currentTimeMillis() }
            OutlinedTextField(value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Note (optional)") })
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (lowBalanceWarning) {
                Text(
                    "This payment is greater than the selected account balance. Tap again to continue.",
                    color = LocalSpendWiseColors.current.warning
                )
            }
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull()
                    if (amount == null || amount <= 0.0 || amount > remaining || accountId == 0L) {
                        error = "Enter a payment up to the remaining amount and select an account."
                    } else {
                        saving = true
                        val available = accounts.firstOrNull { it.first.id == accountId }?.second ?: 0.0
                        if (amount > available && !lowBalanceWarning) {
                            saving = false
                            lowBalanceWarning = true
                            return@Button
                        }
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
                modifier = Modifier.fillMaxWidth().height(SpendWiseDimens.ButtonHeight),
                shape = CircleShape
            ) { Text(if (saving) "Saving…" else if (lowBalanceWarning) "Pay anyway" else "Save") }
        }
    }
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
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(SpendWiseDimens.Space16)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = LocalSpendWiseColors.current.mutedText)
                Text(
                    selected?.let { "${it.first.name} · ${CurrencyFormatter.format(it.second, currency)}" } ?: "Select account",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { (account, balance) ->
                DropdownMenuItem(
                    text = { Text("${account.name} · ${CurrencyFormatter.format(balance, currency)}") },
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
    OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(SpendWiseDimens.Space16)) {
        Text("$label · ${date?.let { debtDateFormat.format(Date(it)) } ?: "Not set"}", modifier = Modifier.fillMaxWidth())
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
