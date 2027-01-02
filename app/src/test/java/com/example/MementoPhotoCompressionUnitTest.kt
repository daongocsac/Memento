package com.example

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import com.example.data.storage.MediaStorageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.util.Random

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MementoPhotoCompressionUnitTest {

    @Test
    fun downscaleHighQuality_shrinksLargeImageToMax1600KeepingRatio() {
        val large = Bitmap.createBitmap(3200, 2400, Bitmap.Config.ARGB_8888)
        val scaled = MediaStorageManager.downscaleHighQuality(large, MediaStorageManager.MAX_PHOTO_DIMENSION_PX)
        try {
            assertEquals(1600, scaled.width)
            assertEquals(1200, scaled.height)
        } finally {
            if (scaled !== large) scaled.recycle()
            large.recycle()
        }
    }

    @Test
    fun downscaleHighQuality_portraitImageKeepsLongestEdge1600() {
        val tall = Bitmap.createBitmap(1800, 3600, Bitmap.Config.ARGB_8888)
        val scaled = MediaStorageManager.downscaleHighQuality(tall, MediaStorageManager.MAX_PHOTO_DIMENSION_PX)
        try {
            assertEquals(800, scaled.width)
            assertEquals(1600, scaled.height)
        } finally {
            if (scaled !== tall) scaled.recycle()
            tall.recycle()
        }
    }

    @Test
    fun downscaleHighQuality_doesNotUpscaleSmallImage() {
        val small = Bitmap.createBitmap(800, 600, Bitmap.Config.ARGB_8888)
        val result = MediaStorageManager.downscaleHighQuality(small, MediaStorageManager.MAX_PHOTO_DIMENSION_PX)
        try {
            assertEquals(800, result.width)
            assertEquals(600, result.height)
            assertTrue(result === small)
        } finally {
            small.recycle()
        }
    }

    @Test
    fun applyExifOrientation_rotates90AndSwapsDimensions() {
        val landscape = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        val rotated = MediaStorageManager.applyExifOrientation(landscape, ExifInterface.ORIENTATION_ROTATE_90)
        try {
            assertEquals(800, rotated.width)
            assertEquals(1200, rotated.height)
        } finally {
            if (rotated !== landscape) rotated.recycle()
            landscape.recycle()
        }
    }

    @Test
    fun renderWatermarkCopy_drawsBottomRightWithoutMutatingSource() {
        val dark = Bitmap.createBitmap(1000, 750, Bitmap.Config.ARGB_8888)
        dark.eraseColor(Color.BLACK)
        val marked = MediaStorageManager.renderWatermarkCopy(dark)
        try {
            // Source remains pure black (never double-watermarked if fallback resize runs)
            var sourceChanged = false
            for (x in 700 until 1000 step 5) {
                for (y in 640 until 750 step 5) {
                    if (dark.getPixel(x, y) != Color.BLACK) {
                        sourceChanged = true
                        break
                    }
                }
            }
            assertFalse("Original source bitmap must stay unwatermarked", sourceChanged)

            // Watermarked copy contains visible navy fill and light outline pixels in bottom-right region
            var brightOutlinePixels = 0
            var navyFillPixels = 0
            for (x in 700 until 990) {
                for (y in 640 until 735) {
                    val p = marked.getPixel(x, y)
                    val r = Color.red(p)
                    val g = Color.green(p)
                    val b = Color.blue(p)
                    if (r > 180 && g > 180 && b > 180) brightOutlinePixels++
                    if (b > 90 && b > r + 40 && b > g + 40) navyFillPixels++
                }
            }
            assertTrue("Expected light outline pixels around watermark, got $brightOutlinePixels", brightOutlinePixels > 20)
            assertTrue("Expected navy #000080 watermark pixels, got $navyFillPixels", navyFillPixels > 20)

            // Verify outer 2.5% corner stays untouched so 16dp rounded corners cannot clip the text
            var cornerBleedPixels = 0
            for (x in 978 until 1000) {
                for (y in 728 until 750) {
                    if (marked.getPixel(x, y) != Color.BLACK) cornerBleedPixels++
                }
            }
            assertEquals("Watermark should stay clear of the extreme bottom-right corner", 0, cornerBleedPixels)
        } finally {
            marked.recycle()
            dark.recycle()
        }
    }

    @Test
    fun compressWithWatermarkAndBudget_startsAtQuality85ForSmallCleanImage() {
        val clean = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        clean.eraseColor(Color.rgb(235, 242, 250))
        try {
            val encoded = MediaStorageManager.compressWithWatermarkAndBudget(clean)
            assertTrue(encoded.bytes.isNotEmpty())
            assertTrue(encoded.bytes.size.toLong() <= MediaStorageManager.MAX_JPEG_BYTES)
            assertEquals(MediaStorageManager.INITIAL_JPEG_QUALITY, encoded.qualityUsed)
            assertFalse(encoded.downscaledToFallback)
            assertEquals(1600, encoded.widthPx)
            assertEquals(1200, encoded.heightPx)

            // Verify valid JPEG output
            val decoded = BitmapFactory.decodeByteArray(encoded.bytes, 0, encoded.bytes.size)
            assertEquals(1600, decoded.width)
            assertEquals(1200, decoded.height)
            decoded.recycle()
        } finally {
            clean.recycle()
        }
    }

    @Test
    fun compressWithWatermarkAndBudget_fallsBackTo1280WhenHighEntropyExceeds400KB() {
        val noisy = Bitmap.createBitmap(1600, 1200, Bitmap.Config.ARGB_8888)
        val rng = Random(42L)
        val pixels = IntArray(1600 * 1200)
        for (i in pixels.indices) {
            pixels[i] = Color.rgb(rng.nextInt(256), rng.nextInt(256), rng.nextInt(256))
        }
        noisy.setPixels(pixels, 0, 1600, 0, 0, 1600, 1200)
        try {
            val encoded = MediaStorageManager.compressWithWatermarkAndBudget(noisy)
            assertTrue(encoded.bytes.isNotEmpty())
            assertTrue("Quality must never drop below 70", encoded.qualityUsed >= MediaStorageManager.MIN_JPEG_QUALITY)
            assertTrue("Should fall back to 1280px for uncompressible noisy 1600px image", encoded.downscaledToFallback)
            assertEquals(1280, encoded.widthPx)
            assertEquals(960, encoded.heightPx)
            assertNotEquals(0, encoded.bytes.size)
        } finally {
            noisy.recycle()
        }
    }
}
