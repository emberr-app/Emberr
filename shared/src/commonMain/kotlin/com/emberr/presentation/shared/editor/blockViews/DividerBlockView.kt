// The divider blocks: a thin solid line and a row of three dots.
package com.emberr.presentation.shared.editor.blockViews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine

private val ThreeDotDividerVerticalPadding = 16.dp
private val DividerDotSize = 6.dp
private val DividerDotGap = 16.dp
private const val DIVIDER_DOT_COUNT = 3
private const val DIVIDER_DOT_ALPHA = 0.4f

@Composable
fun SolidDividerBlockView() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .height(1.5.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(), RoundedCornerShape(1.dp))
    )
}

/** Shows three centred dots that split a note into parts. */
@Composable
fun ThreeDotDividerBlockView() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = ThreeDotDividerVerticalPadding)
            .marksBlockGutterLine(),
        horizontalArrangement = Arrangement.spacedBy(DividerDotGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val dotColor = MaterialTheme.colorScheme.outline.copy(alpha = DIVIDER_DOT_ALPHA).orHighContrastLine()
        repeat(DIVIDER_DOT_COUNT) { DividerDot(color = dotColor) }
    }
}

/** Shows one round dot of the three-dot divider. */
@Composable
private fun DividerDot(color: Color) {
    Box(Modifier.size(DividerDotSize).clip(CircleShape).background(color))
}
