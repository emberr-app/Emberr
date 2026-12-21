// The chevron after a collapsible section's heading, turning around its own drawing so it stays in place.
package com.emberr.presentation.shared.components.visuals

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_down
import org.jetbrains.compose.resources.painterResource

private val ChevronSize = 16.dp
private val ChevronGapAfterHeading = 10.dp
private val ChevronDrop = 2.dp
private val ChevronDownDrawingCenter = TransformOrigin(pivotFractionX = 9f / 24f, pivotFractionY = 9.625f / 24f)

/** Shows the down chevron after a section heading, turned by [rotation] degrees around the chevron's own center. */
@Composable
fun SectionToggleChevron(rotation: () -> Float, contentDescription: String, tint: Color) {
    Icon(
        painter = painterResource(Res.drawable.chevron_down),
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier
            .padding(start = ChevronGapAfterHeading)
            .offset(y = ChevronDrop)
            .size(ChevronSize)
            .graphicsLayer {
                transformOrigin = ChevronDownDrawingCenter
                rotationZ = rotation()
            }
    )
}
