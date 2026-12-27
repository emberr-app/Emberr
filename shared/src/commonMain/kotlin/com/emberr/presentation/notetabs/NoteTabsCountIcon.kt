// The icon of the bottom bar's open notes button: a rounded square with the number of open notes.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
private val IconOutlineWidth = 1.5.dp
private val IconShape = RoundedCornerShape(6.dp)
private val CountTextSize = 11.dp

/** Draws the count at a fixed size, so it fits the square whatever text size is chosen. */
@Composable
internal fun NoteTabsCountIcon(count: Int, tint: Color) {
    val openNotesLabel = stringResource(Res.string.note_tabs_title)
    val countTextSize = with(LocalDensity.current) { CountTextSize.toSp() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(IconSize)
            .border(IconOutlineWidth, tint, IconShape)
            .semantics { contentDescription = openNotesLabel }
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
