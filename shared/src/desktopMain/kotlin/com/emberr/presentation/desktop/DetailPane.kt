// The screens that desktop tabs can show, and how they are written in the settings file and read back.
package com.emberr.presentation.desktop

import com.emberr.domain.model.NoteSearchResult
import com.emberr.presentation.home.overview.OverviewSection
import com.emberr.presentation.search.dailyDateToOpen
import kotlinx.datetime.LocalDate
import java.net.URLDecoder
import java.net.URLEncoder

private const val SAVED_TEXT_FILE_PREFIX = "FILE:"

/** A screen that can be shown in a tab or in one side of a split. */
sealed interface DetailPane {
    /** The daily note of one day. */
    data class Daily(val date: LocalDate) : DetailPane

    /** A tab without a screen, shown when daily notes are off and nothing is open. */
    data object Empty : DetailPane

    /** A note, database, person or canvas from the app. */
    data class Note(val noteId: String) : DetailPane

    /** A text file on the computer, which is never saved in the app. */
    data class TextFile(val path: String) : DetailPane

    /** The deleted notes. */
    data object Trash : DetailPane

    /** The list of people. */
    data object People : DetailPane

    /** The properties that notes can have. */
    data object Properties : DetailPane

    /** The to-dos of all notes. */
    data object Reminders : DetailPane

    /** The bookmarks of all notes. */
    data object Bookmarks : DetailPane

    /** The images of all notes. */
    data object Images : DetailPane

    /** The documents of all notes. */
    data object Documents : DetailPane

    /** The calendar with events and to-dos. */
    data object Calendar : DetailPane

    /** The news about the latest version. */
    data object WhatsNew : DetailPane
}

/** Returns the daily page for a found daily note, and the note's own screen for any other. */
internal fun paneForSearchResult(result: NoteSearchResult): DetailPane {
    val dailyDateString = result.dailyDateToOpen
    return if (dailyDateString != null) DetailPane.Daily(LocalDate.parse(dailyDateString)) else DetailPane.Note(result.note.noteId)
}

/** Writes a screen as the text kept in the settings file; a path is escaped, because it can hold the signs that separate saved tabs. */
internal fun DetailPane.encode(): String = when (this) {
    is DetailPane.Daily -> "DAILY:${date}"
    DetailPane.Empty -> "PANEL:EMPTY"
    is DetailPane.Note -> "NOTE:${noteId}"
    is DetailPane.TextFile -> SAVED_TEXT_FILE_PREFIX + URLEncoder.encode(path, Charsets.UTF_8)
    DetailPane.Trash -> "PANEL:TRASH"
    DetailPane.People -> "PANEL:PEOPLE"
    DetailPane.Properties -> "PANEL:PROPERTIES"
    DetailPane.Reminders -> "PANEL:REMINDERS"
    DetailPane.Bookmarks -> "PANEL:BOOKMARKS"
    DetailPane.Images -> "PANEL:IMAGES"
    DetailPane.Documents -> "PANEL:DOCUMENTS"
    DetailPane.Calendar -> "PANEL:CALENDAR"
    DetailPane.WhatsNew -> "PANEL:WHATS_NEW"
}

/** Reads a saved screen; anything unknown becomes today. */
internal fun decodeDetailPane(raw: String, today: LocalDate): DetailPane = when {
    raw.startsWith("DAILY:") -> runCatching { DetailPane.Daily(LocalDate.parse(raw.removePrefix("DAILY:"))) }
        .getOrElse { DetailPane.Daily(today) }
    raw.startsWith("NOTE:") -> DetailPane.Note(raw.removePrefix("NOTE:"))
    raw.startsWith(SAVED_TEXT_FILE_PREFIX) -> decodeTextFilePane(raw) ?: DetailPane.Daily(today)
    raw == "PANEL:EMPTY" -> DetailPane.Empty
    raw == "PANEL:TRASH" -> DetailPane.Trash
    raw == "PANEL:PEOPLE" -> DetailPane.People
    raw == "PANEL:PROPERTIES" -> DetailPane.Properties
    raw == "PANEL:REMINDERS" -> DetailPane.Reminders
    raw == "PANEL:BOOKMARKS" -> DetailPane.Bookmarks
    raw == "PANEL:IMAGES" -> DetailPane.Images
    raw == "PANEL:DOCUMENTS" -> DetailPane.Documents
    raw == "PANEL:CALENDAR" -> DetailPane.Calendar
    raw == "PANEL:WHATS_NEW" -> DetailPane.WhatsNew
    else -> DetailPane.Daily(today)
}

/** Reads the saved tab of a text file, or returns null when its path is damaged. */
private fun decodeTextFilePane(raw: String): DetailPane.TextFile? = try {
    DetailPane.TextFile(URLDecoder.decode(raw.removePrefix(SAVED_TEXT_FILE_PREFIX), Charsets.UTF_8))
} catch (_: IllegalArgumentException) {
    null
}

/** The paths of the text files among these screens. */
internal fun List<DetailPane>.textFilePaths(): Set<String> =
    filterIsInstance<DetailPane.TextFile>().map { pane -> pane.path }.toSet()

/** Returns the screen that shows this overview section. */
internal fun OverviewSection.detailPane(): DetailPane = when (this) {
    OverviewSection.TASKS -> DetailPane.Reminders
    OverviewSection.BOOKMARKS -> DetailPane.Bookmarks
    OverviewSection.IMAGES -> DetailPane.Images
    OverviewSection.DOCUMENTS -> DetailPane.Documents
}
