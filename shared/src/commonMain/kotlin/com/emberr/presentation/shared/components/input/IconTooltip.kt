package com.emberr.presentation.shared.components.input

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.text.textWithBoldMarkedParts
import com.emberr.presentation.shared.components.visuals.emberrBorder

enum class IconTooltipPosition { Below, Above, Start }

private val HintLinesShape = RoundedCornerShape(10.dp)
private const val HintLineTextAlpha = 0.6f

@Composable
expect fun IconTooltip(
    text: String?,
    position: IconTooltipPosition = IconTooltipPosition.Below,
    shortcutHint: String? = null,
    content: @Composable () -> Unit
)

@Composable
expect fun HintLinesTooltip(
    linesWithBoldMarkedWords: List<String>,
    content: @Composable () -> Unit
)

@Composable
internal fun HintLinesBubble(linesWithBoldMarkedWords: List<String>) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.surface, HintLinesShape)
            .emberrBorder(HintLinesShape)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        linesWithBoldMarkedWords.forEach { line ->
            Text(
                text = textWithBoldMarkedParts(line, boldColor = MaterialTheme.colorScheme.onSurface),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = HintLineTextAlpha),
                maxLines = 1
            )
        }
    }
}
