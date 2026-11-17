package com.emberr.presentation.shared.editor.formatting

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.noteHighlightColorFor
import com.emberr.ui.theme.noteTextColorFor
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.editor_close_colours
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_block_background
import emberr.shared.generated.resources.editor_text_color
import org.jetbrains.compose.resources.stringResource

val HighlightColorMenuWidth = 380.dp
private val HighlightCircleSize = 24.dp
private val RemoveHighlightMarkColor = Color(0xFFE53935)

fun Modifier.removeHighlightMark(): Modifier = this.drawBehind {
    val inset = size.minDimension * 0.24f
    drawLine(
        color = RemoveHighlightMarkColor,
        start = Offset(inset, size.height - inset),
        end = Offset(size.width - inset, inset),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round
    )
}

@Composable
fun HighlightColorCircles(onColorChosen: (String) -> Unit, onClose: () -> Unit) {
    val noteBackgroundColor = MaterialTheme.colorScheme.background
    ColorCircles(
        formatName = "highlight",
        fillColorOf = { color, isDarkTheme -> noteHighlightColorFor(color.storageName, isDarkTheme).compositeOver(noteBackgroundColor) },
        onColorChosen = onColorChosen,
        onClose = onClose
    )
}

@Composable
fun TextAndBackgroundColorCircles(onColorChosen: (String) -> Unit, onClose: () -> Unit) {
    val noteBackgroundColor = MaterialTheme.colorScheme.background
    Column(modifier = Modifier.width(IntrinsicSize.Max)) {
        ColorCirclesHeading(stringResource(Res.string.editor_text_color), onClose = onClose)
        ColorCircles(
            formatName = "textcolor",
            fillColorOf = { color, isDarkTheme -> noteTextColorFor(color.storageName, isDarkTheme) },
            onColorChosen = onColorChosen,
            onClose = onClose,
            showsCloseButton = false
        )
        ColorCirclesHeading(stringResource(Res.string.editor_block_background))
        ColorCircles(
            formatName = "background",
            fillColorOf = { color, isDarkTheme -> noteHighlightColorFor(color.storageName, isDarkTheme).compositeOver(noteBackgroundColor) },
            onColorChosen = onColorChosen,
            onClose = onClose,
            showsCloseButton = false
        )
    }
}

@Composable
private fun ColorCirclesHeading(title: String, onClose: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.weight(1f)
        )
        if (onClose != null) {
            Icon(
                Icons.Default.Close,
                stringResource(Res.string.editor_close_colours),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(14.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            )
        }
    }
}

@Composable
private fun ColorCircles(
    formatName: String,
    fillColorOf: (color: HighlightColor, isDarkTheme: Boolean) -> Color,
    onColorChosen: (String) -> Unit,
    onClose: () -> Unit,
    showsCloseButton: Boolean = true
) {
    val isDarkTheme = LocalAppIsDark.current

    Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showsCloseButton) {
            HighlightCircle(
                fillColor = MaterialTheme.colorScheme.background,
                onClick = onClose
            ) {
                Icon(
                    Icons.Default.Close,
                    stringResource(Res.string.editor_close_colours),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(HighlightCircleSize / 2)
                )
            }
        }

        HighlightCircle(
            fillColor = Color.Transparent,
            showsRemoveMark = true,
            onClick = { onColorChosen("$formatName:none") }
        )

        HighlightColor.entries.forEach { highlightColor ->
            HighlightCircle(
                fillColor = fillColorOf(highlightColor, isDarkTheme),
                onClick = { onColorChosen("$formatName:${highlightColor.storageName}") }
            )
        }
    }
}

@Composable
private fun HighlightCircle(
    fillColor: Color,
    onClick: () -> Unit,
    showsRemoveMark: Boolean = false,
    content: @Composable () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .size(HighlightCircleSize)
            .clip(CircleShape)
            .background(fillColor)
            .then(if (showsRemoveMark) Modifier.removeHighlightMark() else Modifier)
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
