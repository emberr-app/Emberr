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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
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
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.text.shownChatTitle
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.ai_chat_name
import emberr.shared.generated.resources.ai_chat_options
import emberr.shared.generated.resources.ai_delete_this_chat
import emberr.shared.generated.resources.ai_delete_this_chat_message
import emberr.shared.generated.resources.ai_rename
import emberr.shared.generated.resources.ai_rename_chat
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import org.jetbrains.compose.resources.stringResource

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
    var showRenameDialog by remember { mutableStateOf(false) }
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
                    Icons.Default.MoreVert,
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
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.ai_rename)) },
                        onClick = {
                            showMenu = false
                            showRenameDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(Res.string.common_delete)) },
                        onClick = {
                            showMenu = false
                            showDeleteConfirm = true
                        }
                    )
                }
            } else {
                ChatSessionOptionsMenu(
                    anchor = optionsMenuAnchor,
                    expanded = showMenu,
                    onDismiss = { showMenu = false },
                    onRenameClick = { showRenameDialog = true },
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

    if (showRenameDialog) {
        val shownTitle = shownChatTitle(session.title)
        var titleInput by remember { mutableStateOf(shownTitle) }
        EmberrAlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = stringResource(Res.string.ai_rename_chat)
        ) {
            EmberrTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                placeholder = stringResource(Res.string.ai_chat_name),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                onSubmit = { onRename(titleInput); showRenameDialog = false }
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.common_cancel),
                    onClick = { showRenameDialog = false },
                    modifier = Modifier.weight(1f)
                )
                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_save),
                    onClick = { onRename(titleInput); showRenameDialog = false },
                    modifier = Modifier.weight(1f)
                )
            }
        }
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
            icon = { Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp)) },
            onClick = {
                onDismiss()
                onRenameClick()
            }
        )
        EmberrMobileMenuOption(
            label = stringResource(Res.string.common_delete),
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp)) },
            labelColor = MaterialTheme.colorScheme.error,
            onClick = {
                onDismiss()
                onDeleteClick()
            }
        )
    }
}
