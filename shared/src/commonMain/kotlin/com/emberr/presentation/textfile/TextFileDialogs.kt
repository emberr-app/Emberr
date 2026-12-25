// Asks what to do when an open text file was changed by another app or couldn't be saved.
package com.emberr.presentation.textfile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
import emberr.shared.generated.resources.textfile_changed_message
import emberr.shared.generated.resources.textfile_changed_title
import emberr.shared.generated.resources.textfile_close_without_saving
import emberr.shared.generated.resources.textfile_keep_mine
import emberr.shared.generated.resources.textfile_save_failed
import emberr.shared.generated.resources.textfile_save_failed_message
import emberr.shared.generated.resources.textfile_try_again
import emberr.shared.generated.resources.textfile_use_other
import org.jetbrains.compose.resources.stringResource

private const val MESSAGE_ALPHA = 0.75f
private val gapAboveButtons = 20.dp
private val gapBetweenButtons = 8.dp

/** Asks which version of the file to keep; it stays open until one is picked, because either choice drops text. */
@Composable
fun TextFileChangedDialog(fileName: String, onKeepMine: () -> Unit, onUseOther: () -> Unit) {
    TextFileChoiceDialog(
        title = stringResource(Res.string.textfile_changed_title),
        message = stringResource(Res.string.textfile_changed_message, fileName),
        secondaryText = stringResource(Res.string.textfile_use_other),
        onSecondary = onUseOther,
        primaryText = stringResource(Res.string.textfile_keep_mine),
        onPrimary = onKeepMine,
        onDismiss = {}
    )
}

/** Warns that closing the file now loses text, and offers to save again. */
@Composable
fun TextFileNotSavedDialog(
    fileName: String,
    onTryAgain: () -> Unit,
    onCloseWithoutSaving: () -> Unit,
    onDismiss: () -> Unit
) {
    TextFileChoiceDialog(
        title = stringResource(Res.string.textfile_save_failed),
        message = stringResource(Res.string.textfile_save_failed_message, fileName),
        secondaryText = stringResource(Res.string.textfile_close_without_saving),
        onSecondary = onCloseWithoutSaving,
        primaryText = stringResource(Res.string.textfile_try_again),
        onPrimary = onTryAgain,
        onDismiss = onDismiss
    )
}

/** Shows a message above two buttons. */
@Composable
private fun TextFileChoiceDialog(
    title: String,
    message: String,
    secondaryText: String,
    onSecondary: () -> Unit,
    primaryText: String,
    onPrimary: () -> Unit,
    onDismiss: () -> Unit
) {
    EmberrAlertDialog(onDismissRequest = onDismiss, title = title) {
        Text(
            text = message,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = MESSAGE_ALPHA)
        )
        Spacer(Modifier.height(gapAboveButtons))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gapBetweenButtons)) {
            EmberrButtonSecondary(text = secondaryText, onClick = onSecondary, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = primaryText, onClick = onPrimary, modifier = Modifier.weight(1f))
        }
    }
}
