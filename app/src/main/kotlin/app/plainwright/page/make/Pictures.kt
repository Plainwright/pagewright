package app.plainwright.page.make

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.net.Uri
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import java.io.ByteArrayOutputStream

/** Reading and making pictures with Android's own code, for [PhotoPdf] and [Shrink]. */
object Pictures {
    /** Pictures that can't be read small are only read when they fit in memory with room to spare. */
    private const val MAX_WHOLE = 16_000_000L

    /** The photo at [uri], turned the right way up and no bigger than [maxSide], or null when it can't be read. */
    fun photo(resolver: ContentResolver, uri: Uri, maxSide: Int, quality: Int): Jpeg? = try {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val side = maxOf(info.size.width, info.size.height)
            if (side > maxSide) {
                val scale = maxSide.toFloat() / side
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1), (info.size.height * scale).toInt().coerceAtLeast(1))
            }
        }
        jpeg(bitmap, quality)
    } catch (_: Exception) {
        null
    } catch (_: OutOfMemoryError) {
        null
    }

    val recoder = Shrink.Recoder { image, maxSide, quality ->
        val side = maxOf(image.width, image.height)
        val bitmap = if (isPlainJpeg(image)) {
            // Android reads a JPEG at a half, a quarter and so on straight away, without the whole picture in memory.
            var sample = 1
            while (side / (sample * 2) >= maxSide) sample *= 2
            image.cosObject.createRawInputStream().use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } else {
            if (image.width.toLong() * image.height > MAX_WHOLE) null else image.opaqueImage
        }
        if (bitmap == null) null else jpeg(smaller(bitmap, maxSide), quality)
    }

    /** A JPEG in ordinary colour or grey. Those for print, in four inks, Android shows wrongly. */
    private fun isPlainJpeg(image: PDImageXObject): Boolean {
        val filter = image.cosObject.filters.let { if (it is COSArray && it.size() == 1) it.getObject(0) else it }
        return filter == COSName.DCT_DECODE && image.colorSpace.numberOfComponents.let { it == 1 || it == 3 } &&
            image.colorSpace.name in setOf("DeviceRGB", "DeviceGray", "ICCBased", "CalRGB", "CalGray")
    }

    private fun smaller(bitmap: Bitmap, maxSide: Int): Bitmap {
        val side = maxOf(bitmap.width, bitmap.height)
        if (side <= maxSide) return bitmap
        val scale = maxSide.toFloat() / side
        val small = Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true,
        )
        if (small !== bitmap) bitmap.recycle()
        return small
    }

    private fun jpeg(bitmap: Bitmap, quality: Int): Jpeg {
        // A JPEG has no see-through parts; on paper those are white, not black.
        val solid = if (!bitmap.hasAlpha()) bitmap else Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
            Canvas(it).apply {
                drawColor(Color.WHITE)
                drawBitmap(bitmap, 0f, 0f, null)
            }
            bitmap.recycle()
        }
        val out = ByteArrayOutputStream()
        solid.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Jpeg(out.toByteArray(), solid.width, solid.height).also { solid.recycle() }
    }
}
