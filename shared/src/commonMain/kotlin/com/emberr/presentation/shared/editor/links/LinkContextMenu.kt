// The right-click menu on a link in a note: open, send or call, and copy, for web, note, email and phone links.
package com.emberr.presentation.shared.editor.links

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuAtPosition
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import emberr.shared.generated.resources.editor_call_number
import emberr.shared.generated.resources.editor_copy_email
import emberr.shared.generated.resources.editor_copy_link_sentence_case
import emberr.shared.generated.resources.editor_copy_number
import emberr.shared.generated.resources.editor_open_link
import emberr.shared.generated.resources.editor_open_note
import emberr.shared.generated.resources.editor_send_email
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource
import emberr.shared.generated.resources.common_untitled

/** Shows the right-clicked link's actions where the click happened; web links open in the browser unless onOpenWebLink is given. */
@Composable
fun LinkContextMenu(
    hoverState: LinkHoverState,
    onOpenNoteLink: (String) -> Unit = {},
    findNote: (String) -> NoteMetadataEntity? = { null },
    onOpenWebLink: ((String) -> Unit)? = null
) {
    val link = hoverState.rightClickedLink ?: return
    val webLinkActions = rememberWebLinkActions()
    val openWebLink = onOpenWebLink ?: webLinkActions.openLink
    val clickPosition = IntOffset(hoverState.rightClickPosition.x.toInt(), hoverState.rightClickPosition.y.toInt())

    EmberrDesktopMenuAtPosition(position = clickPosition, onDismissRequest = { hoverState.closeMenu() }) {
        when (link) {
            is HoveredLink.Web -> {
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_open_link), onClick = {
                    hoverState.closeMenu()
                    openWebLink(link.url)
                })
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_copy_link_sentence_case), onClick = {
                    hoverState.closeMenu()
                    webLinkActions.copyLink(link.url)
                })
            }
            is HoveredLink.Note -> {
                val untitledLabel = stringResource(Res.string.common_untitled)
                val noteTitle = findNote(link.noteId)?.title?.ifBlank { untitledLabel } ?: untitledLabel
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_open_note), onClick = {
                    hoverState.closeMenu()
                    onOpenNoteLink(link.noteId)
                })
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_copy_link_sentence_case), onClick = {
                    hoverState.closeMenu()
                    webLinkActions.copyLink("[$noteTitle](emberr://note/${link.noteId})")
                })
            }
            is HoveredLink.Email -> {
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_send_email), onClick = {
                    hoverState.closeMenu()
                    webLinkActions.openEmail(link.email)
                })
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_copy_email), onClick = {
                    hoverState.closeMenu()
                    webLinkActions.copyLink(link.email)
                })
            }
            is HoveredLink.Phone -> {
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_call_number), onClick = {
                    hoverState.closeMenu()
                    webLinkActions.openPhone(link.phone)
                })
                EmberrDesktopMenuOption(label = stringResource(Res.string.editor_copy_number), onClick = {
                    hoverState.closeMenu()
                    webLinkActions.copyLink(link.phone)
                })
            }
        }
    }
}
