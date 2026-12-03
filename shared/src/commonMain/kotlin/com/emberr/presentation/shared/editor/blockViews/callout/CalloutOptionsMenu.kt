package com.emberr.presentation.shared.editor.blockViews.callout

import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.MobileMenuAnchor
import com.emberr.presentation.shared.components.orHighContrastLine
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CalloutType
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.EmberrSwitch
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.editor_callout_foldable
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource

private val CalloutMenuRightShift = 8.dp

@Composable
fun CalloutOptionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    block: CalloutBlock,
    onDismiss: () -> Unit,
    onUpdateStyle: (calloutType: CalloutType, isFoldable: Boolean) -> Unit
) {
    val toggleFoldable = { onUpdateStyle(block.calloutType, !block.isFoldable) }
    val foldableSwitch: @Composable () -> Unit = { EmberrSwitch(isOn = block.isFoldable) }
    val calloutTypeIcon: @Composable (CalloutType) -> Unit = { calloutType ->
        Icon(
            painter = painterResource(calloutType.icon()),
            contentDescription = null,
            tint = calloutType.accentColor(),
            modifier = Modifier.size(18.dp)
        )
    }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(240.dp)
        ) {
            EmberrDesktopMenuOption(label = stringResource(Res.string.editor_callout_foldable), onClick = toggleFoldable, trailing = foldableSwitch)
            CalloutType.entries.forEach { calloutType ->
                EmberrDesktopMenuOption(
                    label = calloutType.displayName(),
                    isSelected = calloutType == block.calloutType,
                    icon = { calloutTypeIcon(calloutType) },
                    onClick = {
                        onUpdateStyle(calloutType, block.isFoldable)
                        onDismiss()
                    }
                )
            }
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss, leftShift = -CalloutMenuRightShift) {
            EmberrMobileMenuOption(label = stringResource(Res.string.editor_callout_foldable), onClick = toggleFoldable, trailing = foldableSwitch)
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
            )
            CalloutType.entries.forEach { calloutType ->
                EmberrMobileMenuOption(
                    label = calloutType.displayName(),
                    isSelected = calloutType == block.calloutType,
                    icon = { calloutTypeIcon(calloutType) },
                    onClick = {
                        onDismiss()
                        onUpdateStyle(calloutType, block.isFoldable)
                    }
                )
            }
        }
    }
}
