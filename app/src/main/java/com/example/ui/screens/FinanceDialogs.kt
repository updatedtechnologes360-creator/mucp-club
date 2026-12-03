package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AccountType
import com.example.model.ClubAccount
import com.example.model.ClubMember
import com.example.model.ContributionRecord
import com.example.model.ContributionType
import com.example.model.DonationCategory
import com.example.model.DonationRecord
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.IncomeEntry
import com.example.model.MonthlyDuesCalculator
import com.example.model.PaymentMethodOption
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.theme.Emerald700
import com.example.ui.theme.RoseError
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel
import com.example.ui.viewmodel.formatCurrency
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddContributionDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    existing: ContributionRecord? = null,
    preselectedMember: ClubMember? = null,
    defaultPeriodKey: String = state.currentMonthKey,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedMember by remember(existing, preselectedMember) {
        mutableStateOf(
            existing?.let { ex -> state.members.firstOrNull { it.id == ex.memberId } }
                ?: preselectedMember
                ?: state.members.firstOrNull()
        )
    }
    var type by remember(existing) { mutableStateOf(existing?.typeEnum() ?: ContributionType.MONTHLY) }
    var customPeriodKey by remember(existing) { mutableStateOf(existing?.periodKey ?: defaultPeriodKey) }
    var selectedPeriods by remember(existing) {
        mutableStateOf(setOf(existing?.periodKey ?: defaultPeriodKey))
    }
    var amountPerPeriodStr by remember(existing) {
        mutableStateOf(
            existing?.amount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
                ?: if (state.config.monthlyFeeDefault > 0) state.config.monthlyFeeDefault.toInt().toString() else "500"
        )
    }
    var paymentDate by remember(existing) { mutableStateOf(existing?.paymentDate?.ifBlank { today } ?: today) }
    var paymentMethod by remember(existing) {
        mutableStateOf(
            PaymentMethodOption.entries.firstOrNull {
                it.label == existing?.paymentMethod || it.name == existing?.paymentMethod
            } ?: PaymentMethodOption.CASH
        )
    }
    var selectedAccount by remember(existing) {
        mutableStateOf(
            existing?.let { ex -> state.accounts.firstOrNull { it.id == ex.accountId } }
                ?: state.accounts.firstOrNull()
        )
    }
    var receiptNumber by remember(existing) { mutableStateOf(existing?.receiptNumber ?: "") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var attachmentId by remember(existing) { mutableStateOf(existing?.attachmentId) }

    val memberStatus = remember(selectedMember, state.memberDuesStatuses, state.contributions, state.config.monthlyFeeDefault, state.currentMonthKey) {
        selectedMember?.let { mem ->
            state.memberDuesStatuses.firstOrNull { it.member.id == mem.id }
                ?: MonthlyDuesCalculator.calculateForMember(mem, state.contributions, state.config.monthlyFeeDefault, state.currentMonthKey)
        }
    }

    LaunchedEffect(selectedMember?.id, type, existing?.id) {
        if (existing == null && type == ContributionType.MONTHLY && memberStatus != null) {
            val defaultChoice = memberStatus.dueMonthKeys.firstOrNull()
                ?: if (state.currentMonthKey !in memberStatus.paidMonthKeys) state.currentMonthKey
                else MonthlyDuesCalculator.nextMonthsKeys(state.currentMonthKey, 1).firstOrNull()
                ?: state.currentMonthKey
            selectedPeriods = setOf(defaultChoice)
        }
    }

    val advanceCandidates = remember(state.currentMonthKey) {
        MonthlyDuesCalculator.nextMonthsKeys(state.currentMonthKey, 6)
    }

    val selectableMonthlyPeriods = remember(memberStatus, state.currentMonthKey, advanceCandidates, existing?.periodKey) {
        val dueList = memberStatus?.dueMonthKeys.orEmpty()
        val combined = linkedSetOf<String>()
        existing?.periodKey?.takeIf { it.length == 7 }?.let { combined.add(it) }
        combined.addAll(dueList)
        combined.add(state.currentMonthKey)
        combined.addAll(advanceCandidates)
        combined.toList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "সদস্যের চাঁদা আদায়" else "চাঁদার রশিদ সম্পাদনা") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("সদস্য নির্বাচন করুন *", style = MaterialTheme.typography.labelMedium)
                if (state.members.isEmpty()) {
                    Text("প্রথমে অন্তত একজন সদস্য যোগ করুন।", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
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

                if (memberStatus != null && type == ContributionType.MONTHLY) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = when {
                                    memberStatus.dueMonthKeys.isNotEmpty() ->
                                        "বাকি: ${MonthlyDuesCalculator.toBanglaDigits(memberStatus.dueMonthKeys.size.toString())} মাস (${formatCurrency(memberStatus.dueAmount, state.config.currencySymbol)})"
                                    memberStatus.advanceMonthKeys.isNotEmpty() ->
                                        "অগ্রিম পরিশোধিত: ${MonthlyDuesCalculator.toBanglaDigits(memberStatus.advanceMonthKeys.size.toString())} মাস (${formatCurrency(memberStatus.advanceAmount, state.config.currencySymbol)})"
                                    else -> "চলতি মাস পর্যন্ত সকল চাঁদা পরিশোধিত"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (memberStatus.dueMonthKeys.isNotEmpty()) RoseError else Emerald700,
                                fontWeight = FontWeight.Bold
                            )
                            if (memberStatus.dueMonthKeys.isNotEmpty()) {
                                Text(
                                    "বকেয়া: ${memberStatus.dueMonthKeys.joinToString(", ") { MonthlyDuesCalculator.formatMonthLabel(it) }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoseError
                                )
                            }
                            if (memberStatus.advanceMonthKeys.isNotEmpty()) {
                                Text(
                                    "অগ্রিম: ${memberStatus.advanceMonthKeys.joinToString(", ") { MonthlyDuesCalculator.formatMonthLabel(it) }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Emerald700
                                )
                            }
                        }
                    }
                }

                Text("চাঁদার ধরন", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ContributionType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            onClick = {
                                type = t
                                if (t == ContributionType.ANNUAL) {
                                    customPeriodKey = state.currentYearKey
                                    amountPerPeriodStr = state.config.annualFeeDefault.toInt().toString()
                                } else {
                                    customPeriodKey = state.currentMonthKey
                                    amountPerPeriodStr = state.config.monthlyFeeDefault.toInt().toString()
                                }
                            },
                            label = { Text(t.label) }
                        )
                    }
                }

                if (type == ContributionType.MONTHLY) {
                    Text("বকেয়া / চলতি / অগ্রিম মাস নির্বাচন করুন (একাধিক বাছাই করা যাবে):", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectableMonthlyPeriods.forEach { ym ->
                            val alreadyPaid = memberStatus?.paidMonthKeys?.contains(ym) == true && ym != existing?.periodKey
                            val isDue = memberStatus?.dueMonthKeys?.contains(ym) == true
                            val isAdvance = ym > state.currentMonthKey
                            val suffix = when {
                                alreadyPaid -> " ✓"
                                isDue -> " (বাকি)"
                                isAdvance -> " (অগ্রিম)"
                                else -> " (চলতি)"
                            }
                            val picked = ym in selectedPeriods
                            FilterChip(
                                selected = picked,
                                enabled = !alreadyPaid,
                                onClick = {
                                    if (existing != null) {
                                        selectedPeriods = setOf(ym)
                                        customPeriodKey = ym
                                    } else {
                                        selectedPeriods = if (picked) selectedPeriods - ym else selectedPeriods + ym
                                    }
                                },
                                label = { Text("${MonthlyDuesCalculator.formatMonthLabel(ym)}$suffix") }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customPeriodKey,
                        onValueChange = { customPeriodKey = it },
                        label = { Text("অন্য কোনো নির্দিষ্ট মাস (ঐচ্ছিক, YYYY-MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = customPeriodKey,
                        onValueChange = { customPeriodKey = it },
                        label = { Text("বছর (YYYY) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = amountPerPeriodStr,
                    onValueChange = { amountPerPeriodStr = it },
                    label = {
                        Text(
                            if (type == ContributionType.MONTHLY) "প্রতি মাসের পরিমাণ (${state.config.currencySymbol}) *"
                            else "বার্ষিক পরিমাণ (${state.config.currencySymbol}) *"
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val unitAmt = amountPerPeriodStr.toDoubleOrNull() ?: 0.0
                val effectivePeriods = if (type == ContributionType.MONTHLY) {
                    if (selectedPeriods.isNotEmpty()) selectedPeriods.sorted()
                    else listOfNotNull(customPeriodKey.trim().takeIf { it.isNotEmpty() })
                } else {
                    listOfNotNull(customPeriodKey.trim().takeIf { it.isNotEmpty() })
                }

                if (effectivePeriods.isNotEmpty() && unitAmt > 0.0) {
                    Text(
                        "নির্বাচিত সময়: ${MonthlyDuesCalculator.toBanglaDigits(effectivePeriods.size.toString())}টি • মোট জমা: ${formatCurrency(unitAmt * effectivePeriods.size, state.config.currencySymbol)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = paymentDate,
                    onValueChange = { paymentDate = it },
                    label = { Text("জমার তারিখ (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("রশিদ নম্বর (খালি রাখলে স্বয়ংক্রিয় তৈরি হবে)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("নোট / মন্তব্য") },
                    modifier = Modifier.fillMaxWidth()
                )
                AttachmentPickerRow("CONTRIBUTION", viewModel, attachmentId) { attachmentId = it }
            }
        },
        confirmButton = {
            val amount = amountPerPeriodStr.toDoubleOrNull() ?: 0.0
            val periodsToSave = if (type == ContributionType.MONTHLY) {
                val base = selectedPeriods.toMutableSet()
                val custom = customPeriodKey.trim()
                if (base.isEmpty() && custom.isNotBlank()) base.add(custom)
                base.sorted()
            } else {
                listOfNotNull(customPeriodKey.trim().takeIf { it.isNotBlank() })
            }
            Button(
                onClick = {
                    val m = selectedMember ?: return@Button
                    val acc = selectedAccount ?: return@Button
                    if (existing != null) {
                        val periodToSave = if (type == ContributionType.MONTHLY) {
                            customPeriodKey.trim().ifBlank { periodsToSave.first() }
                        } else {
                            customPeriodKey.trim().ifBlank { existing.periodKey }
                        }
                        viewModel.updateContribution(
                            existing = existing,
                            member = m,
                            contributionType = type.name,
                            periodKey = periodToSave,
                            amount = amount,
                            paymentDate = paymentDate,
                            paymentMethod = paymentMethod.label,
                            accountId = acc.id,
                            receiptNumber = receiptNumber,
                            attachmentId = attachmentId,
                            notes = notes
                        )
                    } else if (periodsToSave.size > 1) {
                        viewModel.addContributionsForPeriods(
                            member = m,
                            contributionType = type.name,
                            periodKeys = periodsToSave,
                            amountPerPeriod = amount,
                            paymentDate = paymentDate,
                            paymentMethod = paymentMethod.label,
                            accountId = acc.id,
                            receiptNumber = receiptNumber,
                            attachmentId = attachmentId,
                            notes = notes
                        )
                    } else {
                        viewModel.addContribution(
                            member = m,
                            contributionType = type.name,
                            periodKey = periodsToSave.first(),
                            amount = amount,
                            paymentDate = paymentDate,
                            paymentMethod = paymentMethod.label,
                            accountId = acc.id,
                            receiptNumber = receiptNumber,
                            attachmentId = attachmentId,
                            notes = notes
                        )
                    }
                    onDismiss()
                },
                enabled = selectedMember != null && selectedAccount != null && amount > 0.0 && periodsToSave.isNotEmpty()
            ) { Text(if (existing == null) "চাঁদা সংরক্ষণ করুন" else "পরিবর্তন সংরক্ষণ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDonationDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    existing: DonationRecord? = null,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var donorName by remember(existing) { mutableStateOf(existing?.donorName ?: "") }
    var linkedMember by remember(existing) {
        mutableStateOf(existing?.memberId?.let { mid -> state.members.firstOrNull { it.id == mid } })
    }
    var amountStr by remember(existing) {
        mutableStateOf(
            existing?.amount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var donationDate by remember(existing) { mutableStateOf(existing?.donationDate?.ifBlank { today } ?: today) }
    var purpose by remember(existing) { mutableStateOf(existing?.purpose ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.categoryEnum() ?: DonationCategory.GENERAL) }
    var paymentMethod by remember(existing) {
        mutableStateOf(
            PaymentMethodOption.entries.firstOrNull {
                it.label == existing?.paymentMethod || it.name == existing?.paymentMethod
            } ?: PaymentMethodOption.CASH
        )
    }
    var selectedAccount by remember(existing) {
        mutableStateOf(
            existing?.let { ex -> state.accounts.firstOrNull { it.id == ex.accountId } }
                ?: state.accounts.firstOrNull()
        )
    }
    var receiptNumber by remember(existing) { mutableStateOf(existing?.receiptNumber ?: "") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var attachmentId by remember(existing) { mutableStateOf(existing?.attachmentId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "অনুদান সংরক্ষণ করুন" else "অনুদানের তথ্য সম্পাদনা") },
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
                    label = { Text("দাতার নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.members.isNotEmpty()) {
                    Text("সদস্য নির্বাচন (ঐচ্ছিক)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = linkedMember == null,
                            onClick = { linkedMember = null },
                            label = { Text("বাইরের দাতা / অতিথি") }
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
                    label = { Text("অনুদানের পরিমাণ (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { purpose = it },
                    label = { Text("অনুদানের উদ্দেশ্য *") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("অনুদানের ক্যাটাগরি", style = MaterialTheme.typography.labelMedium)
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
                    label = { Text("তারিখ (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("রশিদ নম্বর (খালি রাখলে স্বয়ংক্রিয়)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("নোট / মন্তব্য") },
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
                    if (existing == null) {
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
                    } else {
                        viewModel.updateDonation(
                            existing = existing,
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
                    }
                    onDismiss()
                },
                enabled = donorName.trim().length >= 2 && purpose.trim().length >= 2 && amt > 0.0 && selectedAccount != null
            ) { Text(if (existing == null) "সংরক্ষণ করুন" else "হালনাগাদ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddIncomeDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    existing: IncomeEntry? = null,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val categories = listOf("অনুষ্ঠানের আয়", "তহবিল সংগ্রহ", "ব্যাংক মুনাফা", "অনুদান / স্পন্সরশিপ", "অন্যান্য আয়")
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var category by remember(existing) { mutableStateOf(existing?.category?.ifBlank { categories.first() } ?: categories.first()) }
    var sourceName by remember(existing) { mutableStateOf(existing?.sourceName ?: "") }
    var amountStr by remember(existing) {
        mutableStateOf(
            existing?.amount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var incomeDate by remember(existing) { mutableStateOf(existing?.incomeDate?.ifBlank { today } ?: today) }
    var paymentMethod by remember(existing) {
        mutableStateOf(
            PaymentMethodOption.entries.firstOrNull {
                it.label == existing?.paymentMethod || it.name == existing?.paymentMethod
            } ?: PaymentMethodOption.CASH
        )
    }
    var selectedAccount by remember(existing) {
        mutableStateOf(
            existing?.let { ex -> state.accounts.firstOrNull { it.id == ex.accountId } }
                ?: state.accounts.firstOrNull()
        )
    }
    var receiptNumber by remember(existing) { mutableStateOf(existing?.receiptNumber ?: "") }
    var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
    var attachmentId by remember(existing) { mutableStateOf(existing?.attachmentId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "অন্যান্য আয় যোগ করুন" else "অন্যান্য আয় সম্পাদনা") },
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
                    label = { Text("আয়ের শিরোনাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("ক্যাটাগরি", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                    }
                }
                OutlinedTextField(
                    value = sourceName,
                    onValueChange = { sourceName = it },
                    label = { Text("আয়ের উৎস / দাতা *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("পরিমাণ (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = incomeDate,
                    onValueChange = { incomeDate = it },
                    label = { Text("তারিখ (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = receiptNumber,
                    onValueChange = { receiptNumber = it },
                    label = { Text("রশিদ নম্বর (খালি রাখলে স্বয়ংক্রিয়)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("নোট / মন্তব্য") },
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
                    if (existing == null) {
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
                    } else {
                        viewModel.updateIncome(
                            existing = existing,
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
                    }
                    onDismiss()
                },
                enabled = title.trim().length >= 2 && sourceName.trim().length >= 2 && amt > 0.0 && selectedAccount != null
            ) { Text(if (existing == null) "আয় সংরক্ষণ" else "হালনাগাদ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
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
    var amountStr by remember(existing) {
        mutableStateOf(
            existing?.amount?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: ""
        )
    }
    var expenseDate by remember(existing) { mutableStateOf(existing?.expenseDate?.ifBlank { today } ?: today) }
    var description by remember(existing) { mutableStateOf(existing?.description ?: "") }
    var paymentMethod by remember(existing) {
        mutableStateOf(
            PaymentMethodOption.entries.firstOrNull {
                it.label == existing?.paymentMethod || it.name == existing?.paymentMethod
            } ?: PaymentMethodOption.CASH
        )
    }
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
        title = { Text(if (existing == null) "খরচের আবেদন জমা দিন" else "অপেক্ষমাণ খরচ সম্পাদনা") },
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
                    label = { Text("খরচের শিরোনাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("খরচের ক্যাটাগরি", style = MaterialTheme.typography.labelMedium)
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
                    label = { Text("পরিমাণ (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "অনুমোদন নীতি: ব্যালেন্স থেকে টাকা কাটার আগে $neededApprovals জন আলাদা কর্মকর্তার অনুমোদন প্রয়োজন হবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = expenseDate,
                    onValueChange = { expenseDate = it },
                    label = { Text("তারিখ (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("বিস্তারিত বিবরণ *") },
                    modifier = Modifier.fillMaxWidth()
                )
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }
                PaymentMethodRow(paymentMethod) { paymentMethod = it }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("নোট / মন্তব্য") },
                    modifier = Modifier.fillMaxWidth()
                )
                AttachmentPickerRow("EXPENSE", viewModel, attachmentId) { attachmentId = it }
                if (state.config.requireReceiptForExpense && attachmentId.isNullOrBlank()) {
                    Text(
                        "ক্লাবের নিয়ম অনুযায়ী খরচের সাথে বিল বা রশিদের ছবি যুক্ত করা আবশ্যক।",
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
            ) { Text(if (existing == null) "অনুমোদনের জন্য জমা দিন" else "পরিবর্তন সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateAccountDialog(
    viewModel: ClubViewModel,
    existing: ClubAccount? = null,
    onDismiss: () -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
    var type by remember(existing) { mutableStateOf(existing?.typeEnum() ?: AccountType.BANK_ACCOUNT) }
    var bankName by remember(existing) { mutableStateOf(existing?.bankName ?: "") }
    var maskedNo by remember(existing) { mutableStateOf(existing?.accountNumberMasked ?: "") }
    var openingStr by remember(existing) {
        mutableStateOf(
            existing?.openingBalance?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "0"
        )
    }
    var currentStr by remember(existing) {
        mutableStateOf(
            existing?.currentBalance?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "0"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "নতুন ক্লাব হিসাব তৈরি করুন" else "ক্লাব হিসাব সম্পাদনা") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("হিসাবের নাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("ব্যাংক / প্রতিষ্ঠানের নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = maskedNo, onValueChange = { maskedNo = it }, label = { Text("সংক্ষিপ্ত হিসাব নম্বর (যেমন ****১২৩৪)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = openingStr,
                    onValueChange = { openingStr = it },
                    label = { Text("প্রারম্ভিক ব্যালেন্স") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existing != null) {
                    OutlinedTextField(
                        value = currentStr,
                        onValueChange = { currentStr = it },
                        label = { Text("বর্তমান ব্যালেন্স") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            val opening = openingStr.toDoubleOrNull()
            val current = currentStr.toDoubleOrNull()
            Button(
                onClick = {
                    val op = opening ?: 0.0
                    if (existing == null) {
                        viewModel.createAccount(name, type, bankName, maskedNo, op)
                    } else {
                        viewModel.updateAccount(existing, name, type, bankName, maskedNo, op, current ?: existing.currentBalance)
                    }
                    onDismiss()
                },
                enabled = name.trim().length >= 2 && opening != null && opening >= 0.0 && (existing == null || current != null)
            ) { Text(if (existing == null) "তৈরি করুন" else "হিসাব সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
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
        title = { Text("অভ্যন্তরীণ ফান্ড ট্রান্সফার") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "এটি আয় বা ব্যয় হিসেবে গণ্য না হয়ে ক্লাবের এক হিসাব থেকে অন্য হিসাবে ফান্ড স্থানান্তর করে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text("যে হিসাব থেকে যাবে", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.accounts.forEach { acc ->
                        FilterChip(selected = fromAcc?.id == acc.id, onClick = { fromAcc = acc }, label = { Text(acc.name) })
                    }
                }
                Text("যে হিসাবে জমা হবে", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.accounts.forEach { acc ->
                        FilterChip(selected = toAcc?.id == acc.id, onClick = { toAcc = acc }, label = { Text(acc.name) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("ট্রান্সফারের পরিমাণ (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("তারিখ (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = refNo, onValueChange = { refNo = it }, label = { Text("রেফারেন্স / স্লিপ নম্বর") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("নোট / মন্তব্য") }, modifier = Modifier.fillMaxWidth())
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
            ) { Text("ট্রান্সফার করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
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
        Text("ক্লাব হিসাব *", style = MaterialTheme.typography.labelMedium)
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
        Text("পরিশোধের মাধ্যম", style = MaterialTheme.typography.labelMedium)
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
