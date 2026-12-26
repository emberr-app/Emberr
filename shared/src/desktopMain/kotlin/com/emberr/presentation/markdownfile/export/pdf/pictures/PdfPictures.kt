// Reads the pictures a text file links to and makes them ready for a PDF.
package com.emberr.presentation.markdownfile.export.pdf.pictures

import com.emberr.presentation.markdownfile.links.localFileFor
import com.emberr.presentation.markdownfile.pictures.LARGEST_PICTURE_BYTES
import kotlin.math.roundToInt
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.impl.use
import java.io.File
import java.io.IOException

private const val MOST_PIXELS_ON_A_SIDE = 2000f
private const val JPEG_QUALITY = 90
private val jpegExtensions = setOf("jpg", "jpeg")

/** A picture stored in the PDF, with the size it has in its file, in pixels. */
internal class PdfPicture(val image: PDImageXObject, val width: Int, val height: Int)

/** The pictures of one text file, whose links start from the given folder. */
internal class PdfPictures(private val document: PDDocument, private val folder: File) {

    private val pictureByFile = mutableMapOf<File, PdfPicture?>()

    /** Returns the picture at an address, or null when there is none on this computer that can be shown. */
    fun pictureAt(address: String): PdfPicture? {
        val file = localFileFor(address, folder) ?: return null
        if (file !in pictureByFile) pictureByFile[file] = readPicture(file)
        return pictureByFile[file]
    }

    /** Reads one picture; files that aren't pictures give null. */
    private fun readPicture(file: File): PdfPicture? {
        if (!file.isFile || file.length() > LARGEST_PICTURE_BYTES) return null
        return try {
            Image.makeFromEncoded(file.readBytes()).use { image ->
                val bytes = shrunkBytesOf(image, isPhoto = file.extension.lowercase() in jpegExtensions)
                PdfPicture(PDImageXObject.createFromByteArray(document, bytes, file.name), image.width, image.height)
            }
        } catch (_: IOException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    /** Draws the picture upright, and smaller when it has more pixels than paper can show; only photos lose a little quality. */
    private fun shrunkBytesOf(image: Image, isPhoto: Boolean): ByteArray {
        val scale = minOf(1f, MOST_PIXELS_ON_A_SIDE / maxOf(image.width, image.height))
        val width = (image.width * scale).roundToInt().coerceAtLeast(1)
        val height = (image.height * scale).roundToInt().coerceAtLeast(1)
        return Surface.makeRasterN32Premul(width, height).use { surface ->
            surface.canvas.drawImageRect(
                image = image,
                src = Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                dst = Rect.makeWH(width.toFloat(), height.toFloat()),
                samplingMode = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR),
                paint = null,
                strict = true
            )
            if (isPhoto) encodedBytesOf(surface, EncodedImageFormat.JPEG, JPEG_QUALITY) else pngBytesOf(surface)
        }
    }
}

/** Returns what is drawn on a surface as a PNG file, which keeps every pixel. */
internal fun pngBytesOf(surface: Surface): ByteArray = encodedBytesOf(surface, EncodedImageFormat.PNG, quality = 100)

/** Returns what is drawn on a surface as a picture file. */
private fun encodedBytesOf(surface: Surface, format: EncodedImageFormat, quality: Int): ByteArray =
    surface.makeImageSnapshot().use { image ->
        val data = image.encodeToData(format, quality) ?: throw IOException("The picture can't be written as $format")
        data.use { it.bytes }
    }
