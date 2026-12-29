package com.euuen.personai.data.attachment

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.webkit.MimeTypeMap
import com.euuen.personai.data.local.AttachmentEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

enum class AttachmentType(val key: String) {
    IMAGE(AttachmentEntity.TYPE_IMAGE),
    VIDEO(AttachmentEntity.TYPE_VIDEO),
    AUDIO(AttachmentEntity.TYPE_AUDIO);

    companion object {
        fun fromKey(key: String): AttachmentType = entries.firstOrNull { it.key == key } ?: IMAGE
    }
}

data class PendingAttachment(
    val id: String,
    val type: AttachmentType,
    val localPath: String,
    val mimeType: String,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
)

class AttachmentStore(private val context: Context) {
    private val directory: File
        get() = File(context.filesDir, ATTACHMENT_DIR).apply { if (!exists()) mkdirs() }

    suspend fun import(uri: Uri, type: AttachmentType): Result<PendingAttachment> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: defaultMime(type)
                val name = queryDisplayName(resolver, uri) ?: defaultName(type, mime)
                val ext = extensionFor(mime, type)
                val id = UUID.randomUUID().toString()
                val dest = File(directory, if (ext.isEmpty()) id else "$id.$ext")
                val input = resolver.openInputStream(uri) ?: throw IOException("无法读取所选文件")
                input.use { source ->
                    dest.outputStream().use { target -> source.copyTo(target) }
                }
                val size = dest.length()
                val limit = limitBytes(type)
                if (size > limit) {
                    dest.delete()
                    throw IllegalArgumentException("文件过大（上限 ${limit / (1024 * 1024)} MB）")
                }
                if (size == 0L) {
                    dest.delete()
                    throw IOException("文件内容为空")
                }
                val duration = if (type == AttachmentType.IMAGE) 0L else readDurationMs(dest.absolutePath)
                PendingAttachment(
                    id = id,
                    type = type,
                    localPath = dest.absolutePath,
                    mimeType = mime,
                    name = name,
                    sizeBytes = size,
                    durationMs = duration,
                )
            }
        }

    fun deleteFile(path: String) {
        runCatching { File(path).delete() }
    }

    fun cleanupOrphans(validPaths: Collection<String>) {
        val valid = validPaths.toSet()
        val dir = File(context.filesDir, ATTACHMENT_DIR)
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in valid) {
                runCatching { file.delete() }
            }
        }
    }

    suspend fun buildContentParts(
        text: String,
        attachments: List<AttachmentEntity>,
    ): JsonArray = withContext(Dispatchers.IO) {
        val parts = mutableListOf<JsonElement>()
        if (text.isNotBlank()) {
            parts += JsonObject(
                mapOf(
                    "type" to JsonPrimitive("text"),
                    "text" to JsonPrimitive(text),
                ),
            )
        }
        attachments.forEach { attachment ->
            when (attachment.type) {
                AttachmentEntity.TYPE_IMAGE -> {
                    parts += JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("image_url"),
                            "image_url" to JsonObject(mapOf("url" to JsonPrimitive(imageDataUri(attachment)))),
                        ),
                    )
                }
                AttachmentEntity.TYPE_AUDIO -> {
                    parts += JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("input_audio"),
                            "input_audio" to JsonObject(
                                mapOf(
                                    "data" to JsonPrimitive(readBase64(attachment.localPath)),
                                    "format" to JsonPrimitive(audioFormat(attachment)),
                                ),
                            ),
                        ),
                    )
                }
                AttachmentEntity.TYPE_VIDEO -> {
                    parts += JsonObject(
                        mapOf(
                            "type" to JsonPrimitive("video_url"),
                            "video_url" to JsonObject(
                                mapOf(
                                    "url" to JsonPrimitive(
                                        "data:${videoMime(attachment)};base64,${readBase64(attachment.localPath)}",
                                    ),
                                ),
                            ),
                        ),
                    )
                }
            }
        }
        JsonArray(parts)
    }

    private fun imageDataUri(attachment: AttachmentEntity): String {
        val file = File(attachment.localPath)
        if (!file.exists()) throw IOException("图片文件不存在：${attachment.displayName}")
        val mime = attachment.mimeType.lowercase()
        val original = file.readBytes()
        if ((mime == "image/png" || mime == "image/gif" || mime == "image/webp") && original.size <= 2 * 1024 * 1024) {
            return "data:$mime;base64,${Base64.encodeToString(original, Base64.NO_WRAP)}"
        }
        val compressed = compressImage(file.absolutePath) ?: original
        return "data:image/jpeg;base64,${Base64.encodeToString(compressed, Base64.NO_WRAP)}"
    }

    private fun compressImage(path: String, maxDimension: Int = 1280, quality: Int = 85): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(path, opts) ?: return null

        val longest = max(decoded.width, decoded.height)
        val scaled = if (longest > maxDimension) {
            val ratio = maxDimension.toFloat() / longest
            Bitmap.createScaledBitmap(
                decoded,
                (decoded.width * ratio).toInt().coerceAtLeast(1),
                (decoded.height * ratio).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            decoded
        }

        val opaque = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(opaque)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(scaled, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))

        val out = ByteArrayOutputStream()
        opaque.compress(Bitmap.CompressFormat.JPEG, quality, out)

        if (scaled !== decoded) scaled.recycle()
        decoded.recycle()
        opaque.recycle()
        return out.toByteArray()
    }

    private fun readBase64(path: String): String {
        val file = File(path)
        if (!file.exists()) throw IOException("附件文件不存在：${file.name}")
        return Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
    }

    private fun audioFormat(attachment: AttachmentEntity): String {
        val mime = attachment.mimeType.lowercase()
        val ext = attachment.localPath.substringAfterLast('.', "").lowercase()
        return when {
            mime.contains("wav") || ext == "wav" -> "wav"
            mime.contains("mpeg") || mime.contains("mp3") || ext == "mp3" -> "mp3"
            mime.contains("mp4") || ext == "m4a" || ext == "mp4" -> "m4a"
            mime.contains("aac") || ext == "aac" -> "aac"
            mime.contains("ogg") || ext == "ogg" -> "ogg"
            mime.contains("flac") || ext == "flac" -> "flac"
            ext.isNotEmpty() -> ext
            else -> "mp3"
        }
    }

    private fun videoMime(attachment: AttachmentEntity): String =
        attachment.mimeType.lowercase().ifBlank { "video/mp4" }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()

    private fun readDurationMs(path: String): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun defaultMime(type: AttachmentType): String = when (type) {
        AttachmentType.IMAGE -> "image/jpeg"
        AttachmentType.VIDEO -> "video/mp4"
        AttachmentType.AUDIO -> "audio/mpeg"
    }

    private fun defaultName(type: AttachmentType, mime: String): String {
        val ext = extensionFor(mime, type)
        val base = when (type) {
            AttachmentType.IMAGE -> "图片"
            AttachmentType.VIDEO -> "视频"
            AttachmentType.AUDIO -> "音频"
        }
        return if (ext.isEmpty()) base else "$base.$ext"
    }

    private fun extensionFor(mime: String, type: AttachmentType): String {
        val fromMime = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        if (!fromMime.isNullOrBlank()) return fromMime
        return when {
            mime.startsWith("image/") -> mime.substringAfter('/')
            mime.startsWith("video/") -> mime.substringAfter('/')
            mime.startsWith("audio/") -> mime.substringAfter('/')
            else -> when (type) {
                AttachmentType.IMAGE -> "jpg"
                AttachmentType.VIDEO -> "mp4"
                AttachmentType.AUDIO -> "mp3"
            }
        }
    }

    private fun limitBytes(type: AttachmentType): Long = when (type) {
        AttachmentType.IMAGE -> 15L * 1024 * 1024
        AttachmentType.AUDIO -> 10L * 1024 * 1024
        AttachmentType.VIDEO -> MAX_VIDEO_BYTES
    }

    companion object {
        const val MAX_VIDEO_BYTES = 20L * 1024 * 1024
        const val ATTACHMENT_DIR = "attachments"
        const val MAX_ATTACHMENTS = 4
    }
}
