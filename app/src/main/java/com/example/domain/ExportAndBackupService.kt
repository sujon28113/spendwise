package com.example.domain

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import com.example.data.local.*
import com.example.data.preferences.CurrencyOption
import com.example.data.repository.DatabaseSnapshot
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object ExportAndBackupService {

    private val dateTimeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH)
    private val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    fun exportCsv(
        context: Context,
        uri: Uri,
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        currency: CurrencyOption,
        summaryTitle: String? = null,
        incomeTotal: Double? = null,
        expenseTotal: Double? = null,
        netSavings: Double? = null,
        netWorth: Double? = null
    ) {
        val accMap = accounts.associateBy { it.id }
        val catMap = categories.associateBy { it.id }
        val sb = StringBuilder()
        // UTF-8 BOM so Microsoft Excel renders BDT symbol (৳) cleanly
        sb.append('\uFEFF')
        if (summaryTitle != null && incomeTotal != null && expenseTotal != null && netSavings != null) {
            sb.append("Report Period,${csvEscape(summaryTitle)}\n")
            sb.append("Income,${String.format(Locale.ENGLISH, "%.2f", incomeTotal)}\n")
            sb.append("Expenses,${String.format(Locale.ENGLISH, "%.2f", expenseTotal)}\n")
            sb.append("Net Cash Flow,${String.format(Locale.ENGLISH, "%.2f", netSavings)}\n")
            if (netWorth != null) {
                sb.append("Net Worth,${String.format(Locale.ENGLISH, "%.2f", netWorth)}\n")
            }
            sb.append('\n')
        }
        sb.append("Date,Type,Title,Category,Account,To Account,Amount (${currency.code}),Notes,Tags\n")
        for (tx in transactions.sortedByDescending { it.timestamp }) {
            val row = listOf(
                dateTimeFmt.format(Date(tx.timestamp)),
                tx.type.label,
                tx.title,
                tx.categoryId?.let { catMap[it]?.name } ?: "-",
                accMap[tx.accountId]?.name ?: "-",
                tx.toAccountId?.let { accMap[it]?.name } ?: "-",
                String.format(Locale.ENGLISH, "%.2f", tx.amount),
                tx.notes,
                tx.tags
            ).joinToString(",") { csvEscape(it) }
            sb.append(row).append('\n')
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(sb.toString().toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open destination file.")
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\n", " ").replace("\r", " ")
        return if (clean.contains(',') || clean.contains('"')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else clean
    }

    fun exportMonthlyPdfReport(
        context: Context,
        uri: Uri,
        periodTitle: String,
        snapshot: FinancialSnapshot,
        transactions: List<TransactionEntity>,
        accounts: List<AccountEntity>,
        categories: List<CategoryEntity>,
        currency: CurrencyOption,
        periodIncome: Double = snapshot.monthlyIncome,
        periodExpense: Double = snapshot.monthlyExpense,
        periodBreakdown: List<CategoryBreakdownItem> = snapshot.categoryBreakdown,
        isYearlyReport: Boolean = false
    ) {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#17243A")
            textSize = 20f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#17243A")
            textSize = 13f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 9.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E2E8F0")
            strokeWidth = 1f
        }

        var y = 48f
        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 48f) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
        }

        canvas.drawText("SpendWise — Financial Statement", 40f, y, titlePaint)
        y += 18f
        canvas.drawText("Period: $periodTitle   |   Generated: ${dateFmt.format(Date())}", 40f, y, subtitlePaint)
        y += 14f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 24f

        val netFlow = periodIncome - periodExpense
        val rate = if (periodIncome > 0) (netFlow / periodIncome) * 100.0 else 0.0

        canvas.drawText("Financial Summary", 40f, y, sectionPaint)
        y += 18f
        val summaryRows = buildList {
            add("Total Income" to CurrencyFormatter.format(periodIncome, currency))
            add("Total Expenses" to CurrencyFormatter.format(periodExpense, currency))
            add("Net Cash Flow / Savings" to CurrencyFormatter.format(netFlow, currency, showSign = true))
            add("Savings Rate" to "${String.format(Locale.ENGLISH, "%.1f", rate)}%")
            add("Available Liquid Balance" to CurrencyFormatter.format(snapshot.totalBalance, currency))
            add("Savings Goal Reserves" to CurrencyFormatter.format(snapshot.totalSavingsInGoals, currency))
            add("Total Net Worth" to CurrencyFormatter.format(snapshot.netWorthSummary.netWorth, currency))
            if (!isYearlyReport && snapshot.expenseChangePercent != null) {
                add("Expense Change vs Previous Cycle" to "${String.format(Locale.ENGLISH, "%+.1f", snapshot.expenseChangePercent)}%")
            }
        }
        for ((k, v) in summaryRows) {
            ensureSpace(18f)
            canvas.drawText(k, 40f, y, bodyPaint)
            canvas.drawText(v, 360f, y, bodyPaint)
            y += 16f
        }
        y += 12f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 22f

        ensureSpace(80f)
        canvas.drawText("Category-wise Expenses", 40f, y, sectionPaint)
        y += 18f
        if (periodBreakdown.isEmpty()) {
            canvas.drawText("No expenses recorded in this period.", 40f, y, mutedPaint)
            y += 16f
        } else {
            for (item in periodBreakdown.take(15)) {
                ensureSpace(20f)
                val pct = (item.percentage * 100).toInt()
                canvas.drawText(item.categoryName, 40f, y, bodyPaint)
                canvas.drawText("$pct%", 300f, y, mutedPaint)
                canvas.drawText(CurrencyFormatter.format(item.amount, currency), 360f, y, bodyPaint)
                y += 16f
            }
        }

        y += 12f
        ensureSpace(80f)
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 22f
        canvas.drawText("Account Balances & Net Worth Breakdown", 40f, y, sectionPaint)
        y += 18f
        for (acc in snapshot.accountBalances) {
            ensureSpace(18f)
            canvas.drawText("${acc.account.name} (${acc.account.type.label})", 40f, y, bodyPaint)
            canvas.drawText(CurrencyFormatter.format(acc.balance, currency), 360f, y, bodyPaint)
            y += 16f
        }
        ensureSpace(40f)
        canvas.drawText("Manual Assets: ${CurrencyFormatter.format(snapshot.netWorthSummary.manualAssets, currency)}", 40f, y, mutedPaint)
        canvas.drawText("Liabilities: ${CurrencyFormatter.format(snapshot.netWorthSummary.totalLiabilities, currency)}", 300f, y, mutedPaint)
        y += 18f

        if (!isYearlyReport && snapshot.totalBudgetStatus != null) {
            y += 10f
            ensureSpace(70f)
            canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
            y += 22f
            canvas.drawText("Budget Performance", 40f, y, sectionPaint)
            y += 18f
            val tb = snapshot.totalBudgetStatus
            canvas.drawText("Allocated: ${CurrencyFormatter.format(tb.effectiveAllocated, currency)}", 40f, y, bodyPaint)
            canvas.drawText("Spent: ${CurrencyFormatter.format(tb.spent, currency)}", 230f, y, bodyPaint)
            canvas.drawText("Remaining: ${CurrencyFormatter.format(tb.remaining, currency)}", 400f, y, bodyPaint)
            y += 18f
            for (cb in snapshot.categoryBudgets.take(10)) {
                ensureSpace(16f)
                canvas.drawText(cb.categoryName, 40f, y, mutedPaint)
                canvas.drawText("${CurrencyFormatter.format(cb.spent, currency)} / ${CurrencyFormatter.format(cb.effectiveAllocated, currency)}", 300f, y, mutedPaint)
                y += 15f
            }
        }

        if (isYearlyReport) {
            y += 10f
            ensureSpace(80f)
            canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
            y += 22f
            canvas.drawText("Month-by-Month Cash Flow", 40f, y, sectionPaint)
            y += 18f
            for (pt in snapshot.yearlySummary.monthlyPoints) {
                ensureSpace(16f)
                canvas.drawText(pt.label, 40f, y, bodyPaint)
                canvas.drawText("In: ${CurrencyFormatter.format(pt.income, currency)}", 150f, y, mutedPaint)
                canvas.drawText("Out: ${CurrencyFormatter.format(pt.expense, currency)}", 300f, y, mutedPaint)
                canvas.drawText("Net: ${CurrencyFormatter.format(pt.income - pt.expense, currency, showSign = true)}", 440f, y, bodyPaint)
                y += 15f
            }
        }

        y += 12f
        ensureSpace(80f)
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 22f
        canvas.drawText("Transactions (${transactions.size})", 40f, y, sectionPaint)
        y += 18f
        val catMap = categories.associateBy { it.id }
        val accMap = accounts.associateBy { it.id }
        for (tx in transactions.take(40)) {
            ensureSpace(18f)
            val dateStr = dateFmt.format(Date(tx.timestamp))
            val catStr = tx.categoryId?.let { catMap[it]?.name } ?: tx.type.label
            val accStr = accMap[tx.accountId]?.name ?: ""
            val title = tx.title.take(24)
            canvas.drawText(dateStr, 40f, y, mutedPaint)
            canvas.drawText(title, 115f, y, bodyPaint)
            canvas.drawText("$catStr · $accStr".take(22), 270f, y, mutedPaint)
            val sign = if (tx.type == TransactionType.INCOME) "+" else if (tx.type == TransactionType.EXPENSE) "-" else ""
            canvas.drawText("$sign${CurrencyFormatter.format(tx.amount, currency)}", 440f, y, bodyPaint)
            y += 15f
        }

        doc.finishPage(page)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            doc.writeTo(out)
        } ?: error("Unable to open PDF destination.")
        doc.close()
    }

    fun exportJsonBackup(
        context: Context,
        uri: Uri,
        snapshot: DatabaseSnapshot,
        passphrase: String? = null
    ) {
        val jsonStr = serializeSnapshot(snapshot)
        val payload = if (!passphrase.isNullOrBlank()) {
            encryptPayload(jsonStr, passphrase)
        } else {
            jsonStr
        }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(payload.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to write backup file.")
    }

    fun importJsonBackup(
        context: Context,
        uri: Uri,
        passphrase: String? = null
    ): DatabaseSnapshot {
        val raw = context.contentResolver.openInputStream(uri)?.use {
            it.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Unable to read backup file.")

        val root = JSONObject(raw)
        val jsonText = if (root.optBoolean("encrypted", false)) {
            require(!passphrase.isNullOrBlank()) { "This backup is encrypted. Please enter your backup passphrase." }
            decryptPayload(root, passphrase)
        } else {
            raw
        }
        return deserializeSnapshot(jsonText)
    }

    private fun serializeSnapshot(s: DatabaseSnapshot): String {
        val root = JSONObject()
        root.put("version", 3)
        root.put("exportedAt", System.currentTimeMillis())

        root.put("accounts", JSONArray().apply {
            s.accounts.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("name", a.name); put("type", a.type.name)
                    put("openingBalance", a.openingBalance); put("iconKey", a.iconKey)
                    put("isDefault", a.isDefault); put("isArchived", a.isArchived); put("createdAt", a.createdAt)
                })
            }
        })
        root.put("categories", JSONArray().apply {
            s.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("name", c.name); put("type", c.type.name)
                    put("iconKey", c.iconKey); put("colorIndex", c.colorIndex); put("isDefault", c.isDefault)
                })
            }
        })
        root.put("transactions", JSONArray().apply {
            s.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id); put("type", t.type.name); put("amount", t.amount)
                    put("title", t.title); put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("accountId", t.accountId); put("toAccountId", t.toAccountId ?: JSONObject.NULL)
                    put("goalId", t.goalId ?: JSONObject.NULL); put("timestamp", t.timestamp)
                    put("notes", t.notes); put("tags", t.tags)
                    put("recurringId", t.recurringId ?: JSONObject.NULL); put("createdAt", t.createdAt)
                })
            }
        })
        root.put("budgets", JSONArray().apply {
            s.budgets.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("yearMonth", b.yearMonth)
                    put("categoryId", b.categoryId ?: JSONObject.NULL); put("allocatedAmount", b.allocatedAmount)
                    put("carryForwardEnabled", b.carryForwardEnabled); put("carryForwardAmount", b.carryForwardAmount)
                    put("alertThreshold1", b.alertThreshold1); put("alertThreshold2", b.alertThreshold2)
                })
            }
        })
        root.put("goals", JSONArray().apply {
            s.goals.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id); put("name", g.name); put("targetAmount", g.targetAmount)
                    put("savedAmount", g.savedAmount); put("targetDate", g.targetDate ?: JSONObject.NULL)
                    put("description", g.description); put("iconKey", g.iconKey)
                    put("isCompleted", g.isCompleted); put("createdAt", g.createdAt)
                })
            }
        })
        root.put("recurring", JSONArray().apply {
            s.recurring.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id); put("title", r.title); put("type", r.type.name)
                    put("amount", r.amount); put("categoryId", r.categoryId ?: JSONObject.NULL)
                    put("accountId", r.accountId); put("frequency", r.frequency.name)
                    put("customIntervalDays", r.customIntervalDays); put("nextDueDate", r.nextDueDate)
                    put("lastPaidDate", r.lastPaidDate ?: JSONObject.NULL); put("isSubscription", r.isSubscription)
                    put("isEnabled", r.isEnabled); put("autoRecord", r.autoRecord); put("notes", r.notes)
                })
            }
        })
        root.put("bills", JSONArray().apply {
            s.bills.forEach { b ->
                put(JSONObject().apply {
                    put("id", b.id); put("title", b.title); put("billType", b.billType.name)
                    put("amount", b.amount); put("accountId", b.accountId ?: JSONObject.NULL)
                    put("dueDate", b.dueDate); put("isRecurringMonthly", b.isRecurringMonthly)
                    put("isPaid", b.isPaid); put("paidAt", b.paidAt ?: JSONObject.NULL)
                    put("notifyDaysBefore", b.notifyDaysBefore); put("notes", b.notes)
                })
            }
        })
        root.put("netWorthItems", JSONArray().apply {
            s.netWorthItems.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id); put("name", n.name); put("category", n.category.name)
                    put("isAsset", n.isAsset); put("amount", n.amount)
                    put("notes", n.notes); put("updatedAt", n.updatedAt)
                })
            }
        })
        root.put("netWorthSnapshots", JSONArray().apply {
            s.netWorthSnapshots.forEach { sn ->
                put(JSONObject().apply {
                    put("id", sn.id); put("yearMonth", sn.yearMonth)
                    put("totalAssets", sn.totalAssets); put("totalLiabilities", sn.totalLiabilities)
                    put("netWorth", sn.netWorth); put("recordedAt", sn.recordedAt)
                })
            }
        })
        root.put("debtPeople", JSONArray().apply {
            s.debtPeople.forEach { person ->
                put(JSONObject().apply {
                    put("id", person.id); put("name", person.name); put("note", person.note)
                })
            }
        })
        root.put("debts", JSONArray().apply {
            s.debts.forEach { debt ->
                put(JSONObject().apply {
                    put("id", debt.id); put("personId", debt.personId); put("direction", debt.direction.name)
                    put("amount", debt.amount); put("date", debt.date)
                    put("dueDate", debt.dueDate ?: JSONObject.NULL); put("note", debt.note)
                    put("accountId", debt.accountId ?: JSONObject.NULL); put("affectsBalance", debt.affectsBalance)
                })
            }
        })
        root.put("debtPayments", JSONArray().apply {
            s.debtPayments.forEach { payment ->
                put(JSONObject().apply {
                    put("id", payment.id); put("debtId", payment.debtId); put("amount", payment.amount)
                    put("date", payment.date); put("accountId", payment.accountId); put("note", payment.note)
                })
            }
        })
        return root.toString(2)
    }

    private fun deserializeSnapshot(jsonText: String): DatabaseSnapshot {
        val root = JSONObject(jsonText)
        val accounts = (0 until root.getJSONArray("accounts").length()).map { i ->
            val o = root.getJSONArray("accounts").getJSONObject(i)
            AccountEntity(
                id = o.getLong("id"), name = o.getString("name"),
                type = AccountType.valueOf(o.getString("type")),
                openingBalance = o.getDouble("openingBalance"),
                iconKey = o.optString("iconKey", "wallet"),
                isDefault = o.optBoolean("isDefault", false),
                isArchived = o.optBoolean("isArchived", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
        val categories = (0 until root.getJSONArray("categories").length()).map { i ->
            val o = root.getJSONArray("categories").getJSONObject(i)
            CategoryEntity(
                id = o.getLong("id"), name = o.getString("name"),
                type = CategoryType.valueOf(o.getString("type")),
                iconKey = o.optString("iconKey", "category"),
                colorIndex = o.optInt("colorIndex", 0),
                isDefault = o.optBoolean("isDefault", false)
            )
        }
        val transactions = (0 until root.getJSONArray("transactions").length()).map { i ->
            val o = root.getJSONArray("transactions").getJSONObject(i)
            TransactionEntity(
                id = o.getLong("id"), type = TransactionType.valueOf(o.getString("type")),
                amount = o.getDouble("amount"), title = o.getString("title"),
                categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                accountId = o.getLong("accountId"),
                toAccountId = if (o.isNull("toAccountId")) null else o.getLong("toAccountId"),
                goalId = if (o.isNull("goalId")) null else o.getLong("goalId"),
                timestamp = o.getLong("timestamp"),
                notes = o.optString("notes", ""),
                tags = o.optString("tags", ""),
                recurringId = if (o.isNull("recurringId")) null else o.getLong("recurringId"),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
        val budgets = (0 until root.getJSONArray("budgets").length()).map { i ->
            val o = root.getJSONArray("budgets").getJSONObject(i)
            BudgetEntity(
                id = o.getLong("id"), yearMonth = o.getString("yearMonth"),
                categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                allocatedAmount = o.getDouble("allocatedAmount"),
                carryForwardEnabled = o.optBoolean("carryForwardEnabled", false),
                carryForwardAmount = o.optDouble("carryForwardAmount", 0.0),
                alertThreshold1 = o.optInt("alertThreshold1", 70),
                alertThreshold2 = o.optInt("alertThreshold2", 90)
            )
        }
        val goals = (0 until root.getJSONArray("goals").length()).map { i ->
            val o = root.getJSONArray("goals").getJSONObject(i)
            SavingsGoalEntity(
                id = o.getLong("id"), name = o.getString("name"),
                targetAmount = o.getDouble("targetAmount"),
                savedAmount = o.optDouble("savedAmount", 0.0),
                targetDate = if (o.isNull("targetDate")) null else o.getLong("targetDate"),
                description = o.optString("description", ""),
                iconKey = o.optString("iconKey", "target"),
                isCompleted = o.optBoolean("isCompleted", false),
                createdAt = o.optLong("createdAt", System.currentTimeMillis())
            )
        }
        val recurring = (0 until root.getJSONArray("recurring").length()).map { i ->
            val o = root.getJSONArray("recurring").getJSONObject(i)
            RecurringTransactionEntity(
                id = o.getLong("id"), title = o.getString("title"),
                type = TransactionType.valueOf(o.getString("type")),
                amount = o.getDouble("amount"),
                categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                accountId = o.getLong("accountId"),
                frequency = RecurrenceFrequency.valueOf(o.getString("frequency")),
                customIntervalDays = o.optInt("customIntervalDays", 30),
                nextDueDate = o.getLong("nextDueDate"),
                lastPaidDate = if (o.isNull("lastPaidDate")) null else o.getLong("lastPaidDate"),
                isSubscription = o.optBoolean("isSubscription", false),
                isEnabled = o.optBoolean("isEnabled", true),
                autoRecord = o.optBoolean("autoRecord", false),
                notes = o.optString("notes", "")
            )
        }
        val bills = (0 until root.getJSONArray("bills").length()).map { i ->
            val o = root.getJSONArray("bills").getJSONObject(i)
            BillReminderEntity(
                id = o.getLong("id"), title = o.getString("title"),
                billType = BillType.valueOf(o.getString("billType")),
                amount = o.getDouble("amount"),
                accountId = if (o.isNull("accountId")) null else o.getLong("accountId"),
                dueDate = o.getLong("dueDate"),
                isRecurringMonthly = o.optBoolean("isRecurringMonthly", true),
                isPaid = o.optBoolean("isPaid", false),
                paidAt = if (o.isNull("paidAt")) null else o.getLong("paidAt"),
                notifyDaysBefore = o.optInt("notifyDaysBefore", 1),
                notes = o.optString("notes", "")
            )
        }
        val nwArr = root.optJSONArray("netWorthItems")
        val netWorthItems = if (nwArr != null) {
            (0 until nwArr.length()).map { i ->
                val o = nwArr.getJSONObject(i)
                NetWorthItemEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    category = NetWorthCategory.valueOf(o.getString("category")),
                    isAsset = o.getBoolean("isAsset"),
                    amount = o.getDouble("amount"),
                    notes = o.optString("notes", ""),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        } else emptyList()

        val nwSnapArr = root.optJSONArray("netWorthSnapshots")
        val netWorthSnapshots = if (nwSnapArr != null) {
            (0 until nwSnapArr.length()).map { i ->
                val o = nwSnapArr.getJSONObject(i)
                NetWorthSnapshotEntity(
                    id = o.getLong("id"),
                    yearMonth = o.getString("yearMonth"),
                    totalAssets = o.getDouble("totalAssets"),
                    totalLiabilities = o.getDouble("totalLiabilities"),
                    netWorth = o.getDouble("netWorth"),
                    recordedAt = o.optLong("recordedAt", System.currentTimeMillis())
                )
            }
        } else emptyList()

        val peopleArray = root.optJSONArray("debtPeople")
        val debtPeople = if (peopleArray != null) {
            (0 until peopleArray.length()).map { i ->
                val o = peopleArray.getJSONObject(i)
                DebtPersonEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    note = o.optString("note", "")
                )
            }
        } else emptyList()
        val debtsArray = root.optJSONArray("debts")
        val debts = if (debtsArray != null) {
            (0 until debtsArray.length()).map { i ->
                val o = debtsArray.getJSONObject(i)
                DebtEntity(
                    id = o.getLong("id"),
                    personId = o.getLong("personId"),
                    direction = DebtDirection.valueOf(o.getString("direction")),
                    amount = o.getDouble("amount"),
                    date = o.getLong("date"),
                    dueDate = if (o.isNull("dueDate")) null else o.getLong("dueDate"),
                    note = o.optString("note", ""),
                    accountId = if (o.isNull("accountId")) null else o.getLong("accountId"),
                    affectsBalance = o.optBoolean("affectsBalance", true)
                )
            }
        } else emptyList()
        val paymentsArray = root.optJSONArray("debtPayments")
        val debtPayments = if (paymentsArray != null) {
            (0 until paymentsArray.length()).map { i ->
                val o = paymentsArray.getJSONObject(i)
                DebtPaymentEntity(
                    id = o.getLong("id"),
                    debtId = o.getLong("debtId"),
                    amount = o.getDouble("amount"),
                    date = o.getLong("date"),
                    accountId = o.getLong("accountId"),
                    note = o.optString("note", "")
                )
            }
        } else emptyList()

        return DatabaseSnapshot(
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            budgets = budgets,
            goals = goals,
            recurring = recurring,
            bills = bills,
            netWorthItems = netWorthItems,
            netWorthSnapshots = netWorthSnapshots,
            debtPeople = debtPeople,
            debts = debts,
            debtPayments = debtPayments
        )
    }

    private fun deriveAesKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65536, 256)
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun encryptPayload(plainText: String, passphrase: String): String {
        val rng = SecureRandom()
        val salt = ByteArray(16).also { rng.nextBytes(it) }
        val iv = ByteArray(12).also { rng.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveAesKey(passphrase, salt), GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return JSONObject().apply {
            put("encrypted", true)
            put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
            put("data", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
        }.toString(2)
    }

    private fun decryptPayload(root: JSONObject, passphrase: String): String {
        val salt = Base64.decode(root.getString("salt"), Base64.NO_WRAP)
        val iv = Base64.decode(root.getString("iv"), Base64.NO_WRAP)
        val ciphertext = Base64.decode(root.getString("data"), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveAesKey(passphrase, salt), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }
}
