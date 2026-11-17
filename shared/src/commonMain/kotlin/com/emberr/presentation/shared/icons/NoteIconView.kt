package com.emberr.presentation.shared.icons

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.emberr.domain.icons.NoteIconValue
import com.emberr.domain.icons.PackIconShape
import com.emberr.domain.icons.ReiconPack
import com.emberr.domain.util.media.MediaStorageHelper
import okio.Path.Companion.toPath
import org.koin.compose.koinInject

private val packIconVectors = mutableMapOf<String, ImageVector>()
private val StrokeCaps = listOf(StrokeCap.Butt, StrokeCap.Round, StrokeCap.Square)
private val StrokeJoins = listOf(StrokeJoin.Miter, StrokeJoin.Round, StrokeJoin.Bevel)

fun PackIconShape.toImageVector(): ImageVector {
    val builder = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    )
    layers.forEach { layer ->
        val hasStroke = layer.strokeWidth > 0f
        builder.addPath(
            pathData = PathParser().parsePathString(layer.pathData).toNodes(),
            pathFillType = if (layer.usesEvenOddFill) PathFillType.EvenOdd else PathFillType.NonZero,
            fill = if (layer.fills) SolidColor(Color.Black) else null,
            fillAlpha = layer.alpha,
            stroke = if (hasStroke) SolidColor(Color.Black) else null,
            strokeAlpha = layer.alpha,
            strokeLineWidth = layer.strokeWidth,
            strokeLineCap = StrokeCaps[layer.strokeCap],
            strokeLineJoin = StrokeJoins[layer.strokeJoin],
            strokeLineMiter = layer.strokeMiterLimit
        )
    }
    return builder.build()
}

fun PackIconShape.cachedImageVector(): ImageVector =
    packIconVectors.getOrPut(savedText) { toImageVector() }

@Composable
private fun rememberPackIconVector(icon: NoteIconValue.PackIcon): ImageVector? {
    var vector by remember(icon) { mutableStateOf(packIconVectors[icon.savedText]) }
    LaunchedEffect(icon) {
        if (vector == null) vector = ReiconPack.icon(icon.name, icon.weight)?.cachedImageVector()
    }
    return vector
}

@Composable
fun NoteIconView(
    savedIcon: String,
    iconSize: Dp,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    emoji: @Composable (String) -> Unit
) {
    val iconValue = remember(savedIcon) { NoteIconValue.fromSaved(savedIcon) }
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        when (iconValue) {
            is NoteIconValue.Emoji -> emoji(iconValue.emoji)
            is NoteIconValue.PackIcon -> {
                val vector = rememberPackIconVector(iconValue)
                Box(modifier = Modifier.size(iconSize)) {
                    if (vector != null) Icon(vector, contentDescription = null, tint = tint, modifier = Modifier.fillMaxSize())
                }
            }
            is NoteIconValue.ImageIcon -> {
                val mediaStorageHelper = koinInject<MediaStorageHelper>()
                val imagePath = remember(iconValue.fileName) { mediaStorageHelper.getAbsoluteMediaPath(iconValue.fileName).toPath() }
                AsyncImage(
                    model = imagePath,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(iconSize).clip(RoundedCornerShape(iconSize * 0.22f))
                )
            }
            null -> Unit
        }
    }
}
