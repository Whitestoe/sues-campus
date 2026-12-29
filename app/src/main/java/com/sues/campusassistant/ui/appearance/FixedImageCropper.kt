package com.sues.campusassistant.ui.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.exifinterface.media.ExifInterface
import com.sues.campusassistant.R
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Stable
class FixedImageCropperState internal constructor() {
    internal var bitmap by mutableStateOf<Bitmap?>(null)
        private set
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    internal var viewportSize by mutableStateOf(IntSize.Zero)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    private var activeCrops = 0
    private var released = false

    val isReady: Boolean
        get() = bitmap != null

    internal fun loaded(value: Bitmap) {
        if (released) {
            if (!value.isRecycled) value.recycle()
            return
        }
        val previous = bitmap
        bitmap = value
        if (previous != null && previous !== value) recycleIfUnused(previous)
        scale = 1f
        offset = Offset.Zero
        error = null
    }

    internal fun failed(message: String) {
        if (released) return
        val previous = bitmap
        bitmap = null
        if (previous != null) recycleIfUnused(previous)
        error = message
    }

    /** 页面销毁时调用；若仍有后台裁剪在读取源位图，则延迟到裁剪结束再回收。 */
    internal fun release() {
        released = true
        if (activeCrops == 0) {
            val current = bitmap
            bitmap = null
            if (current != null && !current.isRecycled) current.recycle()
        }
    }

    private fun recycleIfUnused(target: Bitmap) {
        if (activeCrops == 0 && target !== bitmap && !target.isRecycled) {
            target.recycle()
        }
    }

    internal fun updateViewport(size: IntSize) {
        viewportSize = size
        offset = clampedOffset(offset, scale)
    }

    fun updateScale(value: Float) {
        scale = value.coerceIn(1f, 4f)
        offset = clampedOffset(offset, scale)
    }

    internal fun transform(pan: Offset, zoom: Float) {
        scale = (scale * zoom).coerceIn(1f, 4f)
        offset = clampedOffset(offset + pan, scale)
    }

    internal fun beginCrop(maxOutputEdge: Int): CropRequest? {
        if (released) return null
        val source = bitmap ?: return null
        val viewport = viewportSize
        if (viewport.width <= 0 || viewport.height <= 0) return null
        val display = displaySize(source, viewport, scale)
        val originX = (viewport.width - display.width) / 2f + offset.x
        val originY = (viewport.height - display.height) / 2f + offset.y
        val sourceX = max(0f, -originX / display.width * source.width)
        val sourceY = max(0f, -originY / display.height * source.height)
        val sourceWidth = min(
            source.width - sourceX,
            viewport.width / display.width * source.width,
        )
        val sourceHeight = min(
            source.height - sourceY,
            viewport.height / display.height * source.height,
        )
        if (sourceWidth < 1f || sourceHeight < 1f) return null
        val full = Rect(0, 0, source.width, source.height)
        val requested = Rect(
            sourceX.roundToInt(),
            sourceY.roundToInt(),
            (sourceX + sourceWidth).roundToInt(),
            (sourceY + sourceHeight).roundToInt(),
        )
        if (!requested.intersect(full) || requested.width() < 1 || requested.height() < 1) {
            return null
        }
        val output = fitWithin(
            requested.width(),
            requested.height(),
            maxOutputEdge.coerceIn(1, BACKGROUND_CROP_OUTPUT_MAX_EDGE),
        )
        activeCrops++
        return CropRequest(source, requested, output.width, output.height)
    }

    internal fun endCrop() {
        activeCrops = (activeCrops - 1).coerceAtLeast(0)
        if (released && activeCrops == 0) {
            val current = bitmap
            bitmap = null
            if (current != null && !current.isRecycled) current.recycle()
        }
    }

    /** 只在后台线程调用；不引用外部状态，源位图由 activeCrops 保护。 */
    internal class CropRequest(
        private val source: Bitmap,
        private val sourceRect: Rect,
        val outputWidth: Int,
        val outputHeight: Int,
    ) {
        fun render(): Bitmap {
            val output = Bitmap.createBitmap(outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
            try {
                val canvas = android.graphics.Canvas(output)
                val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
                canvas.drawBitmap(
                    source,
                    Rect(sourceRect),
                    Rect(0, 0, outputWidth, outputHeight),
                    paint,
                )
                return output
            } catch (error: Throwable) {
                output.recycle()
                throw error
            }
        }
    }

    private fun clampedOffset(value: Offset, requestedScale: Float): Offset {
        val source = bitmap ?: return Offset.Zero
        val viewport = viewportSize
        if (viewport.width <= 0 || viewport.height <= 0) return Offset.Zero
        val display = displaySize(source, viewport, requestedScale)
        val maxX = max(0f, (display.width - viewport.width) / 2f)
        val maxY = max(0f, (display.height - viewport.height) / 2f)
        return Offset(
            value.x.coerceIn(-maxX, maxX),
            value.y.coerceIn(-maxY, maxY),
        )
    }

    private fun displaySize(source: Bitmap, viewport: IntSize, scale: Float): SizeF {
        val base = max(
            viewport.width.toFloat() / source.width,
            viewport.height.toFloat() / source.height,
        )
        return SizeF(source.width * base * scale, source.height * base * scale)
    }

    private data class SizeF(val width: Float, val height: Float)
}

@Composable
fun rememberFixedImageCropperState(inputUri: Uri): FixedImageCropperState {
    val context = LocalContext.current
    val state = remember(inputUri) { FixedImageCropperState() }
    DisposableEffect(state) {
        onDispose { state.release() }
    }
    LaunchedEffect(state, inputUri) {
        var pending: Bitmap? = null
        try {
            try {
                withContext(Dispatchers.IO) {
                    pending = decodeBoundedBitmap(context, inputUri, CROP_DECODE_MAX_EDGE)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                state.failed(
                    if (error is ImageTooLargeException) {
                        context.getString(R.string.str_0781)
                    } else {
                        context.getString(R.string.str_0788)
                    },
                )
                return@LaunchedEffect
            }
            val loaded = pending ?: return@LaunchedEffect
            pending = null
            state.loaded(loaded)
        } finally {
            // 任务在把位图交给 state 之前被取消时，不依赖 GC 回收解码结果。
            val leftover = pending
            if (leftover != null && !leftover.isRecycled) leftover.recycle()
        }
    }
    return state
}

@Composable
fun FixedImageCropper(
    state: FixedImageCropperState,
    aspectRatio: Float,
    palette: SemanticPalette,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val safeRatio = aspectRatio.coerceIn(0.35f, 2f)
        val byWidth = maxWidth
        val width = if (byWidth / safeRatio <= maxHeight) {
            byWidth
        } else {
            maxHeight * safeRatio
        }
        val height = width / safeRatio
        Box(
            modifier = Modifier
                .width(width)
                .height(height)
                .clip(RoundedCornerShape(SuesDesignTokens.Radius.Card))
                .background(palette.surface)
                .border(
                    1.dp,
                    palette.cardBorder,
                    RoundedCornerShape(SuesDesignTokens.Radius.Card),
                )
                .onSizeChanged(state::updateViewport),
        ) {
            val bitmap = state.bitmap
            if (bitmap != null) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(bitmap, state.viewportSize) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                state.transform(pan, zoom)
                            }
                        },
                ) {
                    val baseScale = max(
                        size.width / bitmap.width,
                        size.height / bitmap.height,
                    )
                    val drawWidth = bitmap.width * baseScale * state.scale
                    val drawHeight = bitmap.height * baseScale * state.scale
                    val originX = (size.width - drawWidth) / 2f + state.offset.x
                    val originY = (size.height - drawHeight) / 2f + state.offset.y
                    drawImage(
                        image = bitmap.asImageBitmap(),
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bitmap.width, bitmap.height),
                        dstOffset = IntOffset(
                            originX.roundToInt(),
                            originY.roundToInt(),
                        ),
                        dstSize = IntSize(
                            drawWidth.roundToInt(),
                            drawHeight.roundToInt(),
                        ),
                        filterQuality = FilterQuality.High,
                    )
                }
                CropGrid(color = palette.accent)
            } else {
                if (state.error == null) {
                    CircularProgressIndicator(color = palette.accent)
                } else {
                    Text(state.error.orEmpty(), color = palette.error)
                }
            }
        }
    }
}

@Composable
private fun CropGrid(color: androidx.compose.ui.graphics.Color) {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = 1.dp.toPx()
        for (index in 1..2) {
            val x = size.width * index / 3f
            drawLine(color.copy(alpha = 0.55f), Offset(x, 0f), Offset(x, size.height), stroke)
            val y = size.height * index / 3f
            drawLine(color.copy(alpha = 0.55f), Offset(0f, y), Offset(size.width, y), stroke)
        }
        drawRoundRect(
            color = color.copy(alpha = 0.9f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                SuesDesignTokens.Radius.Card.toPx(),
            ),
        )
    }
}

/** 在后台线程把 content Uri 解码为最长边不超过 [maxEdge] 的软件位图。 */
internal fun decodeBoundedBitmap(context: Context, uri: Uri, maxEdge: Int): Bitmap {
    val resolver = context.contentResolver
    return decodeBoundedBitmap(
        maxEdge = maxEdge,
        createDecoderSource = { ImageDecoder.createSource(resolver, uri) },
        decodeBounds = {
            BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, this) }
            }
        },
        decodeSampled = { sample ->
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(
                    stream,
                    null,
                    BitmapFactory.Options().apply {
                        inSampleSize = sample
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    },
                )
            }
        },
        exifOrientation = {
            resolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        },
    )
}

/** 在后台线程把应用缓存文件解码为最长边不超过 [maxEdge] 的软件位图。 */
internal fun decodeBoundedBitmap(file: File, maxEdge: Int): Bitmap {
    return decodeBoundedBitmap(
        maxEdge = maxEdge,
        createDecoderSource = { ImageDecoder.createSource(file) },
        decodeBounds = {
            BitmapFactory.Options().apply {
                inJustDecodeBounds = true
                BitmapFactory.decodeFile(file.path, this)
            }
        },
        decodeSampled = { sample ->
            BitmapFactory.decodeFile(
                file.path,
                BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                },
            )
        },
        exifOrientation = {
            try {
                ExifInterface(file.path).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }
        },
    )
}

private fun decodeBoundedBitmap(
    maxEdge: Int,
    createDecoderSource: () -> ImageDecoder.Source,
    decodeBounds: () -> BitmapFactory.Options,
    decodeSampled: (Int) -> Bitmap?,
    exifOrientation: () -> Int,
): Bitmap {
    require(maxEdge > 0) { "图片最大尺寸无效" }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // ImageDecoder 会按 EXIF 方向输出；info.size 是旋转后的显示尺寸。
        return ImageDecoder.decodeBitmap(createDecoderSource()) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val target = fitWithin(info.size.width, info.size.height, maxEdge)
            if (target.width != info.size.width || target.height != info.size.height) {
                decoder.setTargetSize(target.width, target.height)
            }
        }
    }
    val bounds = decodeBounds()
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法识别所选图片" }
    val sample = bitmapSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
    var current = decodeSampled(sample) ?: error("无法加载所选图片")
    try {
        val target = fitWithin(current.width, current.height, maxEdge)
        if (target.width != current.width || target.height != current.height) {
            val scaled = Bitmap.createScaledBitmap(current, target.width, target.height, true)
            if (scaled !== current) {
                current.recycle()
                current = scaled
            }
        }
        val matrix = Matrix()
        when (exifOrientation()) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            else -> return current
        }
        val rotated = Bitmap.createBitmap(
            current,
            0,
            0,
            current.width,
            current.height,
            matrix,
            true,
        )
        if (rotated !== current) {
            current.recycle()
            current = rotated
        }
        return current
    } catch (error: Throwable) {
        if (!current.isRecycled) current.recycle()
        throw error
    }
}
