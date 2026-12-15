package com.emberr.presentation.shared.components.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.home_name_placeholder
import emberr.shared.generated.resources.home_rename
import emberr.shared.generated.resources.home_rename_subtitle
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.controls.EmberrTextField

@Composable
fun NameBottomSheet(
    expanded: Boolean,
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    title: String = stringResource(Res.string.home_rename),
    subtitle: String = stringResource(Res.string.home_rename_subtitle),
    confirmLabel: String = stringResource(Res.string.common_save),
    placeholder: String = stringResource(Res.string.home_name_placeholder)
) {
    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = title,
        subtitle = subtitle
    ) { closeAnd ->
        var typedName by remember(currentName) { mutableStateOf(currentName) }
        val confirmTypedName = { if (typedName.isNotBlank()) closeAnd { onConfirm(typedName.trim()) } }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
            EmberrTextField(
                value = typedName,
                onValueChange = { typedName = it },
                placeholder = placeholder,
                modifier = Modifier.fillMaxWidth(),
                onSubmit = confirmTypedName
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { closeAnd(onDismiss) },
                    modifier = Modifier.weight(1f)
                )
                EmberrButtonPrimary(
                    text = confirmLabel,
                    onClick = confirmTypedName,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
