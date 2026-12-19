// The app's secondary filled button, on the control color.
package com.emberr.presentation.shared.components.buttons

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.controls.emberrControlContainerColor
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.visuals.WavingDots
import com.emberr.presentation.shared.components.visuals.highContrastBorderStroke


val EmberrButtonSecondaryShape = RoundedCornerShape(12.dp)

/** The secondary action button, like Cancel: control color, rounded, one line of text that shrinks to fit. */
@Composable
fun EmberrButtonSecondary(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showsWavingDots: Boolean = false
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(46.dp),
        enabled = enabled,
        shape = EmberrButtonSecondaryShape,
        border = highContrastBorderStroke,
        colors = ButtonDefaults.buttonColors(
            containerColor = emberrControlContainerColor(),
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.bodyLarge),
            modifier = Modifier.weight(1f, fill = false)
        )
        if (showsWavingDots) {
            WavingDots(style = MaterialTheme.typography.bodyLarge)
        }
    }
}