package com.example.ui.components

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.ExportManager
import com.example.data.ImageCompressionUtil
import com.example.model.AttachmentDocument
import com.example.ui.viewmodel.ClubViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AttachmentPickerRow(
    linkedType: String,
    viewModel: ClubViewModel,
    existingAttachmentId: String? = null,
    onAttachmentUploaded: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf(false) }
    var statusText by remember(existingAttachmentId) {
        mutableStateOf(
            if (!existingAttachmentId.isNullOrBlank()) "ছবি সংযুক্ত আছে" else "কোনো ছবি যুক্ত নেই (ঐচ্ছিক, সর্বোচ্চ ২৫০ কেবি)"
        )
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            uploading = true
            errorText = null
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    ImageCompressionUtil.compressImageUri(
                        context = context,
                        uri = uri,
                        defaultName = "${linkedType.lowercase()}_${System.currentTimeMillis()}.jpg"
                    )
                }
                compressed.onSuccess { payload ->
                    val tempLinkedId = "pending_${System.currentTimeMillis()}"
                    viewModel.uploadImageAttachment(payload, linkedType, tempLinkedId)
                        .onSuccess { attachmentId ->
                            uploading = false
                            statusText = "আপলোড সম্পন্ন (${payload.sizeBytes / 1024} কেবি)"
                            onAttachmentUploaded(attachmentId)
                        }
                        .onFailure { err ->
                            uploading = false
                            errorText = err.localizedMessage ?: "আপলোড ব্যর্থ হয়েছে"
                        }
                }.onFailure { err ->
                    uploading = false
                    errorText = err.localizedMessage ?: "ছবি কম্প্রেস করা যায়নি"
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = {
                    pickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !uploading,
                shape = RoundedCornerShape(12.dp)
            ) {
                if (uploading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (uploading) "কম্প্রেস হচ্ছে..." else "রশিদ / ছবি যুক্ত করুন")
            }
            if (!existingAttachmentId.isNullOrBlank() || statusText.startsWith("আপলোড সম্পন্ন")) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "সংযুক্ত হয়েছে",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = errorText ?: statusText,
            style = MaterialTheme.typography.bodySmall,
            color = if (errorText != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun AttachmentViewerDialog(
    attachmentId: String,
    viewModel: ClubViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var doc by remember { mutableStateOf<AttachmentDocument?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(attachmentId) {
        loading = true
        viewModel.loadAttachment(attachmentId)
            .onSuccess {
                doc = it
                loading = false
            }
            .onFailure {
                error = it.localizedMessage ?: "সংযুক্ত ছবি লোড করা যায়নি"
                loading = false
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AttachFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(doc?.fileName ?: "সংযুক্ত ডকুমেন্ট")
            }
        },
        text = {
            when {
                loading -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                error != null -> Text(error ?: "ত্রুটি", color = MaterialTheme.colorScheme.error)

                doc == null -> Text("ছবি পাওয়া যায়নি।")

                else -> {
                    val item = doc!!
                    val bitmap = remember(item.base64Data) {
                        ImageCompressionUtil.decodeBase64Bitmap(item.base64Data)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = item.fileName,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "ধরন: ${item.mimeType}  •  সাইজ: ${item.sizeBytes / 1024} কেবি",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val item = doc
            if (item != null) {
                TextButton(
                    onClick = {
                        saveAndShareAttachment(context, item)
                    }
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ডাউনলোড / শেয়ার")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বন্ধ করুন") }
        }
    )
}

@Composable
fun AttachmentChipButton(
    attachmentId: String?,
    onViewClick: (String) -> Unit
) {
    if (!attachmentId.isNullOrBlank()) {
        TextButton(onClick = { onViewClick(attachmentId) }) {
            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("রশিদ দেখুন")
        }
    }
}

@Composable
fun MemberAvatar(
    fullName: String,
    photoAttachmentId: String?,
    viewModel: ClubViewModel,
    isExpatriate: Boolean,
    sizeDp: Int = 48,
    onClick: (() -> Unit)? = null
) {
    var bitmap by remember(photoAttachmentId) { mutableStateOf<android.graphics.Bitmap?>(null) }

    LaunchedEffect(photoAttachmentId) {
        if (!photoAttachmentId.isNullOrBlank()) {
            bitmap = viewModel.loadAttachmentBitmap(photoAttachmentId)
        } else {
            bitmap = null
        }
    }

    val bg = if (isExpatriate) com.example.ui.theme.RoyalBlue100 else com.example.ui.theme.Emerald100
    val fg = if (isExpatriate) com.example.ui.theme.RoyalBlue900 else com.example.ui.theme.Emerald700

    Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = bg,
        modifier = Modifier.size(sizeDp.dp),
        onClick = { onClick?.invoke() },
        enabled = onClick != null
    ) {
        Box(contentAlignment = Alignment.Center) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "$fullName এর প্রোফাইল ছবি",
                    modifier = Modifier
                        .size(sizeDp.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(
                    text = fullName.trim().take(2).uppercase().ifBlank { "স" },
                    style = if (sizeDp >= 64) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                    color = fg,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun ProfilePhotoPickerCard(
    viewModel: ClubViewModel,
    existingAttachmentId: String?,
    onPhotoChanged: (String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf(false) }
    var previewBitmap by remember(existingAttachmentId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(existingAttachmentId) {
        if (!existingAttachmentId.isNullOrBlank() && previewBitmap == null) {
            previewBitmap = viewModel.loadAttachmentBitmap(existingAttachmentId)
        }
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            uploading = true
            errorText = null
            scope.launch {
                val compressed = withContext(Dispatchers.IO) {
                    ImageCompressionUtil.compressImageUri(
                        context = context,
                        uri = uri,
                        defaultName = "member_photo_${System.currentTimeMillis()}.jpg"
                    )
                }
                compressed.onSuccess { payload ->
                    previewBitmap = ImageCompressionUtil.decodeBase64Bitmap(payload.base64Data)
                    val tempLinkedId = "pending_${System.currentTimeMillis()}"
                    viewModel.uploadImageAttachment(payload, "MEMBER_PHOTO", tempLinkedId)
                        .onSuccess { attachmentId ->
                            uploading = false
                            onPhotoChanged(attachmentId)
                        }
                        .onFailure { err ->
                            uploading = false
                            errorText = err.localizedMessage ?: "ছবি আপলোড করা যায়নি"
                        }
                }.onFailure { err ->
                    uploading = false
                    errorText = err.localizedMessage ?: "ছবি প্রক্রিয়াকরণ করা যায়নি"
                }
            }
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = androidx.compose.foundation.shape.CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    val bmp = previewBitmap
                    if (uploading) {
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    } else if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "সদস্যের প্রোফাইল ছবি",
                            modifier = Modifier
                                .size(68.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "প্রোফাইল ছবি নেই",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("সদস্যের প্রোফাইল ছবি", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            pickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !uploading,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            if (uploading) "আপলোড হচ্ছে..."
                            else if (!existingAttachmentId.isNullOrBlank()) "ছবি পরিবর্তন"
                            else "ছবি যোগ করুন"
                        )
                    }
                    if (!existingAttachmentId.isNullOrBlank() && !uploading) {
                        TextButton(onClick = {
                            previewBitmap = null
                            onPhotoChanged(null)
                        }) {
                            Text("সরান")
                        }
                    }
                }
                if (errorText != null) {
                    Text(errorText!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                } else {
                    Text(
                        if (!existingAttachmentId.isNullOrBlank()) "প্রোফাইল ছবি যুক্ত হয়েছে"
                        else "গ্যালারি থেকে ছবি নির্বাচন করুন (ঐচ্ছিক)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun saveAndShareAttachment(context: Context, doc: AttachmentDocument) {
    val bytes = android.util.Base64.decode(doc.base64Data, android.util.Base64.DEFAULT)
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(dir, doc.fileName.ifBlank { "mucp_attachment.jpg" })
    outFile.writeBytes(bytes)
    ExportManager.shareFile(context, outFile, doc.mimeType, doc.fileName)
}
