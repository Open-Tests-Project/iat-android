package com.zsimolabs.iat.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.zsimolabs.iat.core.TestDefinition
import com.zsimolabs.iat.core.trimmed
import java.io.ByteArrayOutputStream
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Turns the picture files of a test into pictures that can be drawn. A
 * picture is decoded when its file is imported, to know that this device can
 * draw it, and again before a session's first block, so that no trial waits
 * for it: the onset time of a trial must not include decoding.
 */
object PictureDecoder {
    /** Whether this device can draw a picture file. */
    fun canShow(file: ByteArray): Boolean = bitmap(file, 64) != null

    /** The picture upright, decoded now and no larger than [maxPixels] on its longer side; nothing when it cannot be read. */
    fun bitmap(file: ByteArray, maxPixels: Int): Bitmap? = try {
        storedSize(file)?.let { (width, height) ->
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize(max(width, height), maxPixels)
                inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
            }
            BitmapFactory.decodeByteArray(file, 0, file.size, options)?.let { fitted(it, maxPixels, orientation(file)) }
        }
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    /**
     * The pictures of a test by name, decoded for a square of [pixels] and
     * handed to the graphics memory where the device allows it, so that the
     * first drawing of a picture has nothing left to do.
     */
    fun images(definition: TestDefinition, pixels: Float): Map<String, ImageBitmap> = buildMap {
        for ((name, picture) in definition.pictures.orEmpty()) {
            val bitmap = picture.bytes?.let { bitmap(it, ceil(pixels).toInt()) } ?: continue
            val ready = bitmap.copy(Bitmap.Config.HARDWARE, false) ?: bitmap
            ready.prepareToDraw()
            put(name, ready.asImageBitmap())
        }
    }

    /** The size of a picture file in pixels, as it is drawn; nothing when it cannot be read. */
    fun size(file: ByteArray): kotlin.Pair<Int, Int>? = storedSize(file)?.let { (width, height) ->
        if (orientation(file) >= ExifInterface.ORIENTATION_TRANSPOSE) height to width else width to height
    }

    private fun storedSize(file: ByteArray): kotlin.Pair<Int, Int>? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(file, 0, file.size, options)
        return if (options.outWidth > 0 && options.outHeight > 0) options.outWidth to options.outHeight else null
    }

    /** Which way a camera held the picture, as the file says it. */
    private fun orientation(file: ByteArray): Int = try {
        ExifInterface(file.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } catch (_: Exception) {
        // A file without such a note, or of a kind the reader does not know.
        ExifInterface.ORIENTATION_NORMAL
    }

    private fun fitted(bitmap: Bitmap, maxPixels: Int, orientation: Int): Bitmap {
        val (width, height) = fittedSize(bitmap.width, bitmap.height, maxPixels)
        val matrix = Matrix()
        matrix.setScale(width.toFloat() / bitmap.width, height.toFloat() / bitmap.height)
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { matrix.postRotate(90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { matrix.postRotate(-90f); matrix.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(-90f)
        }
        return if (matrix.isIdentity) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    /** By how much to divide a picture while it is read: a power of two that leaves it at least as large as asked. */
    internal fun sampleSize(longer: Int, maxPixels: Int): Int {
        var sample = 1
        while (longer / (sample * 2) >= maxPixels) sample *= 2
        return sample
    }

    /** The size of a picture made to fit, with its proportions; one that fits already keeps its own. */
    internal fun fittedSize(width: Int, height: Int, maxPixels: Int): kotlin.Pair<Int, Int> {
        val longer = max(width, height)
        if (longer <= maxPixels) return width to height
        fun scaled(side: Int) = (side.toDouble() * maxPixels / longer).roundToInt().coerceAtLeast(1)
        return scaled(width) to scaled(height)
    }
}

/** Makes the file of a picture someone picked fit a test file. */
object PictureMaker {
    /**
     * The longer side of a picture made here, in pixels: as many as the
     * largest square a picture is shown in has, and what the format advises.
     */
    const val MAX_PIXELS = 720

    /**
     * The file to keep for a picked picture: a PNG or a JPEG no larger than a
     * picture of a test may be, at most [MAX_PIXELS] on its longer side,
     * upright, in sRGB, and without what a camera writes into a file (the
     * place, the device, the time). Nothing when the device cannot read it.
     *
     * A picture with transparency and a drawing stay PNG; a photo becomes a
     * JPEG, also when it came as a PNG, which would weigh many times more.
     */
    fun file(picked: ByteArray, maxBytes: Int = TestDefinition.Picture.MAX_BYTES): ByteArray? {
        val cameAsPng = TestDefinition.Picture.type(picked) == TestDefinition.Picture.PNG
        var side = MAX_PIXELS
        while (side >= 32) {
            val bitmap = PictureDecoder.bitmap(picked, side) ?: return null
            val opaque = isOpaque(bitmap)
            val jpeg = if (opaque) encoded(bitmap, Bitmap.CompressFormat.JPEG) else null
            val png = if (cameAsPng || !opaque) encoded(bitmap, Bitmap.CompressFormat.PNG) else null
            smaller(png, jpeg, maxBytes)?.let { return it }
            side = side * 3 / 4
        }
        return null
    }

    /** The file to keep of the two; nothing when neither is small enough. */
    internal fun smaller(png: ByteArray?, jpeg: ByteArray?, maxBytes: Int): ByteArray? {
        // A photo saved as a PNG weighs several times its JPEG; a drawing does not.
        if (png != null && png.size <= maxBytes && (jpeg == null || png.size <= 3L * jpeg.size)) return png
        return jpeg?.takeIf { it.size <= maxBytes }
    }

    /** Many files have room for transparency and use none of it: what counts is what the picture shows. */
    private fun isOpaque(bitmap: Bitmap): Boolean {
        if (!bitmap.hasAlpha()) return true
        val row = IntArray(bitmap.width)
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            if (row.any { it ushr 24 != 0xFF }) return false
        }
        return true
    }

    private fun encoded(bitmap: Bitmap, format: Bitmap.CompressFormat): ByteArray? {
        val file = ByteArrayOutputStream()
        return if (bitmap.compress(format, 85, file)) file.toByteArray() else null
    }
}

/**
 * What to say for a stimulus: the word, or the picture's description in the
 * language, or failing that its name.
 */
fun TestDefinition.spokenText(stimulus: String, language: String): String {
    val picture = picture(stimulus) ?: return stimulus
    val description = picture.description?.get(language) ?: picture.description?.get(defaultLanguage)
    return description?.trimmed()?.ifEmpty { null } ?: stimulus
}
