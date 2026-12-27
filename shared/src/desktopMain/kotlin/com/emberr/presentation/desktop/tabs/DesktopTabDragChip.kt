// The chip that follows the mouse while a tab is dragged over the page.
package com.emberr.presentation.desktop.tabs

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import com.emberr.domain.repository.NoteRepository
import com.emberr.presentation.desktop.DesktopDragChip
import com.emberr.presentation.desktop.DetailPane
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource

/** Shows the dragged tab's icon and title beside the mouse while it can be dropped into the page. */
@Composable
internal fun DesktopTabDragChip(
    dragState: DesktopTabDragState,
    isOverPage: Boolean,
    containerOriginInWindow: Offset,
    noteRepository: NoteRepository,
    today: LocalDate
) {
    val pane = dragState.lastDraggedTab?.splitState?.focusedPane ?: DetailPane.Empty
    val note = noteShownIn(pane, noteRepository)
    DesktopDragChip(
        isVisible = isOverPage,
        cursorInWindow = { dragState.cursorInWindow },
        containerOriginInWindow = containerOriginInWindow,
        icon = painterResource(iconOf(pane, note)),
        label = desktopTabTitle(pane = pane, note = note, today = today)
    )
}
