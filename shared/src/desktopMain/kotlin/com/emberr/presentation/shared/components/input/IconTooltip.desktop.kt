package com.emberr.presentation.shared.components.input

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.TooltipArea
import androidx.compose.foundation.TooltipPlacement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.visuals.emberrBorder

private const val TOOLTIP_DELAY_MILLIS = 400
private val TooltipGap = 6.dp
private val TooltipShape = RoundedCornerShape(50)

@OptIn(ExperimentalFoundationApi::class)
private val BelowPlacement = TooltipPlacement.ComponentRect(
    anchor = Alignment.BottomCenter,
    alignment = Alignment.BottomCenter,
    offset = DpOffset(0.dp, TooltipGap)
)

@OptIn(ExperimentalFoundationApi::class)
private val AbovePlacement = TooltipPlacement.ComponentRect(
    anchor = Alignment.TopCenter,
    alignment = Alignment.TopCenter,
    offset = DpOffset(0.dp, -TooltipGap)
)

@OptIn(ExperimentalFoundationApi::class)
private val StartPlacement = TooltipPlacement.ComponentRect(
    anchor = Alignment.CenterStart,
    alignment = Alignment.CenterStart,
    offset = DpOffset(-TooltipGap, 0.dp)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun IconTooltip(
    text: String?,
    position: IconTooltipPosition,
    shortcutHint: String?,
    content: @Composable () -> Unit
) {
    if (text == null) {
        content()
        return
    }
    TooltipArea(
        tooltip = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface, TooltipShape)
                    .emberrBorder(TooltipShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                if (shortcutHint != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = shortcutHint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        maxLines = 1
                    )
                }
            }
        },
        delayMillis = TOOLTIP_DELAY_MILLIS,
        tooltipPlacement = when (position) {
            IconTooltipPosition.Below -> BelowPlacement
            IconTooltipPosition.Above -> AbovePlacement
            IconTooltipPosition.Start -> StartPlacement
        },
        content = content
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
actual fun HintLinesTooltip(
    linesWithBoldMarkedWords: List<String>,
    content: @Composable () -> Unit
) {
    TooltipArea(
        tooltip = { HintLinesBubble(linesWithBoldMarkedWords) },
        delayMillis = TOOLTIP_DELAY_MILLIS,
        tooltipPlacement = BelowPlacement,
        content = content
    )
}
