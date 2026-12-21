// The prompt shown when Move to is pointed at another space: notes can't move between spaces, so it offers to copy them.
package com.emberr.presentation.shared.move

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.components_copy
import emberr.shared.generated.resources.components_copy_to_other_space_message
import emberr.shared.generated.resources.components_copy_to_other_space_title
import org.jetbrains.compose.resources.stringResource

private val MessageBottomSpace = 24.dp
private val ButtonGap = 10.dp
private const val MESSAGE_ALPHA = 0.75f

/** Asks whether to copy the notes into spaceName, since they can't move there; Copy calls onCopy and Cancel calls onDismiss. */
@Composable
internal fun CopyToOtherSpaceDialog(spaceName: String, onDismiss: () -> Unit, onCopy: () -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.components_copy_to_other_space_title, spaceName)
    ) {
        Text(
            text = stringResource(Res.string.components_copy_to_other_space_message, spaceName),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = MESSAGE_ALPHA)
        )
        Spacer(Modifier.height(MessageBottomSpace))
        Row(horizontalArrangement = Arrangement.spacedBy(ButtonGap)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.components_copy),
                onClick = onCopy,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
