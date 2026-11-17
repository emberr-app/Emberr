package com.emberr.presentation.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.core.graphics.PathParser
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.ContentScale
import androidx.glance.layout.size
import androidx.glance.unit.ColorProvider
import com.emberr.domain.icons.NoteIconValue
import com.emberr.domain.icons.PackIconShape
import com.emberr.domain.icons.ReiconPack
import com.emberr.domain.icons.emojiIconOrNull
import com.emberr.domain.util.media.MediaStorageHelper
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import java.io.File
import kotlin.math.roundToInt

private const val PACK_ICON_BITMAP_SIZE_PIXELS = 96
private const val ICON_BITMAP_TARGET_SIZE_PIXELS = 160
private val strokeCaps = arrayOf(Paint.Cap.BUTT, Paint.Cap.ROUND, Paint.Cap.SQUARE)
private val strokeJoins = arrayOf(Paint.Join.MITER, Paint.Join.ROUND, Paint.Join.BEVEL)

@Serializable
data class WidgetIconImage(val absolutePath: String, val isTintable: Boolean)

fun widgetEmojiIcon(savedIcon: String?): String? = emojiIconOrNull(savedIcon)?.trim()?.takeIf { it.isNotEmpty() }

class WidgetNoteIconFiles(
    private val context: Context,
    private val mediaStorageHelper: MediaStorageHelper
) {
    suspend fun imageFor(savedIcon: String?): WidgetIconImage? =
        when (val iconValue = NoteIconValue.fromSaved(savedIcon)) {
            is NoteIconValue.PackIcon -> packIconFile(iconValue)?.let { file -> WidgetIconImage(file.absolutePath, isTintable = true) }
            is NoteIconValue.ImageIcon -> mediaStorageHelper.getAbsoluteMediaPath(iconValue.fileName)
                .takeIf { path -> File(path).exists() }
                ?.let { path -> WidgetIconImage(path, isTintable = false) }
            is NoteIconValue.Emoji, null -> null
        }

    private suspend fun packIconFile(icon: NoteIconValue.PackIcon): File? {
        val file = File(context.noBackupFilesDir, "widget_icons/${icon.weight.savedName}_${icon.name}.png")
        if (file.exists()) return file
        val shape = ReiconPack.icon(icon.name, icon.weight) ?: return null
        return try {
            file.parentFile?.mkdirs()
            val bitmap = shape.toBlackBitmap(PACK_ICON_BITMAP_SIZE_PIXELS)
            file.outputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, output) }
            file
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (cause: Exception) {
            WidgetLog.e("Could not draw a pack icon for a widget", cause)
            null
        }
    }
}

private fun PackIconShape.toBlackBitmap(sizePixels: Int): Bitmap {
    val bitmap = Bitmap.createBitmap(sizePixels, sizePixels, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.scale(sizePixels / 24f, sizePixels / 24f)
    layers.forEach { layer ->
        val path = PathParser.createPathFromPathData(layer.pathData).apply {
            fillType = if (layer.usesEvenOddFill) Path.FillType.EVEN_ODD else Path.FillType.WINDING
        }
        val layerAlpha = (layer.alpha * 255).roundToInt()
        if (layer.fills) {
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.BLACK
                alpha = layerAlpha
            })
        }
        if (layer.strokeWidth > 0f) {
            canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.BLACK
                alpha = layerAlpha
                strokeWidth = layer.strokeWidth
                strokeCap = strokeCaps[layer.strokeCap]
                strokeJoin = strokeJoins[layer.strokeJoin]
                strokeMiter = layer.strokeMiterLimit
            })
        }
    }
    return bitmap
}

@Composable
fun WidgetNoteIconImage(image: WidgetIconImage, tint: ColorProvider, size: Dp) {
    val bitmap = remember(image.absolutePath) {
        loadSampledBitmap(
            absolutePath = image.absolutePath,
            targetSidePixels = ICON_BITMAP_TARGET_SIZE_PIXELS,
            measuredSideOf = { width, height -> minOf(width, height) },
            failureMessage = "Could not load a note icon for a widget"
        )
    } ?: return
    Image(
        provider = ImageProvider(bitmap),
        contentDescription = null,
        colorFilter = if (image.isTintable) ColorFilter.tint(tint) else null,
        contentScale = ContentScale.Crop,
        modifier = GlanceModifier.size(size).then(if (image.isTintable) GlanceModifier else GlanceModifier.cornerRadius(size * 0.22f))
    )
}

fun loadSampledBitmap(
    absolutePath: String,
    targetSidePixels: Int,
    measuredSideOf: (width: Int, height: Int) -> Int,
    failureMessage: String
): Bitmap? =
    try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(absolutePath, bounds)
        if (bounds.outWidth <= 0) {
            null
        } else {
            val measuredSide = measuredSideOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (measuredSide / (sampleSize * 2) >= targetSidePixels) {
                sampleSize *= 2
            }
            BitmapFactory.decodeFile(absolutePath, BitmapFactory.Options().apply { inSampleSize = sampleSize })
        }
    } catch (cause: Exception) {
        WidgetLog.e(failureMessage, cause)
        null
    }
