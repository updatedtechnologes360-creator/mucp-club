package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExportManager
import com.example.data.ReportTable
import com.example.model.AccountType
import com.example.model.ClubPermission
import com.example.model.ExpenseStatus
import com.example.model.HumanitarianStatus
import com.example.model.MonthlyDuesStanding
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.formatCurrency

private enum class ReportKind(val title: String) {
    MONTHLY_INCOME("১. মাসিক আয়"),
    MONTHLY_EXPENSE("২. মাসিক ব্যয়"),
    MONTHLY_BALANCE("৩. মাসিক ব্যালেন্স"),
    YEARLY_FINANCIAL("৪. বাৎসরিক হিসাব"),
    MEMBER_CONTRIBUTION("৫. সদস্য চাঁদা রশিদ"),
    DONATION("৬. ডোনেশন রিপোর্ট"),
    HUMANITARIAN("৭. মানবিক সহায়তা"),
    CASH("৮. ক্যাশ রিপোর্ট"),
    BANK("৯. ব্যাংক রিপোর্ট"),
    EXPENSE_CATEGORY("১০. খাতভিত্তিক ব্যয়"),
    PENDING_APPROVAL("১১. অনুমোদন অপেক্ষমাণ"),
    MEMBER_ACTIVITY("১২. কার্যক্রম ও অডিট"),
    MONTHLY_DUES_ADVANCE("১৩. মাসিক চাঁদা বকেয়া ও অগ্রিম")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    state: ClubDashboardState,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currency = state.config.currencySymbol
    val canView = state.currentUser.hasPermission(ClubPermission.VIEW_REPORTS)
    val canExport = state.currentUser.hasPermission(ClubPermission.EXPORT_REPORTS)

    if (!canView) {
        Column(modifier = modifier.fillMaxSize().padding(16.dp)) {
            EmptyStateCard(
                icon = Icons.Rounded.Assessment,
                title = "রিপোর্ট দেখার অনুমতি নেই",
                message = "রিপোর্ট দেখার জন্য ক্লাব অ্যাডমিনকে আপনার অ্যাকাউন্টে 'রিপোর্ট দেখা' অনুমতি চালু করতে বলুন।"
            )
        }
        return
    }

    var selectedReport by remember { mutableStateOf(ReportKind.MONTHLY_INCOME) }
    var monthFilter by remember { mutableStateOf(state.currentMonthKey) }
    var yearFilter by remember { mutableStateOf(state.currentYearKey) }
    var dateFrom by remember { mutableStateOf("") }
    var dateTo by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf("") }
    var memberFilter by remember { mutableStateOf("") }

    val reportTable = remember(
        state, selectedReport, monthFilter, yearFilter, dateFrom, dateTo, categoryFilter, memberFilter
    ) {
        buildReportTable(
            kind = selectedReport,
            state = state,
            currency = currency,
            monthFilter = monthFilter.trim(),
            yearFilter = yearFilter.trim(),
            dateFrom = dateFrom.trim(),
            dateTo = dateTo.trim(),
            categoryFilter = categoryFilter.trim().lowercase(),
            memberFilter = memberFilter.trim().lowercase()
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("আর্থিক ও প্রশাসনিক রিপোর্ট", style = MaterialTheme.typography.titleLarge)
                    Text("১৩টি অফিসিয়াল ক্লাব রিপোর্ট — ফিল্টার, A4 PDF প্রিন্ট, Excel CSV এবং শেয়ারিং সুবিধা।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ReportKind.entries.forEach { kind ->
                            FilterChip(
                                selected = selectedReport == kind,
                                onClick = { selectedReport = kind },
                                label = { Text(kind.title) },
                                modifier = Modifier.testTag("report_chip_${kind.name.lowercase()}")
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = monthFilter,
                            onValueChange = { monthFilter = it },
                            label = { Text("মাস (YYYY-MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = yearFilter,
                            onValueChange = { yearFilter = it },
                            label = { Text("বছর (YYYY)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dateFrom,
                            onValueChange = { dateFrom = it },
                            label = { Text("শুরুর তারিখ") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dateTo,
                            onValueChange = { dateTo = it },
                            label = { Text("শেষ তারিখ") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = categoryFilter,
                            onValueChange = { categoryFilter = it },
                            label = { Text("খাত ফিল্টার") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = memberFilter,
                            onValueChange = { memberFilter = it },
                            label = { Text("সদস্য / দাতা ফিল্টার") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (canExport) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    ExportManager.buildA4PdfFile(context, "MUCP_${selectedReport.name}", reportTable)
                                        .onSuccess { ExportManager.shareFile(context, it, "application/pdf", reportTable.title) }
                                },
                                modifier = Modifier.testTag("export_pdf_button")
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF শেয়ার")
                            }
                            OutlinedButton(
                                onClick = {
                                    ExportManager.buildA4PdfFile(context, "MUCP_${selectedReport.name}", reportTable)
                                        .onSuccess { ExportManager.printPdfFile(context, it, reportTable.title) }
                                },
                                modifier = Modifier.testTag("print_pdf_button")
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("A4 প্রিন্ট")
                            }
                            OutlinedButton(
                                onClick = {
                                    ExportManager.buildCsvFile(context, "MUCP_${selectedReport.name}", reportTable)
                                        .onSuccess { ExportManager.shareFile(context, it, "text/csv", reportTable.title) }
                                },
                                modifier = Modifier.testTag("export_csv_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Excel CSV")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(reportTable.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(reportTable.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp)) {
                        reportTable.columns.forEach { col ->
                            Text(col, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (reportTable.rows.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Share, "ফিল্টার অনুযায়ী কোনো তথ্য নেই", "মাস, বছর, খাত বা তারিখ পরিবর্তন করে দেখুন।") }
        } else {
            itemsIndexed(reportTable.rows) { idx, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (idx % 2 == 1) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    row.forEach { cell ->
                        Text(cell, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }

        if (reportTable.summaryLines.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("রিপোর্ট সারসংক্ষেপ", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        reportTable.summaryLines.forEach { (k, v) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(k, style = MaterialTheme.typography.bodySmall)
                                Text(v, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun matchDate(date: String, prefix: String, from: String, to: String): Boolean {
    if (prefix.isNotBlank() && !date.startsWith(prefix)) return false
    if (from.isNotBlank() && date < from) return false
    if (to.isNotBlank() && date > to) return false
    return true
}

private fun buildReportTable(
    kind: ReportKind,
    state: ClubDashboardState,
    currency: String,
    monthFilter: String,
    yearFilter: String,
    dateFrom: String,
    dateTo: String,
    categoryFilter: String,
    memberFilter: String
): ReportTable {
    fun fmt(v: Double) = formatCurrency(v, currency)

    return when (kind) {
        ReportKind.MONTHLY_INCOME -> {
            val rows = mutableListOf<List<String>>()
            var total = 0.0
            state.contributions.filter {
                matchDate(it.paymentDate, monthFilter, dateFrom, dateTo) &&
                    (memberFilter.isBlank() || it.memberName.lowercase().contains(memberFilter))
            }.forEach {
                total += it.amount
                rows.add(listOf(it.paymentDate, "চাঁদা", it.memberName, it.receiptNumber, fmt(it.amount)))
            }
            state.donations.filter {
                matchDate(it.donationDate, monthFilter, dateFrom, dateTo) &&
                    (categoryFilter.isBlank() || it.categoryEnum().label.lowercase().contains(categoryFilter)) &&
                    (memberFilter.isBlank() || it.donorName.lowercase().contains(memberFilter))
            }.forEach {
                total += it.amount
                rows.add(listOf(it.donationDate, it.categoryEnum().label, it.donorName, it.receiptNumber, fmt(it.amount)))
            }
            state.incomes.filter {
                matchDate(it.incomeDate, monthFilter, dateFrom, dateTo) &&
                    (categoryFilter.isBlank() || it.category.lowercase().contains(categoryFilter))
            }.forEach {
                total += it.amount
                rows.add(listOf(it.incomeDate, it.category, it.sourceName, it.receiptNumber, fmt(it.amount)))
            }
            ReportTable(
                title = "মাসিক আয় রিপোর্ট",
                subtitle = "সময়কাল: ${monthFilter.ifBlank { "সকল মাস" }}",
                columns = listOf("তারিখ", "ধরন", "সদস্য / উৎস", "রশিদ", "পরিমাণ"),
                rows = rows.sortedByDescending { it.firstOrNull() ?: "" },
                summaryLines = listOf("মোট মাসিক আয়" to fmt(total), "মোট এন্ট্রি" to rows.size.toString())
            )
        }

        ReportKind.MONTHLY_EXPENSE -> {
            val exps = state.expenses.filter {
                it.statusEnum() == ExpenseStatus.APPROVED &&
                    matchDate(it.expenseDate, monthFilter, dateFrom, dateTo) &&
                    (categoryFilter.isBlank() || it.categoryEnum().label.lowercase().contains(categoryFilter))
            }
            val total = exps.sumOf { it.amount }
            ReportTable(
                title = "মাসিক ব্যয় রিপোর্ট",
                subtitle = "অনুমোদিত ব্যয় • ${monthFilter.ifBlank { "সকল মাস" }}",
                columns = listOf("তারিখ", "কোড", "শিরোনাম", "খাত", "পরিমাণ"),
                rows = exps.map { listOf(it.expenseDate, it.expenseCode, it.title, it.categoryEnum().label, fmt(it.amount)) },
                summaryLines = listOf("মোট অনুমোদিত ব্যয়" to fmt(total), "মোট এন্ট্রি" to exps.size.toString())
            )
        }

        ReportKind.MONTHLY_BALANCE -> {
            val inc = state.contributions.filter { matchDate(it.paymentDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount } +
                state.donations.filter { matchDate(it.donationDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount } +
                state.incomes.filter { matchDate(it.incomeDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount }
            val exp = state.expenses.filter { it.statusEnum() == ExpenseStatus.APPROVED && matchDate(it.expenseDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount } +
                state.humanitarianCases.filter { it.statusEnum() in listOf(HumanitarianStatus.APPROVED, HumanitarianStatus.DISBURSED) && matchDate(it.assistanceDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount }
            ReportTable(
                title = "মাসিক ব্যালেন্স রিপোর্ট",
                subtitle = "সময়কাল: ${monthFilter.ifBlank { "সব" }}",
                columns = listOf("অ্যাকাউন্ট", "ধরন", "প্রারম্ভিক", "বর্তমান স্থিতি"),
                rows = state.accounts.map { listOf(it.name, it.typeEnum().label, fmt(it.openingBalance), fmt(it.currentBalance)) },
                summaryLines = listOf(
                    "নির্বাচিত সময়ে আয়" to fmt(inc),
                    "নির্বাচিত সময়ে ব্যয় ও সহায়তা" to fmt(exp),
                    "নিট উদ্বৃত্ত / ঘাটতি" to fmt(inc - exp),
                    "মোট ক্লাব ব্যালেন্স" to fmt(state.totalClubBalance)
                )
            )
        }

        ReportKind.YEARLY_FINANCIAL -> {
            val y = yearFilter.ifBlank { state.currentYearKey }
            val rows = state.monthlySeries.map { pt ->
                listOf("$y-${pt.monthIndex.toString().padStart(2, '0')} (${pt.label})", fmt(pt.income), fmt(pt.expense), fmt(pt.income - pt.expense))
            }
            val yrInc = state.monthlySeries.sumOf { it.income }
            val yrExp = state.monthlySeries.sumOf { it.expense }
            ReportTable(
                title = "বাৎসরিক আর্থিক রিপোর্ট ($y)",
                subtitle = "১২ মাসের আয়-ব্যয় বিশ্লেষণ",
                columns = listOf("মাস", "আয়", "ব্যয়", "নিট"),
                rows = rows,
                summaryLines = listOf("বাৎসরিক আয়" to fmt(yrInc), "বাৎসরিক ব্যয়" to fmt(yrExp), "বাৎসরিক নিট" to fmt(yrInc - yrExp))
            )
        }

        ReportKind.MEMBER_CONTRIBUTION -> {
            val items = state.contributions.filter {
                matchDate(it.paymentDate, monthFilter.ifBlank { yearFilter }, dateFrom, dateTo) &&
                    (memberFilter.isBlank() || it.memberName.lowercase().contains(memberFilter) || it.memberCode.lowercase().contains(memberFilter))
            }
            ReportTable(
                title = "সদস্য চাঁদা আদায় রিপোর্ট",
                subtitle = "ফিল্টার: ${monthFilter.ifBlank { yearFilter.ifBlank { "সকল সময়" } }}",
                columns = listOf("কোড", "সদস্য", "মাস", "তারিখ", "রশিদ", "পরিমাণ"),
                rows = items.map { listOf(it.memberCode, it.memberName, it.periodKey, it.paymentDate, it.receiptNumber, fmt(it.amount)) },
                summaryLines = listOf("মোট আদায়কৃত চাঁদা" to fmt(items.sumOf { it.amount }), "মোট রশিদ" to items.size.toString())
            )
        }

        ReportKind.DONATION -> {
            val items = state.donations.filter {
                matchDate(it.donationDate, monthFilter.ifBlank { yearFilter }, dateFrom, dateTo) &&
                    (categoryFilter.isBlank() || it.categoryEnum().label.lowercase().contains(categoryFilter)) &&
                    (memberFilter.isBlank() || it.donorName.lowercase().contains(memberFilter))
            }
            ReportTable(
                title = "ডোনেশন ও অনুদান রিপোর্ট",
                subtitle = "সকল নথিভুক্ত ডোনেশন",
                columns = listOf("তারিখ", "দাতা", "ধরন", "উদ্দেশ্য", "রশিদ", "পরিমাণ"),
                rows = items.map { listOf(it.donationDate, it.donorName, it.categoryEnum().label, it.purpose, it.receiptNumber, fmt(it.amount)) },
                summaryLines = listOf("মোট ডোনেশন" to fmt(items.sumOf { it.amount }), "মোট সংখ্যা" to items.size.toString())
            )
        }

        ReportKind.HUMANITARIAN -> {
            val items = state.humanitarianCases.filter {
                matchDate(it.assistanceDate, monthFilter.ifBlank { yearFilter }, dateFrom, dateTo) &&
                    (categoryFilter.isBlank() || it.categoryEnum().label.lowercase().contains(categoryFilter))
            }
            ReportTable(
                title = "মানবিক সহায়তা রিপোর্ট",
                subtitle = "উপকারভোগীর ব্যক্তিগত তথ্য গোপন রেখে প্রস্তুত সারসংক্ষেপ",
                columns = listOf("কোড", "তারিখ", "শিরোনাম", "খাত", "অবস্থা", "পরিমাণ"),
                rows = items.map { listOf(it.caseCode, it.assistanceDate, it.title, it.categoryEnum().label, it.statusEnum().label, fmt(it.amount)) },
                summaryLines = listOf("অনুমোদিত / বিতরণকৃত সহায়তা" to fmt(state.totalHumanitarianAssistance), "মোট কেস" to items.size.toString())
            )
        }

        ReportKind.CASH -> {
            val cashAccounts = state.accounts.filter { it.typeEnum() == AccountType.CLUB_CASH }
            val cashIds = cashAccounts.map { it.id }.toSet()
            val rows = buildAccountActivityRows(state, cashIds, currency)
            ReportTable(
                title = "ক্যাশ লেনদেন রিপোর্ট",
                subtitle = cashAccounts.joinToString(", ") { it.name }.ifBlank { "ক্লাব ক্যাশ" },
                columns = listOf("তারিখ", "ধরন", "বিবরণ", "পরিমাণ"),
                rows = rows,
                summaryLines = listOf("মোট ক্যাশ ব্যালেন্স" to fmt(cashAccounts.sumOf { it.currentBalance }))
            )
        }

        ReportKind.BANK -> {
            val bankAccounts = state.accounts.filter { it.typeEnum() == AccountType.BANK_ACCOUNT }
            val bankIds = bankAccounts.map { it.id }.toSet()
            val rows = buildAccountActivityRows(state, bankIds, currency)
            ReportTable(
                title = "ব্যাংক লেনদেন রিপোর্ট",
                subtitle = bankAccounts.joinToString(", ") { it.name }.ifBlank { "ব্যাংক অ্যাকাউন্ট" },
                columns = listOf("তারিখ", "ধরন", "বিবরণ", "পরিমাণ"),
                rows = rows,
                summaryLines = listOf("মোট ব্যাংক ব্যালেন্স" to fmt(bankAccounts.sumOf { it.currentBalance }))
            )
        }

        ReportKind.EXPENSE_CATEGORY -> {
            val breakdown = state.expenseByCategory.entries.sortedByDescending { it.value }
            ReportTable(
                title = "খাতভিত্তিক ব্যয় রিপোর্ট",
                subtitle = "অনুমোদিত ব্যয় ও মানবিক সহায়তা",
                columns = listOf("ব্যয়ের খাত", "মোট পরিমাণ"),
                rows = breakdown.map { listOf(it.key.label, fmt(it.value)) },
                summaryLines = listOf("সর্বমোট ব্যয়" to fmt(breakdown.sumOf { it.value }))
            )
        }

        ReportKind.PENDING_APPROVAL -> {
            val pending = state.expenses.filter { it.statusEnum() in listOf(ExpenseStatus.PENDING, ExpenseStatus.PARTIALLY_APPROVED) }
            ReportTable(
                title = "অনুমোদন অপেক্ষমাণ ব্যয় রিপোর্ট",
                subtitle = "${pending.size}টি ব্যয় কর্মকর্তাদের অনুমোদনের অপেক্ষায়",
                columns = listOf("কোড", "তারিখ", "শিরোনাম", "দাখিলকারী", "অগ্রগতি", "পরিমাণ"),
                rows = pending.map { listOf(it.expenseCode, it.expenseDate, it.title, it.submittedByName, "${it.approverUids.size}/${it.requiredApprovals}", fmt(it.amount)) },
                summaryLines = listOf("অপেক্ষমাণ মোট ব্যয়" to fmt(pending.sumOf { it.amount }))
            )
        }

        ReportKind.MEMBER_ACTIVITY -> {
            val items = state.auditLogs.filter {
                memberFilter.isBlank() || it.actorName.lowercase().contains(memberFilter) || it.changesSummary.lowercase().contains(memberFilter)
            }
            ReportTable(
                title = "সদস্য ও কর্মকর্তা কার্যক্রম (অডিট লগ)",
                subtitle = "অপরিবর্তনীয় অডিট ট্রেইল (${items.size}টি রেকর্ড)",
                columns = listOf("ব্যবহারকারী", "পদবি", "কার্যক্রম", "সারসংক্ষেপ"),
                rows = items.take(80).map { listOf(it.actorName, it.actorRole, it.action, it.changesSummary) },
                summaryLines = listOf("মোট অডিট ইভেন্ট" to items.size.toString())
            )
        }

        ReportKind.MONTHLY_DUES_ADVANCE -> {
            val statuses = state.memberDuesStatuses.filter { s ->
                memberFilter.isBlank() ||
                    s.member.fullName.lowercase().contains(memberFilter) ||
                    s.member.memberCode.lowercase().contains(memberFilter) ||
                    s.member.bloodGroup.lowercase().contains(memberFilter)
            }
            val dueMembers = statuses.count { it.dueMonthKeys.isNotEmpty() }
            val advanceMembers = statuses.count { it.advanceMonthKeys.isNotEmpty() }
            val totalDue = statuses.sumOf { it.dueAmount }
            val totalAdvance = statuses.sumOf { it.advanceAmount }
            ReportTable(
                title = "মাসিক চাঁদা বকেয়া ও অগ্রিম রিপোর্ট",
                subtitle = "সদস্যভিত্তিক বাকি মাস, বকেয়া টাকা ও অগ্রিম জমার হিসাব (${state.currentMonthKey})",
                columns = listOf("কোড", "সদস্যের নাম", "রক্ত", "অবস্থা", "বাকি মাস", "বকেয়া", "অগ্রিম মাস", "অগ্রিম"),
                rows = statuses.map { s ->
                    val statusLabel = when (s.standing) {
                        MonthlyDuesStanding.DUE -> "বাকি আছে"
                        MonthlyDuesStanding.ADVANCE -> "অগ্রিম"
                        MonthlyDuesStanding.UP_TO_DATE -> "পরিশোধিত"
                        MonthlyDuesStanding.INACTIVE -> "নিষ্ক্রিয়"
                    }
                    listOf(
                        s.member.memberCode,
                        s.member.fullName,
                        s.member.bloodGroup.ifBlank { "—" },
                        statusLabel,
                        "${s.dueMonthKeys.size} মাস",
                        fmt(s.dueAmount),
                        "${s.advanceMonthKeys.size} মাস",
                        fmt(s.advanceAmount)
                    )
                },
                summaryLines = listOf(
                    "মোট সক্রিয় সদস্য" to statuses.size.toString(),
                    "বাকি আছে (সদস্য)" to "$dueMembers জন",
                    "মোট বকেয়া টাকা" to fmt(totalDue),
                    "অগ্রিম দিয়েছেন (সদস্য)" to "$advanceMembers জন",
                    "মোট অগ্রিম টাকা" to fmt(totalAdvance)
                )
            )
        }
    }
}

private fun buildAccountActivityRows(
    state: ClubDashboardState,
    accountIds: Set<String>,
    currency: String
): List<List<String>> {
    fun fmt(v: Double) = formatCurrency(v, currency)
    val rows = mutableListOf<List<String>>()
    state.contributions.filter { it.accountId in accountIds }.forEach {
        rows.add(listOf(it.paymentDate, "আয় • চাঁদা", "${it.memberName} (${it.receiptNumber})", "+${fmt(it.amount)}"))
    }
    state.donations.filter { it.accountId in accountIds }.forEach {
        rows.add(listOf(it.donationDate, "আয় • ডোনেশন", "${it.donorName} (${it.receiptNumber})", "+${fmt(it.amount)}"))
    }
    state.incomes.filter { it.accountId in accountIds }.forEach {
        rows.add(listOf(it.incomeDate, "আয় • অন্যান্য", it.title, "+${fmt(it.amount)}"))
    }
    state.expenses.filter { it.statusEnum() == ExpenseStatus.APPROVED && it.accountId in accountIds }.forEach {
        rows.add(listOf(it.expenseDate, "ব্যয় • অনুমোদিত", "${it.title} (${it.expenseCode})", "-${fmt(it.amount)}"))
    }
    state.transfers.filter { it.fromAccountId in accountIds || it.toAccountId in accountIds }.forEach {
        val sign = if (it.toAccountId in accountIds) "+" else "-"
        rows.add(listOf(it.transferDate, "ট্রান্সফার", "${it.fromAccountName} -> ${it.toAccountName}", "$sign${fmt(it.amount)}"))
    }
    return rows.sortedByDescending { it.firstOrNull() ?: "" }
}
