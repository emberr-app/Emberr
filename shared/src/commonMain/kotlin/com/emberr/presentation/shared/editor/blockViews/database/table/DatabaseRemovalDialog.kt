// The dialog that asks before removing a database column or property, and says how many filled-in values go with it.
package com.emberr.presentation.shared.editor.blockViews.database.table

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
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonDanger
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.editor.blockViews.database.DatabaseBlockEditor
import com.emberr.presentation.shared.editor.blockViews.database.displayLabelOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.database_delete_property
import emberr.shared.generated.resources.database_delete_property_question
import emberr.shared.generated.resources.database_delete_property_with_values
import emberr.shared.generated.resources.database_delete_shared_property_question
import emberr.shared.generated.resources.database_remove_column
import emberr.shared.generated.resources.database_remove_column_question
import emberr.shared.generated.resources.database_remove_column_with_values
import emberr.shared.generated.resources.editor_remove
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val DialogMessageAlpha = 0.75f
private val DialogMessageButtonsGap = 20.dp
private val DialogButtonGap = 8.dp

/** What the user asked to remove: a column from this database, or a property itself. */
internal sealed interface DatabaseRemoval {
    /** Removes [column] from this database only. */
    data class Column(val column: DatabaseColumnTarget) : DatabaseRemoval
    /** Deletes [property], from every database when [isShared]. */
    data class Property(val property: DatabaseCustomProperty, val isShared: Boolean) : DatabaseRemoval
}

/** Asks before removing a column or deleting a property, saying how many rows hold a value, then does it. */
@Composable
internal fun DatabaseRemovalDialog(
    removal: DatabaseRemoval,
    block: DatabaseBlock,
    rowCount: Int,
    editor: DatabaseBlockEditor,
    onDismiss: () -> Unit
) {
    when (removal) {
        is DatabaseRemoval.Column -> {
            val label = block.displayLabelOf(removal.column)
            DatabaseConfirmDialog(
                title = stringResource(Res.string.database_remove_column),
                message = if (rowCount == 0) {
                    stringResource(Res.string.database_remove_column_question, label)
                } else {
                    pluralStringResource(Res.plurals.database_remove_column_with_values, rowCount, label, rowCount)
                },
                confirmText = stringResource(Res.string.editor_remove),
                onDismiss = onDismiss,
                onConfirm = {
                    onDismiss()
                    editor.removeColumn(block.id, removal.column)
                }
            )
        }
        is DatabaseRemoval.Property -> {
            val name = removal.property.name
            DatabaseConfirmDialog(
                title = stringResource(Res.string.database_delete_property),
                message = when {
                    removal.isShared -> stringResource(Res.string.database_delete_shared_property_question, name)
                    rowCount == 0 -> stringResource(Res.string.database_delete_property_question, name)
                    else -> pluralStringResource(Res.plurals.database_delete_property_with_values, rowCount, name, rowCount)
                },
                confirmText = stringResource(Res.string.common_delete),
                onDismiss = onDismiss,
                onConfirm = {
                    onDismiss()
                    if (removal.isShared) editor.deleteSharedProperty(removal.property.id) else editor.deleteProperty(block.id, removal.property.id)
                }
            )
        }
    }
}

/** Shows a dialog with a title, a message, Cancel and a red confirm button. */
@Composable
private fun DatabaseConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    EmberrAlertDialog(onDismissRequest = onDismiss, title = title) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = DialogMessageAlpha)
        )
        Spacer(modifier = Modifier.height(DialogMessageButtonsGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DialogButtonGap)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
            EmberrButtonDanger(text = confirmText, onClick = onConfirm, modifier = Modifier.weight(1f))
        }
    }
}
