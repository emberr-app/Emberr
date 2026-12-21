// The AI chat history: a search field, recent chats and New chat, in a desktop menu or a phone sheet.
package com.emberr.presentation.ai.history

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.ai.RagViewModel
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.desktopMenuTextPadding
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.controls.EmberrTextField
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.ai_chat_history_title
import emberr.shared.generated.resources.ai_new_chat
import emberr.shared.generated.resources.ai_no_chats_match
import emberr.shared.generated.resources.ai_no_chats_yet
import emberr.shared.generated.resources.ai_recent_chats
import emberr.shared.generated.resources.ai_search_chats
import org.jetbrains.compose.resources.stringResource

private val SheetEdgePadding = 20.dp
private val SheetLabelGap = 8.dp
private val SheetEmptyTextVerticalPadding = 12.dp

/** The phone sheet that shows the chat history. */
@Composable
internal fun ChatHistorySheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
    viewModel: RagViewModel
) {
    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(Res.string.ai_chat_history_title),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { closeAnd ->
        ChatHistoryMenuContent(viewModel = viewModel, closeAnd = closeAnd)
    }
}

/** The chat history list: search, recent chats or an empty message, and New chat, laid out for a desktop menu or a phone sheet. */
@Composable
internal fun ChatHistoryMenuContent(
    viewModel: RagViewModel,
    closeAnd: (() -> Unit) -> Unit
) {
    val sessions by viewModel.sessions.collectAsState()
    val currentSessionId by viewModel.currentSessionId.collectAsState()
    var searchQuery by remember { mutableStateOf("") }

    val filteredSessions = remember(sessions, searchQuery) {
        if (searchQuery.isBlank()) sessions
        else sessions.filter { it.title.contains(searchQuery, ignoreCase = true) }
    }

    val historyRows = @Composable {
        if (isDesktopPlatform) {
            EmberrDesktopMenuSectionHeading(stringResource(Res.string.ai_recent_chats))
        } else {
            Text(
                text = stringResource(Res.string.ai_recent_chats),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(horizontal = SheetEdgePadding)
            )
            Spacer(Modifier.height(SheetLabelGap))
        }

        if (filteredSessions.isEmpty()) {
            Text(
                text = stringResource(if (searchQuery.isBlank()) Res.string.ai_no_chats_yet else Res.string.ai_no_chats_match),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = if (isDesktopPlatform) {
                    Modifier.desktopMenuTextPadding()
                } else {
                    Modifier.padding(vertical = SheetEmptyTextVerticalPadding, horizontal = SheetEdgePadding)
                }
            )
        } else {
            Column {
                filteredSessions.forEach { session ->
                    key(session.id) {
                        ChatSessionRow(
                            session = session,
                            isActive = session.id == currentSessionId,
                            onClick = { closeAnd { viewModel.loadSession(session.id) } },
                            onRename = { newTitle -> viewModel.renameSession(session.id, newTitle) },
                            onDelete = { viewModel.deleteSession(session.id) }
                        )
                    }
                }
            }
        }

        val newChatIcon = @Composable {
            Icon(
                painterResource(Res.drawable.plus),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        if (isDesktopPlatform) {
            EmberrDesktopMenuOption(label = stringResource(Res.string.ai_new_chat), icon = newChatIcon, onClick = { closeAnd { viewModel.clearChat() } })
        } else {
            EmberrBottomSheetOption(label = stringResource(Res.string.ai_new_chat), icon = newChatIcon, onClick = { closeAnd { viewModel.clearChat() } })
        }
    }

    if (isDesktopPlatform) {
        Column(modifier = Modifier.fillMaxWidth()) {
            EmberrTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(Res.string.ai_search_chats),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(EmberrDesktopMenuFieldPadding)
            )
            historyRows()
        }
    } else {
        EmberrSearchSheetBody(
            searchText = searchQuery,
            onSearchTextChange = { searchQuery = it },
            placeholder = stringResource(Res.string.ai_search_chats)
        ) {
            historyRows()
        }
    }
}
