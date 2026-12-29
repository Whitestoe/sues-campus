package com.sues.campusassistant.ui.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.AtomicFile
import androidx.exifinterface.media.ExifInterface
import com.sues.campusassistant.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

class BackgroundImageProcessor(private val context: Context) {
    private val store = AppearanceStore(context)

    suspend fun import(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val mime = context.contentResolver.getType(uri)
            require(mime == null || mime.startsWith("image/")) { context.getString(R.string.str_0778) }
            val source = File.createTempFile("appearance-source-", ".img", context.cacheDir)
            try {
                copyBounded(uri, source)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(source.path, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0) { context.getString(R.string.str_0779) }
                val decoded = decode(source, bounds)
                try {
                    writeWithLimit(decoded, store.backgroundFile())
                    val preview = decoded.scaleTo(960)
                    if (preview !== decoded) {
                        write(preview, store.previewFile(), 72)
                        preview.recycle()
                    } else {
                        write(decoded, store.previewFile(), 72)
                    }
                } finally {
                    decoded.recycle()
                }
            } finally {
                source.delete()
            }
        }
    }

    private fun copyBounded(uri: Uri, target: File) {
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { context.getString(R.string.str_0780) }
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_SOURCE_BYTES) { context.getString(R.string.str_0781) }
                    output.write(buffer, 0, count)
                }
            }
        }
    }

    private fun decode(source: File, bounds: BitmapFactory.Options): Bitmap {
        val width = bounds.outWidth
        val height = bounds.outHeight
        val scale = minOf(MAX_BACKGROUND_EDGE.toFloat() / width, MAX_BACKGROUND_EDGE.toFloat() / height, 1f)
        val targetWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val targetHeight = (height * scale).roundToInt().coerceAtLeast(1)
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, _, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                decoder.setTargetSize(targetWidth, targetHeight)
            }
        } else {
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(width, height, targetWidth, targetHeight)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(source.path, options)?.rotateFromExif(source)
        }
        val decoded = requireNotNull(bitmap) { context.getString(R.string.str_0782) }
        val scaled = decoded.scaleTo(MAX_BACKGROUND_EDGE)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun sampleSize(width: Int, height: Int, targetWidth: Int, targetHeight: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= targetWidth && height / (sample * 2) >= targetHeight) {
            sample *= 2
        }
        return sample
    }

    private fun Bitmap.rotateFromExif(source: File): Bitmap {
        val degrees = when (ExifInterface(source.path).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_NORMAL,
        )) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return this
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true).also {
            if (it !== this) recycle()
        }
    }

    private fun Bitmap.scaleTo(maxEdge: Int): Bitmap {
        val scale = minOf(maxEdge.toFloat() / max(width, height), 1f)
        if (scale == 1f) return this
        return Bitmap.createScaledBitmap(
            this,
            (width * scale).roundToInt().coerceAtLeast(1),
            (height * scale).roundToInt().coerceAtLeast(1),
            true,
        )
    }

    private fun writeWithLimit(bitmap: Bitmap, target: File) {
        listOf(82, 70, 58, 46).forEach { quality ->
            write(bitmap, target, quality)
            if (target.length() <= MAX_BACKGROUND_BYTES) return
        }
        target.delete()
        error(context.getString(R.string.str_0783))
    }

    private fun write(bitmap: Bitmap, target: File, quality: Int) {
        target.parentFile?.mkdirs()
        val atomic = AtomicFile(target)
        val output = atomic.startWrite()
        try {
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            require(bitmap.compress(format, quality, output)) { context.getString(R.string.str_0784) }
            output.flush()
            atomic.finishWrite(output)
        } catch (error: Throwable) {
            atomic.failWrite(output)
            throw error
        }
    }

    private companion object {
        const val MAX_SOURCE_BYTES = 30L * 1024 * 1024
        const val MAX_BACKGROUND_BYTES = 3L * 1024 * 1024
        const val MAX_BACKGROUND_EDGE = 2048
    }
}
