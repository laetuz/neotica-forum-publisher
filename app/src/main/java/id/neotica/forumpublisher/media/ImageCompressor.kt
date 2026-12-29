package id.neotica.forumpublisher.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class CompressedImage(
    val file: File,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val extension: String,
)

/**
 * On-device image pipeline: EXIF-aware downscale to max 1280px, WebP (quality 82) on API 30+,
 * JPEG fallback when WebP is unavailable or on older Android versions.
 */
class ImageCompressor(private val context: Context) {

    private val outputDir: File
        get() = File(context.filesDir, "draft-images").apply { mkdirs() }

    suspend fun compress(uri: Uri): CompressedImage = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                ?: error("Cannot open the selected image")
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("The selected file is not a valid image")

            var sampleSize = 1
            val largest = max(bounds.outWidth, bounds.outHeight)
            while (largest / sampleSize > MAX_DECODE_EDGE) sampleSize *= 2

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOptions) }
                ?: error("Could not decode the selected image")

            val oriented = applyExifOrientation(decoded, uri)
            val scaled = scaleToMaxEdge(oriented)
            try {
                val (file, extension) = encode(scaled)
                CompressedImage(
                    file = file,
                    sizeBytes = file.length(),
                    width = scaled.width,
                    height = scaled.height,
                    extension = extension,
                )
            } finally {
                scaled.recycle()
            }
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            throw IllegalStateException(e.message ?: "Could not process the selected image", e)
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, uri: Uri): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

        if (orientation == ExifInterface.ORIENTATION_NORMAL || orientation == ExifInterface.ORIENTATION_UNDEFINED) {
            return bitmap
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun scaleToMaxEdge(bitmap: Bitmap): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= MAX_EDGE) return bitmap
        val ratio = MAX_EDGE.toFloat() / largest
        val width = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }

    private fun encode(bitmap: Bitmap): Pair<File, String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val webp = encodeWebp(bitmap)
            if (webp != null) return webp to "webp"
        }
        val jpg = File(outputDir, "${UUID.randomUUID()}.jpg")
        try {
            FileOutputStream(jpg).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                    error("JPEG compression failed")
                }
            }
            if (jpg.length() <= 0L) error("JPEG compression produced an empty file")
        } catch (e: Exception) {
            jpg.delete()
            throw e
        }
        return jpg to "jpg"
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun encodeWebp(bitmap: Bitmap): File? {
        val file = File(outputDir, "${UUID.randomUUID()}.webp")
        val ok = runCatching {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.WEBP_LOSSY, WEBP_QUALITY, out)
            }
        }.getOrDefault(false)
        if (!ok || file.length() <= 0L) {
            file.delete()
            return null
        }
        return file
    }

    companion object {
        const val MAX_EDGE = 1280
        const val WEBP_QUALITY = 82
        const val JPEG_QUALITY = 85
        private const val MAX_DECODE_EDGE = 2560

        fun formatSize(sizeBytes: Long): String = when {
            sizeBytes >= 1024 * 1024 -> String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0))
            else -> "${(sizeBytes / 1024.0).roundToInt().coerceAtLeast(1)} KB"
        }
    }
}
