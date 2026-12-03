package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ExportManager
import com.example.data.ThemeMode
import com.example.model.ClubPermission
import com.example.model.ClubRole
import com.example.model.ClubUser
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchFieldBar
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    currentThemeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val user = state.currentUser
    val canManageUsers = user.hasPermission(ClubPermission.MANAGE_USERS) || user.roleEnum().isAdmin
    val canManageSettings = user.hasPermission(ClubPermission.MANAGE_SETTINGS) || user.roleEnum().isAdmin
    val isSuperAdmin = user.roleEnum() == ClubRole.SUPER_ADMIN

    var editingUser by remember { mutableStateOf<ClubUser?>(null) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var auditQuery by remember { mutableStateOf("") }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { json ->
                if (!json.isNullOrBlank()) {
                    viewModel.restoreFromBackupJson(json)
                }
            }
        }
    }

    val filteredLogs = remember(state.auditLogs, auditQuery) {
        val q = auditQuery.trim().lowercase()
        if (q.isEmpty()) state.auditLogs else state.auditLogs.filter {
            it.actorName.lowercase().contains(q) || it.action.lowercase().contains(q) || it.changesSummary.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Appearance & Access Link Card
        item {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Display Theme & Official Portal Link", style = MaterialTheme.typography.titleMedium)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = currentThemeMode == mode,
                                onClick = { onChangeThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Manikpur United Club & Probashi Sangha App")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Access Manikpur United Club & Probashi Sangha (MUCP) Portal:\n${state.config.officialInviteLink}"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share Official Club Link"))
                        },
                        modifier = Modifier.testTag("share_official_link_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share Official Access Link")
                    }
                }
            }
        }

        // 1b. GitHub APK & Repository Download Card
        item {
            val apkUrl = state.config.githubApkDownloadUrl.trim()
            val repoUrl = state.config.githubRepoUrl.trim()
            val primaryDownloadUrl = apkUrl.ifBlank { repoUrl }
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("GitHub APK & Source Download", style = MaterialTheme.typography.titleMedium)
                        }
                        if (canManageSettings) {
                            TextButton(
                                onClick = { showRulesDialog = true },
                                modifier = Modifier.testTag("configure_github_links_button")
                            ) {
                                Text(if (primaryDownloadUrl.isBlank()) "Set Link" else "Edit")
                            }
                        }
                    }

                    if (primaryDownloadUrl.isBlank()) {
                        Text(
                            text = if (canManageSettings) {
                                "No GitHub link set yet. Tap 'Set Link' to add your GitHub Repository or Releases APK URL so members can download updates directly."
                            } else {
                                "GitHub APK release link has not been configured by a Club Admin yet."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Download the latest verified Android APK or inspect the club repository on GitHub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { openHttpsUrl(context, primaryDownloadUrl) },
                                modifier = Modifier.testTag("download_github_apk_button")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Download APK (GitHub)")
                            }
                            if (repoUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { openHttpsUrl(context, repoUrl) },
                                    modifier = Modifier.testTag("open_github_repo_button")
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open GitHub Repo")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "MUCP Club APK Download (GitHub)")
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Download Manikpur United Club & Probashi Sangha (MUCP) App from GitHub:\n$primaryDownloadUrl"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share GitHub Download Link"))
                                },
                                modifier = Modifier.testTag("share_github_link_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share Link")
                            }
                        }
                    }
                }
            }
        }

        // 2. Approval Rules & Club Settings
        if (canManageSettings) {
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Rule, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Financial Approval Rules", style = MaterialTheme.typography.titleMedium)
                            }
                            Button(onClick = { showRulesDialog = true }, modifier = Modifier.testTag("edit_rules_button")) {
                                Text("Configure")
                            }
                        }
                        Text(
                            "Standard expenses require ${state.config.standardRequiredApprovals} officer approvals. Expenses >= ${state.config.currencySymbol}${state.config.highValueThreshold.toInt()} require ${state.config.highValueRequiredApprovals} approvals.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Receipt mandatory: ${if (state.config.requireReceiptForExpense) "Yes" else "Optional"} • Monthly fee default: ${state.config.currencySymbol}${state.config.monthlyFeeDefault.toInt()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Backup & Restore
            item {
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Cloud Backup & Restore", style = MaterialTheme.typography.titleMedium)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    ExportManager.buildBackupJsonFile(
                                        context = context,
                                        config = state.config,
                                        members = state.members,
                                        accounts = state.accounts,
                                        contributions = state.contributions,
                                        donations = state.donations,
                                        incomes = state.incomes,
                                        expenses = state.expenses,
                                        humanitarian = state.humanitarianCases,
                                        transfers = state.transfers
                                    ).onSuccess { file ->
                                        viewModel.logBackupExport("Exported JSON backup (${state.members.size} members, ${state.accounts.size} accounts)")
                                        ExportManager.shareFile(context, file, "application/json", "MUCP JSON Backup")
                                    }
                                },
                                modifier = Modifier.testTag("export_backup_button")
                            ) {
                                Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export JSON Backup")
                            }
                            if (isSuperAdmin) {
                                OutlinedButton(
                                    onClick = { restoreLauncher.launch(arrayOf("application/json", "text/*")) },
                                    modifier = Modifier.testTag("restore_backup_button")
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Restore JSON")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. User Accounts & Roles Matrix
        if (canManageUsers) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.ManageAccounts, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("User Accounts & Permissions (${state.allUsers.size})", style = MaterialTheme.typography.titleMedium)
                }
            }
            items(state.allUsers, key = { it.uid }) { u ->
                Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(u.displayName, style = MaterialTheme.typography.titleSmall)
                            Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(u.roleEnum().label, RoyalBlue100, RoyalBlue900)
                                StatusPill(
                                    label = if (u.active) "Active (${u.permissions.size} perms)" else "Suspended",
                                    containerColor = if (u.active) Emerald100 else RoseContainer,
                                    contentColor = if (u.active) Emerald700 else RoseError
                                )
                            }
                        }
                        OutlinedButton(onClick = { editingUser = u }) { Text("Edit") }
                    }
                }
            }
        }

        // 4. Immutable Audit Log Viewer
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Immutable Audit Trail (${filteredLogs.size})", style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            SearchFieldBar(auditQuery, { auditQuery = it }, "Filter audit logs by actor or action...", "audit_search_input")
        }
        if (filteredLogs.isEmpty()) {
            item {
                EmptyStateCard(Icons.Rounded.AdminPanelSettings, "No Audit Events", "Club audit events appear here automatically.")
            }
        } else {
            items(filteredLogs.take(60), key = { it.id }) { log ->
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(log.action, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("${log.actorName} • ${log.actorRole}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(log.changesSummary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }

    editingUser?.let { target ->
        EditUserPermissionsDialog(
            target = target,
            onDismiss = { editingUser = null },
            onSave = { role, perms, active ->
                viewModel.updateUserRoleAndPermissions(target, role, perms, active)
                editingUser = null
            }
        )
    }

    if (showRulesDialog) {
        EditClubRulesDialog(
            state = state,
            onDismiss = { showRulesDialog = false },
            onSave = { sym, stdReq, highThresh, highReq, reqReceipt, mFee, aFee, link, ghRepo, ghApk ->
                viewModel.updateClubConfig(sym, stdReq, highThresh, highReq, reqReceipt, mFee, aFee, link, ghRepo, ghApk)
                showRulesDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditUserPermissionsDialog(
    target: ClubUser,
    onDismiss: () -> Unit,
    onSave: (ClubRole, List<String>, Boolean) -> Unit
) {
    var role by remember(target) { mutableStateOf(target.roleEnum()) }
    var active by remember(target) { mutableStateOf(target.active) }
    var selectedPerms by remember(target) { mutableStateOf(target.permissions.toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${target.displayName}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Account Active", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Text("Role (tap to apply default permissions)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ClubRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = {
                                role = r
                                selectedPerms = r.defaultPermissions().toSet()
                            },
                            label = { Text(r.label) }
                        )
                    }
                }
                HorizontalDivider()
                Text("Configurable Permissions", style = MaterialTheme.typography.labelMedium)
                ClubPermission.entries.forEach { p ->
                    val checked = p.key in selectedPerms
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                selectedPerms = if (isChecked) selectedPerms + p.key else selectedPerms - p.key
                            }
                        )
                        Text(p.label, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(role, selectedPerms.toList(), active) }) { Text("Save Permissions") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditClubRulesDialog(
    state: ClubDashboardState,
    onDismiss: () -> Unit,
    onSave: (String, Long, Double, Long, Boolean, Double, Double, String, String, String) -> Unit
) {
    val cfg = state.config
    var currency by remember { mutableStateOf(cfg.currencySymbol) }
    var stdReq by remember { mutableStateOf(cfg.standardRequiredApprovals.toString()) }
    var highThresh by remember { mutableStateOf(cfg.highValueThreshold.toInt().toString()) }
    var highReq by remember { mutableStateOf(cfg.highValueRequiredApprovals.toString()) }
    var reqReceipt by remember { mutableStateOf(cfg.requireReceiptForExpense) }
    var monthlyFee by remember { mutableStateOf(cfg.monthlyFeeDefault.toInt().toString()) }
    var annualFee by remember { mutableStateOf(cfg.annualFeeDefault.toInt().toString()) }
    var link by remember { mutableStateOf(cfg.officialInviteLink) }
    var githubRepoUrl by remember { mutableStateOf(cfg.githubRepoUrl) }
    var githubApkUrl by remember { mutableStateOf(cfg.githubApkDownloadUrl) }

    val repoValid = githubRepoUrl.isBlank() || githubRepoUrl.trim().startsWith("https://")
    val apkValid = githubApkUrl.isBlank() || githubApkUrl.trim().startsWith("https://")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Approval & Distribution Rules") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency Symbol") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = stdReq,
                    onValueChange = { stdReq = it },
                    label = { Text("Standard Required Officer Approvals") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = highThresh,
                    onValueChange = { highThresh = it },
                    label = { Text("High-Value Threshold") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = highReq,
                    onValueChange = { highReq = it },
                    label = { Text("High-Value Required Approvals") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Require Receipt Image for Expenses", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = reqReceipt, onCheckedChange = { reqReceipt = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyFee,
                        onValueChange = { monthlyFee = it },
                        label = { Text("Default Monthly Fee") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = annualFee,
                        onValueChange = { annualFee = it },
                        label = { Text("Default Annual Fee") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = link, onValueChange = { link = it }, label = { Text("Official Portal Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = githubRepoUrl,
                    onValueChange = { githubRepoUrl = it },
                    label = { Text("GitHub Repository URL") },
                    placeholder = { Text("https://github.com/org/mucp-club") },
                    isError = !repoValid,
                    supportingText = if (!repoValid) {
                        { Text("Must start with https://") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = githubApkUrl,
                    onValueChange = { githubApkUrl = it },
                    label = { Text("GitHub APK / Releases Download URL") },
                    placeholder = { Text("https://github.com/org/mucp-club/releases/latest") },
                    isError = !apkValid,
                    supportingText = if (!apkValid) {
                        { Text("Must start with https://") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        currency,
                        stdReq.toLongOrNull() ?: 2L,
                        highThresh.toDoubleOrNull() ?: 10000.0,
                        highReq.toLongOrNull() ?: 3L,
                        reqReceipt,
                        monthlyFee.toDoubleOrNull() ?: 500.0,
                        annualFee.toDoubleOrNull() ?: 6000.0,
                        link,
                        githubRepoUrl,
                        githubApkUrl
                    )
                },
                enabled = repoValid && apkValid
            ) { Text("Save Rules") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun openHttpsUrl(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    if (!trimmed.startsWith("https://")) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
        context.startActivity(intent)
    }
}
