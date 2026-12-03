package com.example.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BloodGroupOption
import com.example.model.MembershipType
import com.example.ui.components.ProfilePhotoPickerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald700
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.ClubViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemberRegistrationScreen(
    state: ClubDashboardState,
    viewModel: ClubViewModel,
    busy: Boolean,
    canSkip: Boolean,
    onSkip: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val user = state.currentUser
    val suggestedCode = remember(state.members) {
        val existingCodes = state.members.map { it.memberCode.trim().uppercase() }.toSet()
        var num = state.members.size + 1
        while ("MUCP-${num.toString().padStart(3, '0')}" in existingCodes) {
            num++
        }
        "MUCP-${num.toString().padStart(3, '0')}"
    }

    var fullName by remember(user.uid) { mutableStateOf(user.displayName) }
    var fatherOrSpouseName by remember { mutableStateOf("") }
    var membershipType by remember { mutableStateOf(MembershipType.LOCAL) }
    var bloodGroup by remember { mutableStateOf("") }
    var occupation by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var emergencyContact by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("মানিকপুর") }
    var country by remember { mutableStateOf("বাংলাদেশ") }
    var address by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var photoAttachmentId by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(56.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mucp_official_logo_1796207661585),
                            contentDescription = stringResource(R.string.cd_club_logo),
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "স্বাগতম! সদস্য রেজিস্ট্রেশন করুন",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${user.email} দিয়ে সাইন-ইন সম্পন্ন হয়েছে। ক্লাবের সদস্য তালিকায় যুক্ত হতে নিচের তথ্য পূরণ করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill("সদস্য কোড: $suggestedCode", RoyalBlue100, RoyalBlue900)
                    StatusPill("স্বয়ংক্রিয় সক্রিয় সদস্যপদ", Emerald100, Emerald700)
                }

                ProfilePhotoPickerCard(
                    viewModel = viewModel,
                    existingAttachmentId = photoAttachmentId,
                    onPhotoChanged = { photoAttachmentId = it }
                )

                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("পূর্ণ নাম *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_full_name_input")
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
                            selected = membershipType == option,
                            onClick = {
                                membershipType = option
                                if (option == MembershipType.EXPATRIATE && country == "বাংলাদেশ") {
                                    country = ""
                                } else if (option == MembershipType.LOCAL && country.isBlank()) {
                                    country = "বাংলাদেশ"
                                }
                            },
                            label = { Text(option.label) }
                        )
                    }
                }

                Text("রক্তের গ্রুপ (Blood Group)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BloodGroupOption.entries.forEach { bg ->
                        val selected = bloodGroup == bg.label
                        FilterChip(
                            selected = selected,
                            onClick = { bloodGroup = if (selected) "" else bg.label },
                            label = { Text(bg.label) }
                        )
                    }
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
                    label = { Text("মোবাইল নম্বর *") },
                    placeholder = { Text("+8801XXXXXXXXX") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_phone_input")
                )

                OutlinedTextField(
                    value = whatsapp,
                    onValueChange = { whatsapp = it },
                    label = { Text("হোয়াটসঅ্যাপ নম্বর") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = emergencyContact,
                    onValueChange = { emergencyContact = it },
                    label = { Text("জরুরি যোগাযোগ নম্বর (পরিবার)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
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
                        label = { Text(if (membershipType == MembershipType.EXPATRIATE) "প্রবাসের দেশ *" else "দেশ") },
                        placeholder = { Text("যেমন: সৌদি আরব / বাংলাদেশ") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("পূর্ণ ঠিকানা") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("অতিরিক্ত মন্তব্য (ঐচ্ছিক)") },
                    modifier = Modifier.fillMaxWidth()
                )

                val formValid = fullName.trim().length >= 2 &&
                    phone.trim().length >= 6 &&
                    (membershipType == MembershipType.LOCAL || country.trim().length >= 2)

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        viewModel.registerSelfAsMember(
                            suggestedCode = suggestedCode,
                            fullName = fullName,
                            membershipType = membershipType.name,
                            village = village,
                            country = country,
                            bloodGroup = bloodGroup,
                            occupation = occupation,
                            fatherOrSpouseName = fatherOrSpouseName,
                            phone = phone,
                            whatsapp = whatsapp,
                            emergencyContact = emergencyContact,
                            dateOfBirth = dateOfBirth,
                            address = address,
                            notes = notes,
                            photoAttachmentId = photoAttachmentId
                        )
                    },
                    enabled = formValid && !busy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("complete_member_registration_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("নিবন্ধন সংরক্ষিত হচ্ছে...")
                    } else {
                        Icon(Icons.Rounded.HowToReg, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("সদস্য রেজিস্ট্রেশন সম্পন্ন করুন")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (canSkip) Arrangement.SpaceBetween else Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (canSkip) {
                        TextButton(
                            onClick = onSkip,
                            modifier = Modifier.testTag("skip_registration_button")
                        ) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("পরে করবো (ড্যাশবোর্ডে যান)")
                        }
                    }
                    OutlinedButton(onClick = onSignOutClick) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("অন্য অ্যাকাউন্ট ব্যবহার")
                    }
                }

                Text(
                    text = "আপনার মোবাইল নম্বর ও ব্যক্তিগত তথ্য গোপন থাকবে — শুধুমাত্র ক্লাব কর্মকর্তারা ও আপনি নিজে দেখতে পারবেন।",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
