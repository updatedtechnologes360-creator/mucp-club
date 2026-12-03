package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExportManager
import com.example.data.ReportTable
import com.example.model.ClubMember
import com.example.model.ClubPermission
import com.example.model.DonationCategory
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.ExpenseStatus
import com.example.model.MemberStatus
import com.example.ui.components.AttachmentChipButton
import com.example.ui.components.AttachmentViewerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel
import com.example.ui.viewmodel.formatCurrency

enum class FinanceActionRequest {
    NONE,
    ADD_CONTRIBUTION,
    ADD_DONATION,
    ADD_INCOME,
    ADD_EXPENSE,
    REVIEW_APPROVALS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinanceScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    initialRequest: FinanceActionRequest = FinanceActionRequest.NONE,
    onConsumeRequest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Contributions", "Donations", "Income", "Expenses & Approvals", "Cash & Bank")
    var selectedTab by remember { mutableIntStateOf(0) }

    var showAddContribution by remember { mutableStateOf(false) }
    var preselectedMemberForContribution by remember { mutableStateOf<ClubMember?>(null) }
    var showAddDonation by remember { mutableStateOf(false) }
    var showAddIncome by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseRecord?>(null) }
    var showAddEditExpense by remember { mutableStateOf(false) }
    var showCreateAccount by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var viewingAttachmentId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialRequest) {
        when (initialRequest) {
            FinanceActionRequest.ADD_CONTRIBUTION -> {
                selectedTab = 0
                preselectedMemberForContribution = null
                showAddContribution = true
                onConsumeRequest()
            }
            FinanceActionRequest.ADD_DONATION -> {
                selectedTab = 1
                showAddDonation = true
                onConsumeRequest()
            }
            FinanceActionRequest.ADD_INCOME -> {
                selectedTab = 2
                showAddIncome = true
                onConsumeRequest()
            }
            FinanceActionRequest.ADD_EXPENSE -> {
                selectedTab = 3
                editingExpense = null
                showAddEditExpense = true
                onConsumeRequest()
            }
            FinanceActionRequest.REVIEW_APPROVALS -> {
                selectedTab = 3
                onConsumeRequest()
            }
            FinanceActionRequest.NONE -> Unit
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label) },
                    modifier = Modifier.testTag("finance_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> ContributionsTab(
                state = state,
                onAddContribution = { member ->
                    preselectedMemberForContribution = member
                    showAddContribution = true
                },
                onViewAttachment = { viewingAttachmentId = it }
            )
            1 -> DonationsTab(
                state = state,
                onAddDonation = { showAddDonation = true },
                onViewAttachment = { viewingAttachmentId = it }
            )
            2 -> IncomeTab(
                state = state,
                onAddIncome = { showAddIncome = true },
                onViewAttachment = { viewingAttachmentId = it }
            )
            3 -> ExpensesApprovalsTab(
                state = state,
                viewModel = viewModel,
                onAddExpense = {
                    editingExpense = null
                    showAddEditExpense = true
                },
                onEditExpense = { exp ->
                    editingExpense = exp
                    showAddEditExpense = true
                },
                onViewAttachment = { viewingAttachmentId = it }
            )
            4 -> AccountsAndTransfersTab(
                state = state,
                onCreateAccount = { showCreateAccount = true },
                onTransfer = { showTransferDialog = true }
            )
        }
    }

    if (showAddContribution) {
        AddContributionDialog(
            state = state,
            viewModel = viewModel,
            preselectedMember = preselectedMemberForContribution,
            onDismiss = { showAddContribution = false }
        )
    }
    if (showAddDonation) {
        AddDonationDialog(state = state, viewModel = viewModel, onDismiss = { showAddDonation = false })
    }
    if (showAddIncome) {
        AddIncomeDialog(state = state, viewModel = viewModel, onDismiss = { showAddIncome = false })
    }
    if (showAddEditExpense) {
        AddEditExpenseDialog(
            state = state,
            viewModel = viewModel,
            existing = editingExpense,
            onDismiss = { showAddEditExpense = false }
        )
    }
    if (showCreateAccount) {
        CreateAccountDialog(viewModel = viewModel, onDismiss = { showCreateAccount = false })
    }
    if (showTransferDialog) {
        AccountTransferDialog(state = state, viewModel = viewModel, onDismiss = { showTransferDialog = false })
    }
    viewingAttachmentId?.let { attId ->
        AttachmentViewerDialog(attachmentId = attId, viewModel = viewModel, onDismiss = { viewingAttachmentId = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContributionsTab(
    state: ClubDashboardState,
    onAddContribution: (ClubMember?) -> Unit,
    onViewAttachment: (String) -> Unit
) {
    val currency = state.config.currencySymbol
    val canAdd = state.currentUser.hasPermission(ClubPermission.ADD_INCOME)
    var periodFilter by remember { mutableStateOf(state.currentMonthKey) }
    var showUnpaidOnly by remember { mutableStateOf(false) }

    val activeMembers = remember(state.members) {
        state.members.filter { it.statusEnum() == MemberStatus.ACTIVE }
    }
    val paidMemberIds = remember(state.contributions, periodFilter) {
        state.contributions.filter { periodFilter.isBlank() || it.periodKey == periodFilter }.map { it.memberId }.toSet()
    }
    val unpaidMembers = remember(activeMembers, paidMemberIds) {
        activeMembers.filter { it.id !in paidMemberIds }
    }
    val filteredRecords = remember(state.contributions, periodFilter) {
        if (periodFilter.isBlank()) state.contributions else state.contributions.filter { it.periodKey.startsWith(periodFilter) }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Membership Contributions", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Total: ${formatCurrency(state.totalContributions, currency)} • ${paidMemberIds.size}/${activeMembers.size} paid ($periodFilter)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canAdd) {
                            Button(onClick = { onAddContribution(null) }, modifier = Modifier.testTag("add_contribution_button")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Record")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = periodFilter,
                            onValueChange = { periodFilter = it },
                            label = { Text("Period Filter (YYYY-MM or YYYY)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = showUnpaidOnly,
                            onClick = { showUnpaidOnly = !showUnpaidOnly },
                            label = { Text("Unpaid (${unpaidMembers.size})") }
                        )
                    }
                }
            }
        }

        if (showUnpaidOnly) {
            if (unpaidMembers.isEmpty()) {
                item {
                    EmptyStateCard(Icons.Rounded.CheckCircle, "All Active Members Paid", "Every active member has contributed for $periodFilter.")
                }
            } else {
                items(unpaidMembers, key = { it.id }) { member ->
                    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.fullName, style = MaterialTheme.typography.titleSmall)
                                Text("${member.memberCode} • ${member.typeEnum().label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (canAdd) {
                                OutlinedButton(onClick = { onAddContribution(member) }) { Text("Collect") }
                            } else {
                                StatusPill("Unpaid", GoldContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                }
            }
        } else if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(Icons.Rounded.Savings, "No Contributions Found", "Record monthly or annual contributions using the Record button.")
            }
        } else {
            items(filteredRecords, key = { it.id }) { item ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.memberName} (${item.memberCode})", style = MaterialTheme.typography.titleSmall)
                                Text("${item.periodKey} • ${item.typeEnum().label} • ${item.paymentDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                formatCurrency(item.amount, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Emerald600,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("Paid", Emerald100, Emerald700)
                            StatusPill(item.receiptNumber, RoyalBlue100, RoyalBlue900)
                            Text(item.paymentMethod, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                        }
                        AttachmentChipButton(item.attachmentId, onViewAttachment)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DonationsTab(
    state: ClubDashboardState,
    onAddDonation: () -> Unit,
    onViewAttachment: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = state.config.currencySymbol
    val canAdd = state.currentUser.hasPermission(ClubPermission.ADD_INCOME)
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<DonationCategory?>(null) }

    val filtered = remember(state.donations, query, selectedCategory) {
        val q = query.trim().lowercase()
        state.donations.filter { d ->
            val catMatch = selectedCategory == null || d.categoryEnum() == selectedCategory
            val qMatch = q.isEmpty() || d.donorName.lowercase().contains(q) || d.purpose.lowercase().contains(q) || d.receiptNumber.lowercase().contains(q)
            catMatch && qMatch
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Donations Ledger", style = MaterialTheme.typography.titleLarge)
                        Text("Total Received: ${formatCurrency(state.totalDonations, currency)} (${state.donations.size} donations)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canAdd) {
                        Button(onClick = onAddDonation, modifier = Modifier.testTag("add_donation_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Donate")
                        }
                    }
                }
            }
        }
        item {
            SearchFieldBar(query, { query = it }, "Search donor, purpose, or receipt #...", "donation_search_input")
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All") })
                DonationCategory.entries.forEach { cat ->
                    FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.label) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Favorite, "No Donations Found", "Record member or public donations to build club and humanitarian funds.") }
        } else {
            items(filtered, key = { it.id }) { don ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(don.donorName, style = MaterialTheme.typography.titleSmall)
                                Text("${don.purpose} • ${don.donationDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                formatCurrency(don.amount, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = RoyalBlue900,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(don.categoryEnum().label, RoyalBlue100, RoyalBlue900)
                                StatusPill(don.receiptNumber, Emerald100, Emerald700)
                            }
                            TextButton(onClick = {
                                val receiptTable = ReportTable(
                                    title = "Official Donation Receipt",
                                    subtitle = "Receipt #${don.receiptNumber}",
                                    columns = listOf("Field", "Details"),
                                    rows = listOf(
                                        listOf("Donor Name", don.donorName),
                                        listOf("Donation Date", don.donationDate),
                                        listOf("Category", don.categoryEnum().label),
                                        listOf("Purpose", don.purpose),
                                        listOf("Payment Method", don.paymentMethod),
                                        listOf("Amount", formatCurrency(don.amount, currency)),
                                        listOf("Recorded By", don.createdByName)
                                    ),
                                    summaryLines = listOf("Official Acknowledged Amount" to formatCurrency(don.amount, currency))
                                )
                                ExportManager.buildA4PdfFile(context, "Receipt_${don.receiptNumber}", receiptTable)
                                    .onSuccess { ExportManager.printPdfFile(context, it, "Donation Receipt ${don.receiptNumber}") }
                            }) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Receipt")
                            }
                        }
                        AttachmentChipButton(don.attachmentId, onViewAttachment)
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomeTab(
    state: ClubDashboardState,
    onAddIncome: () -> Unit,
    onViewAttachment: (String) -> Unit
) {
    val currency = state.config.currencySymbol
    val canAdd = state.currentUser.hasPermission(ClubPermission.ADD_INCOME)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("Other Club Income", style = MaterialTheme.typography.titleLarge)
                        Text("Total Other Income: ${formatCurrency(state.totalOtherIncome, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canAdd) {
                        Button(onClick = onAddIncome, modifier = Modifier.testTag("add_income_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Income")
                        }
                    }
                }
            }
        }
        if (state.incomes.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Payments, "No Other Income Entries", "Record event income, fundraising, sponsorships, or bank profit.") }
        } else {
            items(state.incomes, key = { it.id }) { inc ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inc.title, style = MaterialTheme.typography.titleSmall)
                                Text("${inc.category} • From: ${inc.sourceName} • ${inc.incomeDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                formatCurrency(inc.amount, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Emerald600,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        StatusPill(inc.receiptNumber, Emerald100, Emerald700)
                        AttachmentChipButton(inc.attachmentId, onViewAttachment)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExpensesApprovalsTab(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    onAddExpense: () -> Unit,
    onEditExpense: (ExpenseRecord) -> Unit,
    onViewAttachment: (String) -> Unit
) {
    val currency = state.config.currencySymbol
    val user = state.currentUser
    val canAdd = user.hasPermission(ClubPermission.ADD_EXPENSE)
    val canApprove = user.hasPermission(ClubPermission.APPROVE_EXPENSE)
    val canEdit = user.hasPermission(ClubPermission.EDIT_RECORDS)
    val canDelete = user.hasPermission(ClubPermission.DELETE_RECORDS)

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<ExpenseStatus?>(null) }
    var catFilter by remember { mutableStateOf<ExpenseCategory?>(null) }
    var rejectingExpense by remember { mutableStateOf<ExpenseRecord?>(null) }
    var rejectionReason by remember { mutableStateOf("") }

    val filtered = remember(state.expenses, query, statusFilter, catFilter) {
        val q = query.trim().lowercase()
        state.expenses.filter { exp ->
            val sOk = statusFilter == null || exp.statusEnum() == statusFilter
            val cOk = catFilter == null || exp.categoryEnum() == catFilter
            val qOk = q.isEmpty() || exp.title.lowercase().contains(q) || exp.expenseCode.lowercase().contains(q) || exp.submittedByName.lowercase().contains(q)
            sOk && cOk && qOk
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expenses & Multi-Officer Approvals", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Rule: ${state.config.standardRequiredApprovals} approvals standard, ${state.config.highValueRequiredApprovals} for >= ${formatCurrency(state.config.highValueThreshold, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canAdd) {
                            Button(onClick = onAddExpense, modifier = Modifier.testTag("add_expense_button")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Expense")
                            }
                        }
                    }
                }
            }
        }
        item { SearchFieldBar(query, { query = it }, "Search expense title, ID, or submitter...", "expense_search_input") }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("All Statuses") })
                ExpenseStatus.entries.forEach { st ->
                    FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st.label) })
                }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = catFilter == null, onClick = { catFilter = null }, label = { Text("All Categories") })
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(selected = catFilter == cat, onClick = { catFilter = cat }, label = { Text(cat.label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.ReceiptLong, "No Expenses Match Filters", "Submit an expense or clear active filters.") }
        } else {
            items(filtered, key = { it.id }) { exp ->
                val status = exp.statusEnum()
                val alreadyApproved = exp.approverUids.contains(user.uid)
                val isFinalized = status in listOf(ExpenseStatus.APPROVED, ExpenseStatus.REJECTED)
                val progress = (exp.approverUids.size.toFloat() / exp.requiredApprovals.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exp.title, style = MaterialTheme.typography.titleMedium)
                                Text("${exp.expenseCode} • ${exp.categoryEnum().label} • ${exp.expenseDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                formatCurrency(exp.amount, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = RoseError,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(exp.description, style = MaterialTheme.typography.bodySmall)
                        Text("Submitted by ${exp.submittedByName} • ${exp.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val (bg, fg) = when (status) {
                                ExpenseStatus.APPROVED -> Emerald100 to Emerald700
                                ExpenseStatus.REJECTED -> RoseContainer to RoseError
                                ExpenseStatus.PARTIALLY_APPROVED -> RoyalBlue100 to RoyalBlue900
                                ExpenseStatus.PENDING -> GoldContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            }
                            StatusPill(status.label, bg, fg)
                            Text(
                                "${exp.approverUids.size} / ${exp.requiredApprovals} Officer Approvals",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily)
                            )
                        }

                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50)),
                            color = if (status == ExpenseStatus.REJECTED) RoseError else Emerald600,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        if (exp.approvalHistory.isNotEmpty()) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("Approval Trail", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    exp.approvalHistory.forEach { step ->
                                        Text("• $step", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        AttachmentChipButton(exp.attachmentId, onViewAttachment)

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!isFinalized && canApprove && !alreadyApproved) {
                                Button(
                                    onClick = { viewModel.approveExpense(exp) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                    modifier = Modifier.testTag("approve_expense_${exp.id}")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Approve")
                                }
                            } else if (!isFinalized && alreadyApproved) {
                                StatusPill("Your approval recorded", Emerald100, Emerald700)
                            }
                            if (!isFinalized && canApprove) {
                                OutlinedButton(
                                    onClick = {
                                        rejectionReason = ""
                                        rejectingExpense = exp
                                    },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = RoseError)
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Reject")
                                }
                            }
                            if (status == ExpenseStatus.PENDING && canEdit) {
                                TextButton(onClick = { onEditExpense(exp) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                            if (status == ExpenseStatus.PENDING && canDelete) {
                                TextButton(
                                    onClick = { viewModel.deletePendingExpense(exp) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = RoseError)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Delete")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    rejectingExpense?.let { exp ->
        AlertDialog(
            onDismissRequest = { rejectingExpense = null },
            title = { Text("Reject ${exp.expenseCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Please enter an audit reason for rejecting '${exp.title}':", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = rejectionReason,
                        onValueChange = { rejectionReason = it },
                        label = { Text("Rejection Reason *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.rejectExpense(exp, rejectionReason)
                        rejectingExpense = null
                    },
                    enabled = rejectionReason.trim().length >= 3,
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError)
                ) { Text("Confirm Reject") }
            },
            dismissButton = { TextButton(onClick = { rejectingExpense = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountsAndTransfersTab(
    state: ClubDashboardState,
    onCreateAccount: () -> Unit,
    onTransfer: () -> Unit
) {
    val currency = state.config.currencySymbol
    val canManageFin = state.currentUser.hasPermission(ClubPermission.ADD_INCOME) || state.currentUser.hasPermission(ClubPermission.MANAGE_SETTINGS)
    val openingTotal = state.accounts.sumOf { it.openingBalance }
    val expectedClosing = openingTotal + state.totalIncome - state.totalExpenses
    val actualTotal = state.totalClubBalance
    val variance = actualTotal - expectedClosing

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cash & Bank Management", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Combined Balance: ${formatCurrency(actualTotal, currency)} across ${state.accounts.size} accounts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (canManageFin) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onTransfer, modifier = Modifier.testTag("account_transfer_button")) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Account Transfer")
                            }
                            OutlinedButton(onClick = onCreateAccount, modifier = Modifier.testTag("create_account_button")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Account")
                            }
                        }
                    }
                }
            }
        }

        items(state.accounts, key = { it.id }) { acc ->
            Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = RoyalBlue900, modifier = Modifier.size(28.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(acc.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                listOfNotNull(acc.typeEnum().label, acc.bankName, acc.accountNumberMasked).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("Opening: ${formatCurrency(acc.openingBalance, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Text(
                        formatCurrency(acc.currentBalance, currency),
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                        color = Emerald600,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ledger Reconciliation Summary", style = MaterialTheme.typography.titleMedium)
                    ReconcileRow("Total Opening Balances", formatCurrency(openingTotal, currency))
                    ReconcileRow("(+) Total Recorded Income", formatCurrency(state.totalIncome, currency))
                    ReconcileRow("(-) Total Approved Expenses & Aid", formatCurrency(state.totalExpenses, currency))
                    HorizontalDivider()
                    ReconcileRow("Expected Closing Balance", formatCurrency(expectedClosing, currency))
                    ReconcileRow("Actual Account Balances", formatCurrency(actualTotal, currency))
                    ReconcileRow(
                        "Reconciliation Variance",
                        formatCurrency(variance, currency),
                        highlightColor = if (kotlin.math.abs(variance) < 0.01) Emerald600 else GoldAccent
                    )
                }
            }
        }

        item {
            Text("Internal Account Transfers (${state.transfers.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.transfers.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.SwapHoriz, "No Internal Transfers", "Transfers between Club Cash and Bank Account appear here without affecting income or expense totals.") }
        } else {
            items(state.transfers, key = { it.id }) { tr ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${tr.fromAccountName} -> ${tr.toAccountName}", style = MaterialTheme.typography.titleSmall)
                            Text("${tr.transferDate} • Ref: ${tr.referenceNo ?: "—"} • ${tr.createdByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            formatCurrency(tr.amount, currency),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = RoyalBlue900,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReconcileRow(label: String, value: String, highlightColor: androidx.compose.ui.graphics.Color? = null) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.SemiBold,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}
