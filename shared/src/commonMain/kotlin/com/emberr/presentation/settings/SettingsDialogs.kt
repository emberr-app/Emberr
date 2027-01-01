// The questions Settings asks before turning something off or clearing it, and the sheet with the top bar fades.
package com.emberr.presentation.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.settings_clear_all_data_dialog_message
import emberr.shared.generated.resources.settings_clear_all_data_dialog_title
import emberr.shared.generated.resources.settings_top_bar_fade
import emberr.shared.generated.resources.settings_top_bar_fade_progressive
import emberr.shared.generated.resources.settings_top_bar_fade_subtitle
import emberr.shared.generated.resources.settings_turn_off
import emberr.shared.generated.resources.settings_turn_off_ai_dialog_message
import emberr.shared.generated.resources.settings_turn_off_ai_dialog_title
import emberr.shared.generated.resources.settings_unpair
import emberr.shared.generated.resources.settings_unpair_dialog_message_desktop
import emberr.shared.generated.resources.settings_unpair_dialog_message_phone
import emberr.shared.generated.resources.settings_unpair_dialog_title
import com.emberr.presentation.shared.TopBarFadeStyle
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.label

/** Picks how content fades under the top bar. */
@Composable
internal fun TopBarFadeStyleSheet(
    selectedFadeStyle: TopBarFadeStyle,
    isProgressive: Boolean,
    onFadeStylePicked: (String) -> Unit,
    onProgressiveChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    EmberrBottomSheet(
        expanded = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.settings_top_bar_fade),
        subtitle = stringResource(Res.string.settings_top_bar_fade_subtitle),
        contentHorizontalPadding = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            TopBarFadeStyle.entries.filter { isDebugBuild || it != TopBarFadeStyle.FALLBACK }.forEach { option ->
                EmberrBottomSheetOption(
                    label = option.label(isProgressive),
                    isSelected = option == selectedFadeStyle,
                    onClick = {
                        onFadeStylePicked(option.name)
                        onDismiss()
                    }
                )
            }

            if (selectedFadeStyle != TopBarFadeStyle.NONE && !selectedFadeStyle.isAlwaysFlatOnThisPlatform) {
                EmberrBottomSheetOption(
                    label = stringResource(Res.string.settings_top_bar_fade_progressive),
                    onClick = { onProgressiveChange(!isProgressive) },
                    trailing = { EmberrSwitch(isOn = isProgressive) }
                )
            }

            EmberrButtonPrimary(
                text = stringResource(Res.string.common_close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
            )
        }
    }
}

/** Asks before AI features and their data go. */
@Composable
internal fun DisableAiDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_turn_off_ai_dialog_title)
    ) {
        Text(
            text = stringResource(Res.string.settings_turn_off_ai_dialog_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.settings_turn_off),
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/** Asks before everything on this device is erased. */
@Composable
internal fun ClearAllDataDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_clear_all_data_dialog_title)
    ) {
        Text(
            text = stringResource(Res.string.settings_clear_all_data_dialog_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = onConfirm,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = EmberrShadowElevation.None)
            ) {
                Text(stringResource(Res.string.common_delete), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

/** Asks before LAN sync forgets the paired device. */
@Composable
internal fun UnpairDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(Res.string.settings_unpair_dialog_title)
    ) {
        Text(
            text = if (isDesktopPlatform) {
                stringResource(Res.string.settings_unpair_dialog_message_desktop)
            } else {
                stringResource(Res.string.settings_unpair_dialog_message_phone)
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.settings_unpair),
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
