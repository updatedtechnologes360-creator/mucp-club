package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class CompressedAttachmentPayload(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Int,
    val base64Data: String
)

object ImageCompressionUtil {
    private const val MAX_DIMENSION = 800
    private const val MAX_BYTES = 180_000

    fun compressImageUri(context: Context, uri: Uri, defaultName: String): Result<CompressedAttachmentPayload> {
        return try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) {
                return Result.failure(IllegalArgumentException("Unable to decode selected image."))
            }

            var sampleSize = 1
            while (max(origW / sampleSize, origH / sampleSize) > MAX_DIMENSION * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return Result.failure(IllegalArgumentException("Failed to read image stream."))

            val scale = minOf(
                1f,
                MAX_DIMENSION.toFloat() / max(decoded.width, decoded.height).toFloat()
            )
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                ).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            var quality = 75
            var bytes: ByteArray
            val out = ByteArrayOutputStream()
            do {
                out.reset()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 10
            } while (bytes.size > MAX_BYTES && quality >= 25)

            scaled.recycle()

            if (bytes.size > 250_000) {
                return Result.failure(IllegalArgumentException("Image exceeds maximum 250 KB upload limit even after compression."))
            }

            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val safeName = defaultName.take(100).ifBlank { "attachment_${System.currentTimeMillis()}.jpg" }
            Result.success(
                CompressedAttachmentPayload(
                    fileName = safeName,
                    mimeType = "image/jpeg",
                    sizeBytes = bytes.size,
                    base64Data = base64
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBase64Bitmap(base64Data: String): Bitmap? {
        return try {
            val raw = Base64.decode(base64Data, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(raw, 0, raw.size)
        } catch (_: Exception) {
            null
        }
    }
}
