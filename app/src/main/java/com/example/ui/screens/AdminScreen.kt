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
                        Text("থিম ও অফিসিয়াল পোর্টাল লিংক", style = MaterialTheme.typography.titleMedium)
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
                                putExtra(Intent.EXTRA_SUBJECT, "মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘ অ্যাপ")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘ (MUCP) পোর্টাল লিংক:\n${state.config.officialInviteLink}"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "অফিসিয়াল ক্লাব লিংক শেয়ার করুন"))
                        },
                        modifier = Modifier.testTag("share_official_link_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("অফিসিয়াল লিংক শেয়ার করুন")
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
                            Text("গিটহাব APK ও সোর্স ডাউনলোড", style = MaterialTheme.typography.titleMedium)
                        }
                        if (canManageSettings) {
                            TextButton(
                                onClick = { showRulesDialog = true },
                                modifier = Modifier.testTag("configure_github_links_button")
                            ) {
                                Text(if (primaryDownloadUrl.isBlank()) "লিংক সেট করুন" else "সম্পাদনা")
                            }
                        }
                    }

                    if (primaryDownloadUrl.isBlank()) {
                        Text(
                            text = if (canManageSettings) {
                                "এখনো কোনো গিটহাব লিংক সেট করা হয়নি। 'লিংক সেট করুন' বাটনে ট্যাপ করে গিটহাব রিপোজিটরি বা APK রিলিজ লিংক যোগ করুন।"
                            } else {
                                "ক্লাব অ্যাডমিন এখনো গিটহাব APK ডাউনলোড লিংক সেট করেননি।"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "গিটহাব থেকে সর্বশেষ ভেরিফাইড Android APK ডাউনলোড বা রিপোজিটরি দেখুন।",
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
                                Text("APK ডাউনলোড (গিটহাব)")
                            }
                            if (repoUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = { openHttpsUrl(context, repoUrl) },
                                    modifier = Modifier.testTag("open_github_repo_button")
                                ) {
                                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("গিটহাব রিপোজিটরি")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "MUCP Club APK ডাউনলোড (গিটহাব)")
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘ (MUCP) অ্যাপ ডাউনলোড করুন:\n$primaryDownloadUrl"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "গিটহাব ডাউনলোড লিংক শেয়ার"))
                                },
                                modifier = Modifier.testTag("share_github_link_button")
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("লিংক শেয়ার")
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
                                Text("আর্থিক অনুমোদনের নিয়মাবলি", style = MaterialTheme.typography.titleMedium)
                            }
                            Button(onClick = { showRulesDialog = true }, modifier = Modifier.testTag("edit_rules_button")) {
                                Text("সেটিংস")
                            }
                        }
                        Text(
                            "সাধারণ ব্যয়ের জন্য ${state.config.standardRequiredApprovals} জন কর্মকর্তার অনুমোদন প্রয়োজন। ${state.config.currencySymbol}${state.config.highValueThreshold.toInt()} বা তার বেশি ব্যয়ে ${state.config.highValueRequiredApprovals} জন অনুমোদনকারী প্রয়োজন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "রশিদ ছবি বাধ্যতামূলক: ${if (state.config.requireReceiptForExpense) "হ্যাঁ" else "ঐচ্ছিক"} • ডিফল্ট মাসিক চাঁদা: ${state.config.currencySymbol}${state.config.monthlyFeeDefault.toInt()}",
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
                            Text("ক্লাউড ব্যাকআপ ও রিস্টোর", style = MaterialTheme.typography.titleMedium)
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
                                        viewModel.logBackupExport("JSON ব্যাকআপ এক্সপোর্ট (${state.members.size} সদস্য, ${state.accounts.size} অ্যাকাউন্ট)")
                                        ExportManager.shareFile(context, file, "application/json", "MUCP JSON ব্যাকআপ")
                                    }
                                },
                                modifier = Modifier.testTag("export_backup_button")
                            ) {
                                Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("JSON ব্যাকআপ ডাউনলোড")
                            }
                            if (isSuperAdmin) {
                                OutlinedButton(
                                    onClick = { restoreLauncher.launch(arrayOf("application/json", "text/*")) },
                                    modifier = Modifier.testTag("restore_backup_button")
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("JSON রিস্টোর")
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
                    Text("ব্যবহারকারী ও অনুমতি তালিকা (${state.allUsers.size})", style = MaterialTheme.typography.titleMedium)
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
                                    label = if (u.active) "সক্রিয় (${u.permissions.size}টি অনুমতি)" else "স্থগিত",
                                    containerColor = if (u.active) Emerald100 else RoseContainer,
                                    contentColor = if (u.active) Emerald700 else RoseError
                                )
                            }
                        }
                        OutlinedButton(onClick = { editingUser = u }) { Text("সম্পাদনা") }
                    }
                }
            }
        }

        // 4. Immutable Audit Log Viewer
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.History, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("অপরিবর্তনীয় অডিট লগ (${filteredLogs.size})", style = MaterialTheme.typography.titleMedium)
            }
        }
        item {
            SearchFieldBar(auditQuery, { auditQuery = it }, "ব্যবহারকারী বা কার্যক্রম দিয়ে খুঁজুন...", "audit_search_input")
        }
        if (filteredLogs.isEmpty()) {
            item {
                EmptyStateCard(Icons.Rounded.AdminPanelSettings, "কোনো অডিট লগ নেই", "ক্লাবের সকল কার্যক্রমের লগ এখানে স্বয়ংক্রিয়ভাবে সংরক্ষিত হয়।")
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
        title = { Text("অনুমতি পরিচালনা: ${target.displayName}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("অ্যাকাউন্ট সক্রিয়", style = MaterialTheme.typography.titleSmall)
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                Text("পদবি (ট্যাপ করলে ডিফল্ট অনুমতি সেট হবে)", style = MaterialTheme.typography.labelMedium)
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
                Text("কাস্টম অনুমতিসমূহ", style = MaterialTheme.typography.labelMedium)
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
            Button(onClick = { onSave(role, selectedPerms.toList(), active) }) { Text("অনুমতি সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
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
        title = { Text("অনুমোদন ও বিতরণ নিয়ম সেটিংস") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("মুদ্রার চিহ্ন") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = stdReq,
                    onValueChange = { stdReq = it },
                    label = { Text("সাধারণ ব্যয়ে প্রয়োজনীয় অনুমোদন সংখ্যা") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = highThresh,
                    onValueChange = { highThresh = it },
                    label = { Text("বড় অঙ্কের সীমা") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = highReq,
                    onValueChange = { highReq = it },
                    label = { Text("বড় ব্যয়ে প্রয়োজনীয় অনুমোদন সংখ্যা") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ব্যয়ের ক্ষেত্রে রশিদ ছবি বাধ্যতামূলক", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = reqReceipt, onCheckedChange = { reqReceipt = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyFee,
                        onValueChange = { monthlyFee = it },
                        label = { Text("ডিফল্ট মাসিক চাঁদা") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = annualFee,
                        onValueChange = { annualFee = it },
                        label = { Text("ডিফল্ট বার্ষিক ফি") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = link, onValueChange = { link = it }, label = { Text("অফিসিয়াল পোর্টাল লিংক") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = githubRepoUrl,
                    onValueChange = { githubRepoUrl = it },
                    label = { Text("গিটহাব রিপোজিটরি URL") },
                    placeholder = { Text("https://github.com/org/mucp-club") },
                    isError = !repoValid,
                    supportingText = if (!repoValid) {
                        { Text("অবশ্যই https:// দিয়ে শুরু হতে হবে") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = githubApkUrl,
                    onValueChange = { githubApkUrl = it },
                    label = { Text("গিটহাব APK / রিলিজ ডাউনলোড URL") },
                    placeholder = { Text("https://github.com/org/mucp-club/releases/latest") },
                    isError = !apkValid,
                    supportingText = if (!apkValid) {
                        { Text("অবশ্যই https:// দিয়ে শুরু হতে হবে") }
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
            ) { Text("নিয়ম সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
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
