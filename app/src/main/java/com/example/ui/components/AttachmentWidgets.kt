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
            if (!existingAttachmentId.isNullOrBlank()) "Attachment linked" else "No image attached (optional, max 250 KB compressed)"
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
                            statusText = "Uploaded (${payload.sizeBytes / 1024} KB compressed JPEG)"
                            onAttachmentUploaded(attachmentId)
                        }
                        .onFailure { err ->
                            uploading = false
                            errorText = err.localizedMessage ?: "Upload failed"
                        }
                }.onFailure { err ->
                    uploading = false
                    errorText = err.localizedMessage ?: "Compression failed"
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
                Text(if (uploading) "Compressing..." else "Attach Receipt / Photo")
            }
            if (!existingAttachmentId.isNullOrBlank() || statusText.startsWith("Uploaded")) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Attached",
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
                error = it.localizedMessage ?: "Could not load attachment"
                loading = false
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AttachFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(doc?.fileName ?: "Document Attachment")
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

                error != null -> Text(error ?: "Error", color = MaterialTheme.colorScheme.error)

                doc == null -> Text("Attachment not found.")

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
                                text = "Type: ${item.mimeType}  •  Size: ${item.sizeBytes / 1024} KB",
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
                    Text("Download / Share")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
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
            Text("View Receipt")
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
