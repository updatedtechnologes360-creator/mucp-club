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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.BeneficiaryConfidential
import com.example.model.ClubPermission
import com.example.model.HumanitarianCase
import com.example.model.HumanitarianCategory
import com.example.model.HumanitarianStatus
import com.example.ui.components.AttachmentChipButton
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.components.AttachmentViewerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel
import com.example.ui.viewmodel.formatCurrency
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HumanitarianScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    openAddInitially: Boolean = false,
    onConsumeInitial: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val currency = state.config.currencySymbol
    val canAdd = state.currentUser.hasPermission(ClubPermission.ADD_EXPENSE)
    val canApprove = state.currentUser.hasPermission(ClubPermission.APPROVE_EXPENSE)
    val isOfficer = state.currentUser.roleEnum().isOfficer

    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<HumanitarianCategory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var inspectingCase by remember { mutableStateOf<HumanitarianCase?>(null) }
    var viewingAttachmentId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openAddInitially) {
        if (openAddInitially && canAdd) {
            showAddDialog = true
            onConsumeInitial()
        }
    }

    val monthlyTotal = remember(state.humanitarianCases, state.currentMonthKey) {
        state.humanitarianCases
            .filter {
                it.statusEnum() in listOf(HumanitarianStatus.APPROVED, HumanitarianStatus.DISBURSED) &&
                    it.assistanceDate.startsWith(state.currentMonthKey)
            }.sumOf { it.amount }
    }
    val yearlyTotal = remember(state.humanitarianCases, state.currentYearKey) {
        state.humanitarianCases
            .filter {
                it.statusEnum() in listOf(HumanitarianStatus.APPROVED, HumanitarianStatus.DISBURSED) &&
                    it.assistanceDate.startsWith(state.currentYearKey)
            }.sumOf { it.amount }
    }

    val filtered = remember(state.humanitarianCases, query, selectedCategory) {
        val q = query.trim().lowercase()
        state.humanitarianCases.filter { c ->
            val catOk = selectedCategory == null || c.categoryEnum() == selectedCategory
            val qOk = q.isEmpty() || c.title.lowercase().contains(q) || c.caseCode.lowercase().contains(q) || c.description.lowercase().contains(q)
            catOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Humanitarian Assistance", style = MaterialTheme.typography.titleLarge)
                            Text("Protected beneficiary welfare & support tracking", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (canAdd) {
                            Button(onClick = { showAddDialog = true }, modifier = Modifier.testTag("add_humanitarian_button")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Aid")
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("Total Aid: ${formatCurrency(state.totalHumanitarianAssistance, currency)}", Emerald100, Emerald700)
                        StatusPill("This Month: ${formatCurrency(monthlyTotal, currency)}", RoyalBlue100, RoyalBlue900)
                        StatusPill("This Year: ${formatCurrency(yearlyTotal, currency)}", GoldContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }
        }

        item { SearchFieldBar(query, { query = it }, "Search case title, ID, or description...", "humanitarian_search_input") }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("All") })
                HumanitarianCategory.entries.forEach { cat ->
                    FilterChip(selected = selectedCategory == cat, onClick = { selectedCategory = cat }, label = { Text(cat.label) })
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.VolunteerActivism,
                    title = "No Humanitarian Cases",
                    message = "Create a humanitarian assistance case to support families, medical care, or emergency relief."
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val status = item.statusEnum()
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                Text("${item.caseCode} • ${item.categoryEnum().label} • ${item.assistanceDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                formatCurrency(item.amount, currency),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = RoyalBlue900,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(item.description, style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val (bg, fg) = when (status) {
                                HumanitarianStatus.DISBURSED -> Emerald100 to Emerald700
                                HumanitarianStatus.APPROVED -> RoyalBlue100 to RoyalBlue900
                                HumanitarianStatus.REJECTED -> RoseContainer to RoseError
                                HumanitarianStatus.PENDING -> GoldContainer to MaterialTheme.colorScheme.onTertiaryContainer
                            }
                            StatusPill(status.label, bg, fg)
                            item.approvedBy?.takeIf { it.isNotBlank() }?.let {
                                Text("Reviewed by $it", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.CenterVertically))
                            }
                        }

                        AttachmentChipButton(item.attachmentId) { viewingAttachmentId = it }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isOfficer || item.createdByUid == state.currentUser.uid) {
                                OutlinedButton(onClick = { inspectingCase = item }) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Beneficiary Details")
                                }
                            }
                            if (canApprove && status == HumanitarianStatus.PENDING) {
                                Button(
                                    onClick = { viewModel.updateHumanitarianStatus(item, HumanitarianStatus.APPROVED) },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue900)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Approve")
                                }
                                TextButton(
                                    onClick = { viewModel.updateHumanitarianStatus(item, HumanitarianStatus.REJECTED) },
                                    colors = ButtonDefaults.textButtonColors(contentColor = RoseError)
                                ) { Text("Reject") }
                            }
                            if (canApprove && status == HumanitarianStatus.APPROVED) {
                                Button(
                                    onClick = { viewModel.updateHumanitarianStatus(item, HumanitarianStatus.DISBURSED) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                                ) {
                                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Disburse Funds")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddHumanitarianCaseDialog(state = state, viewModel = viewModel, onDismiss = { showAddDialog = false })
    }

    inspectingCase?.let { caseItem ->
        ConfidentialBeneficiaryDialog(
            caseItem = caseItem,
            viewModel = viewModel,
            onDismiss = { inspectingCase = null }
        )
    }

    viewingAttachmentId?.let { attId ->
        AttachmentViewerDialog(attachmentId = attId, viewModel = viewModel, onDismiss = { viewingAttachmentId = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddHumanitarianCaseDialog(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(HumanitarianCategory.MEDICAL) }
    var amountStr by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(today) }
    var description by remember { mutableStateOf("") }
    var selectedAccount by remember { mutableStateOf(state.accounts.firstOrNull()) }
    var beneficiaryName by remember { mutableStateOf("") }
    var beneficiaryAddress by remember { mutableStateOf("") }
    var contactNumber by remember { mutableStateOf("") }
    var confidentialNotes by remember { mutableStateOf("") }
    var attachmentId by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Humanitarian Assistance Case") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Case Summary / Title *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Assistance Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HumanitarianCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) })
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Assistance Amount (${state.config.currencySymbol}) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Assistance Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Public Case Description") }, modifier = Modifier.fillMaxWidth())
                AccountSelectorRow(state.accounts, selectedAccount) { selectedAccount = it }

                Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Confidential Beneficiary Info (Officers Only)", style = MaterialTheme.typography.labelLarge)
                        OutlinedTextField(value = beneficiaryName, onValueChange = { beneficiaryName = it }, label = { Text("Beneficiary Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = contactNumber, onValueChange = { contactNumber = it }, label = { Text("Contact Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = beneficiaryAddress, onValueChange = { beneficiaryAddress = it }, label = { Text("Address / Village") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = confidentialNotes, onValueChange = { confidentialNotes = it }, label = { Text("Confidential Notes") }, modifier = Modifier.fillMaxWidth())
                    }
                }
                AttachmentPickerRow("HUMANITARIAN", viewModel, attachmentId) { attachmentId = it }
            }
        },
        confirmButton = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = {
                    val acc = selectedAccount ?: return@Button
                    viewModel.saveHumanitarianCase(
                        title = title,
                        category = category.name,
                        amount = amt,
                        assistanceDate = date,
                        description = description,
                        accountId = acc.id,
                        attachmentId = attachmentId,
                        beneficiaryName = beneficiaryName,
                        beneficiaryAddress = beneficiaryAddress,
                        contactNumber = contactNumber,
                        confidentialNotes = confidentialNotes
                    )
                    onDismiss()
                },
                enabled = title.trim().length >= 2 && beneficiaryName.trim().length >= 2 && amt > 0.0 && selectedAccount != null
            ) { Text("Create Case") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ConfidentialBeneficiaryDialog(
    caseItem: HumanitarianCase,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    var loading by remember(caseItem.id) { mutableStateOf(true) }
    var data by remember(caseItem.id) { mutableStateOf<BeneficiaryConfidential?>(null) }
    var err by remember(caseItem.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(caseItem.id) {
        viewModel.loadBeneficiaryConfidential(caseItem.id)
            .onSuccess {
                data = it
                loading = false
            }
            .onFailure {
                err = it.localizedMessage ?: "Access restricted"
                loading = false
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confidential Beneficiary (${caseItem.caseCode})") },
        text = {
            when {
                loading -> CircularProgressIndicator()
                err != null -> Text(err ?: "Restricted", color = MaterialTheme.colorScheme.error)
                data == null -> Text("No confidential beneficiary details recorded.")
                else -> {
                    val b = data!!
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Name: ${b.beneficiaryName}", style = MaterialTheme.typography.titleSmall)
                        Text("Contact: ${b.contactNumber.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                        Text("Address: ${b.beneficiaryAddress.ifBlank { "—" }}", style = MaterialTheme.typography.bodyMedium)
                        if (b.notes.isNotBlank()) {
                            Text("Notes: ${b.notes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
