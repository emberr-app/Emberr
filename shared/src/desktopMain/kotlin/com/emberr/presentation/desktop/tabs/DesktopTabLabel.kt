// The icon and title a desktop tab shows for its screen.
package com.emberr.presentation.desktop.tabs

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.presentation.desktop.DetailPane
import com.emberr.presentation.home.overview.OverviewSection
import com.emberr.presentation.home.overview.label
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.icons.NoteIconView
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.badge_plus
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.daily_today
import emberr.shared.generated.resources.desktop_empty_tab
import emberr.shared.generated.resources.file_code_corner
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.home_calendar
import emberr.shared.generated.resources.people2
import emberr.shared.generated.resources.people_title
import emberr.shared.generated.resources.properties_title
import emberr.shared.generated.resources.sliders_horizontal
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.trash_title
import emberr.shared.generated.resources.whatsnew_title
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File

internal val TAB_ICON_SIZE = 16.dp
private val TAB_EMOJI_SIZE = 14.sp

/** Follows the details of the note on this screen; null for other screens and until they are read. */
@Composable
internal fun noteShownIn(pane: DetailPane, noteRepository: NoteRepository): NoteMetadataEntity? {
    val noteId = (pane as? DetailPane.Note)?.noteId
    val note by remember(noteId) {
        if (noteId == null) flowOf(null) else noteRepository.observeNoteMetadata(noteId)
    }.collectAsState(initial = null)
    return note
}

/** Shows the note's own icon, or the icon of the screen. */
@Composable
internal fun DesktopTabIcon(pane: DetailPane, note: NoteMetadataEntity?, tint: Color) {
    val noteIcon = note?.icon
    if (!noteIcon.isNullOrEmpty()) {
        NoteIconView(savedIcon = noteIcon, iconSize = TAB_ICON_SIZE) { emoji ->
            Text(text = emoji, fontSize = TAB_EMOJI_SIZE)
        }
        return
    }
    Icon(
        painter = painterResource(iconOf(pane, note)),
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(TAB_ICON_SIZE)
    )
}

/** Returns the title of the screen; a note has none until its details are read. */
@Composable
internal fun desktopTabTitle(pane: DetailPane, note: NoteMetadataEntity?, today: LocalDate): String = when (pane) {
    is DetailPane.Daily ->
        if (pane.date == today) stringResource(Res.string.daily_today)
        else formatDate(pane.date, DateTextStyle.SHORT_WEEKDAY_SHORT_MONTH_DAY)
    is DetailPane.Note -> if (note == null) "" else shownNoteTitle(note.title)
    is DetailPane.TextFile -> File(pane.path).name
    DetailPane.Empty -> stringResource(Res.string.desktop_empty_tab)
    DetailPane.Trash -> stringResource(Res.string.trash_title)
    DetailPane.People -> stringResource(Res.string.people_title)
    DetailPane.Properties -> stringResource(Res.string.properties_title)
    DetailPane.Reminders -> OverviewSection.TASKS.label()
    DetailPane.Bookmarks -> OverviewSection.BOOKMARKS.label()
    DetailPane.Images -> OverviewSection.IMAGES.label()
    DetailPane.Documents -> OverviewSection.DOCUMENTS.label()
    DetailPane.Calendar -> stringResource(Res.string.home_calendar)
    DetailPane.WhatsNew -> stringResource(Res.string.whatsnew_title)
}

/** Picks the icon for a screen or for a note without its own icon. */
internal fun iconOf(pane: DetailPane, note: NoteMetadataEntity?): DrawableResource = when (pane) {
    is DetailPane.Daily -> Res.drawable.calendar_day
    is DetailPane.Note -> if (note?.kind == NoteKind.CANVAS) Res.drawable.group else Res.drawable.file_text
    is DetailPane.TextFile -> Res.drawable.file_code_corner
    DetailPane.Empty -> Res.drawable.file_text
    DetailPane.Trash -> Res.drawable.trash
    DetailPane.People -> Res.drawable.people2
    DetailPane.Properties -> Res.drawable.sliders_horizontal
    DetailPane.Reminders -> OverviewSection.TASKS.icon
    DetailPane.Bookmarks -> OverviewSection.BOOKMARKS.icon
    DetailPane.Images -> OverviewSection.IMAGES.icon
    DetailPane.Documents -> OverviewSection.DOCUMENTS.icon
    DetailPane.Calendar -> Res.drawable.calendar
    DetailPane.WhatsNew -> Res.drawable.badge_plus
}
