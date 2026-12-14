package com.sues.campusassistant.ui.appearance

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.roundToInt

/** 单张输入图片的文件字节上限，避免把超大原图复制进缓存。 */
internal const val MAX_IMAGE_SOURCE_BYTES = 30L * 1024 * 1024

/** 裁剪编辑时解码到内存的最长边；显示和输出只需要这个量级。 */
internal const val CROP_DECODE_MAX_EDGE = 2_048

/** 背景裁剪结果的最长边上限。 */
internal const val BACKGROUND_CROP_OUTPUT_MAX_EDGE = 2_048

/** 快捷方式图标（256dp 保存、列表/预览显示）的最长边上限。 */
internal const val SHORTCUT_ICON_MAX_EDGE = 256

internal data class PixelSize(val width: Int, val height: Int)

/** 等比缩到最长边不超过 [maxEdge]；不放大，极小边至少保留 1px。 */
internal fun fitWithin(width: Int, height: Int, maxEdge: Int): PixelSize {
    require(width > 0 && height > 0) { "图片尺寸无效" }
    require(maxEdge > 0) { "图片最大尺寸无效" }
    val longest = maxOf(width, height)
    if (longest <= maxEdge) return PixelSize(width, height)
    val scale = maxEdge.toDouble() / longest.toDouble()
    return PixelSize(
        (width * scale).roundToInt().coerceAtLeast(1),
        (height * scale).roundToInt().coerceAtLeast(1),
    )
}

/**
 * BitmapFactory 的 inSampleSize 必须是 2 的幂。按最长边取最小的 2 的幂，
 * 保证缩放后的宽、高都不超过 [maxEdge]（不再要求宽高同时满足条件）。
 */
internal fun bitmapSampleSize(width: Int, height: Int, maxEdge: Int): Int {
    require(width > 0 && height > 0) { "图片尺寸无效" }
    require(maxEdge > 0) { "图片最大尺寸无效" }
    var sample = 1
    while (
        sample < MAX_BITMAP_SAMPLE &&
        (ceilDiv(width, sample) > maxEdge || ceilDiv(height, sample) > maxEdge)
    ) {
        sample = sample shl 1
    }
    return sample
}

private const val MAX_BITMAP_SAMPLE = 1 shl 30

private fun ceilDiv(value: Int, divisor: Int): Long =
    (value.toLong() + divisor.toLong() - 1L) / divisor.toLong()

internal class ImageTooLargeException(limitBytes: Long) : IOException(
    if (limitBytes >= BYTES_PER_MB) {
        "图片超过 ${limitBytes / BYTES_PER_MB} MB"
    } else {
        "图片超过 $limitBytes 字节"
    },
)

private const val BYTES_PER_MB = 1024L * 1024L

/** 流式复制并强制执行字节上限；超限时抛 [ImageTooLargeException]，不会写出越界分片。 */
internal fun copyImageWithLimit(
    input: InputStream,
    output: OutputStream,
    maxBytes: Long = MAX_IMAGE_SOURCE_BYTES,
) {
    require(maxBytes >= 0) { "图片大小上限无效" }
    val buffer = ByteArray(16 * 1024)
    var total = 0L
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        if (count == 0) continue
        total += count
        if (total > maxBytes) throw ImageTooLargeException(maxBytes)
        output.write(buffer, 0, count)
    }
}
