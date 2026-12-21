// The @ mention menu's labels and sections: notes, people, New note and Load more.
package com.emberr.presentation.shared.editor.mention

import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.people.personDisplayName
import com.emberr.presentation.shared.components.text.NoteTitleNames
import com.emberr.presentation.shared.components.text.rememberNoteTitleNames
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.doc_text
import emberr.shared.generated.resources.doc_text_plus
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.user2
import androidx.compose.runtime.Composable
import com.emberr.presentation.shared.editor.slash.SlashMenuIcon
import com.emberr.presentation.shared.editor.slash.SlashMenuItemData
import com.emberr.presentation.shared.editor.slash.SlashMenuSectionData
import emberr.shared.generated.resources.editor_create_new_note
import emberr.shared.generated.resources.editor_load_more
import emberr.shared.generated.resources.editor_mention_section_notes
import emberr.shared.generated.resources.editor_mention_section_people
import emberr.shared.generated.resources.editor_new_note_named
import org.jetbrains.compose.resources.stringResource

const val MENTION_RESULTS_PER_STEP = 5

data class MentionMenuLabels(
    val createNewNote: String,
    val noteTitleNames: NoteTitleNames,
    val newNoteForQuery: String,
    val notes: String,
    val people: String,
    val loadMore: String
)

/** Reads the @ mention menu's phrases for the current language. */
@Composable
fun mentionMenuLabels(query: String): MentionMenuLabels = MentionMenuLabels(
    createNewNote = stringResource(Res.string.editor_create_new_note),
    noteTitleNames = rememberNoteTitleNames(),
    newNoteForQuery = stringResource(Res.string.editor_new_note_named, query),
    notes = stringResource(Res.string.editor_mention_section_notes),
    people = stringResource(Res.string.editor_mention_section_people),
    loadMore = stringResource(Res.string.editor_load_more)
)

/** Builds the Notes and People sections for a mention query, with New note and Load more rows where they apply. */
fun mentionMenuSections(
    labels: MentionMenuLabels,
    query: String,
    mentionableNotes: List<NoteMetadataEntity>,
    shownNoteCount: Int,
    shownPeopleCount: Int,
    onShowMoreNotes: () -> Unit,
    onShowMorePeople: () -> Unit,
    onCreateBlankNote: () -> Unit,
    onCreateNote: (title: String) -> Unit,
    onPick: (NoteMetadataEntity) -> Unit
): List<SlashMenuSectionData> {
    val (people, notes) = mentionableNotes
        .filter { note -> note.title.contains(query, ignoreCase = true) }
        .partition { note -> note.kind == NoteKind.PERSON }

    val noteEntries = buildList {
        add(SlashMenuItemData(labels.createNewNote, SlashMenuIcon.Drawable(Res.drawable.doc_text_plus), onCreateBlankNote))
        notes.take(shownNoteCount).forEach { note ->
            val icon = note.icon?.let { SlashMenuIcon.NoteIcon(it) } ?: SlashMenuIcon.Drawable(Res.drawable.doc_text)
            add(SlashMenuItemData(labels.noteTitleNames.shown(note.title), icon) { onPick(note) })
        }
        if (notes.size > shownNoteCount) add(loadMoreEntry(labels.loadMore, onShowMoreNotes))
        if (query.isNotBlank()) {
            add(SlashMenuItemData(labels.newNoteForQuery, SlashMenuIcon.Drawable(Res.drawable.plus)) { onCreateNote(query) })
        }
    }

    val personEntries = buildList {
        people.take(shownPeopleCount).forEach { person ->
            val icon = person.icon?.let { SlashMenuIcon.Label(it) } ?: SlashMenuIcon.Drawable(Res.drawable.user2)
            add(SlashMenuItemData(personDisplayName(person.title), icon) { onPick(person) })
        }
        if (people.size > shownPeopleCount) add(loadMoreEntry(labels.loadMore, onShowMorePeople))
    }

    return listOfNotNull(
        SlashMenuSectionData(labels.notes, noteEntries),
        personEntries.takeIf { it.isNotEmpty() }?.let { SlashMenuSectionData(labels.people, it) }
    )
}

/** Builds the Load more row that shows the next batch of results. */
private fun loadMoreEntry(label: String, onShowMore: () -> Unit): SlashMenuItemData =
    SlashMenuItemData(label, SlashMenuIcon.Drawable(Res.drawable.plus), onShowMore)
