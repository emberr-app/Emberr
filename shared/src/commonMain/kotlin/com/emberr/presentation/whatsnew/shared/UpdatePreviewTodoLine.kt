// One to-do line, drawn with the app's checkbox, that several What's New previews show inside their notes.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.controls.EmberrCheckbox

internal val UpdatePreviewLineHeight = 36.dp
internal val UpdatePreviewSubtaskIndent = 28.dp
internal val UpdatePreviewCheckboxCenterX = 12.dp
private val CheckboxToTextGap = 6.dp

/** A to-do line of fixed height: the checkbox, its text crossed out once ticked, and anything shown after the text. */
@Composable
internal fun UpdatePreviewTodoLine(
    text: String,
    isChecked: Boolean,
    modifier: Modifier = Modifier,
    isInProgress: Boolean = false,
    indentLevel: Int = 0,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(UpdatePreviewLineHeight)
            .padding(start = UpdatePreviewSubtaskIndent * indentLevel)
    ) {
        EmberrCheckbox(checked = isChecked, onCheckedChange = null, isInProgress = isInProgress)
        Spacer(modifier = Modifier.width(CheckboxToTextGap))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isChecked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onBackground,
            textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
            maxLines = 1
        )
        trailing()
    }
}
