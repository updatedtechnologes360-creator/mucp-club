package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ClubPermission
import com.example.model.ClubRole
import com.example.model.ClubUser
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue700
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel

private const val BOOTSTRAPPED_SUPER_ADMIN_EMAIL = "mohammad.taleb.055@gmail.com"

private enum class UserPartitionFilter(val label: String) {
    ALL("সকল"),
    FINANCE("অর্থ ও হিসাব"),
    ADMIN("প্রশাসন"),
    GENERAL("সাধারণ সদস্য"),
    SUSPENDED("স্থগিত")
}

private data class PermissionCategoryGroup(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val permissions: List<ClubPermission>
)

private val permissionGroups = listOf(
    PermissionCategoryGroup(
        title = "১. আয়-ব্যয় ও আর্থিক অ্যাক্সেস",
        subtitle = "অর্থ সম্পাদক ও হিসাবরক্ষকের আয়-ব্যয় এন্ট্রি ও অনুমোদন",
        icon = Icons.Rounded.AccountBalanceWallet,
        permissions = listOf(
            ClubPermission.VIEW_FINANCIALS,
            ClubPermission.ADD_INCOME,
            ClubPermission.ADD_EXPENSE,
            ClubPermission.APPROVE_EXPENSE
        )
    ),
    PermissionCategoryGroup(
        title = "২. সদস্য ও রেকর্ড পরিচালনা",
        subtitle = "সদস্য যোগ, সম্পাদনা ও ডিলিট পার্টিশন",
        icon = Icons.Rounded.Groups,
        permissions = listOf(
            ClubPermission.VIEW_DASHBOARD,
            ClubPermission.MANAGE_MEMBERS,
            ClubPermission.EDIT_RECORDS,
            ClubPermission.DELETE_RECORDS
        )
    ),
    PermissionCategoryGroup(
        title = "৩. রিপোর্ট ও ক্লাব প্রশাসন",
        subtitle = "রিপোর্ট প্রিন্ট, ইউজার পারমিশন ও সেটিংস",
        icon = Icons.Rounded.AdminPanelSettings,
        permissions = listOf(
            ClubPermission.VIEW_REPORTS,
            ClubPermission.EXPORT_REPORTS,
            ClubPermission.MANAGE_USERS,
            ClubPermission.MANAGE_SETTINGS
        )
    )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionsScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    modifier: Modifier = Modifier
) {
    val currentUser = state.currentUser
    val canManageUsers = currentUser.roleEnum() == ClubRole.SUPER_ADMIN ||
        currentUser.roleEnum().isAdmin ||
        currentUser.hasPermission(ClubPermission.MANAGE_USERS)

    if (!canManageUsers) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            EmptyStateCard(
                icon = Icons.Rounded.Lock,
                title = "সুপার অ্যাডমিন অ্যাক্সেস প্রয়োজন",
                message = "শুধুমাত্র সুপার অ্যাডমিন বা পারমিশন পরিচালনার দায়িত্বপ্রাপ্ত কর্মকর্তা কে কোন পার্টিশন পাবেন তা নির্ধারণ করতে পারবেন।"
            )
        }
        return
    }

    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(UserPartitionFilter.ALL) }
    var editingUser by remember { mutableStateOf<ClubUser?>(null) }

    val filteredUsers = remember(state.allUsers, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        state.allUsers
            .filter { u ->
                val role = u.roleEnum()
                val matchesFilter = when (filter) {
                    UserPartitionFilter.ALL -> true
                    UserPartitionFilter.FINANCE -> role in listOf(
                        ClubRole.LOCAL_FINANCE_SECRETARY,
                        ClubRole.EXPATRIATE_FINANCE_SECRETARY,
                        ClubRole.ACCOUNTANT
                    ) || u.hasPermission(ClubPermission.ADD_INCOME) || u.hasPermission(ClubPermission.ADD_EXPENSE)
                    UserPartitionFilter.ADMIN -> role.isAdmin || u.hasPermission(ClubPermission.MANAGE_USERS)
                    UserPartitionFilter.GENERAL -> role == ClubRole.GENERAL_MEMBER
                    UserPartitionFilter.SUSPENDED -> !u.active
                }
                val matchesSearch = q.isEmpty() ||
                    u.displayName.lowercase().contains(q) ||
                    u.email.lowercase().contains(q) ||
                    role.label.lowercase().contains(q)
                matchesFilter && matchesSearch
            }
            .sortedWith(
                compareByDescending<ClubUser> { it.roleEnum() == ClubRole.SUPER_ADMIN }
                    .thenByDescending { it.roleEnum().isAdmin }
                    .thenByDescending { it.roleEnum().isOfficer }
                    .thenBy { it.displayName.lowercase() }
            )
    }

    val activeCount = remember(state.allUsers) { state.allUsers.count { it.active } }
    val financeCount = remember(state.allUsers) {
        state.allUsers.count {
            it.active && (it.hasPermission(ClubPermission.ADD_INCOME) || it.hasPermission(ClubPermission.ADD_EXPENSE))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    RoyalBlue700.copy(alpha = 0.14f),
                                    Emerald700.copy(alpha = 0.06f)
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoyalBlue100,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = RoyalBlue900
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("সুপার অ্যাডমিন পারমিশন কন্ট্রোল", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "কাকে কোন বিভাগ বা পার্টিশনের অ্যাক্সেস দেবেন এখান থেকে নির্ধারণ করুন — যেমন অর্থ সম্পাদককে আয়-ব্যয় ও অনুমোদনের অ্যাক্সেস।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("মোট ইউজার: ${state.allUsers.size}", RoyalBlue100, RoyalBlue900)
                        StatusPill("সক্রিয়: $activeCount", Emerald100, Emerald700)
                        StatusPill("আয়-ব্যয় অ্যাক্সেস: $financeCount", GoldContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
            }
        }

        item {
            SearchFieldBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "নাম, ইমেইল বা পদবি দিয়ে ব্যবহারকারী খুঁজুন...",
                testTag = "permissions_search_input"
            )
        }

        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                UserPartitionFilter.entries.forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label) }
                    )
                }
            }
        }

        if (filteredUsers.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ManageAccounts,
                    title = "কোনো ব্যবহারকারী পাওয়া যায়নি",
                    message = "অনুসন্ধানের শব্দ বা ফিল্টার পরিবর্তন করে আবার চেষ্টা করুন।"
                )
            }
        } else {
            items(filteredUsers, key = { it.uid }) { target ->
                UserPermissionSummaryCard(
                    target = target,
                    isSelf = target.uid == currentUser.uid,
                    onEditClick = { editingUser = target }
                )
            }
        }
    }

    editingUser?.let { target ->
        ManageUserPartitionDialog(
            target = target,
            currentActor = currentUser,
            onDismiss = { editingUser = null },
            onSave = { role, perms, active ->
                viewModel.updateUserRoleAndPermissions(target, role, perms, active)
                editingUser = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserPermissionSummaryCard(
    target: ClubUser,
    isSelf: Boolean,
    onEditClick: () -> Unit
) {
    val role = target.roleEnum()
    val effectivePerms = remember(target) {
        if (role == ClubRole.SUPER_ADMIN) ClubPermission.entries.map { it.key }.toSet()
        else target.permissions.toSet()
    }
    val partitionBadges = remember(effectivePerms) {
        buildList {
            if (ClubPermission.ADD_INCOME.key in effectivePerms) add("আয় যোগ")
            if (ClubPermission.ADD_EXPENSE.key in effectivePerms) add("ব্যয় যোগ")
            if (ClubPermission.APPROVE_EXPENSE.key in effectivePerms) add("ব্যয় অনুমোদন")
            if (ClubPermission.MANAGE_MEMBERS.key in effectivePerms) add("সদস্য পরিচালনা")
            if (ClubPermission.DELETE_RECORDS.key in effectivePerms) add("সদস্য/রেকর্ড ডিলিট")
            if (ClubPermission.VIEW_REPORTS.key in effectivePerms) add("রিপোর্ট")
            if (ClubPermission.MANAGE_USERS.key in effectivePerms) add("পারমিশন নিয়ন্ত্রণ")
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("permission_user_card_${target.uid}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (role == ClubRole.SUPER_ADMIN) RoyalBlue700 else RoyalBlue100,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = target.displayName.trim().take(1).uppercase().ifBlank { "U" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (role == ClubRole.SUPER_ADMIN) MaterialTheme.colorScheme.onPrimary else RoyalBlue900
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(target.displayName, style = MaterialTheme.typography.titleMedium)
                        if (isSelf) {
                            StatusPill("আপনি", Emerald100, Emerald700)
                        }
                    }
                    Text(
                        target.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_permissions_${target.uid}"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("পারমিশন দিন")
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(role.label, RoyalBlue100, RoyalBlue900)
                StatusPill(
                    label = if (target.active) "সক্রিয় (${effectivePerms.size}টি অনুমতি)" else "স্থগিত",
                    containerColor = if (target.active) Emerald100 else RoseContainer,
                    contentColor = if (target.active) Emerald700 else RoseError
                )
            }

            if (partitionBadges.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    partitionBadges.forEach { badge ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    "শুধুমাত্র সাধারণ সদস্য ড্যাশবোর্ড অ্যাক্সেস রয়েছে",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ManageUserPartitionDialog(
    target: ClubUser,
    currentActor: ClubUser,
    onDismiss: () -> Unit,
    onSave: (ClubRole, List<String>, Boolean) -> Unit
) {
    val isBootstrappedOwner = target.email.equals(BOOTSTRAPPED_SUPER_ADMIN_EMAIL, ignoreCase = true)
    val isSelfSuperAdmin = target.uid == currentActor.uid && currentActor.roleEnum() == ClubRole.SUPER_ADMIN
    val lockCriticalAdminControls = isBootstrappedOwner || isSelfSuperAdmin

    var role by remember(target) { mutableStateOf(target.roleEnum()) }
    var active by remember(target) { mutableStateOf(target.active) }
    var selectedPerms by remember(target) {
        mutableStateOf(
            if (target.roleEnum() == ClubRole.SUPER_ADMIN) {
                ClubPermission.entries.map { it.key }.toSet()
            } else {
                target.permissions.toSet()
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(target.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        target.email,
                        style = MaterialTheme.typography.labelSmall,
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অ্যাকাউন্ট সক্রিয়", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (lockCriticalAdminControls) "প্রধান সুপার অ্যাডমিন অ্যাকাউন্ট নিষ্ক্রিয় করা যাবে না"
                                else "বন্ধ করলে এই ইউজার লগইন করে তথ্য দেখতে পারবেন না",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = active,
                            enabled = !lockCriticalAdminControls,
                            onCheckedChange = { active = it }
                        )
                    }
                }

                Text("১ ক্লিকে পার্টিশন প্যাক (দ্রুত সেটআপ)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        enabled = !lockCriticalAdminControls,
                        onClick = {
                            if (role !in listOf(ClubRole.LOCAL_FINANCE_SECRETARY, ClubRole.EXPATRIATE_FINANCE_SECRETARY, ClubRole.ACCOUNTANT)) {
                                role = ClubRole.LOCAL_FINANCE_SECRETARY
                            }
                            selectedPerms = role.defaultPermissions().toSet()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("preset_finance_bundle")
                    ) {
                        Text("অর্থ সম্পাদক (আয়+ব্যয়+অনুমোদন)")
                    }
                    OutlinedButton(
                        enabled = !lockCriticalAdminControls,
                        onClick = {
                            if (role == ClubRole.GENERAL_MEMBER) {
                                role = ClubRole.ACCOUNTANT
                            }
                            selectedPerms = setOf(
                                ClubPermission.VIEW_DASHBOARD.key,
                                ClubPermission.VIEW_FINANCIALS.key,
                                ClubPermission.ADD_INCOME.key,
                                ClubPermission.VIEW_REPORTS.key
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("preset_income_only_bundle")
                    ) {
                        Text("শুধু আয় ও চাঁদা আদায়")
                    }
                    OutlinedButton(
                        enabled = !lockCriticalAdminControls,
                        onClick = {
                            if (role == ClubRole.GENERAL_MEMBER) {
                                role = ClubRole.SUPERVISOR
                            }
                            selectedPerms = setOf(
                                ClubPermission.VIEW_DASHBOARD.key,
                                ClubPermission.MANAGE_MEMBERS.key,
                                ClubPermission.EDIT_RECORDS.key,
                                ClubPermission.DELETE_RECORDS.key,
                                ClubPermission.VIEW_REPORTS.key
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("preset_member_admin_bundle")
                    ) {
                        Text("সদস্য যোগ ও ডিলিট")
                    }
                    OutlinedButton(
                        enabled = !lockCriticalAdminControls,
                        onClick = {
                            role = ClubRole.GENERAL_MEMBER
                            selectedPerms = ClubRole.GENERAL_MEMBER.defaultPermissions().toSet()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("preset_general_member_bundle")
                    ) {
                        Text("সাধারণ সদস্য")
                    }
                }

                HorizontalDivider()

                Text("ক্লাব পদবি / রোল", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClubRole.entries.forEach { r ->
                        val chipEnabled = !lockCriticalAdminControls || r == ClubRole.SUPER_ADMIN
                        FilterChip(
                            selected = role == r,
                            enabled = chipEnabled,
                            onClick = {
                                role = r
                                selectedPerms = r.defaultPermissions().toSet()
                            },
                            label = { Text(r.label) }
                        )
                    }
                }

                HorizontalDivider()

                Text("বিভাগীয় পারমিশন (আলাদাভাবে চালু/বন্ধ করুন)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                if (role == ClubRole.SUPER_ADMIN) {
                    Text(
                        "সুপার অ্যাডমিন পদবিতে ক্লাবের সকল পার্টিশনের পূর্ণ অ্যাক্সেস স্বয়ংক্রিয়ভাবে চালু থাকে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                permissionGroups.forEach { group ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(group.icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(group.title, style = MaterialTheme.typography.titleSmall)
                                    Text(group.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            group.permissions.forEach { perm ->
                                val isChecked = role == ClubRole.SUPER_ADMIN || perm.key in selectedPerms
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = perm.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Switch(
                                        checked = isChecked,
                                        enabled = role != ClubRole.SUPER_ADMIN,
                                        onCheckedChange = { checked ->
                                            selectedPerms = if (checked) selectedPerms + perm.key else selectedPerms - perm.key
                                        },
                                        modifier = Modifier.testTag("perm_switch_${perm.key}")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalPerms = if (role == ClubRole.SUPER_ADMIN) {
                        ClubPermission.entries.map { it.key }
                    } else {
                        selectedPerms.toList()
                    }
                    onSave(role, finalPerms, if (lockCriticalAdminControls) true else active)
                },
                modifier = Modifier.testTag("save_permissions_button")
            ) {
                Text("পারমিশন সংরক্ষণ করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("বাতিল")
            }
        }
    )
}
