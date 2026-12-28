// A number with a minus and a plus button, used by the custom repeat and custom reminder forms.
package com.emberr.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_decrease
import emberr.shared.generated.resources.calendar_increase
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ICON_ALPHA = 0.3f
private val StepperButtonShape = RoundedCornerShape(12.dp)
private val StepperButtonSize = 30.dp
private val StepperIconSize = 16.dp
private val StepperNumberMinWidth = 36.dp
private val StepperSpacing = 4.dp

/** The number between its two buttons, each turned off at its end of the allowed numbers. */
@Composable
internal fun NumberStepper(number: Int, allowedNumbers: IntRange, onNumberChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StepperSpacing)
    ) {
        StepperButton(
            icon = Res.drawable.minus,
            contentDescription = stringResource(Res.string.calendar_decrease),
            enabled = number > allowedNumbers.first,
            onClick = { onNumberChange(number - 1) }
        )
        Text(
            text = number.toString(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = StepperNumberMinWidth)
        )
        StepperButton(
            icon = Res.drawable.plus,
            contentDescription = stringResource(Res.string.calendar_increase),
            enabled = number < allowedNumbers.last,
            onClick = { onNumberChange(number + 1) }
        )
    }
}

/** A small round plus or minus button that changes a number by one. */
@Composable
private fun StepperButton(
    icon: DrawableResource,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconTooltip(text = contentDescription) {
        Box(
            modifier = Modifier
                .size(StepperButtonSize)
                .clip(StepperButtonShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else DISABLED_ICON_ALPHA),
                modifier = Modifier.size(StepperIconSize)
            )
        }
    }
}
