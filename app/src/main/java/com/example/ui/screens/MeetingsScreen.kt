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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.ClubMeeting
import com.example.model.ClubPermission
import com.example.ui.components.AttachmentChipButton
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.components.AttachmentViewerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeetingsScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    modifier: Modifier = Modifier
) {
    val canManage = state.currentUser.roleEnum().isOfficer || state.currentUser.hasPermission(ClubPermission.MANAGE_MEMBERS)
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var monthFilter by remember { mutableStateOf("") }
    var showUpcomingOnly by remember { mutableStateOf(false) }
    var editingMeeting by remember { mutableStateOf<ClubMeeting?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var viewingAttachmentId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(state.meetings, monthFilter, showUpcomingOnly) {
        state.meetings.filter { m ->
            val mOk = monthFilter.isBlank() || m.meetingDate.startsWith(monthFilter.trim())
            val upOk = !showUpcomingOnly || m.meetingDate >= today
            mOk && upOk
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
                            Text("মিটিং ও কার্যক্রমের ক্যালেন্ডার", style = MaterialTheme.typography.titleLarge)
                            Text("নোটিশ, আলোচ্যসূচি, কার্যবিবরণী, উপস্থিতি ও সিদ্ধান্ত", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (canManage) {
                            Button(
                                onClick = {
                                    editingMeeting = null
                                    showEditDialog = true
                                },
                                modifier = Modifier.testTag("add_meeting_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("নতুন মিটিং")
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = monthFilter,
                            onValueChange = { monthFilter = it },
                            label = { Text("মাস অনুযায়ী খুঁজুন (YYYY-MM)") },
                            leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = showUpcomingOnly,
                            onClick = { showUpcomingOnly = !showUpcomingOnly },
                            label = { Text("আসন্ন") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Event,
                    title = "কোনো মিটিং পাওয়া যায়নি",
                    message = "কমিটির মিটিং নির্ধারণ করুন, নোটিশ প্রকাশ করুন এবং গৃহীত সিদ্ধান্ত সংরক্ষণ করুন।"
                )
            }
        } else {
            items(filtered, key = { it.id }) { m ->
                val isUpcoming = m.meetingDate >= today
                Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.title, style = MaterialTheme.typography.titleMedium)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("${m.meetingDate} • সময় ${m.meetingTime} • ${m.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (canManage) {
                                IconButton(onClick = {
                                    editingMeeting = m
                                    showEditDialog = true
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "মিটিং সম্পাদনা")
                                }
                            }
                        }

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(
                                label = if (isUpcoming) "আসন্ন" else "সম্পন্ন",
                                containerColor = if (isUpcoming) RoyalBlue100 else Emerald100,
                                contentColor = if (isUpcoming) RoyalBlue900 else Emerald700
                            )
                            StatusPill("${m.attendeeCount} জন উপস্থিত", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        if (!m.noticeText.isNullOrBlank()) {
                            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text("অফিসিয়াল নোটিশ", style = MaterialTheme.typography.labelSmall)
                                    Text(m.noticeText, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        if (m.agenda.isNotBlank()) {
                            Text("আলোচ্যসূচি: ${m.agenda}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (!m.minutes.isNullOrBlank()) {
                            Text("কার্যবিবরণী: ${m.minutes}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!m.decisions.isNullOrBlank()) {
                            HorizontalDivider()
                            Text("গৃহীত সিদ্ধান্ত: ${m.decisions}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (m.attendeeNames.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("উপস্থিত: ${m.attendeeNames.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        AttachmentChipButton(m.attachmentId) { viewingAttachmentId = it }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        AddEditMeetingDialog(
            state = state,
            existing = editingMeeting,
            viewModel = viewModel,
            onDismiss = { showEditDialog = false }
        )
    }

    viewingAttachmentId?.let { attId ->
        AttachmentViewerDialog(attachmentId = attId, viewModel = viewModel, onDismiss = { viewingAttachmentId = null })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditMeetingDialog(
    state: ClubDashboardState,
    existing: ClubMeeting?,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var title by remember(existing) { mutableStateOf(existing?.title ?: "") }
    var date by remember(existing) { mutableStateOf(existing?.meetingDate?.ifBlank { today } ?: today) }
    var time by remember(existing) { mutableStateOf(existing?.meetingTime ?: "18:00") }
    var location by remember(existing) { mutableStateOf(existing?.location ?: "মানিকপুর ক্লাব অফিস / অনলাইন") }
    var noticeText by remember(existing) { mutableStateOf(existing?.noticeText ?: "") }
    var agenda by remember(existing) { mutableStateOf(existing?.agenda ?: "") }
    var minutes by remember(existing) { mutableStateOf(existing?.minutes ?: "") }
    var decisions by remember(existing) { mutableStateOf(existing?.decisions ?: "") }
    var selectedAttendees by remember(existing) { mutableStateOf(existing?.attendeeNames?.toSet() ?: emptySet()) }
    var attachmentId by remember(existing) { mutableStateOf(existing?.attachmentId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "নতুন মিটিং যোগ করুন" else "মিটিং হালনাগাদ করুন") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("মিটিংয়ের শিরোনাম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("তারিখ (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text("সময়") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("স্থান / অনলাইন লিংক *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = noticeText, onValueChange = { noticeText = it }, label = { Text("অফিসিয়াল নোটিশ") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = agenda, onValueChange = { agenda = it }, label = { Text("আলোচ্যসূচি") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = minutes, onValueChange = { minutes = it }, label = { Text("কার্যবিবরণী") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = decisions, onValueChange = { decisions = it }, label = { Text("গৃহীত সিদ্ধান্ত") }, modifier = Modifier.fillMaxWidth())

                if (state.members.isNotEmpty()) {
                    Text("উপস্থিতি (${selectedAttendees.size} জন নির্বাচিত)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.members.take(45).forEach { m ->
                            val picked = m.fullName in selectedAttendees
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedAttendees = if (picked) selectedAttendees - m.fullName else selectedAttendees + m.fullName
                                },
                                label = { Text(m.fullName) }
                            )
                        }
                    }
                }
                AttachmentPickerRow("MEETING_DOC", viewModel, attachmentId) { attachmentId = it }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.saveMeeting(
                        existing = existing,
                        title = title,
                        meetingDate = date,
                        meetingTime = time,
                        location = location,
                        agenda = agenda,
                        minutes = minutes,
                        decisions = decisions,
                        noticeText = noticeText,
                        attendeeNames = selectedAttendees.toList(),
                        attachmentId = attachmentId
                    )
                    onDismiss()
                },
                enabled = title.trim().length >= 2 && location.trim().length >= 2
            ) { Text(if (existing == null) "মিটিং সংরক্ষণ" else "হালনাগাদ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
