package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AccountType
import com.example.model.ClubAccount
import com.example.model.ClubMember
import com.example.model.ContributionType
import com.example.model.DonationCategory
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.PaymentMethodOption
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddContributionDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    preselectedMember: ClubMember? = null,
    defaultPeriodKey: String = state.currentMonthKey,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedMember by remember { mutableStateOf(preselectedMember ?: state.members.firstOrNull()) }
    var type by remember { mutableStateOf(ContributionType.MONTHLY) }
    var periodKey by remember { mutableStateOf(defaultPeriodKey) }
    var amountStr by remember {
        mutableStateOf(
            if (state.config.monthlyFeeDefault > 0) state.config.monthlyFeeDefault.toInt().toString() else "500"
        )
    }
    var paymentDate by remember { mutableStateOf(today) }
    var paymentMethod by remember { mutableStateOf(PaymentMethodOption.CASH) }
    var selectedAccount by remember { mutableStateOf(state.accounts.firstOrNull()) }
    var receiptNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var attachmentId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Membership Contribution") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Select Member *", style = MaterialTheme.typography.labelMedium)
                if (state.members.isEmpty()) {
                    Text("Please add at least one member first.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.members.take(45).forEach { m ->
                            FilterChip(
                                selected = selectedMember?.id == m.id,
                                onClick = { selectedMember = m },
                                label = { Text("${m.memberCode} ${m.fullName}") }
                            )
                        }
                    }
                }
                Text("Contribution Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContributionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (t == ContributionType.ANNUAL) {
                                    periodKey = state.currentYearKey
                                    amountStr = state.config.annualFeeDefault.toInt().toString()
                                } else {
                                    periodKey = state.currentMonthKey
                                    amountStr = state.config.monthlyFeeDefault.toInt().toString()
                                }
                            },
                            label = { Text(t.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = periodKey,
                    onValueChange = { periodKey = it },
                    label = { Text("Period (YYYY-MM or YYYY) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = paymentDate,
                    onValueChange = { paymentDate = it },
                    label = { Text("Payment Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("Receipt Number (auto if blank)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                AttachmentPickerRow("CONTRIBUTION", viewModel, attachmentId) { attachmentId = it }
            }
        },
        confirmButton = {
            val amount = amountStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val m = selectedMember ?: return@Button
                    val acc = selectedAccount ?: return@Button
                    viewModel.addContribution(
                        member = m,
                        contributionType = type.name,
                        periodKey = periodKey,
                        amount = amount,
                        paymentDate = paymentDate,
                        paymentMethod = paymentMethod.label,
                        accountId = acc.id,
                        receiptNumber = receiptNumber,
                        attachmentId = attachmentId,
                        notes = notes
                    )
                    onDismiss()
                },
                enabled = selectedMember != null && selectedAccount != null && amount > 0.0 && periodKey.isNotBlank()
            ) { Text("Save Contribution") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDonationDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var donorName by remember { mutableStateOf("") }
    var linkedMember by remember { mutableStateOf<ClubMember?>(null) }
    var amountStr by remember { mutableStateOf("") }
    var donationDate by remember { mutableStateOf(today) }
    var purpose by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(DonationCategory.GENERAL) }
    var paymentMethod by remember { mutableStateOf(PaymentMethodOption.CASH) }
    var selectedAccount by remember { mutableStateOf(state.accounts.firstOrNull()) }
    var receiptNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var attachmentId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Donation") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = donorName,
                    onValueChange = { donorName = it },
                    label = { Text("Donor Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.members.isNotEmpty()) {
                    Text("Link Member (Optional)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = linkedMember == null,
                            onClick = { linkedMember = null },
                            label = { Text("Non-Member / Guest") }
                        )
                        state.members.take(15).forEach { m ->
                            FilterChip(
                                selected = linkedMember?.id == m.id,
                                onClick = {
                                    linkedMember = m
                                    if (donorName.isBlank()) donorName = m.fullName
                                },
                                label = { Text("${m.memberCode} ${m.fullName}") }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Donation Amount (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it },
                    label = { Text("Donation Purpose *") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Donation Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DonationCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = donationDate,
                    onValueChange = { donationDate = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("Receipt Number (auto if blank)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                AttachmentPickerRow("DONATION", viewModel, attachmentId) { attachmentId = it }
            }
        },
        confirmButton = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val acc = selectedAccount ?: return@Button
                    viewModel.addDonation(
                        donorName = donorName,
                        memberId = linkedMember?.id,
                        amount = amt,
                        donationDate = donationDate,
                        purpose = purpose,
                        category = category.name,
                        paymentMethod = paymentMethod.label,
                        accountId = acc.id,
                        receiptNumber = receiptNumber,
                        attachmentId = attachmentId,
                        notes = notes
                    )
                    onDismiss()
                },
                enabled = donorName.trim().length >= 2 && purpose.trim().length >= 2 && amt > 0.0 && selectedAccount != null
            ) { Text("Save Donation") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddIncomeDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Event Income") }
    var sourceName by remember { mutableStateOf("") }
    var amountStr by remember { mutableStateOf("") }
    var incomeDate by remember { mutableStateOf(today) }
    var paymentMethod by remember { mutableStateOf(PaymentMethodOption.CASH) }
    var selectedAccount by remember { mutableStateOf(state.accounts.firstOrNull()) }
    var receiptNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var attachmentId by remember { mutableStateOf<String?>(null) }

    val categories = listOf("Event Income", "Fundraising", "Bank Profit", "Grant / Sponsorship", "Other Income")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Club Income") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Income Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                OutlinedTextField(
                    value = sourceName,
                    onValueChange = { sourceName = it },
                    label = { Text("Received From / Source *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = incomeDate,
                    onValueChange = { incomeDate = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("Receipt Number (auto if blank)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                AttachmentPickerRow("INCOME", viewModel, attachmentId) { attachmentId = it }
            }
        },
        confirmButton = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val acc = selectedAccount ?: return@Button
                    viewModel.addIncome(
                        title = title,
                        category = category,
                        sourceName = sourceName,
                        amount = amt,
                        incomeDate = incomeDate,
                        paymentMethod = paymentMethod.label,
                        accountId = acc.id,
                        receiptNumber = receiptNumber,
                        attachmentId = attachmentId,
                        notes = notes
                    )
                    onDismiss()
                },
                enabled = title.trim().length >= 2 && sourceName.trim().length >= 2 && amt > 0.0 && selectedAccount != null
            ) { Text("Save Income") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    existing: ExpenseRecord? = null,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.categoryEnum() ?: ExpenseCategory.ESSENTIAL_CLUB) }
    var amountStr by remember(existing) { mutableStateOf(existing?.amount?.toString() ?: "") }
    var expenseDate by remember(existing) { mutableStateOf(existing?.expenseDate?.ifBlank { today } ?: today) }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var paymentMethod by remember(existing) { mutableStateOf(PaymentMethodOption.CASH) }
    var selectedAccount by remember(existing) {
        mutableStateOf(state.accounts.firstOrNull { it.id == existing?.accountId } ?: state.accounts.firstOrNull())
    }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var attachmentId by remember(existing) { mutableStateOf(existing?.attachmentId) }

    val amountPreview = amountStr.toDoubleOrNull() ?: 0.0
    val neededApprovals = if (amountPreview >= state.config.highValueThreshold) {
        state.config.highValueRequiredApprovals
    } else {
        state.config.standardRequiredApprovals
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Submit Expense Request" else "Edit Pending Expense") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Expense Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Expense Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpenseCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Amount (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Approval policy: requires $neededApprovals distinct officer approvals before balance deduction.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = expenseDate,
                    onValueChange = { expenseDate = it },
                    label = { Text("Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Detailed Description *") },
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                AttachmentPickerRow("EXPENSE", viewModel, attachmentId) { attachmentId = it }
                if (state.config.requireReceiptForExpense && attachmentId.isNullOrBlank()) {
                    Text(
                        "Club policy requires a bill/receipt attachment before submission.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            val validReceipt = !state.config.requireReceiptForExpense || !attachmentId.isNullOrBlank()
            Button(
                onClick = {
                    val acc = selectedAccount ?: return@Button
                    if (existing == null) {
                        viewModel.submitExpense(
                            title = title,
                            category = category.name,
                            amount = amountPreview,
                            expenseDate = expenseDate,
                            description = description,
                            paymentMethod = paymentMethod.label,
                            accountId = acc.id,
                            attachmentId = attachmentId,
                            notes = notes
                        )
                    } else {
                        viewModel.updatePendingExpense(
                            expense = existing,
                            title = title,
                            category = category.name,
                            amount = amountPreview,
                            expenseDate = expenseDate,
                            description = description,
                            paymentMethod = paymentMethod.label,
                            accountId = acc.id,
                            attachmentId = attachmentId,
                            notes = notes
                        )
                    }
                    onDismiss()
                },
                enabled = title.trim().length >= 2 && description.trim().length >= 2 && amountPreview > 0.0 && selectedAccount != null && validReceipt
            ) { Text(if (existing == null) "Submit for Approval" else "Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateAccountDialog(
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AccountType.BANK_ACCOUNT) }
    var bankName by remember { mutableStateOf("") }
    var maskedNo by remember { mutableStateOf("") }
    var openingStr by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Club Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Account Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank / Institution Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maskedNo, onValueChange = { maskedNo = it }, label = { Text("Masked Account Number (e.g., ****1234)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = openingStr,
                    onValueChange = { openingStr = it },
                    label = { Text("Opening Balance") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val opening = openingStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    viewModel.createAccount(name, type, bankName, maskedNo, opening)
                    onDismiss()
                },
                enabled = name.trim().length >= 2 && opening >= 0.0
            ) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountTransferDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var fromAcc by remember { mutableStateOf(state.accounts.firstOrNull()) }
    var toAcc by remember { mutableStateOf(state.accounts.drop(1).firstOrNull()) }
    var amountStr by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today) }
    var refNo by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Internal Account Transfer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Moves funds between club accounts without counting as income or expense.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("From Account", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.accounts.forEach { acc ->
                        FilterChip(selected = fromAcc?.id == acc.id, onClick = { fromAcc = acc }, label = { Text(acc.name) })
                    }
                }
                Text("To Account", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.accounts.forEach { acc ->
                        FilterChip(selected = toAcc?.id == acc.id, onClick = { toAcc = acc }, label = { Text(acc.name) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Transfer Amount (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = refNo, onValueChange = { refNo = it }, label = { Text("Reference / Slip No") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val f = fromAcc ?: return@Button
                    val t = toAcc ?: return@Button
                    viewModel.transferBetweenAccounts(f, t, amt, date, refNo, notes)
                    onDismiss()
                },
                enabled = fromAcc != null && toAcc != null && fromAcc?.id != toAcc?.id && amt > 0.0
            ) { Text("Transfer Funds") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountSelectorRow(
    accounts: List<ClubAccount>,
    selected: ClubAccount?,
    onSelect: (ClubAccount) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Club Account *", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            accounts.forEach { acc ->
                FilterChip(
                    selected = selected?.id == acc.id,
                    onClick = { onSelect(acc) },
                    label = { Text(acc.name) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentMethodRow(
    selected: PaymentMethodOption,
    onSelect: (PaymentMethodOption) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Payment Method", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PaymentMethodOption.entries.forEach { m ->
                FilterChip(
                    selected = selected == m,
                    onClick = { onSelect(m) },
                    label = { Text(m.label) }
                )
            }
        }
    }
}
