package com.sues.campusassistant.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.content.res.Resources
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.sues.campusassistant.ui.appearance.AppearancePalettes
import com.sues.campusassistant.ui.appearance.BackgroundMode
import com.sues.campusassistant.ui.appearance.SemanticPalette
import com.sues.campusassistant.ui.appearance.ThemeMode
import java.io.File
import kotlin.math.roundToInt

internal object WidgetBackgroundRenderer {
    private val density by lazy { Resources.getSystem().displayMetrics.density }

    fun render(
        width: Int,
        height: Int,
        palette: SemanticPalette,
        mode: BackgroundMode,
        solidColor: Long?,
        opacity: Float,
        dimAmount: Float,
        imageFile: File?,
    ): Bitmap {
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val radius = minOf(width, height) * 0.10f
        canvas.clipPath(Path().apply {
            addRoundRect(RectF(0f, 0f, width.toFloat(), height.toFloat()), radius, radius, Path.Direction.CW)
        })
        val layer = canvas.saveLayerAlpha(
            0f,
            0f,
            width.toFloat(),
            height.toFloat(),
            (opacity.coerceIn(0f, 1f) * 255).roundToInt(),
        )
        when (mode) {
            BackgroundMode.THEME -> drawTheme(canvas, width, height, palette, radius)
            BackgroundMode.SOLID -> canvas.drawColor(
                AppearancePalettes.solidColor(
                    solidColor?.let(::Color) ?: palette.widgetSurface,
                    palette,
                ).toArgb()
            )
            BackgroundMode.IMAGE -> {
                val bitmap = imageFile?.let(::decodeSampled)
                if (bitmap == null) {
                    drawTheme(canvas, width, height, palette, radius)
                } else {
                    drawCropped(canvas, bitmap, width, height)
                    bitmap.recycle()
                    canvas.drawColor(android.graphics.Color.argb((dimAmount.coerceIn(0f, 1f) * 255).roundToInt(), 0, 0, 0))
                }
            }
        }
        canvas.restoreToCount(layer)
        return output
    }

    private fun drawTheme(
        canvas: Canvas,
        width: Int,
        height: Int,
        palette: SemanticPalette,
        cornerRadius: Float,
    ) {
        canvas.drawColor(palette.surface.toArgb())
        // v1.3：桌面组件为实色不透明，浅色下同样需要肉眼可见的边界；
        // 改用不透明中性 widgetBorder，不再用彩色 overlay @ 0.14。
        val outlineColor = if (palette.mode == ThemeMode.LIGHT) {
            palette.widgetBorder
        } else {
            palette.widgetOverlay.copy(alpha = 0.12f)
        }
        val strokeWidth = 1f * density
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokeWidth
            color = outlineColor.toArgb()
        }
        val inset = strokeWidth / 2f
        val outlineRadius = (cornerRadius - inset).coerceAtLeast(0f)
        canvas.drawRoundRect(
            RectF(
                inset,
                inset,
                width.toFloat() - inset,
                height.toFloat() - inset,
            ),
            outlineRadius,
            outlineRadius,
            outline,
        )
    }

    private fun decodeSampled(file: File): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = 1
            while (
                bounds.outWidth / inSampleSize > 960 ||
                bounds.outHeight / inSampleSize > 480
            ) {
                inSampleSize *= 2
            }
        }
        BitmapFactory.decodeFile(file.absolutePath, options)
    }.getOrNull()

    private fun drawCropped(canvas: Canvas, source: Bitmap, width: Int, height: Int) {
        val targetAspect = width.toFloat() / height
        val sourceAspect = source.width.toFloat() / source.height
        val sourceRect = if (sourceAspect > targetAspect) {
            val croppedWidth = (source.height * targetAspect).toInt().coerceAtLeast(1)
            val left = (source.width - croppedWidth) / 2
            Rect(left, 0, left + croppedWidth, source.height)
        } else {
            val croppedHeight = (source.width / targetAspect).toInt().coerceAtLeast(1)
            val top = (source.height - croppedHeight) / 2
            Rect(0, top, source.width, top + croppedHeight)
        }
        canvas.drawBitmap(
            source,
            sourceRect,
            Rect(0, 0, width, height),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG),
        )
    }
}
