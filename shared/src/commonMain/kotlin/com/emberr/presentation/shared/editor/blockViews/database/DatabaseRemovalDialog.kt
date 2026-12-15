package com.emberr.presentation.shared.editor.blockViews.database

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

internal sealed interface DatabaseRemoval {
    data class Column(val column: DatabaseColumnTarget) : DatabaseRemoval
    data class Property(val property: DatabaseCustomProperty, val isShared: Boolean) : DatabaseRemoval
}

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
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
            EmberrButtonDanger(text = confirmText, onClick = onConfirm, modifier = Modifier.weight(1f))
        }
    }
}
