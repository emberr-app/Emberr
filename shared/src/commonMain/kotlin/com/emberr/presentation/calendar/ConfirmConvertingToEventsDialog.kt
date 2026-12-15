package com.emberr.presentation.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_convert
import emberr.shared.generated.resources.common_cancel
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ConfirmConvertingToEventsDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit,
    onConvert: () -> Unit
) {
    EmberrAlertDialog(onDismissRequest = onDismiss, title = title) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.calendar_convert),
                onClick = onConvert,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
