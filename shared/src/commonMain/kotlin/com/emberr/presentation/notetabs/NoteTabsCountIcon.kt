// The icon of the bottom bar's open notes button: a rounded square with the number of open notes.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_tabs_title
import org.jetbrains.compose.resources.stringResource

private val IconSize = 20.dp
private val OutlineWidth = 18.5.dp
private val OutlineHeight = 18.dp
private val OutlineCornerRadius = 4.dp
private val OutlineLineWidth = 1.25.dp
private val CountTextSize = 10.dp

/** Draws the count in a square that looks as big as the home icon, slightly wider than high, with the count at a fixed size so it always fits. */
@Composable
internal fun NoteTabsCountIcon(count: Int, tint: Color) {
    val tabsLabel = stringResource(Res.string.note_tabs_title)
    val countTextSize = with(LocalDensity.current) { CountTextSize.toSp() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(IconSize)
            .drawBehind { drawCountOutline(tint) }
            .semantics { contentDescription = tabsLabel }
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = countTextSize,
                lineHeight = countTextSize,
                letterSpacing = 0.sp
            ),
            fontWeight = FontWeight.Medium,
            color = tint,
            maxLines = 1
        )
    }
}

/** Draws the outline in the middle of the icon, with exactly the line width of the home icon. */
private fun DrawScope.drawCountOutline(color: Color) {
    val lineWidth = OutlineLineWidth.toPx()
    // The line is drawn half inside and half outside its path, so the path is one line width smaller than the outline
    val pathSize = Size(OutlineWidth.toPx() - lineWidth, OutlineHeight.toPx() - lineWidth)
    drawRoundRect(
        color = color,
        topLeft = Offset((size.width - pathSize.width) / 2, (size.height - pathSize.height) / 2),
        size = pathSize,
        cornerRadius = CornerRadius(OutlineCornerRadius.toPx() - lineWidth / 2),
        style = Stroke(lineWidth)
    )
}
