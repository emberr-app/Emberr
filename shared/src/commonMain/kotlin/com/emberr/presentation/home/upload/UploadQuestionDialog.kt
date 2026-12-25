// Shows the question an upload is waiting on: import linked notes, or choose the folder of linked files.
package com.emberr.presentation.home.upload

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.emberr.domain.importer.linked.LinkedFilesAnswer
import com.emberr.domain.importer.linked.LinkedFilesQuestion
import com.emberr.presentation.settings.data.importer.rememberImportFolderPicker
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.controls.EmberrCheckbox
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.home_upload_also_import_notes
import emberr.shared.generated.resources.home_upload_attachments_message
import emberr.shared.generated.resources.home_upload_attachments_title
import emberr.shared.generated.resources.home_upload_choose
import emberr.shared.generated.resources.home_upload_import_all
import emberr.shared.generated.resources.home_upload_linked_notes_folder_message
import emberr.shared.generated.resources.home_upload_linked_notes_message
import emberr.shared.generated.resources.home_upload_linked_notes_title
import emberr.shared.generated.resources.home_upload_skip
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

private val SpaceAboveButtons = 24.dp
private val SpaceAboveCheckbox = 16.dp
private val SpaceBesideCheckbox = 12.dp
private val SpaceBetweenButtons = 10.dp
private const val MESSAGE_TEXT_OPACITY = 0.75f

/** Shows the waiting upload's question, if it has one. */
@Composable
fun UploadQuestionDialog(viewModel: NoteUploadViewModel = koinViewModel()) {
    val question by viewModel.question.collectAsState()
    when (val shownQuestion = question) {
        is LinkedFilesQuestion.ImportLinkedNotes -> ImportLinkedNotesDialog(shownQuestion.noteCount, viewModel::answerQuestion)
        is LinkedFilesQuestion.ChooseFolder -> ChooseFolderDialog(shownQuestion, viewModel::answerQuestion)
        null -> Unit
    }
}

/** Asks whether to import the notes the uploaded files link to. */
@Composable
private fun ImportLinkedNotesDialog(noteCount: Int, onAnswer: (LinkedFilesAnswer?) -> Unit) {
    EmberrAlertDialog(onDismissRequest = { onAnswer(null) }, title = stringResource(Res.string.home_upload_linked_notes_title)) {
        QuestionMessage(pluralStringResource(Res.plurals.home_upload_linked_notes_message, noteCount, noteCount))
        Spacer(Modifier.height(SpaceAboveButtons))
        QuestionButtons(
            confirmText = stringResource(Res.string.home_upload_import_all),
            onConfirm = { onAnswer(LinkedFilesAnswer(folderLocation = null, importsLinkedNotes = true)) },
            onSkip = { onAnswer(null) }
        )
    }
}

/** Asks for the folder of the linked files; closing the folder picker returns to the question. */
@Composable
private fun ChooseFolderDialog(question: LinkedFilesQuestion.ChooseFolder, onAnswer: (LinkedFilesAnswer?) -> Unit) {
    var importsLinkedNotes by rememberSaveable { mutableStateOf(true) }
    val openFolderPicker = rememberImportFolderPicker { folderLocation ->
        onAnswer(LinkedFilesAnswer(folderLocation, importsLinkedNotes))
    }
    val hasAttachments = question.attachmentCount > 0
    val title = if (hasAttachments) Res.string.home_upload_attachments_title else Res.string.home_upload_linked_notes_title

    EmberrAlertDialog(onDismissRequest = { onAnswer(null) }, title = stringResource(title)) {
        if (hasAttachments) {
            QuestionMessage(
                pluralStringResource(Res.plurals.home_upload_attachments_message, question.attachmentCount, question.attachmentCount)
            )
        } else {
            QuestionMessage(
                pluralStringResource(Res.plurals.home_upload_linked_notes_folder_message, question.noteCount, question.noteCount)
            )
        }
        if (hasAttachments && question.noteCount > 0) {
            Spacer(Modifier.height(SpaceAboveCheckbox))
            LinkedNotesCheckbox(question.noteCount, importsLinkedNotes, onCheckedChange = { importsLinkedNotes = it })
        }
        Spacer(Modifier.height(SpaceAboveButtons))
        QuestionButtons(
            confirmText = stringResource(Res.string.home_upload_choose),
            onConfirm = { openFolderPicker?.invoke() },
            onSkip = { onAnswer(null) }
        )
    }
}

/** Shows the question's explanation. */
@Composable
private fun QuestionMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = MESSAGE_TEXT_OPACITY)
    )
}

/** Shows a row that chooses whether the linked notes are imported with the attachments. */
@Composable
private fun LinkedNotesCheckbox(noteCount: Int, isChecked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpaceBesideCheckbox),
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = isChecked, role = Role.Checkbox, onValueChange = onCheckedChange)
    ) {
        EmberrCheckbox(checked = isChecked, onCheckedChange = null)
        Text(
            text = pluralStringResource(Res.plurals.home_upload_also_import_notes, noteCount, noteCount),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Shows the Skip button beside the button that goes ahead. */
@Composable
private fun QuestionButtons(confirmText: String, onConfirm: () -> Unit, onSkip: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(SpaceBetweenButtons)) {
        EmberrButtonSecondary(
            text = stringResource(Res.string.home_upload_skip),
            onClick = onSkip,
            modifier = Modifier.weight(1f)
        )
        EmberrButtonPrimary(
            text = confirmText,
            onClick = onConfirm,
            modifier = Modifier.weight(1f)
        )
    }
}
