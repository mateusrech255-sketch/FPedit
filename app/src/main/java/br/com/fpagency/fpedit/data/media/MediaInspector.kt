package br.com.fpagency.fpedit.data.media

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class MediaMetadataResult(
    val durationUs: Long,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val rotation: Int,
    val isImage: Boolean = false
)

@Singleton
class MediaInspector @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    fun inspectMedia(uriString: String): MediaMetadataResult? {
        val uri = parseUri(uriString)
        val mimeType = try {
            context.contentResolver.getType(uri)
        } catch (_: Exception) {
            null
        }

        if (mimeType?.startsWith("image/") == true || isImageFileName(uriString)) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
            } catch (_: Exception) {}
            return MediaMetadataResult(
                durationUs = 5_000_000L,
                width = bounds.outWidth.takeIf { it > 0 } ?: 1080,
                height = bounds.outHeight.takeIf { it > 0 } ?: 1920,
                frameRate = 30,
                rotation = 0,
                isImage = true
            )
        }

        val retriever = MediaMetadataRetriever()
        return try {
            if (uri.scheme == "content" || uri.scheme == "file") {
                retriever.setDataSource(context, uri)
            } else {
                try {
                    retriever.setDataSource(context, uri)
                } catch (_: Exception) {
                    retriever.setDataSource(uriString)
                }
            }

            val durationMsStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationMsStr?.toLongOrNull() ?: 0L
            val durationUs = durationMs * 1000L

            val widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            val width = widthStr?.toIntOrNull() ?: 0

            val heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            val height = heightStr?.toIntOrNull() ?: 0

            val frameRateStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
            val frameRate = frameRateStr?.toFloatOrNull()?.toInt() ?: 30

            val rotationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            val rotation = rotationStr?.toIntOrNull() ?: 0

            MediaMetadataResult(
                durationUs = durationUs,
                width = width,
                height = height,
                frameRate = frameRate,
                rotation = rotation,
                isImage = false
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
    }

    private fun parseUri(uriString: String): Uri {
        val uri = Uri.parse(uriString)
        return if (uri.scheme == null) Uri.fromFile(File(uriString)) else uri
    }

    private fun isImageFileName(path: String): Boolean {
        val lower = path.lowercase()
        return lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".heic")
    }
}
