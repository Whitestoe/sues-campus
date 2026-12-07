package com.sues.campusassistant.ui.appearance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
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
import com.sues.campusassistant.ui.theme.SuesDesignTokens
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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

    val isReady: Boolean
        get() = bitmap != null

    internal fun loaded(value: Bitmap) {
        bitmap = value
        scale = 1f
        offset = Offset.Zero
        error = null
    }

    internal fun failed(message: String) {
        bitmap = null
        error = message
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

    fun crop(): Bitmap? {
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
        val full = android.graphics.Rect(0, 0, source.width, source.height)
        val requested = android.graphics.Rect(
            sourceX.roundToInt(),
            sourceY.roundToInt(),
            (sourceX + sourceWidth).roundToInt(),
            (sourceY + sourceHeight).roundToInt(),
        )
        if (!requested.intersect(full) || requested.width() < 1 || requested.height() < 1) {
            return null
        }
        return Bitmap.createBitmap(
            source,
            requested.left,
            requested.top,
            requested.width(),
            requested.height(),
        )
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
    LaunchedEffect(inputUri) {
        val result = withContext(Dispatchers.IO) {
            runCatching { loadBitmap(context, inputUri) }
        }
        result.onSuccess(state::loaded)
            .onFailure { state.failed(it.message ?: "无法加载所选图片") }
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

private fun loadBitmap(context: Context, uri: Uri): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, bounds)
    }
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法识别所选图片" }
    var sample = 1
    while (
        bounds.outWidth / (sample * 2) >= MAX_EDGE &&
        bounds.outHeight / (sample * 2) >= MAX_EDGE
    ) {
        sample *= 2
    }
    val decoded = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(
            it,
            null,
            BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        )
    } ?: error("无法加载所选图片")
    val rotation = context.contentResolver.openInputStream(uri)?.use { stream ->
        when (
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    } ?: 0f
    if (rotation == 0f) return decoded
    val matrix = Matrix().apply { postRotate(rotation) }
    return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        .also { if (it !== decoded) decoded.recycle() }
}

private const val MAX_EDGE = 4_096
