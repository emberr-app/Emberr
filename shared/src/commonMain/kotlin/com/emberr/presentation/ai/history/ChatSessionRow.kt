// One chat in the AI chat history list, with its rename and delete menu, rename menu or sheet, and delete dialog.
package com.emberr.presentation.ai.history

import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.domain.ai.chat.ChatSession
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.ai.components.clickableWithoutMobileRipple
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuContent
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuWidth
import com.emberr.presentation.shared.components.sheets.NameBottomSheet
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.text.shownChatTitle
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.trash
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.ai_chat_name
import emberr.shared.generated.resources.ai_chat_options
import emberr.shared.generated.resources.ai_delete_this_chat
import emberr.shared.generated.resources.ai_delete_this_chat_message
import emberr.shared.generated.resources.ai_rename
import emberr.shared.generated.resources.ai_rename_chat
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import org.jetbrains.compose.resources.stringResource

/** Shows one past chat with its title, opening it on click and offering rename and delete from its menu. */
@Composable
internal fun ChatSessionRow(
    session: ChatSession,
    isActive: Boolean,
    onClick: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val optionsMenuAnchor = rememberMobileMenuAnchor()
    var isRenaming by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val chatOptionsButton: @Composable () -> Unit = {
        Box(
            modifier = if (isDesktopPlatform) {
                Modifier
            } else {
                Modifier
                    .mobileMenuArea(optionsMenuAnchor)
                    .mobileMenuTrigger(optionsMenuAnchor)
                    .opensMobileMenuOnHold(optionsMenuAnchor) { showMenu = true }
            }
        ) {
            IconTooltip(text = stringResource(Res.string.ai_chat_options)) {
                Icon(
                    painterResource(Res.drawable.ellipsis),
                    contentDescription = stringResource(Res.string.ai_chat_options),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier
                        .size(20.dp)
                        .clickableWithoutMobileRipple { showMenu = true }
                )
            }

            if (isDesktopPlatform) {
                EmberrDesktopMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.ai_rename),
                        onClick = {
                            showMenu = false
                            isRenaming = true
                        }
                    )
                    EmberrDesktopMenuOption(
                        label = stringResource(Res.string.common_delete),
                        onClick = {
                            showMenu = false
                            showDeleteConfirm = true
                        }
                    )
                }
                EmberrDesktopMenu(
                    expanded = isRenaming,
                    onDismissRequest = { isRenaming = false },
                    modifier = Modifier.width(EmberrDesktopNameMenuWidth)
                ) {
                    EmberrDesktopNameMenuContent(
                        title = stringResource(Res.string.ai_rename_chat),
                        initialName = shownChatTitle(session.title),
                        placeholder = stringResource(Res.string.ai_chat_name),
                        onNameSave = onRename,
                        onDone = { isRenaming = false }
                    )
                }
            } else {
                ChatSessionOptionsMenu(
                    anchor = optionsMenuAnchor,
                    expanded = showMenu,
                    onDismiss = { showMenu = false },
                    onRenameClick = { isRenaming = true },
                    onDeleteClick = { showDeleteConfirm = true }
                )
            }
        }
    }

    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(
            label = shownChatTitle(session.title),
            subtitle = session.messages.lastOrNull()?.text.orEmpty(),
            isSelected = isActive,
            trailing = chatOptionsButton,
            onClick = onClick
        )
    } else {
        EmberrBottomSheetOption(
            label = shownChatTitle(session.title),
            subtitle = session.messages.lastOrNull()?.text.orEmpty(),
            isSelected = isActive,
            showsSelectedDot = false,
            labelMaxLines = 1,
            subtitleMaxLines = 1,
            trailing = chatOptionsButton,
            onClick = onClick
        )
    }

    if (!isDesktopPlatform) {
        NameBottomSheet(
            expanded = isRenaming,
            currentName = shownChatTitle(session.title),
            onDismiss = { isRenaming = false },
            onConfirm = onRename,
            title = stringResource(Res.string.ai_rename_chat),
            placeholder = stringResource(Res.string.ai_chat_name)
        )
    }

    if (showDeleteConfirm) {
        EmberrAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = stringResource(Res.string.ai_delete_this_chat)
        ) {
            Text(
                text = stringResource(Res.string.ai_delete_this_chat_message),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { showDeleteConfirm = false },
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { onDelete(); showDeleteConfirm = false },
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
}

/** Shows the phone menu with rename and delete for one chat. */
@Composable
private fun ChatSessionOptionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss) {
        EmberrMobileMenuOption(
            label = stringResource(Res.string.ai_rename),
            icon = { Icon(painterResource(Res.drawable.pen), contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)) },
            onClick = {
                onDismiss()
                onRenameClick()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.common_delete),
            icon = { Icon(painterResource(Res.drawable.trash), contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp)) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = {
                onDismiss()
                onDeleteClick()
            }
        )
    }
}
