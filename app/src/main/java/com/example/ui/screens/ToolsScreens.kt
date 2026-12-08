package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.domain.CategoryBreakdownItem
import com.example.domain.CurrencyFormatter
import com.example.domain.FinanceCalculator
import com.example.domain.PurchaseEvaluation
import com.example.ui.SpendWiseUiState
import com.example.ui.components.CleanCard
import com.example.ui.components.CompactRowGroup
import com.example.ui.components.FormattedMarkdownText
import com.example.ui.theme.LocalSpendWiseColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onToggleConsent: (Boolean) -> Unit,
    onAskQuestion: (String) -> Unit,
    onClearChat: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val clipboard = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val density = LocalDensity.current
    var input by remember { mutableStateOf("") }
    var copiedMsgId by remember { mutableStateOf<Long?>(null) }
    val timeFmt = remember { SimpleDateFormat("hh:mm a", Locale.ENGLISH) }
    val listState = rememberLazyListState()

    val isImeVisible = WindowInsets.isImeVisible
    val lastMsg = state.aiMessages.lastOrNull()
    val lastMsgLength = lastMsg?.text?.length ?: 0
    val hasPendingIndicator = state.isAiThinking && lastMsg?.isStreaming != true
    val totalChatItems = state.aiMessages.size + if (hasPendingIndicator) 1 else 0

    LaunchedEffect(state.aiMessages.size, hasPendingIndicator, isImeVisible) {
        if (totalChatItems > 0) {
            listState.animateScrollToItem(totalChatItems - 1)
        }
    }

    LaunchedEffect(lastMsgLength) {
        if (lastMsg?.isStreaming == true && totalChatItems > 0) {
            listState.scrollToItem(totalChatItems - 1)
        }
    }

    val suggestedQuestions = listOf(
        "Where did most of my money go this month?",
        "How much did I spend on food?",
        "Why did my expenses increase?",
        "Am I staying within my budget?",
        "How much can I save next month?",
        "What is my current net worth and upcoming bills?",
        "Compare my spending over the last three months."
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("AI Financial Assistant") },
                    navigationIcon = {
                        IconButton(onClick = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onBack()
                        }) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (state.aiMessages.isNotEmpty()) {
                            TextButton(onClick = onClearChat, modifier = Modifier.testTag("ai_clear_chat")) {
                                Text("Clear")
                            }
                        }
                    }
                )
                HorizontalDivider(color = semantic.border, thickness = 1.dp)
            }
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .consumeWindowInsets(pad)
        ) {
            if (!state.preferences.aiAssistantConsent) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(16.dp)
                ) {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Enable Gemini Financial Assistant", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "SpendWise will only send anonymized financial summaries (never account numbers or credentials) to Gemini when you explicitly opt in.",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.mutedText
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onToggleConsent(true) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("ai_consent_button")
                        ) {
                            Text("Allow Gemini Insights")
                        }
                    }
                }
            } else {
                // Suggested Questions strip (compact, fixed below header)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestedQuestions.forEach { q ->
                        AssistChip(
                            onClick = { onAskQuestion(q) },
                            enabled = !state.isAiThinking,
                            label = {
                                Text(
                                    q,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 14.sp)
                                )
                            },
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }

                // Scrollable Conversation Area — automatically resizes with IME
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)
                ) {
                    if (state.aiMessages.isEmpty() && !state.isAiThinking) {
                        item {
                            CleanCard {
                                Text("Ask Gemini about your finances", style = MaterialTheme.typography.titleSmall)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Tap a suggested prompt above or ask your own question. Responses use your actual recorded ledger, budgets, goals, bills, and net worth.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.mutedText
                                )
                            }
                        }
                    } else {
                        itemsIndexed(state.aiMessages, key = { _, msg -> msg.id }) { index, msg ->
                            val previousMessage = state.aiMessages.getOrNull(index - 1)
                            AnimatedVisibility(
                                visible = true,
                                enter = fadeIn(tween(200)) + slideInVertically(
                                    animationSpec = tween(200),
                                    initialOffsetY = { with(density) { 8.dp.roundToPx() } }
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            top = if (previousMessage != null && previousMessage.isUser != msg.isUser) {
                                                8.dp
                                            } else {
                                                0.dp
                                            }
                                        ),
                                    horizontalAlignment = if (msg.isUser) Alignment.End else Alignment.Start
                                ) {
                                    val bg = when {
                                        msg.isUser -> MaterialTheme.colorScheme.primary
                                        msg.isError -> semantic.negativeContainer
                                        else -> Color(0xFF262626)
                                    }
                                    val fg = when {
                                        msg.isUser -> MaterialTheme.colorScheme.onPrimary
                                        msg.isError -> semantic.negative
                                        else -> Color(0xFFE8E8E8)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = bg,
                                        modifier = Modifier.widthIn(max = screenWidth * 0.88f)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                            if (msg.isUser || msg.isError) {
                                                Text(
                                                    text = msg.text,
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontSize = 15.sp,
                                                        lineHeight = 22.5.sp
                                                    ),
                                                    color = fg
                                                )
                                            } else {
                                                FormattedMarkdownText(
                                                    markdown = msg.text,
                                                    baseColor = fg
                                                )
                                            }
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = timeFmt.format(Date(msg.timestampMillis)),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                                                    color = semantic.mutedText
                                                )
                                                if (!msg.isUser && !msg.isStreaming && msg.text.isNotBlank()) {
                                                    TextButton(
                                                        onClick = {
                                                            clipboard.setText(AnnotatedString(msg.text))
                                                            copiedMsgId = msg.id
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                        modifier = Modifier.height(28.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (copiedMsgId == msg.id) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                                            contentDescription = "Copy response",
                                                            modifier = Modifier.size(14.dp),
                                                            tint = semantic.mutedText
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = if (copiedMsgId == msg.id) "Copied" else "Copy",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = semantic.mutedText
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (hasPendingIndicator) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = if (lastMsg?.isUser == true) 8.dp else 0.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    AiTypingIndicator()
                                }
                            }
                        }
                    }
                }

                // Fixed Bottom Message Composer — pinned immediately above navigation bar or IME
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(
                                WindowInsets.navigationBars.union(WindowInsets.ime)
                                    .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
                            )
                    ) {
                        HorizontalDivider(color = semantic.border, thickness = 1.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = input,
                                onValueChange = { input = it },
                                placeholder = {
                                    ShrinkingPlaceholder(
                                        text = "Ask about spending, budgets, net worth...",
                                        color = semantic.mutedText
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Default
                                ),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    lineHeight = 22.5.sp
                                ),
                                shape = RoundedCornerShape(26.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF141414),
                                    unfocusedContainerColor = Color(0xFF141414),
                                    focusedBorderColor = Color.Transparent,
                                    unfocusedBorderColor = Color.Transparent,
                                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                    focusedPlaceholderColor = semantic.mutedText,
                                    unfocusedPlaceholderColor = semantic.mutedText
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .testTag("ai_question_input")
                            )
                            FilledIconButton(
                                onClick = {
                                    val trimmed = input.trim()
                                    if (trimmed.isNotEmpty()) {
                                        onAskQuestion(trimmed)
                                        input = ""
                                    }
                                },
                                enabled = input.isNotBlank() && !state.isAiThinking,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color(0xFFF5F5F5),
                                    contentColor = Color(0xFF141414),
                                    disabledContainerColor = if (input.isNotBlank()) {
                                        Color(0xFFF5F5F5)
                                    } else {
                                        Color(0xFF343434)
                                    },
                                    disabledContentColor = if (input.isNotBlank()) {
                                        Color(0xFF141414)
                                    } else {
                                        Color(0xFF8E8E93)
                                    }
                                ),
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .size(48.dp)
                                    .testTag("ai_send_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Send")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiTypingIndicator() {
    val infinite = rememberInfiniteTransition(label = "ai_typing")
    val a1 by infinite.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse, StartOffset(0)),
        label = "d1"
    )
    val a2 by infinite.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse, StartOffset(160)),
        label = "d2"
    )
    val a3 by infinite.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse, StartOffset(320)),
        label = "d3"
    )
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xFF262626)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(a1, a2, a3).forEach { alpha ->
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF8E8E93).copy(alpha = alpha))
                )
            }
        }
    }
}

@Composable
private fun ShrinkingPlaceholder(text: String, color: Color) {
    var fontSize by remember(text) { mutableFloatStateOf(15f) }
    Text(
        text = text,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        fontSize = fontSize.sp,
        color = color,
        onTextLayout = { result ->
            if (result.didOverflowWidth && fontSize > 8f) {
                fontSize -= 0.5f
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseCalculatorScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit
) {
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val snapshot = state.snapshot ?: return
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }

    var purchaseText by remember { mutableStateOf("") }
    var balanceText by remember(snapshot.totalBalance) { mutableStateOf(snapshot.totalBalance.toLong().toString()) }
    var incomeText by remember(snapshot.monthlyIncome) { mutableStateOf(snapshot.monthlyIncome.toLong().toString()) }
    var expenseText by remember(snapshot.monthlyExpense) { mutableStateOf(snapshot.monthlyExpense.toLong().toString()) }
    var budgetRemainingText by remember(snapshot.totalBudgetStatus?.remaining) {
        mutableStateOf(snapshot.totalBudgetStatus?.remaining?.toLong()?.toString() ?: "")
    }
    val activeGoalsRemaining = remember(state.goals) {
        state.goals.filter { !it.isCompleted }.sumOf { ((it.targetAmount - it.savedAmount).coerceAtLeast(0.0)) / 6.0 }
    }
    var goalReserveText by remember(activeGoalsRemaining) { mutableStateOf(activeGoalsRemaining.toLong().toString()) }
    var expectedDateMillis by remember { mutableStateOf<Long?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var urgency by remember { mutableStateOf("Optional") }
    var result by remember { mutableStateOf<PurchaseEvaluation?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = expectedDateMillis ?: (System.currentTimeMillis() + 30L * 86_400_000L)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    expectedDateMillis = pickerState.selectedDateMillis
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Purchase Decision Calculator") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CleanCard {
                Text(
                    "Evaluates affordability against your liquid balance, remaining monthly budget, cash flow, target purchase date, and savings goals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = semantic.mutedText
                )
            }

            OutlinedTextField(
                value = purchaseText,
                onValueChange = { purchaseText = it.filter { c -> c.isDigit() || c == '.' }; error = null },
                label = { Text("Purchase Amount (${currency.code})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("purchase_amount_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Available Balance") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = goalReserveText,
                    onValueChange = { goalReserveText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Monthly Goal Target") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = incomeText,
                    onValueChange = { incomeText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Monthly Income") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = expenseText,
                    onValueChange = { expenseText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Monthly Expenses") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = budgetRemainingText,
                onValueChange = { budgetRemainingText = it.filter { c -> c.isDigit() || c == '.' || c == '-' } },
                label = { Text("Remaining Monthly Budget (optional)") },
                placeholder = { Text("Leave blank if no monthly budget limit") },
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
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(expectedDateMillis?.let { "Expected Date: ${dateFmt.format(Date(it))}" } ?: "Expected Purchase Date (Optional)")
                }
                if (expectedDateMillis != null) {
                    IconButton(onClick = { expectedDateMillis = null }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear purchase date")
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Optional", "Soon", "Essential").forEach { level ->
                    FilterChip(selected = urgency == level, onClick = { urgency = level }, label = { Text(level) })
                }
            }

            if (error != null) {
                Text(error!!, style = MaterialTheme.typography.bodySmall, color = semantic.negative)
            }

            Button(
                onClick = {
                    val pAmt = purchaseText.toDoubleOrNull()
                    if (pAmt == null || pAmt <= 0.0) {
                        error = "Enter a valid purchase amount."
                        return@Button
                    }
                    result = FinanceCalculator.evaluatePurchase(
                        purchaseAmount = pAmt,
                        availableBalance = balanceText.toDoubleOrNull() ?: 0.0,
                        monthlyIncome = incomeText.toDoubleOrNull() ?: 0.0,
                        monthlyExpenses = expenseText.toDoubleOrNull() ?: 0.0,
                        monthlyGoalReserve = goalReserveText.toDoubleOrNull() ?: 0.0,
                        urgency = urgency,
                        currency = currency,
                        remainingMonthlyBudget = budgetRemainingText.toDoubleOrNull(),
                        expectedPurchaseDateMillis = expectedDateMillis
                    )
                },
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("purchase_evaluate_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Evaluate Purchase")
            }

            result?.let { eval ->
                CleanCard {
                    Text(
                        text = if (eval.fitsComfortably) "Fits Comfortably" else if (eval.fitsBudget) "Fits with Caution" else "Stretch / Wait Recommended",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (eval.fitsComfortably) semantic.positive else if (eval.fitsBudget) semantic.warning else semantic.negative
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(eval.recommendation, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = semantic.border)
                    Spacer(Modifier.height(10.dp))

                    Text("Impact on Monthly Budget", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (eval.remainingBudgetAfter != null) {
                            if (eval.exceedsMonthlyBudget) {
                                "Over remaining monthly budget by ${CurrencyFormatter.format(kotlin.math.abs(eval.remainingBudgetAfter), currency)}"
                            } else {
                                "${CurrencyFormatter.format(eval.remainingBudgetAfter, currency)} remains in monthly budget"
                            }
                        } else {
                            "No monthly budget limit specified."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (eval.exceedsMonthlyBudget) semantic.negative else MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(Modifier.height(8.dp))
                    Text("Impact on Savings Goals", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    Spacer(Modifier.height(2.dp))
                    Text(eval.goalImpactSummary, style = MaterialTheme.typography.bodySmall)

                    Spacer(Modifier.height(8.dp))
                    Text("Breakdown", style = MaterialTheme.typography.labelMedium, color = semantic.mutedText)
                    Spacer(Modifier.height(4.dp))
                    eval.reasons.forEach { reason ->
                        Text("• $reason", style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                    }
                    eval.estimatedMonthsToSave?.let { m ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (eval.monthsUntilTargetDate != null) {
                                "Saving timeline: ~$m mo needed vs ${eval.monthsUntilTargetDate} mo until target date"
                            } else {
                                "Estimated saving timeline: ~$m month(s)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    state: SpendWiseUiState,
    onBack: () -> Unit,
    onExportCsv: (Context, Uri, List<TransactionEntity>?, String?, Double?, Double?) -> Unit,
    onExportPdf: (Context, Uri, String, List<TransactionEntity>?, Double?, Double?, List<CategoryBreakdownItem>?, Boolean) -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalSpendWiseColors.current
    val currency = state.preferences.currency
    val hide = state.preferences.hideBalances
    val snapshot = state.snapshot ?: return
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }

    var isYearlyReport by remember { mutableStateOf(false) }
    val cycleOptions = remember(snapshot.monthlyTrend, snapshot.yearMonth) {
        (snapshot.monthlyTrend.map { it.yearMonth } + snapshot.yearMonth).distinct().sortedDescending()
    }
    var selectedYearMonth by remember(snapshot.yearMonth) { mutableStateOf(snapshot.yearMonth) }
    val selectedYear = remember(snapshot.yearlySummary.year) { snapshot.yearlySummary.year }

    val periodRange = remember(isYearlyReport, selectedYearMonth, selectedYear, state.preferences.firstDayOfMonth) {
        if (isYearlyReport) {
            val s = Calendar.getInstance().apply {
                set(selectedYear, Calendar.JANUARY, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val e = Calendar.getInstance().apply {
                set(selectedYear, Calendar.DECEMBER, 31, 23, 59, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
            s..e
        } else {
            val r = FinanceCalculator.cycleRangeForYearMonth(selectedYearMonth, state.preferences.firstDayOfMonth)
                ?: FinanceCalculator.currentCycleRange(state.preferences.firstDayOfMonth).second
            r.startMillis..r.endMillis
        }
    }

    val periodTransactions = remember(state.transactions, periodRange) {
        state.transactions.filter { it.timestamp in periodRange }
    }
    val periodIncome = remember(periodTransactions) {
        periodTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
    }
    val periodExpense = remember(periodTransactions) {
        periodTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
    }
    val periodNet = periodIncome - periodExpense
    val periodRate = if (periodIncome > 0) (periodNet / periodIncome) * 100.0 else 0.0
    val periodBreakdown = remember(periodTransactions, catMap) {
        FinanceCalculator.buildCategoryBreakdown(periodTransactions, catMap)
    }
    val periodLabel = if (isYearlyReport) "Year $selectedYear" else "Cycle $selectedYearMonth"

    val csvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) {
            onExportCsv(context, uri, periodTransactions, periodLabel, periodIncome, periodExpense)
        }
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) {
            onExportPdf(
                context,
                uri,
                periodLabel,
                periodTransactions,
                periodIncome,
                periodExpense,
                periodBreakdown,
                isYearlyReport
            )
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Monthly & Yearly Reports") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !isYearlyReport,
                        onClick = { isYearlyReport = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text("Monthly Report") }
                    SegmentedButton(
                        selected = isYearlyReport,
                        onClick = { isYearlyReport = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text("Yearly Report") }
                }
            }

            if (!isYearlyReport) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cycleOptions.forEach { ym ->
                            FilterChip(
                                selected = selectedYearMonth == ym,
                                onClick = { selectedYearMonth = ym },
                                label = { Text(ym) }
                            )
                        }
                    }
                }
            }

            item {
                CleanCard {
                    Text("$periodLabel Statement", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    ReportRow("Total Income", CurrencyFormatter.format(periodIncome, currency, hide = hide), semantic.positive)
                    ReportRow("Total Expenses", CurrencyFormatter.format(periodExpense, currency, hide = hide), semantic.negative)
                    ReportRow("Net Cash Flow", CurrencyFormatter.format(periodNet, currency, showSign = true, hide = hide), MaterialTheme.colorScheme.onSurface)
                    ReportRow("Savings Rate", "${String.format(Locale.ENGLISH, "%.1f", periodRate)}%", MaterialTheme.colorScheme.onSurface)
                    ReportRow("Available Balance", CurrencyFormatter.format(snapshot.totalBalance, currency, hide = hide), MaterialTheme.colorScheme.onSurface)
                    ReportRow("Total Net Worth", CurrencyFormatter.format(snapshot.netWorthSummary.netWorth, currency, hide = hide), semantic.positive)
                }
            }

            if (isYearlyReport) {
                item {
                    CleanCard {
                        Text("Month-by-Month Summary ($selectedYear)", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        CompactRowGroup {
                            snapshot.yearlySummary.monthlyPoints.forEachIndexed { idx, pt ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(pt.label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "+${CurrencyFormatter.formatCompact(pt.income, currency)} / -${CurrencyFormatter.formatCompact(pt.expense, currency)}".let {
                                            if (hide) "•••" else it
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semantic.mutedText
                                    )
                                }
                                if (idx < snapshot.yearlySummary.monthlyPoints.lastIndex) {
                                    HorizontalDivider(color = semantic.border)
                                }
                            }
                        }
                    }
                }
            }

            item {
                CleanCard {
                    Text("Export Statement", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Exports a formatted PDF financial statement or Excel-compatible UTF-8 CSV for $periodLabel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.mutedText
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val fileTag = if (isYearlyReport) "Year_$selectedYear" else selectedYearMonth
                                pdfLauncher.launch("SpendWise_$fileTag.pdf")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val fileTag = if (isYearlyReport) "Year_$selectedYear" else selectedYearMonth
                                csvLauncher.launch("SpendWise_$fileTag.csv")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Outlined.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export CSV")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = LocalSpendWiseColors.current.mutedText)
        Text(value, style = MaterialTheme.typography.titleSmall, color = valueColor)
    }
}
