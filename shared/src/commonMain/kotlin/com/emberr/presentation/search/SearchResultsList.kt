package com.emberr.presentation.search

import com.emberr.presentation.shared.components.opensMobileMenuOnHold
import androidx.compose.ui.platform.LocalViewConfiguration
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.MobileMenuAnchor
import com.emberr.presentation.shared.components.MobileMenuPlacement
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.orHighContrastLine
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.model.NoteSearchResult
import com.emberr.domain.people.PersonSearchResult
import com.emberr.presentation.calendar.CalendarEvent
import com.emberr.presentation.calendar.CalendarEventSearchResult
import com.emberr.presentation.calendar.matchingDetail
import com.emberr.presentation.calendar.searchResultDateLabel
import com.emberr.presentation.calendar.toCategoryColor
import com.emberr.presentation.people.personDetailSearchLine
import com.emberr.presentation.people.shownPersonName
import com.emberr.presentation.shared.components.BottomBarInputRequest
import com.emberr.presentation.shared.components.LocalBottomBarInput
import com.emberr.presentation.shared.components.PersonAvatar
import com.emberr.presentation.shared.components.shownNoteTitle
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.trash
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.search_daily
import emberr.shared.generated.resources.search_events
import emberr.shared.generated.resources.search_in_parent
import emberr.shared.generated.resources.search_move_to_trash
import emberr.shared.generated.resources.search_note_title_placeholder
import emberr.shared.generated.resources.search_notes
import emberr.shared.generated.resources.search_nothing_found
import emberr.shared.generated.resources.search_people
import emberr.shared.generated.resources.search_pinned
import emberr.shared.generated.resources.search_rename
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.home_rename_note_named
import emberr.shared.generated.resources.search_repeats
import emberr.shared.generated.resources.search_show_all_events
import emberr.shared.generated.resources.search_show_all_people
import emberr.shared.generated.resources.search_start_typing
import emberr.shared.generated.resources.search_untitled_event
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val EMPTY_MESSAGE_DELAY_MILLIS = 350L
private const val COLLAPSED_EVENT_RESULT_COUNT = 3
private const val COLLAPSED_PERSON_RESULT_COUNT = 3
private val PersonResultAvatarSize = 36.dp
private val ResultShape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)

/**
 * The shared result list behind cross-note search. Results arrive in two waves (title/snippet
 * hits first, block-content hits a moment later), so the "nothing found" message waits out a
 * short settle delay instead of flashing between those two emissions.
 */
@Composable
fun SearchResultsList(
    query: String,
    results: List<NoteSearchResult>,
    eventResults: List<CalendarEventSearchResult>,
    personResults: List<PersonSearchResult>,
    onNoteClick: (String) -> Unit,
    onDailyNoteClick: (String) -> Unit,
    onEventClick: (CalendarEvent) -> Unit,
    onPersonClick: (personNoteId: String) -> Unit,
    onRenameNote: (noteId: String, newTitle: String) -> Unit,
    onSetNoteFavorite: (noteId: String, isFavorite: Boolean) -> Unit,
    onTrashNote: (noteId: String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp)
) {
    var hasSettledOnNoResults by remember { mutableStateOf(false) }
    var resultWithOptions by remember { mutableStateOf<NoteSearchResult?>(null) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    val optionsMenuAnchor = rememberMobileMenuAnchor()
    val longPressMillis = LocalViewConfiguration.current.longPressTimeoutMillis
    val bottomBarInput = LocalBottomBarInput.current
    val titlePlaceholder = stringResource(Res.string.search_note_title_placeholder)
    val saveLabel = stringResource(Res.string.common_save)
    var areAllEventsShown by remember(query) { mutableStateOf(false) }
    var areAllPeopleShown by remember(query) { mutableStateOf(false) }
    val hasNoResults = results.isEmpty() && eventResults.isEmpty() && personResults.isEmpty()

    LaunchedEffect(query, results, eventResults, personResults) {
        hasSettledOnNoResults = false
        if (hasNoResults) {
            delay(EMPTY_MESSAGE_DELAY_MILLIS)
            hasSettledOnNoResults = true
        }
    }

    val peopleHeader = stringResource(Res.string.search_people)
    val eventsHeader = stringResource(Res.string.search_events)
    val notesHeader = stringResource(Res.string.search_notes)

    Box(modifier = modifier.mobileMenuArea(optionsMenuAnchor)) {
        when {
            query.isBlank() -> SearchMessage(stringResource(Res.string.search_start_typing), contentPadding)
            hasNoResults ->
                if (hasSettledOnNoResults) SearchMessage(stringResource(Res.string.search_nothing_found), contentPadding)
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (personResults.isNotEmpty()) {
                    item(key = "people_header") { SearchSectionHeader(peopleHeader) }
                    val shownPersonResults = if (areAllPeopleShown) {
                        personResults
                    } else {
                        personResults.take(COLLAPSED_PERSON_RESULT_COUNT)
                    }
                    items(shownPersonResults, key = { "person_${it.person.noteId}" }) { personResult ->
                        PersonSearchResultRow(
                            result = personResult,
                            query = query,
                            onClick = { onPersonClick(personResult.person.noteId) }
                        )
                    }
                    if (shownPersonResults.size < personResults.size) {
                        item(key = "people_show_all") {
                            Text(
                                text = pluralStringResource(Res.plurals.search_show_all_people, personResults.size, personResults.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { areAllPeopleShown = true }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                if (eventResults.isNotEmpty()) {
                    item(key = "events_header") {
                        SearchSectionHeader(
                            eventsHeader,
                            modifier = if (personResults.isNotEmpty()) Modifier.padding(top = 8.dp) else Modifier
                        )
                    }
                    val shownEventResults = if (areAllEventsShown) {
                        eventResults
                    } else {
                        eventResults.take(COLLAPSED_EVENT_RESULT_COUNT)
                    }
                    items(shownEventResults, key = { "event_${it.event.blockId}_${it.event.dateString}" }) { eventResult ->
                        EventSearchResultRow(
                            result = eventResult,
                            query = query,
                            onClick = { onEventClick(eventResult.event) }
                        )
                    }
                    if (shownEventResults.size < eventResults.size) {
                        item(key = "events_show_all") {
                            Text(
                                text = pluralStringResource(Res.plurals.search_show_all_events, eventResults.size, eventResults.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { areAllEventsShown = true }
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                if (results.isNotEmpty() && (eventResults.isNotEmpty() || personResults.isNotEmpty())) {
                    item(key = "notes_header") { SearchSectionHeader(notesHeader, modifier = Modifier.padding(top = 8.dp)) }
                }
                items(results, key = { it.note.noteId }) { result ->
                    SearchResultRow(
                        result = result,
                        query = query,
                        onClick = {
                            if (result.note.isDaily) {
                                result.dailyDateToOpen?.let(onDailyNoteClick)
                            } else {
                                onNoteClick(result.note.noteId)
                            }
                        },
                        modifier = Modifier.mobileMenuTrigger(optionsMenuAnchor).then(
                            if (result.canBeRenamed || result.canBeFavoritedOrTrashed) {
                                Modifier.opensMobileMenuOnHold(optionsMenuAnchor, holdMillis = longPressMillis) {
                                    resultWithOptions = result
                                    showOptionsMenu = true
                                }
                            } else {
                                Modifier
                            }
                        )
                    )
                }
            }
        }
    }

    resultWithOptions?.let { result ->
        SearchResultOptionsMenu(
            anchor = optionsMenuAnchor,
            expanded = showOptionsMenu,
            result = result,
            onDismiss = { showOptionsMenu = false },
            onOpenRename = {
                val noteId = result.note.noteId
                val currentTitle = result.note.title
                bottomBarInput?.open(
                    BottomBarInputRequest(
                        caption = { stringResource(Res.string.home_rename_note_named, shownNoteTitle(currentTitle)) },
                        placeholder = titlePlaceholder,
                        confirmDescription = saveLabel,
                        initialText = currentTitle,
                        onConfirm = { newTitle -> onRenameNote(noteId, newTitle) }
                    )
                )
            },
            onToggleFavorite = { onSetNoteFavorite(result.note.noteId, !result.note.isFavorite) },
            onTrash = { onTrashNote(result.note.noteId) }
        )
    }
}

@Composable
private fun SearchResultOptionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    result: NoteSearchResult,
    onDismiss: () -> Unit,
    onOpenRename: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTrash: () -> Unit
) {
    fun closeMenuAnd(action: () -> Unit) {
        onDismiss()
        action()
    }

    EmberrMobileMenu(
        anchor = anchor,
        expanded = expanded,
        onDismissRequest = onDismiss,
        cutoutShape = ResultShape,
        placement = MobileMenuPlacement.Finger
    ) {
        if (result.canBeRenamed) {
            EmberrMobileMenuOption(
                label = stringResource(Res.string.search_rename),
                icon = { SearchResultOptionIcon(painterResource(Res.drawable.pen), MaterialTheme.colorScheme.onSurface) },
                onClick = { closeMenuAnd(onOpenRename) }
            )
        }
        if (result.canBeFavoritedOrTrashed) {
            EmberrMobileMenuOption(
                label = result.favoriteOptionLabel,
                icon = {
                    SearchResultOptionIcon(
                        rememberVectorPainter(if (result.note.isFavorite) Icons.Default.Star else Icons.Default.StarBorder),
                        MaterialTheme.colorScheme.onSurface
                    )
                },
                onClick = { closeMenuAnd(onToggleFavorite) }
            )
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp, horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
            )
            EmberrMobileMenuOption(
                label = stringResource(Res.string.search_move_to_trash),
                icon = { SearchResultOptionIcon(painterResource(Res.drawable.trash), MaterialTheme.colorScheme.error) },
                labelColor = MaterialTheme.colorScheme.error,
                onClick = { closeMenuAnd(onTrash) }
            )
        }
    }
}

@Composable
private fun SearchResultOptionIcon(icon: Painter, tint: Color) {
    Icon(painter = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
}

@Composable
private fun SearchSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = modifier.padding(start = 4.dp)
    )
}

@Composable
private fun EventSearchResultRow(
    result: CalendarEventSearchResult,
    query: String,
    onClick: () -> Unit
) {
    val event = result.event
    val trimmedQuery = query.trim()
    val highlightStyle = defaultHighlightStyle(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    val matchingDetail = event.matchingDetail(trimmedQuery)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ResultShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(
                        result.category?.colorHex?.toCategoryColor() ?: MaterialTheme.colorScheme.outline,
                        CircleShape
                    )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = highlightMatches(event.text.ifBlank { stringResource(Res.string.search_untitled_event) }, trimmedQuery, highlightStyle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        matchingDetail?.let { detail ->
            Text(
                text = highlightMatches(detail, trimmedQuery, highlightStyle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Icon(
                painter = painterResource(Res.drawable.calendar_day),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = event.searchResultDateLabel(LocalUsesTwentyFourHourClock.current),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (event.recurrenceRule != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    painter = painterResource(Res.drawable.refresh_cw),
                    contentDescription = stringResource(Res.string.search_repeats),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
private fun PersonSearchResultRow(
    result: PersonSearchResult,
    query: String,
    onClick: () -> Unit
) {
    val person = result.person
    val trimmedQuery = query.trim()
    val highlightStyle = defaultHighlightStyle(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    val name = shownPersonName(person.title)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(ResultShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        PersonAvatar(personNoteId = person.noteId, name = name, icon = person.icon, photoPath = person.coverImagePath, size = PersonResultAvatarSize)
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = highlightMatches(name, trimmedQuery, highlightStyle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            result.shownDetail?.let { detail ->
                Text(
                    text = highlightMatches(personDetailSearchLine(detail), trimmedQuery, highlightStyle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SearchMessage(text: String, contentPadding: PaddingValues) {
    Box(modifier = Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
    }
}

@Composable
private fun SearchResultRow(
    result: NoteSearchResult,
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val note: NoteMetadataEntity = result.note
    val highlightStyle = defaultHighlightStyle(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))

    // A daily note is stored with the title "Daily: <date>", which the calendar chip below already
    // says - so the title line shows the bare date and the chip carries the "Daily" part.
    val dailyDateString = note.dateString?.takeIf { note.isDaily }
    val titleText = if (result.isPinnedBlocks) stringResource(Res.string.search_pinned) else dailyDateString ?: shownNoteTitle(note.title)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ResultShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = highlightMatches(titleText, query, highlightStyle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (result.matchedText.isNotBlank() && result.matchedText != note.title) {
            Text(
                text = highlightMatches(result.matchedText, query, highlightStyle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        result.parentTitle?.let { parentTitle ->
            Text(
                text = stringResource(Res.string.search_in_parent, parentTitle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        if (dailyDateString != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Icon(
                    painter = painterResource(Res.drawable.calendar_day),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(Res.string.search_daily),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
