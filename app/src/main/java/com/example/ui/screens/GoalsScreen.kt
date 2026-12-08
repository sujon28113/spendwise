package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.SavingsGoalEntity
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.preferences.CurrencyOption
import com.example.domain.CurrencyFormatter
import com.example.domain.FinanceCalculator
import com.example.ui.SpendWiseUiState
import com.example.ui.components.*
import com.example.ui.theme.AppInset
import com.example.ui.theme.AppText
import com.example.ui.theme.AppViolet
import com.example.ui.theme.GoalProgressViolet
import com.example.ui.theme.LocalSpendWiseColors
import com.example.ui.theme.SpendWiseDimens
import com.example.ui.theme.SpendWiseGoalSummaryStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@Composable
fun GoalsScreen(
    state: SpendWiseUiState,
    onSaveGoal: (SavingsGoalEntity) -> Unit,
    onDeleteGoal: (SavingsGoalEntity) -> Unit,
    onContribute: (SavingsGoalEntity, Long, Double, String) -> Unit,
    onWithdraw: (SavingsGoalEntity, Long, Double, String) -> Unit,
    onDismissGoalBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val accMap = remember(state.accounts) { state.accounts.associateBy { it.id } }

    var editingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }
    var inspectingGoal by remember { mutableStateOf<SavingsGoalEntity?>(null) }
    var moveGoal by remember { mutableStateOf<Pair<SavingsGoalEntity, Boolean>?>(null) }

    if (showCreateDialog || editingGoal != null) {
        GoalEditorDialog(
            existing = editingGoal,
            currencyCode = currency.code,
            onDismiss = { showCreateDialog = false; editingGoal = null },
            onSave = { goal ->
                onSaveGoal(goal)
                showCreateDialog = false
                editingGoal = null
            }
        )
    }

    if (showCalculator) {
        GoalCalculatorDialog(
            goals = state.goals,
            currency = currency,
            onDismiss = { showCalculator = false }
        )
    }

    if (inspectingGoal != null) {
        val g = inspectingGoal!!
        val goalTx = remember(state.transactions, g.id) {
            state.transactions.filter { it.goalId == g.id }
        }
        GoalHistorySheet(
            goal = g,
            transactions = goalTx,
            accMap = accMap,
            currency = currency,
            hide = hide,
            onDismiss = { inspectingGoal = null },
            onEdit = {
                inspectingGoal = null
                editingGoal = g
            },
            onDelete = {
                inspectingGoal = null
                onDeleteGoal(g)
            }
        )
    }

    if (moveGoal != null) {
        val (goal, isDeposit) = moveGoal!!
        GoalTransferDialog(
            goal = goal,
            isDeposit = isDeposit,
            accounts = state.accounts.filter { !it.isArchived },
            currencyCode = currency.code,
            onDismiss = { moveGoal = null },
            onConfirm = { accId, amt, note ->
                if (isDeposit) onContribute(goal, accId, amt, note)
                else onWithdraw(goal, accId, amt, note)
                moveGoal = null
            }
        )
    }

    val totalTarget = remember(state.goals) { state.goals.sumOf { it.targetAmount } }
    val totalSaved = remember(state.goals) { state.goals.sumOf { it.savedAmount } }
    val totalRemaining = (totalTarget - totalSaved).coerceAtLeast(0.0)
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = SpendWiseDimens.ScreenMargin, end = SpendWiseDimens.ScreenMargin, top = SpendWiseDimens.Space16, bottom = SpendWiseDimens.BottomContentPadding + navBottomInset),
        verticalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Savings Goals", style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = { showCalculator = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .size(SpendWiseDimens.HeaderCircleSize)
                            .testTag("goal_calculator_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Outlined.Calculate,
                                contentDescription = "Goal Contribution Calculator",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = SpendWiseDimens.Space16, vertical = SpendWiseDimens.Space12),
                        modifier = Modifier
                            .height(SpendWiseDimens.CompactButtonHeight)
                            .testTag("add_goal_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Goal", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Goal Completion Celebration Banner
        item {
            AnimatedVisibility(
                visible = state.goalCompletedBanner != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = semantic.positiveContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = semantic.positive)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = state.goalCompletedBanner.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.positive,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissGoalBanner) { Text("Dismiss") }
                    }
                }
            }
        }

        if (state.goals.isNotEmpty()) {
            item {
                CleanCard(contentPadding = PaddingValues(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Saved in Goals", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            StyledCurrencyText(
                                formatted = CurrencyFormatter.format(totalSaved, currency, hide = hide),
                                currencySymbol = currency.symbol,
                                style = SpendWiseGoalSummaryStyle,
                                color = AppText
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Remaining", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            StyledCurrencyText(
                                formatted = CurrencyFormatter.format(totalRemaining, currency, hide = hide),
                                currencySymbol = currency.symbol,
                                style = SpendWiseGoalSummaryStyle
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Target", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            StyledCurrencyText(
                                formatted = CurrencyFormatter.format(totalTarget, currency, hide = hide),
                                currencySymbol = currency.symbol,
                                style = SpendWiseGoalSummaryStyle
                            )
                        }
                    }
                }
            }
        }

        if (state.goals.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.Flag,
                    title = "No savings goals yet",
                    subtitle = "Create a target for an Emergency Fund, Laptop, Education, or Travel.",
                    actionLabel = "Create First Goal",
                    onAction = { showCreateDialog = true }
                )
            }
        } else {
            items(state.goals, key = { it.id }) { goal ->
                val ratio = if (goal.targetAmount > 0) (goal.savedAmount / goal.targetAmount).toFloat() else 0f
                val pct = (ratio * 100).toInt().coerceAtMost(999)
                val remaining = (goal.targetAmount - goal.savedAmount).coerceAtLeast(0.0)
                val plan = FinanceCalculator.calculateGoalContributionPlan(goal.targetAmount, goal.savedAmount, goal.targetDate)

                CleanCard(onClick = { inspectingGoal = goal }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryIconBadge(
                            iconKey = goal.iconKey,
                            colorIndex = if (goal.isCompleted) 0 else 1,
                            sizeDp = SpendWiseDimens.IconCircleSize.value.toInt(),
                            iconTint = AppViolet,
                            containerColor = AppInset
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(goal.name, style = MaterialTheme.typography.titleMedium)
                                if (goal.isCompleted) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.Outlined.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = semantic.positive,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (goal.description.isNotBlank()) {
                                Text(goal.description, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                            }
                            goal.targetDate?.let { d ->
                                Text("Target: ${dateFmt.format(Date(d))}", style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
                            }
                        }
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (goal.isCompleted) semantic.positive else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    AnimatedProgressBar(
                        progress = ratio,
                        color = GoalProgressViolet,
                        heightDp = SpendWiseDimens.ProgressHeight.value.toInt()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        StyledCurrencyText(
                            formatted = "${CurrencyFormatter.format(goal.savedAmount, currency, hide = hide)} saved",
                            currencySymbol = currency.symbol,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StyledCurrencyText(
                            formatted = if (goal.isCompleted) "Completed" else "${CurrencyFormatter.format(remaining, currency, hide = hide)} left",
                            currencySymbol = currency.symbol,
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.mutedText
                        )
                    }
                    if (plan != null && !goal.isCompleted && plan.remainingAmount > 0) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Monthly plan: ${CurrencyFormatter.format(plan.requiredMonthlyContribution, currency, hide = hide)}/mo for ${plan.monthsRemaining} mo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(SpendWiseDimens.Space12)) {
                        Button(
                            onClick = { moveGoal = goal to true },
                            modifier = Modifier.weight(1f).height(SpendWiseDimens.CompactButtonHeight),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Contribute", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = { moveGoal = goal to false },
                            enabled = goal.savedAmount > 0,
                            modifier = Modifier.weight(1f).height(SpendWiseDimens.CompactButtonHeight),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                                disabledContentColor = semantic.mutedText
                            ),
                            border = androidx.compose.foundation.BorderStroke(1.dp, semantic.hairlineDivider)
                        ) {
                            Text("Withdraw", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalEditorDialog(
    existing: SavingsGoalEntity?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (SavingsGoalEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var targetText by remember {
        mutableStateOf(existing?.targetAmount?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "")
    }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var targetDateMillis by remember { mutableStateOf(existing?.targetDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = targetDateMillis ?: (System.currentTimeMillis() + 90L * 86_400_000L)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    targetDateMillis = pickerState.selectedDateMillis
                    showDatePicker = false
                }) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Savings Goal" else "Edit Goal") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g., Emergency Fund, New Laptop") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { c -> c.isDigit() || c == '.' }; error = null },
                    label = { Text("Target Amount ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(targetDateMillis?.let { dateFmt.format(Date(it)) } ?: "Target Date (Optional)")
                    }
                    if (targetDateMillis != null) {
                        IconButton(onClick = { targetDateMillis = null }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear target date")
                        }
                    }
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = LocalSpendWiseColors.current.negative)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val target = targetText.toDoubleOrNull()
                if (name.isBlank()) {
                    error = "Please enter a goal name."
                    return@TextButton
                }
                if (target == null || target <= 0.0) {
                    error = "Please enter a valid target amount."
                    return@TextButton
                }
                val saved = existing?.savedAmount ?: 0.0
                onSave(
                    SavingsGoalEntity(
                        id = existing?.id ?: 0L,
                        name = name.trim(),
                        targetAmount = target,
                        savedAmount = saved,
                        targetDate = targetDateMillis,
                        description = desc.trim(),
                        iconKey = existing?.iconKey ?: "target",
                        isCompleted = saved >= target,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun GoalCalculatorDialog(
    goals: List<SavingsGoalEntity>,
    currency: CurrencyOption,
    onDismiss: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    var targetText by remember { mutableStateOf(goals.firstOrNull()?.targetAmount?.toLong()?.toString() ?: "100000") }
    var savedText by remember { mutableStateOf(goals.firstOrNull()?.savedAmount?.toLong()?.toString() ?: "0") }
    var monthsText by remember { mutableStateOf("12") }
    var monthlyText by remember { mutableStateOf("") }
    var calcByMonths by remember { mutableStateOf(true) }

    val target = targetText.toDoubleOrNull() ?: 0.0
    val saved = savedText.toDoubleOrNull() ?: 0.0
    val remaining = (target - saved).coerceAtLeast(0.0)
    val months = (monthsText.toIntOrNull() ?: 1).coerceAtLeast(1)
    val monthly = monthlyText.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Goal Contribution Calculator") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = calcByMonths,
                        onClick = { calcByMonths = true },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                    ) { Text("By Months") }
                    SegmentedButton(
                        selected = !calcByMonths,
                        onClick = { calcByMonths = false },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                    ) { Text("By Monthly") }
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Target (${currency.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = savedText,
                    onValueChange = { savedText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Already Saved (${currency.code})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (calcByMonths) {
                    OutlinedTextField(
                        value = monthsText,
                        onValueChange = { monthsText = it.filter(Char::isDigit) },
                        label = { Text("Months to Target") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = monthlyText,
                        onValueChange = { monthlyText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("Planned Monthly Deposit (${currency.code})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CleanCard(contentPadding = PaddingValues(12.dp)) {
                    Text("Remaining to save: ${CurrencyFormatter.format(remaining, currency)}", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    Spacer(Modifier.height(4.dp))
                    if (calcByMonths) {
                        val reqMonthly = remaining / months.toDouble()
                        Text(
                            text = "Required Monthly: ${CurrencyFormatter.format(reqMonthly, currency)}/mo",
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.positive
                        )
                    } else {
                        val neededMonths = if (monthly > 0) ceil(remaining / monthly).toInt() else null
                        Text(
                            text = neededMonths?.let { "Estimated Time: $it month(s)" } ?: "Enter a positive monthly deposit.",
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.positive
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GoalHistorySheet(
    goal: SavingsGoalEntity,
    transactions: List<TransactionEntity>,
    accMap: Map<Long, AccountEntity>,
    currency: CurrencyOption,
    hide: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(goal.name, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${CurrencyFormatter.format(goal.savedAmount, currency, hide = hide)} of ${CurrencyFormatter.format(goal.targetAmount, currency, hide = hide)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    border = androidx.compose.foundation.BorderStroke(1.dp, semantic.hairlineDivider)
                ) {
                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit Goal")
                }
                Button(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = semantic.negative
                    )
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete")
                }
            }

            Text("Contribution History", style = MaterialTheme.typography.labelLarge, color = semantic.mutedText)
            if (transactions.isEmpty()) {
                Text(
                    text = "No contributions or withdrawals recorded for this goal yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText
                )
            } else {
                CompactRowGroup(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                    transactions.take(15).forEachIndexed { idx, tx ->
                        val isDeposit = tx.type == TransactionType.GOAL_CONTRIBUTION
                        val accName = accMap[tx.accountId]?.name ?: "Account"
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isDeposit) "Contribution from $accName" else "Withdrawal to $accName",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${fmt.format(Date(tx.timestamp))}${if (tx.notes.isNotBlank()) " · ${tx.notes}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.mutedText
                                )
                            }
                            Text(
                                text = (if (isDeposit) "+" else "-") + CurrencyFormatter.format(tx.amount, currency, hide = hide),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isDeposit) semantic.positive else AppText
                            )
                        }
                        if (idx < transactions.take(15).lastIndex) {
                            HorizontalDivider(color = semantic.hairlineDivider)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalTransferDialog(
    goal: SavingsGoalEntity,
    isDeposit: Boolean,
    accounts: List<AccountEntity>,
    currencyCode: String,
    onDismiss: () -> Unit,
    onConfirm: (Long, Double, String) -> Unit
) {
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 0L) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDeposit) "Contribute to ${goal.name}" else "Withdraw from ${goal.name}") },
        text = {
            DismissKeyboardOnBack()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Moves funds without counting as new income or expense.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalSpendWiseColors.current.mutedText
                )
                Box {
                    val accName = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Select Account"
                    OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isDeposit) "From: $accName" else "To: $accName", modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        accounts.forEach { acc ->
                            DropdownMenuItem(text = { Text(acc.name) }, onClick = {
                                selectedAccountId = acc.id; expanded = false
                            })
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' }; error = null },
                    label = { Text("Amount ($currencyCode)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error!!, style = MaterialTheme.typography.bodySmall, color = LocalSpendWiseColors.current.negative)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (amt == null || amt <= 0.0) {
                    error = "Enter a valid amount."
                    return@TextButton
                }
                if (accounts.isEmpty()) {
                    error = "No accounts available."
                    return@TextButton
                }
                onConfirm(selectedAccountId, amt, note)
            }) { Text("Confirm") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
