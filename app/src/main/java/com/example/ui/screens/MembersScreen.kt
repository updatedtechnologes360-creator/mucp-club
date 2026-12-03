package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ExportManager
import com.example.data.ReportTable
import com.example.model.ClubMember
import com.example.model.ClubPermission
import com.example.model.MemberPrivateContact
import com.example.model.MemberStatus
import com.example.model.MembershipType
import com.example.ui.components.AttachmentChipButton
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.components.AttachmentViewerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel
import com.example.ui.viewmodel.formatCurrency
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MemberFilter(val label: String) {
    ALL("All"),
    LOCAL("Local"),
    EXPATRIATE("Expatriate"),
    ACTIVE("Active"),
    INACTIVE("Inactive")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MembersScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    openAddDialogInitially: Boolean = false,
    onConsumeInitialDialog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canManage = state.currentUser.hasPermission(ClubPermission.MANAGE_MEMBERS)
    val canExport = state.currentUser.hasPermission(ClubPermission.EXPORT_REPORTS)
    val currency = state.config.currencySymbol

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(MemberFilter.ALL) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<ClubMember?>(null) }
    var viewingMember by remember { mutableStateOf<ClubMember?>(null) }
    var viewingAttachmentId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openAddDialogInitially) {
        if (openAddDialogInitially && canManage) {
            editingMember = null
            showEditDialog = true
            onConsumeInitialDialog()
        }
    }

    val filteredMembers = remember(state.members, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        state.members.filter { m ->
            val matchesFilter = when (activeFilter) {
                MemberFilter.ALL -> true
                MemberFilter.LOCAL -> m.typeEnum() == MembershipType.LOCAL
                MemberFilter.EXPATRIATE -> m.typeEnum() == MembershipType.EXPATRIATE
                MemberFilter.ACTIVE -> m.statusEnum() == MemberStatus.ACTIVE
                MemberFilter.INACTIVE -> m.statusEnum() == MemberStatus.INACTIVE
            }
            val matchesSearch = q.isEmpty() ||
                m.fullName.lowercase().contains(q) ||
                m.memberCode.lowercase().contains(q) ||
                m.village.lowercase().contains(q) ||
                m.country.lowercase().contains(q)
            matchesFilter && matchesSearch
        }
    }

    val memberTable = remember(filteredMembers) {
        ReportTable(
            title = "Member Directory (${activeFilter.label})",
            subtitle = "Total: ${filteredMembers.size} members",
            columns = listOf("ID Code", "Full Name", "Type", "Status", "Village", "Country", "Joined"),
            rows = filteredMembers.map {
                listOf(it.memberCode, it.fullName, it.typeEnum().label, it.statusEnum().label, it.village, it.country, it.joiningDate)
            },
            summaryLines = listOf(
                "Total Listed Members" to filteredMembers.size.toString(),
                "Local Members" to filteredMembers.count { it.typeEnum() == MembershipType.LOCAL }.toString(),
                "Expatriate Members" to filteredMembers.count { it.typeEnum() == MembershipType.EXPATRIATE }.toString(),
                "Active Members" to filteredMembers.count { it.statusEnum() == MemberStatus.ACTIVE }.toString()
            )
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Club Member Directory", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "${state.members.size} registered • ${state.members.count { it.typeEnum() == MembershipType.EXPATRIATE }} expatriates",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (canManage) {
                                Button(
                                    onClick = {
                                        editingMember = null
                                        showEditDialog = true
                                    },
                                    modifier = Modifier.testTag("add_member_button"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add")
                                }
                            }
                        }

                        if (canExport && filteredMembers.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        ExportManager.buildCsvFile(context, "MUCP_Members", memberTable)
                                            .onSuccess { ExportManager.shareFile(context, it, "text/csv", "MUCP Member List CSV") }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Export CSV")
                                }
                                OutlinedButton(
                                    onClick = {
                                        ExportManager.buildA4PdfFile(context, "MUCP_Members", memberTable)
                                            .onSuccess { ExportManager.printPdfFile(context, it, "MUCP Member List") }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Print PDF")
                                }
                            }
                        }
                    }
                }
            }

            item {
                SearchFieldBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search by name, ID code, village, or country...",
                    testTag = "members_search_input"
                )
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemberFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter.label) }
                        )
                    }
                }
            }

            if (filteredMembers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "No Members Found",
                        message = "Adjust your search or add a new member to Manikpur United Club & Probashi Sangha."
                    )
                }
            } else {
                items(filteredMembers, key = { it.id }) { member ->
                    val isActive = member.statusEnum() == MemberStatus.ACTIVE
                    val isExpat = member.typeEnum() == MembershipType.EXPATRIATE
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("member_card_${member.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isExpat) RoyalBlue100 else Emerald100,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = member.fullName.take(2).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isExpat) RoyalBlue900 else Emerald700,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(member.fullName, style = MaterialTheme.typography.titleMedium)
                                }
                                Text(
                                    "${member.memberCode} • ${member.village}, ${member.country}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill(
                                        label = member.typeEnum().label,
                                        containerColor = if (isExpat) RoyalBlue100 else Emerald100,
                                        contentColor = if (isExpat) RoyalBlue900 else Emerald700
                                    )
                                    StatusPill(
                                        label = member.statusEnum().label,
                                        containerColor = if (isActive) Emerald100 else GoldContainer,
                                        contentColor = if (isActive) Emerald700 else MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { viewingMember = member }) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = "View member profile")
                                }
                                if (canManage) {
                                    IconButton(onClick = {
                                        editingMember = member
                                        showEditDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit member")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        AddEditMemberDialog(
            existing = editingMember,
            suggestedCode = "MUCP-${(state.members.size + 1).toString().padStart(3, '0')}",
            viewModel = viewModel,
            onDismiss = { showEditDialog = false },
            onSave = { code, name, type, status, village, country, joinDate, phone, whatsapp, address, notes, photoId ->
                viewModel.saveMember(
                    existing = editingMember,
                    memberCode = code,
                    fullName = name,
                    membershipType = type.name,
                    status = status.name,
                    village = village,
                    country = country,
                    joiningDate = joinDate,
                    phone = phone,
                    whatsapp = whatsapp,
                    address = address,
                    notes = notes,
                    photoAttachmentId = photoId
                )
                showEditDialog = false
            }
        )
    }

    viewingMember?.let { member ->
        MemberProfileDialog(
            member = member,
            state = state,
            currencySymbol = currency,
            canManage = canManage,
            viewModel = viewModel,
            onViewAttachment = { viewingAttachmentId = it },
            onEdit = {
                viewingMember = null
                editingMember = member
                showEditDialog = true
            },
            onDelete = {
                viewModel.deleteMember(member)
                viewingMember = null
            },
            onDismiss = { viewingMember = null }
        )
    }

    viewingAttachmentId?.let { attId ->
        AttachmentViewerDialog(
            attachmentId = attId,
            viewModel = viewModel,
            onDismiss = { viewingAttachmentId = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditMemberDialog(
    existing: ClubMember?,
    suggestedCode: String,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit,
    onSave: (String, String, MembershipType, MemberStatus, String, String, String, String, String, String, String, String?) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var memberCode by remember(existing) { mutableStateOf(existing?.memberCode ?: suggestedCode) }
    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
    var type by remember(existing) { mutableStateOf(existing?.typeEnum() ?: MembershipType.LOCAL) }
    var status by remember(existing) { mutableStateOf(existing?.statusEnum() ?: MemberStatus.ACTIVE) }
    var village by remember(existing) { mutableStateOf(existing?.village ?: "Manikpur") }
    var country by remember(existing) { mutableStateOf(existing?.country ?: "Bangladesh") }
    var joiningDate by remember(existing) { mutableStateOf(existing?.joiningDate?.ifBlank { today } ?: today) }
    var phone by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var photoAttachmentId by remember(existing) { mutableStateOf(existing?.photoAttachmentId) }
    var loadingContact by remember(existing) { mutableStateOf(existing != null) }

    LaunchedEffect(existing?.id) {
        if (existing != null) {
            viewModel.loadMemberPrivateContact(existing.id).onSuccess { contact ->
                if (contact != null) {
                    phone = contact.phone
                    whatsapp = contact.whatsapp
                    address = contact.address
                    notes = contact.notes
                }
            }
            loadingContact = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add New Member" else "Edit Member") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (loadingContact) {
                    LinearLoaderRow("Loading private contact fields...")
                }
                OutlinedTextField(
                    value = memberCode,
                    onValueChange = { memberCode = it },
                    label = { Text("Member ID Code *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Membership Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MembershipType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                Text("Member Status", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MemberStatus.entries.forEach { option ->
                        FilterChip(
                            selected = status == option,
                            onClick = { status = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("WhatsApp Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Address") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = village,
                        onValueChange = { village = it },
                        label = { Text("Village") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("Country") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = joiningDate,
                    onValueChange = { joiningDate = it },
                    label = { Text("Joining Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    modifier = Modifier.fillMaxWidth()
                )
                AttachmentPickerRow(
                    linkedType = "MEMBER_PHOTO",
                    viewModel = viewModel,
                    existingAttachmentId = photoAttachmentId,
                    onAttachmentUploaded = { photoAttachmentId = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        memberCode, fullName, type, status, village, country,
                        joiningDate, phone, whatsapp, address, notes, photoAttachmentId
                    )
                },
                enabled = memberCode.trim().length >= 2 && fullName.trim().length >= 2
            ) {
                Text(if (existing == null) "Save Member" else "Update")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MemberProfileDialog(
    member: ClubMember,
    state: ClubDashboardState,
    currencySymbol: String,
    canManage: Boolean,
    viewModel: ClubViewModel,
    onViewAttachment: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var privateContact by remember(member.id) { mutableStateOf<MemberPrivateContact?>(null) }
    var contactRestricted by remember(member.id) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(member.id) {
        viewModel.loadMemberPrivateContact(member.id)
            .onSuccess { privateContact = it }
            .onFailure { contactRestricted = true }
    }

    val memberContributions = remember(state.contributions, member.id) {
        state.contributions.filter { it.memberId == member.id }
    }
    val memberDonations = remember(state.donations, member.id) {
        state.donations.filter { it.memberId == member.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(member.fullName, style = MaterialTheme.typography.titleLarge)
                Text("${member.memberCode} • ${member.typeEnum().label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("${member.village}, ${member.country} • Joined ${member.joiningDate}", style = MaterialTheme.typography.bodySmall)
                }

                AttachmentChipButton(attachmentId = member.photoAttachmentId, onViewClick = onViewAttachment)

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Contact Details", style = MaterialTheme.typography.labelLarge)
                        if (contactRestricted) {
                            Text("Private contact details are visible to club officers only.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (privateContact == null) {
                            Text("No private contact details stored.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            val c = privateContact!!
                            Text("Phone: ${c.phone.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                            Text("WhatsApp: ${c.whatsapp.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                            Text("Address: ${c.address.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                            if (c.notes.isNotBlank()) Text("Notes: ${c.notes}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    "Contribution History (${formatCurrency(memberContributions.sumOf { it.amount }, currencySymbol)})",
                    style = MaterialTheme.typography.titleSmall
                )
                if (memberContributions.isEmpty()) {
                    Text("No contributions recorded for this member.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    memberContributions.take(6).forEach { con ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${con.periodKey} (${con.typeEnum().label})", style = MaterialTheme.typography.bodySmall)
                            Text(
                                formatCurrency(con.amount, currencySymbol),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    "Donation History (${formatCurrency(memberDonations.sumOf { it.amount }, currencySymbol)})",
                    style = MaterialTheme.typography.titleSmall
                )
                if (memberDonations.isEmpty()) {
                    Text("No donations linked to this member.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    memberDonations.take(6).forEach { don ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${don.donationDate} • ${don.purpose}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Text(
                                formatCurrency(don.amount, currencySymbol),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (canManage) {
                    if (!confirmDelete) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove Member")
                        }
                    } else {
                        Button(
                            onClick = onDelete,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Confirm Delete ${member.memberCode}")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canManage) {
                TextButton(onClick = onEdit) { Text("Edit Profile") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun LinearLoaderRow(label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}
