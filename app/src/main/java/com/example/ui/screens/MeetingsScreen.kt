package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.model.ClubMeeting
import com.example.model.ClubPermission
import com.example.ui.components.AttachmentChipButton
import com.example.ui.components.AttachmentPickerRow
import com.example.ui.components.AttachmentViewerDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeetingsScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canManage = state.currentUser.roleEnum().isOfficer || state.currentUser.hasPermission(ClubPermission.MANAGE_MEMBERS)
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val nowTime = remember { SimpleDateFormat("HH:mm", Locale.US).format(Date()) }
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

    val activeAudioMeeting = remember(state.meetings, today) {
        state.meetings.firstOrNull { !extractAudioLink(it).isNullOrBlank() && it.meetingDate >= today }
            ?: state.meetings.firstOrNull { !extractAudioLink(it).isNullOrBlank() }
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
                            Text("নোটিশ, আলোচ্যসূচি, কার্যবিবরণী, উপস্থিতি ও অডিও মিটিং", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

        // International & Local Live Audio Meeting Card
        item {
            val activeLink = activeAudioMeeting?.let { extractAudioLink(it) }
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = RoyalBlue900)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("দেশ-বিদেশ থেকে লাইভ অডিও মিটিং", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "বাংলাদেশ ও প্রবাসের সকল সদস্য একই লিংক থেকে একসাথে ভয়েস/অডিও মিটিংয়ে যুক্ত হতে পারবেন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (activeAudioMeeting != null && !activeLink.isNullOrBlank()) {
                        Surface(color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(activeAudioMeeting.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${activeAudioMeeting.meetingDate} • সময় ${activeAudioMeeting.meetingTime}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { openMeetingUrl(context, activeLink) },
                                colors = ButtonDefaults.buttonColors(containerColor = Emerald600),
                                modifier = Modifier.testTag("join_live_audio_meeting_button")
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("অডিও মিটিংয়ে যোগ দিন")
                            }
                            OutlinedButton(
                                onClick = { shareMeetingLink(context, activeAudioMeeting.title, activeLink) }
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("লিংক শেয়ার")
                            }
                        }
                    }

                    if (canManage) {
                        OutlinedButton(
                            onClick = {
                                val roomUrl = generateAudioRoomUrl()
                                viewModel.saveMeeting(
                                    existing = null,
                                    title = "ক্লাব লাইভ অডিও মিটিং",
                                    meetingDate = today,
                                    meetingTime = nowTime,
                                    location = "দেশ ও প্রবাস অনলাইন অডিও রুম",
                                    agenda = "দেশ ও বিদেশের সদস্যদের সাথে ক্লাব কার্যক্রম ও সিদ্ধান্ত আলোচনা",
                                    minutes = "",
                                    decisions = "",
                                    noticeText = "সবাইকে সরাসরি অডিও মিটিংয়ে যোগ দেওয়ার অনুরোধ করা হচ্ছে।",
                                    attendeeNames = listOf(state.currentUser.displayName),
                                    audioMeetingLink = roomUrl,
                                    attachmentId = null
                                )
                                openMeetingUrl(context, roomUrl)
                            },
                            modifier = Modifier.testTag("start_instant_audio_meeting_button")
                        ) {
                            Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("তাৎক্ষণিক অডিও মিটিং শুরু করুন")
                        }
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Event,
                    title = "কোনো মিটিং পাওয়া যায়নি",
                    message = "কমিটির মিটিং নির্ধারণ করুন, অডিও রুম লিংক দিন এবং গৃহীত সিদ্ধান্ত সংরক্ষণ করুন।"
                )
            }
        } else {
            items(filtered, key = { it.id }) { m ->
                val isUpcoming = m.meetingDate >= today
                val audioLink = extractAudioLink(m)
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

                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(
                                label = if (isUpcoming) "আসন্ন" else "সম্পন্ন",
                                containerColor = if (isUpcoming) RoyalBlue100 else Emerald100,
                                contentColor = if (isUpcoming) RoyalBlue900 else Emerald700
                            )
                            StatusPill("${m.attendeeCount} জন উপস্থিত", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                            if (!audioLink.isNullOrBlank()) {
                                StatusPill("অডিও রুম যুক্ত", Emerald100, Emerald700)
                            }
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

                        if (!audioLink.isNullOrBlank()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { openMeetingUrl(context, audioLink) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Emerald600)
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("অডিও মিটিংয়ে যোগ দিন")
                                }
                                OutlinedButton(
                                    onClick = { shareMeetingLink(context, m.title, audioLink) }
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("লিংক শেয়ার")
                                }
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
    var audioMeetingLink by remember(existing) { mutableStateOf(existing?.audioMeetingLink ?: "") }
    var noticeText by remember(existing) { mutableStateOf(existing?.noticeText ?: "") }
    var agenda by remember(existing) { mutableStateOf(existing?.agenda ?: "") }
    var minutes by remember(existing) { mutableStateOf(existing?.minutes ?: "") }
    var decisions by remember(existing) { mutableStateOf(existing?.decisions ?: "") }
    var selectedAttendees by remember(existing) { mutableStateOf(existing?.attendeeNames?.toSet() ?: emptySet()) }
    var attachmentId by remember(existing) { mutableStateOf(existing?.attachmentId) }

    val linkValid = audioMeetingLink.isBlank() || audioMeetingLink.trim().startsWith("https://")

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
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("স্থান / মাধ্যম *") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                OutlinedTextField(
                    value = audioMeetingLink,
                    onValueChange = { audioMeetingLink = it },
                    label = { Text("অডিও / অনলাইন মিটিং লিংক (ঐচ্ছিক)") },
                    placeholder = { Text("https://meet.jit.si/... বা Google Meet লিংক") },
                    isError = !linkValid,
                    supportingText = if (!linkValid) {
                        { Text("লিংক অবশ্যই https:// দিয়ে শুরু হতে হবে") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { audioMeetingLink = generateAudioRoomUrl() }
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ফ্রি অডিও রুম লিংক তৈরি করুন")
                }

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
                        audioMeetingLink = audioMeetingLink,
                        attachmentId = attachmentId
                    )
                    onDismiss()
                },
                enabled = title.trim().length >= 2 && location.trim().length >= 2 && linkValid
            ) { Text(if (existing == null) "মিটিং সংরক্ষণ" else "হালনাগাদ করুন") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}

private fun generateAudioRoomUrl(): String {
    val suffix = UUID.randomUUID().toString().replace("-", "").take(8)
    return "https://meet.jit.si/mucp-manikpur-$suffix#config.startAudioOnly=true&config.startWithVideoMuted=true"
}

private fun extractAudioLink(meeting: ClubMeeting): String? {
    val direct = meeting.audioMeetingLink?.trim()
    if (!direct.isNullOrBlank() && direct.startsWith("https://")) return direct
    val match = Regex("https://\\S+").find(meeting.location)
    return match?.value
}

private fun openMeetingUrl(context: Context, rawUrl: String) {
    val trimmed = rawUrl.trim()
    if (!trimmed.startsWith("https://")) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
        context.startActivity(intent)
    }
}

private fun shareMeetingLink(context: Context, title: String, link: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "MUCP অডিও মিটিং: $title")
        putExtra(
            Intent.EXTRA_TEXT,
            "মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘ (MUCP) - $title\nঅডিও মিটিংয়ে যুক্ত হতে নিচের লিংকে ট্যাপ করুন:\n$link"
        )
    }
    context.startActivity(Intent.createChooser(intent, "মিটিং লিংক শেয়ার করুন"))
}
