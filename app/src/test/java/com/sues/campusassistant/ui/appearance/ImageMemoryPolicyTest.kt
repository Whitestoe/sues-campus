package com.sues.campusassistant.ui.appearance

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.Arrays

class ImageMemoryPolicyTest {
    @Test
    fun fitWithinBoundsTheLongestEdgeWithoutUpscaling() {
        assertEquals(PixelSize(100, 60), fitWithin(100, 60, 2_048))
        assertEquals(PixelSize(2_048, 1_536), fitWithin(8_192, 6_144, 2_048))
        assertEquals(PixelSize(2_048, 1_024), fitWithin(6_000, 3_000, 2_048))
        assertEquals(PixelSize(256, 192), fitWithin(2_048, 1_536, 256))
        assertEquals(PixelSize(256, 1), fitWithin(10_000, 1, 256))
    }

    @Test
    fun fitWithinRejectsInvalidDimensions() {
        assertThrows(IllegalArgumentException::class.java) { fitWithin(0, 100, 256) }
        assertThrows(IllegalArgumentException::class.java) { fitWithin(100, 100, 0) }
    }

    @Test
    fun bitmapSampleSizeBoundsBothEdgesForWideAndTallImages() {
        assertEquals(1, bitmapSampleSize(800, 600, 2_048))
        assertEquals(1, bitmapSampleSize(2_048, 2_048, 2_048))
        assertEquals(4, bitmapSampleSize(8_192, 6_144, 2_048))
        assertEquals(4, bitmapSampleSize(6_144, 8_192, 2_048))
        assertEquals(2, bitmapSampleSize(4_096, 1_024, 2_048))
        assertEquals(2, bitmapSampleSize(1_024, 4_096, 2_048))
        assertEquals(64, bitmapSampleSize(10_000, 10, 256))
    }

    @Test
    fun bitmapSampleSizeAlwaysCoversTheLongestEdge() {
        val edges = listOf(1, 255, 256, 257, 1_024, 2_047, 2_048, 2_049, 8_192, 10_000)
        for (maxEdge in listOf(64, 256, 2_048)) {
            for (width in edges) {
                for (height in edges) {
                    val sample = bitmapSampleSize(width, height, maxEdge)
                    assertEquals(0, sample and (sample - 1))
                    val scaledWidth = (width + sample - 1) / sample
                    val scaledHeight = (height + sample - 1) / sample
                    if (maxOf(width, height) > maxEdge) {
                        assertTrue(scaledWidth <= maxEdge)
                        assertTrue(scaledHeight <= maxEdge)
                    }
                }
            }
        }
    }

    @Test
    fun copyImageWithLimitCopiesExactlyAtTheLimit() {
        val data = ByteArray(16 * 1024 + 7) { index -> (index % 251).toByte() }
        val output = ByteArrayOutputStream()
        copyImageWithLimit(ByteArrayInputStream(data), output, data.size.toLong())
        assertArrayEquals(data, output.toByteArray())
    }

    @Test
    fun copyImageWithLimitRejectsInputOverTheLimitWithoutWritingTheOverflowChunk() {
        val output = ByteArrayOutputStream()
        val error = assertThrows(ImageTooLargeException::class.java) {
            copyImageWithLimit(ByteArrayInputStream(ByteArray(5)), output, 4L)
        }
        assertEquals("图片超过 4 字节", error.message)
        assertEquals(0, output.size())
    }

    @Test
    fun copyImageWithLimitUsesThirtyMegabyteDefaultLimit() {
        val limit = 30L * 1024 * 1024
        val oversized = object : InputStream() {
            private var remaining = limit + 1

            override fun read(): Int {
                if (remaining <= 0L) return -1
                remaining--
                return 7
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (length == 0) return 0
                if (remaining <= 0L) return -1
                val count = minOf(length.toLong(), remaining).toInt()
                Arrays.fill(buffer, offset, offset + count, 7.toByte())
                remaining -= count
                return count
            }
        }
        val output = object : OutputStream() {
            override fun write(value: Int) = Unit
            override fun write(buffer: ByteArray, offset: Int, length: Int) = Unit
        }
        val error = assertThrows(ImageTooLargeException::class.java) {
            copyImageWithLimit(oversized, output)
        }
        assertEquals("图片超过 30 MB", error.message)
    }
}
