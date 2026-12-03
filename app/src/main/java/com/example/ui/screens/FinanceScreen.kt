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
import androidx.compose.material3.IconButton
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
import com.example.model.ClubAccount
import com.example.model.ClubMember
import com.example.model.ClubPermission
import com.example.model.ContributionRecord
import com.example.model.DonationCategory
import com.example.model.DonationRecord
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.ExpenseStatus
import com.example.model.IncomeEntry
import com.example.model.MemberStatus
import com.example.model.MonthlyDuesCalculator
import com.example.model.MonthlyDuesStanding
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
    VIEW_CONTRIBUTIONS,
    ADD_CONTRIBUTION,
    ADD_DONATION,
    ADD_INCOME,
    ADD_EXPENSE,
    REVIEW_APPROVALS
}

private enum class ContributionSubTab {
    ALL_MEMBERS,
    DUE_ONLY,
    ADVANCE_ONLY,
    RECEIPTS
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
    val tabs = listOf("মাসিক চাঁদা", "ডোনেশন", "অন্যান্য আয়", "ব্যয় ও অনুমোদন", "ক্যাশ ও ব্যাংক")
    var selectedTab by remember { mutableIntStateOf(0) }

    var showAddContribution by remember { mutableStateOf(false) }
    var editingContribution by remember { mutableStateOf<ContributionRecord?>(null) }
    var deletingContribution by remember { mutableStateOf<ContributionRecord?>(null) }
    var preselectedMemberForContribution by remember { mutableStateOf<ClubMember?>(null) }
    var showAddDonation by remember { mutableStateOf(false) }
    var editingDonation by remember { mutableStateOf<DonationRecord?>(null) }
    var deletingDonation by remember { mutableStateOf<DonationRecord?>(null) }
    var showAddIncome by remember { mutableStateOf(false) }
    var editingIncome by remember { mutableStateOf<IncomeEntry?>(null) }
    var deletingIncome by remember { mutableStateOf<IncomeEntry?>(null) }
    var editingExpense by remember { mutableStateOf<ExpenseRecord?>(null) }
    var showAddEditExpense by remember { mutableStateOf(false) }
    var showCreateAccount by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<ClubAccount?>(null) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var viewingAttachmentId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialRequest) {
        when (initialRequest) {
            FinanceActionRequest.VIEW_CONTRIBUTIONS -> {
                selectedTab = 0
                onConsumeRequest()
            }
            FinanceActionRequest.ADD_CONTRIBUTION -> {
                selectedTab = 0
                editingContribution = null
                preselectedMemberForContribution = null
                showAddContribution = true
                onConsumeRequest()
            }
            FinanceActionRequest.ADD_DONATION -> {
                selectedTab = 1
                editingDonation = null
                showAddDonation = true
                onConsumeRequest()
            }
            FinanceActionRequest.ADD_INCOME -> {
                selectedTab = 2
                editingIncome = null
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
                    editingContribution = null
                    preselectedMemberForContribution = member
                    showAddContribution = true
                },
                onEditContribution = { con ->
                    editingContribution = con
                    preselectedMemberForContribution = null
                    showAddContribution = true
                },
                onDeleteContribution = { con ->
                    deletingContribution = con
                },
                onViewAttachment = { viewingAttachmentId = it }
            )
            1 -> DonationsTab(
                state = state,
                onAddDonation = {
                    editingDonation = null
                    showAddDonation = true
                },
                onEditDonation = { don ->
                    editingDonation = don
                    showAddDonation = true
                },
                onDeleteDonation = { don ->
                    deletingDonation = don
                },
                onViewAttachment = { viewingAttachmentId = it }
            )
            2 -> IncomeTab(
                state = state,
                onAddIncome = {
                    editingIncome = null
                    showAddIncome = true
                },
                onEditIncome = { inc ->
                    editingIncome = inc
                    showAddIncome = true
                },
                onDeleteIncome = { inc ->
                    deletingIncome = inc
                },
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
                onCreateAccount = {
                    editingAccount = null
                    showCreateAccount = true
                },
                onEditAccount = { acc ->
                    editingAccount = acc
                    showCreateAccount = true
                },
                onTransfer = { showTransferDialog = true }
            )
        }
    }

    if (showAddContribution) {
        AddContributionDialog(
            state = state,
            viewModel = viewModel,
            existing = editingContribution,
            preselectedMember = preselectedMemberForContribution,
            onDismiss = {
                showAddContribution = false
                editingContribution = null
            }
        )
    }
    if (showAddDonation) {
        AddDonationDialog(
            state = state,
            viewModel = viewModel,
            existing = editingDonation,
            onDismiss = {
                showAddDonation = false
                editingDonation = null
            }
        )
    }
    if (showAddIncome) {
        AddIncomeDialog(
            state = state,
            viewModel = viewModel,
            existing = editingIncome,
            onDismiss = {
                showAddIncome = false
                editingIncome = null
            }
        )
    }
    if (showAddEditExpense) {
        AddEditExpenseDialog(
            state = state,
            viewModel = viewModel,
            existing = editingExpense,
            onDismiss = {
                showAddEditExpense = false
                editingExpense = null
            }
        )
    }
    if (showCreateAccount) {
        CreateAccountDialog(
            viewModel = viewModel,
            existing = editingAccount,
            onDismiss = {
                showCreateAccount = false
                editingAccount = null
            }
        )
    }
    if (showTransferDialog) {
        AccountTransferDialog(state = state, viewModel = viewModel, onDismiss = { showTransferDialog = false })
    }

    deletingContribution?.let { con ->
        AlertDialog(
            onDismissRequest = { deletingContribution = null },
            title = { Text("চাঁদার রশিদ মুছে ফেলবেন?") },
            text = {
                Text(
                    "${con.memberName}-এর ${MonthlyDuesCalculator.formatMonthLabel(con.periodKey)} মাসের ${formatCurrency(con.amount, state.config.currencySymbol)} চাঁদার রশিদ (#${con.receiptNumber}) মুছে ফেলা হবে এবং সংশ্লিষ্ট হিসাব থেকে এই টাকা বাদ দেওয়া হবে।",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteContribution(con)
                        deletingContribution = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError),
                    modifier = Modifier.testTag("confirm_delete_contribution_button")
                ) { Text("হ্যাঁ, মুছে ফেলুন") }
            },
            dismissButton = {
                TextButton(onClick = { deletingContribution = null }) { Text("বাতিল") }
            }
        )
    }

    deletingDonation?.let { don ->
        AlertDialog(
            onDismissRequest = { deletingDonation = null },
            title = { Text("অনুদান রশিদ মুছে ফেলবেন?") },
            text = {
                Text(
                    "${don.donorName}-এর ${formatCurrency(don.amount, state.config.currencySymbol)} অনুদান রশিদ (#${don.receiptNumber}) মুছে ফেলা হবে এবং হিসাব ব্যালেন্স সমন্বয় করা হবে।",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteDonation(don)
                        deletingDonation = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError)
                ) { Text("হ্যাঁ, মুছে ফেলুন") }
            },
            dismissButton = {
                TextButton(onClick = { deletingDonation = null }) { Text("বাতিল") }
            }
        )
    }

    deletingIncome?.let { inc ->
        AlertDialog(
            onDismissRequest = { deletingIncome = null },
            title = { Text("অন্যান্য আয় মুছে ফেলবেন?") },
            text = {
                Text(
                    "'${inc.title}' (${formatCurrency(inc.amount, state.config.currencySymbol)}) এন্ট্রিটি মুছে ফেলা হবে এবং হিসাব ব্যালেন্স সমন্বয় করা হবে।",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteIncome(inc)
                        deletingIncome = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoseError)
                ) { Text("হ্যাঁ, মুছে ফেলুন") }
            },
            dismissButton = {
                TextButton(onClick = { deletingIncome = null }) { Text("বাতিল") }
            }
        )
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
    onEditContribution: (ContributionRecord) -> Unit,
    onDeleteContribution: (ContributionRecord) -> Unit,
    onViewAttachment: (String) -> Unit
) {
    val currency = state.config.currencySymbol
    val canAdd = state.currentUser.hasPermission(ClubPermission.ADD_INCOME)
    val canViewFin = state.currentUser.hasPermission(ClubPermission.VIEW_FINANCIALS)
    val canEdit = state.currentUser.roleEnum().isAdmin || state.currentUser.hasPermission(ClubPermission.EDIT_RECORDS)
    val canDelete = state.currentUser.roleEnum().isAdmin || state.currentUser.hasPermission(ClubPermission.DELETE_RECORDS)
    var periodFilter by remember { mutableStateOf("") }
    var memberFilterId by remember { mutableStateOf<String?>(null) }
    var subTab by remember(canViewFin) {
        mutableStateOf(if (canViewFin) ContributionSubTab.ALL_MEMBERS else ContributionSubTab.RECEIPTS)
    }

    val activeMemberStatuses = remember(state.memberDuesStatuses) {
        state.memberDuesStatuses.filter { it.member.statusEnum() == MemberStatus.ACTIVE }
    }
    val dueStatuses = remember(activeMemberStatuses) {
        activeMemberStatuses.filter { it.standing == MonthlyDuesStanding.DUE }
            .sortedByDescending { it.dueMonthKeys.size }
    }
    val advanceStatuses = remember(activeMemberStatuses) {
        activeMemberStatuses.filter { it.advanceMonthKeys.isNotEmpty() }
            .sortedByDescending { it.advanceMonthKeys.size }
    }

    val receiptCountByMember = remember(state.contributions) {
        state.contributions.groupingBy { it.memberId }.eachCount()
    }

    val filteredRecords = remember(state.contributions, periodFilter, memberFilterId) {
        val p = periodFilter.trim()
        state.contributions.filter { con ->
            val matchPeriod = p.isBlank() || con.periodKey.startsWith(p) || con.memberName.contains(p, ignoreCase = true) || con.receiptNumber.contains(p, ignoreCase = true)
            val matchMember = memberFilterId == null || con.memberId == memberFilterId
            matchPeriod && matchMember
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("সদস্যদের মাসিক ও বার্ষিক চাঁদা", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "মোট আদায়: ${formatCurrency(state.totalContributions, currency)} • মাসিক হার: ${formatCurrency(state.config.monthlyFeeDefault, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canAdd) {
                            Button(onClick = { onAddContribution(null) }, modifier = Modifier.testTag("add_contribution_button")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("চাঁদা আদায়")
                            }
                        }
                    }

                    if (canViewFin) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                "বাকি আছে: ${MonthlyDuesCalculator.toBanglaDigits(dueStatuses.size.toString())} জন (${formatCurrency(state.totalDueAmount, currency)})",
                                RoseContainer,
                                RoseError
                            )
                            StatusPill(
                                "অগ্রিম দিছে: ${MonthlyDuesCalculator.toBanglaDigits(advanceStatuses.size.toString())} জন (${formatCurrency(state.totalAdvanceAmount, currency)})",
                                Emerald100,
                                Emerald700
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = subTab == ContributionSubTab.ALL_MEMBERS,
                                onClick = { subTab = ContributionSubTab.ALL_MEMBERS },
                                label = { Text("সদস্য হিসাব (${activeMemberStatuses.size})") }
                            )
                            FilterChip(
                                selected = subTab == ContributionSubTab.DUE_ONLY,
                                onClick = { subTab = ContributionSubTab.DUE_ONLY },
                                label = { Text("বাকি আছে (${dueStatuses.size})") }
                            )
                            FilterChip(
                                selected = subTab == ContributionSubTab.ADVANCE_ONLY,
                                onClick = { subTab = ContributionSubTab.ADVANCE_ONLY },
                                label = { Text("অগ্রিম দিছে (${advanceStatuses.size})") }
                            )
                            FilterChip(
                                selected = subTab == ContributionSubTab.RECEIPTS,
                                onClick = { subTab = ContributionSubTab.RECEIPTS },
                                label = { Text("জমা রশিদ (${filteredRecords.size})") }
                            )
                        }
                    }

                    if (subTab == ContributionSubTab.RECEIPTS) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            memberFilterId?.let { mid ->
                                val memberName = state.members.firstOrNull { it.id == mid }?.fullName ?: "নির্বাচিত সদস্য"
                                FilterChip(
                                    selected = true,
                                    onClick = { memberFilterId = null },
                                    label = { Text("সদস্য: $memberName (সকল রশিদ দেখুন ✕)") }
                                )
                            }
                            OutlinedTextField(
                                value = periodFilter,
                                onValueChange = { periodFilter = it },
                                label = { Text("মাস, সদস্য বা রশিদ খুঁজুন (যেমন YYYY-MM)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        if (canViewFin && subTab != ContributionSubTab.RECEIPTS) {
            val targetList = when (subTab) {
                ContributionSubTab.ALL_MEMBERS -> activeMemberStatuses
                ContributionSubTab.DUE_ONLY -> dueStatuses
                ContributionSubTab.ADVANCE_ONLY -> advanceStatuses
                ContributionSubTab.RECEIPTS -> emptyList()
            }
            if (targetList.isEmpty()) {
                item {
                    val emptyTitle = when (subTab) {
                        ContributionSubTab.DUE_ONLY -> "কারও মাসিক চাঁদা বাকি নেই"
                        ContributionSubTab.ADVANCE_ONLY -> "এখনো কেউ অগ্রিম চাঁদা দেয়নি"
                        else -> "কোনো সক্রিয় সদস্য পাওয়া যায়নি"
                    }
                    EmptyStateCard(Icons.Rounded.CheckCircle, emptyTitle, "সকল সক্রিয় সদস্যের মাসিক চাঁদার অবস্থা এখানে দেখানো হয়।")
                }
            } else {
                items(targetList, key = { it.member.id }) { st ->
                    val memberReceipts = receiptCountByMember[st.member.id] ?: 0
                    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.member.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${st.member.memberCode} • ${st.member.typeEnum().label} • যোগদান ${st.member.joiningDate}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canAdd) {
                                    OutlinedButton(onClick = { onAddContribution(st.member) }) {
                                        Text("চাঁদা নিন")
                                    }
                                }
                            }

                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                when {
                                    st.dueMonthKeys.isNotEmpty() -> {
                                        StatusPill(
                                            "${MonthlyDuesCalculator.toBanglaDigits(st.dueMonthKeys.size.toString())} মাস বাকি • ${formatCurrency(st.dueAmount, currency)}",
                                            RoseContainer,
                                            RoseError
                                        )
                                    }
                                    st.advanceMonthKeys.isEmpty() -> {
                                        StatusPill("চলতি মাস পর্যন্ত হালনাগাদ", RoyalBlue100, RoyalBlue900)
                                    }
                                }
                                if (st.advanceMonthKeys.isNotEmpty()) {
                                    StatusPill(
                                        "${MonthlyDuesCalculator.toBanglaDigits(st.advanceMonthKeys.size.toString())} মাস অগ্রিম • ${formatCurrency(st.advanceAmount, currency)}",
                                        Emerald100,
                                        Emerald700
                                    )
                                }
                            }

                            if (st.dueMonthKeys.isNotEmpty()) {
                                val dueMonthsStr = st.dueMonthKeys.joinToString(", ") { MonthlyDuesCalculator.formatMonthLabel(it) }
                                Text(
                                    "বকেয়া মাস: $dueMonthsStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoseError
                                )
                            }
                            if (st.advanceMonthKeys.isNotEmpty()) {
                                val advMonthsStr = st.advanceMonthKeys.joinToString(", ") { MonthlyDuesCalculator.formatMonthLabel(it) }
                                Text(
                                    "অগ্রিম পরিশোধিত মাস: $advMonthsStr",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald700
                                )
                            }
                            if (memberReceipts > 0 && (canEdit || canDelete)) {
                                TextButton(
                                    onClick = {
                                        memberFilterId = st.member.id
                                        subTab = ContributionSubTab.RECEIPTS
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("রশিদ দেখুন / এডিট / ডিলিট (${MonthlyDuesCalculator.toBanglaDigits(memberReceipts.toString())})")
                                }
                            }
                        }
                    }
                }
            }
        } else if (filteredRecords.isEmpty()) {
            item {
                EmptyStateCard(Icons.Rounded.Savings, "কোনো চাঁদার রশিদ পাওয়া যায়নি", "উপরের 'চাঁদা আদায়' বোতাম থেকে মাসিক বা বার্ষিক চাঁদা সংরক্ষণ করুন।")
            }
        } else {
            items(filteredRecords, key = { it.id }) { item ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.memberName} (${item.memberCode})", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${MonthlyDuesCalculator.formatMonthLabel(item.periodKey)} • ${item.typeEnum().label} • তারিখ: ${item.paymentDate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                formatCurrency(item.amount, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Emerald600,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isAdvance = item.periodKey > state.currentMonthKey && item.periodKey.length == 7
                            StatusPill(
                                if (isAdvance) "অগ্রিম পরিশোধিত" else "পরিশোধিত",
                                Emerald100,
                                Emerald700
                            )
                            StatusPill(item.receiptNumber, RoyalBlue100, RoyalBlue900)
                            Text(item.paymentMethod, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                        }
                        AttachmentChipButton(item.attachmentId, onViewAttachment)
                        if (canEdit || canDelete) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (canEdit) {
                                    TextButton(
                                        onClick = { onEditContribution(item) },
                                        modifier = Modifier.testTag("edit_contribution_${item.id}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("সম্পাদনা")
                                    }
                                }
                                if (canDelete) {
                                    TextButton(
                                        onClick = { onDeleteContribution(item) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = RoseError),
                                        modifier = Modifier.testTag("delete_contribution_${item.id}")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("মুছে ফেলুন")
                                    }
                                }
                            }
                        }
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
    onEditDonation: (DonationRecord) -> Unit,
    onDeleteDonation: (DonationRecord) -> Unit,
    onViewAttachment: (String) -> Unit
) {
    val context = LocalContext.current
    val currency = state.config.currencySymbol
    val canAdd = state.currentUser.hasPermission(ClubPermission.ADD_INCOME)
    val canEdit = state.currentUser.roleEnum().isAdmin || state.currentUser.hasPermission(ClubPermission.EDIT_RECORDS)
    val canDelete = state.currentUser.roleEnum().isAdmin || state.currentUser.hasPermission(ClubPermission.DELETE_RECORDS)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text("অনুদান হিসাব (ডোনেশন)", style = MaterialTheme.typography.titleLarge)
                        Text("মোট প্রাপ্ত: ${formatCurrency(state.totalDonations, currency)} (${state.donations.size}টি অনুদান)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canAdd) {
                        Button(onClick = onAddDonation, modifier = Modifier.testTag("add_donation_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("অনুদান যোগ")
                        }
                    }
                }
            }
        }
        item {
            SearchFieldBar(query, { query = it }, "দাতার নাম, উদ্দেশ্য বা রশিদ নম্বর খুঁজুন...", "donation_search_input")
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("সকল") })
                DonationCategory.entries.forEach { cat ->
                    FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.label) })
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Favorite, "কোনো অনুদান পাওয়া যায়নি", "ক্লাব ও মানবিক তহবিলের জন্য সদস্য বা শুভাকাঙ্ক্ষীদের অনুদান যোগ করুন।") }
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
                                    title = "অফিসিয়াল অনুদান রশিদ",
                                    subtitle = "রশিদ নং #${don.receiptNumber}",
                                    columns = listOf("তথ্য", "বিবরণ"),
                                    rows = listOf(
                                        listOf("দাতার নাম", don.donorName),
                                        listOf("অনুদানের তারিখ", don.donationDate),
                                        listOf("ক্যাটাগরি", don.categoryEnum().label),
                                        listOf("উদ্দেশ্য", don.purpose),
                                        listOf("পরিশোধের মাধ্যম", don.paymentMethod),
                                        listOf("পরিমাণ", formatCurrency(don.amount, currency)),
                                        listOf("সংগ্রহকারী", don.createdByName)
                                    ),
                                    summaryLines = listOf("গৃহীত অনুদানের পরিমাণ" to formatCurrency(don.amount, currency))
                                )
                                ExportManager.buildA4PdfFile(context, "Receipt_${don.receiptNumber}", receiptTable)
                                    .onSuccess { ExportManager.printPdfFile(context, it, "অনুদান রশিদ ${don.receiptNumber}") }
                            }) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("রশিদ")
                            }
                        }
                        AttachmentChipButton(don.attachmentId, onViewAttachment)
                        if (canEdit || canDelete) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (canEdit) {
                                    TextButton(
                                        onClick = { onEditDonation(don) },
                                        modifier = Modifier.testTag("edit_donation_${don.id}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("সম্পাদনা")
                                    }
                                }
                                if (canDelete) {
                                    TextButton(
                                        onClick = { onDeleteDonation(don) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = RoseError),
                                        modifier = Modifier.testTag("delete_donation_${don.id}")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("মুছে ফেলুন")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncomeTab(
    state: ClubDashboardState,
    onAddIncome: () -> Unit,
    onEditIncome: (IncomeEntry) -> Unit,
    onDeleteIncome: (IncomeEntry) -> Unit,
    onViewAttachment: (String) -> Unit
) {
    val currency = state.config.currencySymbol
    val canAdd = state.currentUser.hasPermission(ClubPermission.ADD_INCOME)
    val canEdit = state.currentUser.roleEnum().isAdmin || state.currentUser.hasPermission(ClubPermission.EDIT_RECORDS)
    val canDelete = state.currentUser.roleEnum().isAdmin || state.currentUser.hasPermission(ClubPermission.DELETE_RECORDS)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ক্লাবের অন্যান্য আয়", style = MaterialTheme.typography.titleLarge)
                        Text("মোট অন্যান্য আয়: ${formatCurrency(state.totalOtherIncome, currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canAdd) {
                        Button(onClick = onAddIncome, modifier = Modifier.testTag("add_income_button")) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("আয় যোগ")
                        }
                    }
                }
            }
        }
        if (state.incomes.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.Payments, "অন্যান্য আয়ের কোনো এন্ট্রি নেই", "অনুষ্ঠানের আয়, স্পন্সরশিপ বা ব্যাংকের মুনাফা এখানে যোগ করুন।") }
        } else {
            items(state.incomes, key = { it.id }) { inc ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(inc.title, style = MaterialTheme.typography.titleSmall)
                                Text("${inc.category} • উৎস: ${inc.sourceName} • ${inc.incomeDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        if (canEdit || canDelete) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (canEdit) {
                                    TextButton(
                                        onClick = { onEditIncome(inc) },
                                        modifier = Modifier.testTag("edit_income_${inc.id}")
                                    ) {
                                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("সম্পাদনা")
                                    }
                                }
                                if (canDelete) {
                                    TextButton(
                                        onClick = { onDeleteIncome(inc) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = RoseError),
                                        modifier = Modifier.testTag("delete_income_${inc.id}")
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("মুছে ফেলুন")
                                    }
                                }
                            }
                        }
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
    val canEdit = user.roleEnum().isAdmin || user.hasPermission(ClubPermission.EDIT_RECORDS)
    val canDelete = user.roleEnum().isAdmin || user.hasPermission(ClubPermission.DELETE_RECORDS)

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
                            Text("খরচ ও বহুমুখী কর্মকর্তা অনুমোদন", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "নিয়ম: সাধারণ খরচে ${state.config.standardRequiredApprovals} জন, এবং ${formatCurrency(state.config.highValueThreshold, currency)}+ খরচে ${state.config.highValueRequiredApprovals} জন কর্মকর্তার অনুমোদন প্রয়োজন",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canAdd) {
                            Button(onClick = onAddExpense, modifier = Modifier.testTag("add_expense_button")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("খরচ যোগ")
                            }
                        }
                    }
                }
            }
        }
        item { SearchFieldBar(query, { query = it }, "খরচের শিরোনাম, কোড বা জমাদাতার নাম খুঁজুন...", "expense_search_input") }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = statusFilter == null, onClick = { statusFilter = null }, label = { Text("সব অবস্থা") })
                ExpenseStatus.entries.forEach { st ->
                    FilterChip(selected = statusFilter == st, onClick = { statusFilter = st }, label = { Text(st.label) })
                }
            }
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = catFilter == null, onClick = { catFilter = null }, label = { Text("সব ক্যাটাগরি") })
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(selected = catFilter == cat, onClick = { catFilter = cat }, label = { Text(cat.label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.ReceiptLong, "কোনো খরচ পাওয়া যায়নি", "নতুন খরচ জমা দিন অথবা ফিল্টার পরিষ্কার করুন।") }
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
                        Text("জমা দিয়েছেন: ${exp.submittedByName} • ${exp.paymentMethod}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val (bg, fg) = when (status) {
                                ExpenseStatus.APPROVED -> Emerald100 to Emerald700
                                ExpenseStatus.REJECTED -> RoseContainer to RoseError
                                ExpenseStatus.PARTIALLY_APPROVED -> RoyalBlue100 to RoyalBlue900
                                ExpenseStatus.PENDING -> GoldContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            }
                            StatusPill(status.label, bg, fg)
                            Text(
                                "${exp.approverUids.size} / ${exp.requiredApprovals} জন অনুমোদন",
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
                                    Text("অনুমোদনের বিবরণ", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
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
                                    Text("অনুমোদন দিন")
                                }
                            } else if (!isFinalized && alreadyApproved) {
                                StatusPill("আপনার অনুমোদন সম্পন্ন", Emerald100, Emerald700)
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
                                    Text("বাতিল করুন")
                                }
                            }
                            if (status == ExpenseStatus.PENDING && canEdit) {
                                TextButton(onClick = { onEditExpense(exp) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("সম্পাদনা")
                                }
                            }
                            if (status == ExpenseStatus.PENDING && canDelete) {
                                TextButton(
                                    onClick = { viewModel.deletePendingExpense(exp) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = RoseError)
                                ) {
                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("মুছে ফেলুন")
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
            title = { Text("${exp.expenseCode} বাতিল করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("'${exp.title}' খরচটি বাতিল করার কারণ লিখুন:", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = rejectionReason,
                        onValueChange = { rejectionReason = it },
                        label = { Text("বাতিলের কারণ *") },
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
                ) { Text("বাতিল নিশ্চিত করুন") }
            },
            dismissButton = { TextButton(onClick = { rejectingExpense = null }) { Text("বন্ধ করুন") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountsAndTransfersTab(
    state: ClubDashboardState,
    onCreateAccount: () -> Unit,
    onEditAccount: (ClubAccount) -> Unit,
    onTransfer: () -> Unit
) {
    val currency = state.config.currencySymbol
    val canManageFin = state.currentUser.hasPermission(ClubPermission.ADD_INCOME) || state.currentUser.hasPermission(ClubPermission.MANAGE_SETTINGS)
    val canEditAcc = state.currentUser.roleEnum().isAdmin ||
        state.currentUser.hasPermission(ClubPermission.EDIT_RECORDS) ||
        state.currentUser.hasPermission(ClubPermission.MANAGE_SETTINGS)
    val openingTotal = state.accounts.sumOf { it.openingBalance }
    val expectedClosing = openingTotal + state.totalIncome - state.totalExpenses
    val actualTotal = state.totalClubBalance
    val variance = actualTotal - expectedClosing

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ক্যাশ ও ব্যাংক হিসাব পরিচালনা", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${state.accounts.size}টি হিসাবে মোট ব্যালেন্স: ${formatCurrency(actualTotal, currency)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (canManageFin) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = onTransfer, modifier = Modifier.testTag("account_transfer_button")) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("হিসাব ট্রান্সফার")
                            }
                            OutlinedButton(onClick = onCreateAccount, modifier = Modifier.testTag("create_account_button")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("নতুন হিসাব")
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
                                listOfNotNull(acc.typeEnum().label, acc.bankName?.takeIf { it.isNotBlank() }, acc.accountNumberMasked?.takeIf { it.isNotBlank() }).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("প্রারম্ভিক ব্যালেন্স: ${formatCurrency(acc.openingBalance, currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            formatCurrency(acc.currentBalance, currency),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                            color = Emerald600,
                            fontWeight = FontWeight.Bold
                        )
                        if (canEditAcc) {
                            IconButton(
                                onClick = { onEditAccount(acc) },
                                modifier = Modifier.testTag("edit_account_${acc.id}")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "হিসাব সম্পাদনা")
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("হিসাব মিলানো (রিকনসিলিয়েশন)", style = MaterialTheme.typography.titleMedium)
                    ReconcileRow("মোট প্রারম্ভিক ব্যালেন্স", formatCurrency(openingTotal, currency))
                    ReconcileRow("(+) মোট সংরক্ষিত আয়", formatCurrency(state.totalIncome, currency))
                    ReconcileRow("(-) মোট অনুমোদিত ব্যয় ও সহায়তা", formatCurrency(state.totalExpenses, currency))
                    HorizontalDivider()
                    ReconcileRow("প্রত্যাশিত সমাপনী ব্যালেন্স", formatCurrency(expectedClosing, currency))
                    ReconcileRow("প্রকৃত হিসাব ব্যালেন্স", formatCurrency(actualTotal, currency))
                    ReconcileRow(
                        "হিসাবের পার্থক্য",
                        formatCurrency(variance, currency),
                        highlightColor = if (kotlin.math.abs(variance) < 0.01) Emerald600 else GoldAccent
                    )
                }
            }
        }

        item {
            Text("অভ্যন্তরীণ ফান্ড ট্রান্সফার (${state.transfers.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (state.transfers.isEmpty()) {
            item { EmptyStateCard(Icons.Rounded.SwapHoriz, "কোনো অভ্যন্তরীণ ট্রান্সফার নেই", "ক্লাব ক্যাশ ও ব্যাংক হিসাবের মধ্যে ফান্ড ট্রান্সফার করলে আয় বা ব্যয়ের হিসেবে প্রভাব না ফেলে এখানে দেখা যাবে।") }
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
                            Text("${tr.transferDate} • রেফারেন্স: ${tr.referenceNo ?: "—"} • ${tr.createdByName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
