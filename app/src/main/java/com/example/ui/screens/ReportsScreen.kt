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
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.formatCurrency

private enum class ReportKind(val title: String) {
    MONTHLY_INCOME("1. Monthly Income"),
    MONTHLY_EXPENSE("2. Monthly Expense"),
    MONTHLY_BALANCE("3. Monthly Balance"),
    YEARLY_FINANCIAL("4. Yearly Financial"),
    MEMBER_CONTRIBUTION("5. Member Contribution"),
    DONATION("6. Donation Report"),
    HUMANITARIAN("7. Humanitarian Assistance"),
    CASH("8. Cash Report"),
    BANK("9. Bank Report"),
    EXPENSE_CATEGORY("10. Expense Category"),
    PENDING_APPROVAL("11. Pending Approval"),
    MEMBER_ACTIVITY("12. Member Activity")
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
                title = "Reports Access Restricted",
                message = "Ask a Club Administrator to enable 'View Reports' permission on your account."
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
                    Text("Financial & Governance Reports", style = MaterialTheme.typography.titleLarge)
                    Text("Select any of the 12 official club reports with filters, A4 PDF print, Excel CSV, and sharing.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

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
                            label = { Text("Month (YYYY-MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = yearFilter,
                            onValueChange = { yearFilter = it },
                            label = { Text("Year (YYYY)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dateFrom,
                            onValueChange = { dateFrom = it },
                            label = { Text("From Date") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dateTo,
                            onValueChange = { dateTo = it },
                            label = { Text("To Date") },
                            placeholder = { Text("YYYY-MM-DD") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = categoryFilter,
                            onValueChange = { categoryFilter = it },
                            label = { Text("Category Filter") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = memberFilter,
                            onValueChange = { memberFilter = it },
                            label = { Text("Member / Donor Filter") },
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
                                Text("Export / Share PDF")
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
                                Text("Print A4")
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
                                Text("Export Excel CSV")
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
            item { EmptyStateCard(Icons.Rounded.Share, "No Rows Match Filters", "Adjust month, year, category, or date range to inspect records.") }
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
                        Text("Report Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                rows.add(listOf(it.paymentDate, "Contribution", it.memberName, it.receiptNumber, fmt(it.amount)))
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
                title = "Monthly Income Report",
                subtitle = "Period: ${monthFilter.ifBlank { "All Months" }}",
                columns = listOf("Date", "Type", "Source / Member", "Receipt", "Amount"),
                rows = rows.sortedByDescending { it.firstOrNull() ?: "" },
                summaryLines = listOf("Total Monthly Income" to fmt(total), "Entries" to rows.size.toString())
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
                title = "Monthly Expense Report",
                subtitle = "Approved Expenses • ${monthFilter.ifBlank { "All Months" }}",
                columns = listOf("Date", "Code", "Title", "Category", "Amount"),
                rows = exps.map { listOf(it.expenseDate, it.expenseCode, it.title, it.categoryEnum().label, fmt(it.amount)) },
                summaryLines = listOf("Total Approved Expenses" to fmt(total), "Entries" to exps.size.toString())
            )
        }

        ReportKind.MONTHLY_BALANCE -> {
            val inc = state.contributions.filter { matchDate(it.paymentDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount } +
                state.donations.filter { matchDate(it.donationDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount } +
                state.incomes.filter { matchDate(it.incomeDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount }
            val exp = state.expenses.filter { it.statusEnum() == ExpenseStatus.APPROVED && matchDate(it.expenseDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount } +
                state.humanitarianCases.filter { it.statusEnum() in listOf(HumanitarianStatus.APPROVED, HumanitarianStatus.DISBURSED) && matchDate(it.assistanceDate, monthFilter, dateFrom, dateTo) }.sumOf { it.amount }
            ReportTable(
                title = "Monthly Balance Report",
                subtitle = "Period: ${monthFilter.ifBlank { "All" }}",
                columns = listOf("Account", "Type", "Opening", "Current Balance"),
                rows = state.accounts.map { listOf(it.name, it.typeEnum().label, fmt(it.openingBalance), fmt(it.currentBalance)) },
                summaryLines = listOf(
                    "Period Income" to fmt(inc),
                    "Period Expenses & Aid" to fmt(exp),
                    "Period Net Surplus/Deficit" to fmt(inc - exp),
                    "Combined Club Balance" to fmt(state.totalClubBalance)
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
                title = "Yearly Financial Report ($y)",
                subtitle = "12-Month Breakdown",
                columns = listOf("Month", "Income", "Expenses", "Net"),
                rows = rows,
                summaryLines = listOf("Yearly Income" to fmt(yrInc), "Yearly Expenses" to fmt(yrExp), "Yearly Net" to fmt(yrInc - yrExp))
            )
        }

        ReportKind.MEMBER_CONTRIBUTION -> {
            val items = state.contributions.filter {
                matchDate(it.paymentDate, monthFilter.ifBlank { yearFilter }, dateFrom, dateTo) &&
                    (memberFilter.isBlank() || it.memberName.lowercase().contains(memberFilter) || it.memberCode.lowercase().contains(memberFilter))
            }
            ReportTable(
                title = "Member Contribution Report",
                subtitle = "Filter: ${monthFilter.ifBlank { yearFilter.ifBlank { "All" } }}",
                columns = listOf("Code", "Member", "Period", "Date", "Receipt", "Amount"),
                rows = items.map { listOf(it.memberCode, it.memberName, it.periodKey, it.paymentDate, it.receiptNumber, fmt(it.amount)) },
                summaryLines = listOf("Total Contributions" to fmt(items.sumOf { it.amount }), "Total Receipts" to items.size.toString())
            )
        }

        ReportKind.DONATION -> {
            val items = state.donations.filter {
                matchDate(it.donationDate, monthFilter.ifBlank { yearFilter }, dateFrom, dateTo) &&
                    (categoryFilter.isBlank() || it.categoryEnum().label.lowercase().contains(categoryFilter)) &&
                    (memberFilter.isBlank() || it.donorName.lowercase().contains(memberFilter))
            }
            ReportTable(
                title = "Donation Report",
                subtitle = "All Recorded Donations",
                columns = listOf("Date", "Donor", "Category", "Purpose", "Receipt", "Amount"),
                rows = items.map { listOf(it.donationDate, it.donorName, it.categoryEnum().label, it.purpose, it.receiptNumber, fmt(it.amount)) },
                summaryLines = listOf("Total Donations" to fmt(items.sumOf { it.amount }), "Donations Count" to items.size.toString())
            )
        }

        ReportKind.HUMANITARIAN -> {
            val items = state.humanitarianCases.filter {
                matchDate(it.assistanceDate, monthFilter.ifBlank { yearFilter }, dateFrom, dateTo) &&
                    (categoryFilter.isBlank() || it.categoryEnum().label.lowercase().contains(categoryFilter))
            }
            ReportTable(
                title = "Humanitarian Assistance Report",
                subtitle = "Privacy-redacted public summary (beneficiary PII excluded)",
                columns = listOf("Code", "Date", "Title", "Category", "Status", "Amount"),
                rows = items.map { listOf(it.caseCode, it.assistanceDate, it.title, it.categoryEnum().label, it.statusEnum().label, fmt(it.amount)) },
                summaryLines = listOf("Approved/Disbursed Aid" to fmt(state.totalHumanitarianAssistance), "Cases" to items.size.toString())
            )
        }

        ReportKind.CASH -> {
            val cashAccounts = state.accounts.filter { it.typeEnum() == AccountType.CLUB_CASH }
            val cashIds = cashAccounts.map { it.id }.toSet()
            val rows = buildAccountActivityRows(state, cashIds, currency)
            ReportTable(
                title = "Cash Report",
                subtitle = cashAccounts.joinToString(", ") { it.name }.ifBlank { "Club Cash" },
                columns = listOf("Date", "Type", "Details", "Amount"),
                rows = rows,
                summaryLines = listOf("Total Club Cash Balance" to fmt(cashAccounts.sumOf { it.currentBalance }))
            )
        }

        ReportKind.BANK -> {
            val bankAccounts = state.accounts.filter { it.typeEnum() == AccountType.BANK_ACCOUNT }
            val bankIds = bankAccounts.map { it.id }.toSet()
            val rows = buildAccountActivityRows(state, bankIds, currency)
            ReportTable(
                title = "Bank Report",
                subtitle = bankAccounts.joinToString(", ") { it.name }.ifBlank { "Bank Accounts" },
                columns = listOf("Date", "Type", "Details", "Amount"),
                rows = rows,
                summaryLines = listOf("Total Bank Balance" to fmt(bankAccounts.sumOf { it.currentBalance }))
            )
        }

        ReportKind.EXPENSE_CATEGORY -> {
            val breakdown = state.expenseByCategory.entries.sortedByDescending { it.value }
            ReportTable(
                title = "Expense Category Report",
                subtitle = "Approved Expenses + Humanitarian Aid",
                columns = listOf("Category", "Amount"),
                rows = breakdown.map { listOf(it.key.label, fmt(it.value)) },
                summaryLines = listOf("Combined Expenses" to fmt(breakdown.sumOf { it.value }))
            )
        }

        ReportKind.PENDING_APPROVAL -> {
            val pending = state.expenses.filter { it.statusEnum() in listOf(ExpenseStatus.PENDING, ExpenseStatus.PARTIALLY_APPROVED) }
            ReportTable(
                title = "Pending Approval Report",
                subtitle = "${pending.size} expenses awaiting officer sign-off",
                columns = listOf("Code", "Date", "Title", "Submitted By", "Progress", "Amount"),
                rows = pending.map { listOf(it.expenseCode, it.expenseDate, it.title, it.submittedByName, "${it.approverUids.size}/${it.requiredApprovals}", fmt(it.amount)) },
                summaryLines = listOf("Total Pending Amount" to fmt(pending.sumOf { it.amount }))
            )
        }

        ReportKind.MEMBER_ACTIVITY -> {
            val items = state.auditLogs.filter {
                memberFilter.isBlank() || it.actorName.lowercase().contains(memberFilter) || it.changesSummary.lowercase().contains(memberFilter)
            }
            ReportTable(
                title = "Member & Officer Activity Report",
                subtitle = "Immutable Audit Trail (${items.size} events)",
                columns = listOf("Actor", "Role", "Action", "Summary"),
                rows = items.take(80).map { listOf(it.actorName, it.actorRole, it.action, it.changesSummary) },
                summaryLines = listOf("Audit Events Logged" to items.size.toString())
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
        rows.add(listOf(it.paymentDate, "IN • Contribution", "${it.memberName} (${it.receiptNumber})", "+${fmt(it.amount)}"))
    }
    state.donations.filter { it.accountId in accountIds }.forEach {
        rows.add(listOf(it.donationDate, "IN • Donation", "${it.donorName} (${it.receiptNumber})", "+${fmt(it.amount)}"))
    }
    state.incomes.filter { it.accountId in accountIds }.forEach {
        rows.add(listOf(it.incomeDate, "IN • Income", it.title, "+${fmt(it.amount)}"))
    }
    state.expenses.filter { it.statusEnum() == ExpenseStatus.APPROVED && it.accountId in accountIds }.forEach {
        rows.add(listOf(it.expenseDate, "OUT • Expense", "${it.title} (${it.expenseCode})", "-${fmt(it.amount)}"))
    }
    state.transfers.filter { it.fromAccountId in accountIds || it.toAccountId in accountIds }.forEach {
        val sign = if (it.toAccountId in accountIds) "+" else "-"
        rows.add(listOf(it.transferDate, "TRANSFER", "${it.fromAccountName} -> ${it.toAccountName}", "$sign${fmt(it.amount)}"))
    }
    return rows.sortedByDescending { it.firstOrNull() ?: "" }
}
