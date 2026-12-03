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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Work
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
import com.example.model.BloodGroupOption
import com.example.model.ClubMember
import com.example.model.ClubPermission
import com.example.model.ClubRole
import com.example.model.MemberPrivateContact
import com.example.model.MemberStatus
import com.example.model.MembershipType
import com.example.model.MonthlyDuesCalculator
import com.example.model.MonthlyDuesStanding
import com.example.ui.components.AttachmentViewerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MemberAvatar
import com.example.ui.components.ProfilePhotoPickerCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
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

private enum class MemberFilter(val label: String, val requiresFin: Boolean = false) {
    ALL("সকল"),
    LOCAL("স্থানীয়"),
    EXPATRIATE("প্রবাসী"),
    ACTIVE("সক্রিয়"),
    INACTIVE("নিষ্ক্রিয়"),
    DUE("বাকি আছে", requiresFin = true),
    ADVANCE("অগ্রিম দিছে", requiresFin = true)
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
    val canDeleteMember = state.currentUser.roleEnum() == ClubRole.SUPER_ADMIN ||
        (canManage && state.currentUser.hasPermission(ClubPermission.DELETE_RECORDS))
    val canExport = state.currentUser.hasPermission(ClubPermission.EXPORT_REPORTS)
    val canViewFin = state.currentUser.hasPermission(ClubPermission.VIEW_FINANCIALS)
    val currency = state.config.currencySymbol

    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(MemberFilter.ALL) }
    var bloodGroupFilter by remember { mutableStateOf<String?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<ClubMember?>(null) }
    var viewingMember by remember { mutableStateOf<ClubMember?>(null) }
    var deletingMember by remember { mutableStateOf<ClubMember?>(null) }
    var viewingAttachmentId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openAddDialogInitially) {
        if (openAddDialogInitially && canManage) {
            editingMember = null
            showEditDialog = true
            onConsumeInitialDialog()
        }
    }

    val statusByMemberId = remember(state.memberDuesStatuses) {
        state.memberDuesStatuses.associateBy { it.member.id }
    }

    val availableFilters = remember(canViewFin) {
        MemberFilter.entries.filter { !it.requiresFin || canViewFin }
    }

    val filteredMembers = remember(state.members, statusByMemberId, searchQuery, activeFilter, bloodGroupFilter) {
        val q = searchQuery.trim().lowercase()
        state.members.filter { m ->
            val st = statusByMemberId[m.id]
            val matchesFilter = when (activeFilter) {
                MemberFilter.ALL -> true
                MemberFilter.LOCAL -> m.typeEnum() == MembershipType.LOCAL
                MemberFilter.EXPATRIATE -> m.typeEnum() == MembershipType.EXPATRIATE
                MemberFilter.ACTIVE -> m.statusEnum() == MemberStatus.ACTIVE
                MemberFilter.INACTIVE -> m.statusEnum() == MemberStatus.INACTIVE
                MemberFilter.DUE -> st?.standing == MonthlyDuesStanding.DUE
                MemberFilter.ADVANCE -> (st?.advanceMonthKeys?.isNotEmpty() == true)
            }
            val matchesBlood = bloodGroupFilter == null || m.bloodGroup.equals(bloodGroupFilter, ignoreCase = true)
            val matchesSearch = q.isEmpty() ||
                m.fullName.lowercase().contains(q) ||
                m.memberCode.lowercase().contains(q) ||
                m.village.lowercase().contains(q) ||
                m.country.lowercase().contains(q) ||
                m.bloodGroup.lowercase().contains(q) ||
                m.occupation.lowercase().contains(q) ||
                m.clubDesignation.lowercase().contains(q) ||
                m.fatherOrSpouseName.lowercase().contains(q)
            matchesFilter && matchesBlood && matchesSearch
        }
    }

    val memberTable = remember(filteredMembers, activeFilter, bloodGroupFilter) {
        val bgSuffix = bloodGroupFilter?.let { " • রক্ত: $it" } ?: ""
        ReportTable(
            title = "সদস্য তালিকা (${activeFilter.label}$bgSuffix)",
            subtitle = "মোট: ${filteredMembers.size} জন সদস্য",
            columns = listOf("কোড", "পূর্ণ নাম", "পদবি", "রক্ত", "ধরন", "অবস্থা", "গ্রাম", "দেশ"),
            rows = filteredMembers.map {
                listOf(
                    it.memberCode,
                    it.fullName,
                    it.clubDesignation.ifBlank { "সদস্য" },
                    it.bloodGroup.ifBlank { "—" },
                    it.typeEnum().label,
                    it.statusEnum().label,
                    it.village,
                    it.country
                )
            },
            summaryLines = listOf(
                "তালিকাভুক্ত মোট সদস্য" to filteredMembers.size.toString(),
                "স্থানীয় সদস্য" to filteredMembers.count { it.typeEnum() == MembershipType.LOCAL }.toString(),
                "প্রবাসী সদস্য" to filteredMembers.count { it.typeEnum() == MembershipType.EXPATRIATE }.toString(),
                "সক্রিয় সদস্য" to filteredMembers.count { it.statusEnum() == MemberStatus.ACTIVE }.toString()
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ক্লাব সদস্য তালিকা", style = MaterialTheme.typography.titleLarge)
                                Text(
                                    "মোট ${state.members.size} জন • ${state.members.count { it.typeEnum() == MembershipType.EXPATRIATE }} জন প্রবাসী",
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
                                    Text("যোগ করুন")
                                }
                            }
                        }

                        if (canExport && filteredMembers.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        ExportManager.buildCsvFile(context, "MUCP_Members", memberTable)
                                            .onSuccess { ExportManager.shareFile(context, it, "text/csv", "MUCP সদস্য তালিকা CSV") }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("CSV এক্সপোর্ট")
                                }
                                OutlinedButton(
                                    onClick = {
                                        ExportManager.buildA4PdfFile(context, "MUCP_Members", memberTable)
                                            .onSuccess { ExportManager.printPdfFile(context, it, "MUCP সদস্য তালিকা") }
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("PDF প্রিন্ট")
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
                    placeholder = "নাম, কোড, গ্রাম, দেশ, রক্তের গ্রুপ বা পেশা খুঁজুন...",
                    testTag = "members_search_input"
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        availableFilters.forEach { filter ->
                            FilterChip(
                                selected = activeFilter == filter,
                                onClick = { activeFilter = filter },
                                label = { Text(filter.label) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = bloodGroupFilter == null,
                            onClick = { bloodGroupFilter = null },
                            leadingIcon = { Icon(Icons.Rounded.Bloodtype, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("সব রক্তের গ্রুপ") }
                        )
                        BloodGroupOption.entries.filter { it != BloodGroupOption.UNKNOWN }.forEach { bg ->
                            FilterChip(
                                selected = bloodGroupFilter == bg.label,
                                onClick = {
                                    bloodGroupFilter = if (bloodGroupFilter == bg.label) null else bg.label
                                },
                                label = { Text(bg.label) }
                            )
                        }
                    }
                }
            }

            if (filteredMembers.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "কোনো সদস্য পাওয়া যায়নি",
                        message = "খোঁজার তথ্য পরিবর্তন করুন অথবা মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘে নতুন সদস্য যোগ করুন।"
                    )
                }
            } else {
                items(filteredMembers, key = { it.id }) { member ->
                    val isActive = member.statusEnum() == MemberStatus.ACTIVE
                    val isExpat = member.typeEnum() == MembershipType.EXPATRIATE
                    val dues = statusByMemberId[member.id]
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
                            MemberAvatar(
                                fullName = member.fullName,
                                photoAttachmentId = member.photoAttachmentId,
                                viewModel = viewModel,
                                isExpatriate = isExpat,
                                sizeDp = 48,
                                onClick = { viewingMember = member }
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(member.fullName, style = MaterialTheme.typography.titleMedium)
                                val subtitleParts = listOfNotNull(
                                    member.memberCode,
                                    member.clubDesignation.takeIf { it.isNotBlank() },
                                    "${member.village}, ${member.country}"
                                )
                                Text(
                                    subtitleParts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                    if (member.bloodGroup.isNotBlank() && member.bloodGroup != BloodGroupOption.UNKNOWN.label) {
                                        StatusPill(
                                            label = "রক্ত: ${member.bloodGroup}",
                                            containerColor = RoseContainer,
                                            contentColor = RoseError
                                        )
                                    }
                                    if (member.occupation.isNotBlank()) {
                                        StatusPill(
                                            label = member.occupation,
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (canViewFin && dues != null && isActive) {
                                        if (dues.dueMonthKeys.isNotEmpty()) {
                                            StatusPill(
                                                label = "${MonthlyDuesCalculator.toBanglaDigits(dues.dueMonthKeys.size.toString())} মাস বাকি (${formatCurrency(dues.dueAmount, currency)})",
                                                containerColor = RoseContainer,
                                                contentColor = RoseError
                                            )
                                        }
                                        if (dues.advanceMonthKeys.isNotEmpty()) {
                                            StatusPill(
                                                label = "${MonthlyDuesCalculator.toBanglaDigits(dues.advanceMonthKeys.size.toString())} মাস অগ্রিম (${formatCurrency(dues.advanceAmount, currency)})",
                                                containerColor = Emerald100,
                                                contentColor = Emerald700
                                            )
                                        }
                                        if (dues.dueMonthKeys.isEmpty() && dues.advanceMonthKeys.isEmpty()) {
                                            StatusPill(
                                                label = "চাঁদা হালনাগাদ",
                                                containerColor = RoyalBlue100,
                                                contentColor = RoyalBlue900
                                            )
                                        }
                                    }
                                }
                            }
                            Row {
                                val isOwnProfile = member.id == state.currentUser.linkedMemberId ||
                                    member.linkedUserUid == state.currentUser.uid ||
                                    member.id == "mem_${state.currentUser.uid}"
                                IconButton(onClick = { viewingMember = member }) {
                                    Icon(Icons.Rounded.Visibility, contentDescription = "সদস্য প্রোফাইল দেখুন")
                                }
                                if (canManage || isOwnProfile) {
                                    IconButton(onClick = {
                                        editingMember = member
                                        showEditDialog = true
                                    }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "সদস্য সম্পাদনা")
                                    }
                                }
                                if (canDeleteMember) {
                                    IconButton(
                                        onClick = { deletingMember = member },
                                        modifier = Modifier.testTag("delete_member_${member.memberCode}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "সদস্য মুছে ফেলুন",
                                            tint = MaterialTheme.colorScheme.error
                                        )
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
        val isSelfEditOnly = editingMember != null && !canManage
        AddEditMemberDialog(
            existing = editingMember,
            isSelfEditOnly = isSelfEditOnly,
            suggestedCode = "MUCP-${(state.members.size + 1).toString().padStart(3, '0')}",
            viewModel = viewModel,
            onDismiss = { showEditDialog = false },
            onSave = { code, name, type, status, village, country, joinDate, bloodGroup, designation, occupation, fatherName, phone, whatsapp, emergency, dob, address, notes, photoId ->
                viewModel.saveMember(
                    existing = editingMember,
                    memberCode = code,
                    fullName = name,
                    membershipType = type.name,
                    status = status.name,
                    village = village,
                    country = country,
                    joiningDate = joinDate,
                    bloodGroup = bloodGroup,
                    clubDesignation = designation,
                    occupation = occupation,
                    fatherOrSpouseName = fatherName,
                    phone = phone,
                    whatsapp = whatsapp,
                    emergencyContact = emergency,
                    dateOfBirth = dob,
                    address = address,
                    notes = notes,
                    photoAttachmentId = photoId
                )
                showEditDialog = false
            }
        )
    }

    viewingMember?.let { member ->
        val isOwnProfile = member.id == state.currentUser.linkedMemberId ||
            member.linkedUserUid == state.currentUser.uid ||
            member.id == "mem_${state.currentUser.uid}"
        MemberProfileDialog(
            member = member,
            state = state,
            currencySymbol = currency,
            canManage = canManage,
            canDelete = canDeleteMember,
            canEditProfile = canManage || isOwnProfile,
            canViewFin = canViewFin || isOwnProfile,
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

    deletingMember?.let { member ->
        AlertDialog(
            onDismissRequest = { deletingMember = null },
            title = { Text("সদস্য মুছে ফেলবেন?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${member.fullName} (${member.memberCode})-কে ক্লাবের সদস্য তালিকা থেকে স্থায়ীভাবে মুছে ফেলা হবে।",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "সতর্কতা: সদস্যের ব্যক্তিগত যোগাযোগের তথ্যও মুছে যাবে। তবে পূর্বের চাঁদা ও অনুদানের হিসাব অডিটের জন্য সংরক্ষিত থাকবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteMember(member)
                        deletingMember = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_member_button")
                ) {
                    Text("হ্যাঁ, মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingMember = null }) {
                    Text("বাতিল")
                }
            }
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
    isSelfEditOnly: Boolean = false,
    suggestedCode: String,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit,
    onSave: (
        String, String, MembershipType, MemberStatus, String, String, String,
        String, String, String, String,
        String, String, String, String, String, String, String?
    ) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var memberCode by remember(existing) { mutableStateOf(existing?.memberCode ?: suggestedCode) }
    var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
    var fatherOrSpouseName by remember(existing) { mutableStateOf(existing?.fatherOrSpouseName ?: "") }
    var clubDesignation by remember(existing) { mutableStateOf(existing?.clubDesignation ?: "সাধারণ সদস্য") }
    var type by remember(existing) { mutableStateOf(existing?.typeEnum() ?: MembershipType.LOCAL) }
    var status by remember(existing) { mutableStateOf(existing?.statusEnum() ?: MemberStatus.ACTIVE) }
    var bloodGroup by remember(existing) { mutableStateOf(existing?.bloodGroup ?: "") }
    var occupation by remember(existing) { mutableStateOf(existing?.occupation ?: "") }
    var village by remember(existing) { mutableStateOf(existing?.village ?: "মানিকপুর") }
    var country by remember(existing) { mutableStateOf(existing?.country ?: "বাংলাদেশ") }
    var joiningDate by remember(existing) { mutableStateOf(existing?.joiningDate?.ifBlank { today } ?: today) }
    var phone by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var emergencyContact by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var photoAttachmentId by remember(existing) { mutableStateOf(existing?.photoAttachmentId) }
    var loadingContact by remember(existing) { mutableStateOf(existing != null) }

    val designationPresets = listOf("সাধারণ সদস্য", "কার্যকরী সদস্য", "উপদেষ্টা", "সহ-সভাপতি", "অর্থ সম্পাদক")

    LaunchedEffect(existing?.id) {
        if (existing != null) {
            viewModel.loadMemberPrivateContact(existing.id).onSuccess { contact ->
                if (contact != null) {
                    phone = contact.phone
                    whatsapp = contact.whatsapp
                    emergencyContact = contact.emergencyContact
                    dateOfBirth = contact.dateOfBirth
                    address = contact.address
                    notes = contact.notes
                }
            }
            loadingContact = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "নতুন সদস্য যোগ করুন" else "সদস্যের তথ্য সম্পাদনা") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfilePhotoPickerCard(
                    viewModel = viewModel,
                    existingAttachmentId = photoAttachmentId,
                    onPhotoChanged = { photoAttachmentId = it }
                )

                if (loadingContact) {
                    LinearLoaderRow("ব্যক্তিগত যোগাযোগের তথ্য লোড হচ্ছে...")
                }

                OutlinedTextField(
                    value = memberCode,
                    onValueChange = { if (!isSelfEditOnly) memberCode = it },
                    enabled = !isSelfEditOnly,
                    label = { Text("সদস্য কোড *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("পূর্ণ নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fatherOrSpouseName,
                    onValueChange = { fatherOrSpouseName = it },
                    label = { Text("পিতা / স্বামীর নাম") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("সদস্যের ধরন", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MembershipType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label) }
                        )
                    }
                }

                if (!isSelfEditOnly) {
                    Text("সদস্যের অবস্থা", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MemberStatus.entries.forEach { option ->
                            FilterChip(
                                selected = status == option,
                                onClick = { status = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                }

                Text("রক্তের গ্রুপ (Blood Group)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BloodGroupOption.entries.forEach { bg ->
                        val selected = bloodGroup == bg.label
                        FilterChip(
                            selected = selected,
                            onClick = {
                                bloodGroup = if (selected) "" else bg.label
                            },
                            label = { Text(bg.label) }
                        )
                    }
                }

                if (!isSelfEditOnly) {
                    Text("ক্লাব পদবি / দায়িত্ব", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        designationPresets.forEach { preset ->
                            FilterChip(
                                selected = clubDesignation == preset,
                                onClick = { clubDesignation = preset },
                                label = { Text(preset) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = clubDesignation,
                        onValueChange = { clubDesignation = it },
                        label = { Text("পদবি (কাস্টম লিখতে পারেন)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = occupation,
                    onValueChange = { occupation = it },
                    label = { Text("পেশা / কর্মক্ষেত্র") },
                    placeholder = { Text("যেমন: প্রবাসী চাকরিজীবী, ব্যবসায়ী, ছাত্র") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("মোবাইল নম্বর") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("হোয়াটসঅ্যাপ নম্বর") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emergencyContact,
                    onValueChange = { emergencyContact = it },
                    label = { Text("জরুরি যোগাযোগ নম্বর (পরিবার)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateOfBirth,
                    onValueChange = { dateOfBirth = it },
                    label = { Text("জন্ম তারিখ (YYYY-MM-DD)") },
                    placeholder = { Text("যেমন: 1995-05-15") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("পূর্ণ ঠিকানা") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = village,
                        onValueChange = { village = it },
                        label = { Text("গ্রাম / এলাকা") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("দেশ / অবস্থান") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = joiningDate,
                    onValueChange = { if (!isSelfEditOnly) joiningDate = it },
                    enabled = !isSelfEditOnly,
                    label = { Text("যোগদানের তারিখ (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("অতিরিক্ত নোট") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        memberCode, fullName, type, status, village, country,
                        joiningDate, bloodGroup, clubDesignation, occupation, fatherOrSpouseName,
                        phone, whatsapp, emergencyContact, dateOfBirth, address, notes, photoAttachmentId
                    )
                },
                enabled = memberCode.trim().length >= 2 && fullName.trim().length >= 2
            ) {
                Text(if (existing == null) "সদস্য সংরক্ষণ" else "হালনাগাদ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MemberProfileDialog(
    member: ClubMember,
    state: ClubDashboardState,
    currencySymbol: String,
    canManage: Boolean,
    canDelete: Boolean,
    canEditProfile: Boolean,
    canViewFin: Boolean,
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
    val monthlyStatus = remember(state.memberDuesStatuses, member.id) {
        state.memberDuesStatuses.firstOrNull { it.member.id == member.id }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MemberAvatar(
                    fullName = member.fullName,
                    photoAttachmentId = member.photoAttachmentId,
                    viewModel = viewModel,
                    isExpatriate = member.typeEnum() == MembershipType.EXPATRIATE,
                    sizeDp = 58,
                    onClick = member.photoAttachmentId?.let { attId ->
                        { onViewAttachment(attId) }
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(member.fullName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        listOfNotNull(member.memberCode, member.clubDesignation.takeIf { it.isNotBlank() }, member.typeEnum().label).joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (member.bloodGroup.isNotBlank()) {
                        StatusPill("রক্তের গ্রুপ: ${member.bloodGroup}", RoseContainer, RoseError)
                    }
                    StatusPill(member.statusEnum().label, Emerald100, Emerald700)
                }

                if (member.fatherOrSpouseName.isNotBlank()) {
                    Text("পিতা / স্বামী: ${member.fatherOrSpouseName}", style = MaterialTheme.typography.bodySmall)
                }
                if (member.occupation.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Work, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("পেশা: ${member.occupation}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Public, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text("${member.village}, ${member.country} • যোগদান: ${member.joiningDate}", style = MaterialTheme.typography.bodySmall)
                }

                if (!member.photoAttachmentId.isNullOrBlank()) {
                    TextButton(onClick = { onViewAttachment(member.photoAttachmentId) }) {
                        Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("বড় প্রোফাইল ছবি দেখুন")
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("ব্যক্তিগত ও যোগাযোগের তথ্য", style = MaterialTheme.typography.labelLarge)
                        if (contactRestricted) {
                            Text("ব্যক্তিগত যোগাযোগের তথ্য শুধুমাত্র ক্লাব কর্মকর্তারা দেখতে পারবেন।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (privateContact == null) {
                            Text("কোনো ব্যক্তিগত যোগাযোগের তথ্য সংরক্ষিত নেই।", style = MaterialTheme.typography.bodySmall)
                        } else {
                            val c = privateContact!!
                            Text("মোবাইল: ${c.phone.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                            Text("হোয়াটসঅ্যাপ: ${c.whatsapp.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                            Text("জরুরি যোগাযোগ: ${c.emergencyContact.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                            if (c.dateOfBirth.isNotBlank()) Text("জন্ম তারিখ: ${c.dateOfBirth}", style = MaterialTheme.typography.bodySmall)
                            Text("ঠিকানা: ${c.address.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                            if (c.notes.isNotBlank()) Text("নোট: ${c.notes}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                if (canViewFin && monthlyStatus != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("মাসিক চাঁদার হিসাব (বাকি ও অগ্রিম)", style = MaterialTheme.typography.labelLarge)
                            Text("অবস্থা: ${monthlyStatus.standing.label}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            if (monthlyStatus.dueMonthKeys.isNotEmpty()) {
                                val dueLabels = monthlyStatus.dueMonthKeys.joinToString(", ") {
                                    MonthlyDuesCalculator.formatMonthLabel(it)
                                }
                                Text(
                                    "বাকি আছে: ${MonthlyDuesCalculator.toBanglaDigits(monthlyStatus.dueMonthKeys.size.toString())} মাস (${formatCurrency(monthlyStatus.dueAmount, currencySymbol)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = RoseError,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("বকেয়া মাসসমূহ: $dueLabels", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (monthlyStatus.advanceMonthKeys.isNotEmpty()) {
                                val advLabels = monthlyStatus.advanceMonthKeys.joinToString(", ") {
                                    MonthlyDuesCalculator.formatMonthLabel(it)
                                }
                                Text(
                                    "অগ্রিম পরিশোধিত: ${MonthlyDuesCalculator.toBanglaDigits(monthlyStatus.advanceMonthKeys.size.toString())} মাস (${formatCurrency(monthlyStatus.advanceAmount, currencySymbol)})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Emerald700,
                                    fontWeight = FontWeight.Bold
                                )
                                Text("অগ্রিম মাসসমূহ: $advLabels", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (monthlyStatus.dueMonthKeys.isEmpty() && monthlyStatus.advanceMonthKeys.isEmpty() && member.statusEnum() == MemberStatus.ACTIVE) {
                                Text("চলতি মাস পর্যন্ত সকল মাসিক চাঁদা হালনাগাদ রয়েছে।", style = MaterialTheme.typography.bodySmall, color = Emerald700)
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    "চাঁদা প্রদানের ইতিহাস (${formatCurrency(memberContributions.sumOf { it.amount }, currencySymbol)})",
                    style = MaterialTheme.typography.titleSmall
                )
                if (memberContributions.isEmpty()) {
                    Text("এই সদস্যের কোনো চাঁদার রেকর্ড নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    memberContributions.take(6).forEach { con ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${MonthlyDuesCalculator.formatMonthLabel(con.periodKey)} (${con.typeEnum().label})", style = MaterialTheme.typography.bodySmall)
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
                    "অনুদান ইতিহাস (${formatCurrency(memberDonations.sumOf { it.amount }, currencySymbol)})",
                    style = MaterialTheme.typography.titleSmall
                )
                if (memberDonations.isEmpty()) {
                    Text("এই সদস্যের কোনো অনুদানের রেকর্ড নেই।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                if (canDelete) {
                    if (!confirmDelete) {
                        TextButton(
                            onClick = { confirmDelete = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("সদস্য তালিকা থেকে সরান")
                        }
                    } else {
                        Button(
                            onClick = onDelete,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("মুছে ফেলা নিশ্চিত করুন (${member.memberCode})")
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (canEditProfile) {
                TextButton(onClick = onEdit) { Text(if (canManage) "প্রোফাইল সম্পাদনা" else "আমার প্রোফাইল সম্পাদনা") }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ করুন") }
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
