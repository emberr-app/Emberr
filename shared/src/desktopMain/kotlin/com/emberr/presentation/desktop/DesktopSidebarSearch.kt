// The desktop sidebar search: its search bar and the note, calendar item and people results with their menus.
package com.emberr.presentation.desktop

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopNameMenuWidth
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isTask
import com.emberr.presentation.calendar.CalendarItemSearchResult
import com.emberr.presentation.calendar.matchingDetail
import com.emberr.presentation.calendar.searchResultDateLabel
import com.emberr.presentation.calendar.titleOrUntitled
import com.emberr.presentation.calendar.toCategoryColor
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.presentation.home.HomeItemKey
import com.emberr.domain.model.NoteSearchResult
import com.emberr.presentation.search.canBeFavorited
import com.emberr.presentation.search.canBeTrashed
import com.emberr.presentation.search.canBeRenamed
import com.emberr.presentation.search.isPinnedBlocks
import com.emberr.presentation.search.favoriteOptionLabel
import com.emberr.presentation.search.defaultHighlightStyle
import com.emberr.presentation.search.highlightMatches
import com.emberr.presentation.people.personDetailSearchLine
import com.emberr.presentation.people.shownPersonName
import com.emberr.presentation.shared.components.people.PersonAvatar
import com.emberr.domain.people.PersonSearchResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import com.emberr.presentation.shared.components.layout.EmberrSidebarSearchBar
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.pen
import emberr.shared.generated.resources.star
import emberr.shared.generated.resources.star_outline
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.refresh_cw
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.home.overview.label
import emberr.shared.generated.resources.app_shell_search_anything
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.desktop_split_view
import emberr.shared.generated.resources.desktop_rename_note
import emberr.shared.generated.resources.desktop_search_no_match
import emberr.shared.generated.resources.search_daily
import emberr.shared.generated.resources.search_calendar
import emberr.shared.generated.resources.search_in_parent
import emberr.shared.generated.resources.search_notes
import emberr.shared.generated.resources.search_people
import emberr.shared.generated.resources.search_pinned
import emberr.shared.generated.resources.search_rename
import emberr.shared.generated.resources.search_repeats
import emberr.shared.generated.resources.search_show_all_calendar_items
import emberr.shared.generated.resources.search_tasks
import emberr.shared.generated.resources.search_show_all_people
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource

@Composable
internal fun Modifier.noRippleClickable(interactionSource: MutableInteractionSource = remember { MutableInteractionSource() }, onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
    )

private const val SEARCH_EMPTY_MESSAGE_DELAY_MS = 350L
private val SidebarSearchResultShape = RoundedCornerShape(10.dp)
private const val COLLAPSED_CALENDAR_ITEM_RESULT_COUNT = 3
private const val COLLAPSED_PERSON_RESULT_COUNT = 3
private val SidebarPersonResultAvatarSize = 28.dp

@Composable
internal fun SidebarSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    shouldRequestFocus: Boolean,
    onFocusRequestHandled: () -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(shouldRequestFocus) {
        if (shouldRequestFocus) {
            runCatching { focusRequester.requestFocus() }
            onFocusRequestHandled()
        }
    }

    EmberrSidebarSearchBar(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = stringResource(Res.string.app_shell_search_anything),
        modifier = modifier,
        textFieldModifier = Modifier.focusRequester(focusRequester)
    )
}

/** Shows the sidebar search results in sections: notes, calendar items and people. */
@Composable
internal fun SidebarSearchResults(
    query: String,
    results: List<NoteSearchResult>,
    calendarItemResults: List<CalendarItemSearchResult>,
    personResults: List<PersonSearchResult>,
    onResultClick: (NoteSearchResult) -> Unit,
    onCalendarItemClick: (CalendarItem) -> Unit,
    onPersonClick: (personNoteId: String) -> Unit,
    openInSplitViewActionFor: (NoteSearchResult) -> (() -> Unit)?,
    onRenameNote: (noteId: String, newTitle: String) -> Unit,
    onRenameNoteDone: (noteId: String, finalTitle: String) -> Unit,
    onSetNoteFavorite: (noteId: String, isFavorite: Boolean) -> Unit,
    onTrashNote: (noteId: String) -> Unit,
    dragState: DesktopListDragState,
    rowHeightPx: Float,
    onDropOutsideList: (payload: String, cursorInWindow: Offset) -> Unit,
    modifier: Modifier = Modifier
) {
    val resultsListState = rememberLazyListState()
    var hasSettledOnNoResults by remember { mutableStateOf(false) }
    var areAllCalendarItemsShown by remember(query) { mutableStateOf(false) }
    var areAllTasksShown by remember(query) { mutableStateOf(false) }
    var areAllPeopleShown by remember(query) { mutableStateOf(false) }
    val (taskResults, calendarSectionResults) = remember(calendarItemResults) { calendarItemResults.partition { it.item.isTask } }
    val shownPersonResults = if (areAllPeopleShown) personResults else personResults.take(COLLAPSED_PERSON_RESULT_COUNT)
    val isShowAllPeopleVisible = shownPersonResults.size < personResults.size
    val personRowCount = if (personResults.isEmpty()) 0 else 1 + shownPersonResults.size + (if (isShowAllPeopleVisible) 1 else 0)
    val calendarItemRowCount = calendarItemSectionRowCount(calendarSectionResults, areAllCalendarItemsShown) +
        calendarItemSectionRowCount(taskResults, areAllTasksShown)
    val isNotesHeaderVisible = results.isNotEmpty() && (personResults.isNotEmpty() || calendarItemResults.isNotEmpty())
    val rowCountBeforeNotes = personRowCount + calendarItemRowCount + (if (isNotesHeaderVisible) 1 else 0)
    val hasNoResults = results.isEmpty() && calendarItemResults.isEmpty() && personResults.isEmpty()

    LaunchedEffect(query, results, calendarItemResults, personResults) {
        hasSettledOnNoResults = false
        if (hasNoResults) {
            delay(SEARCH_EMPTY_MESSAGE_DELAY_MS)
            hasSettledOnNoResults = true
        }
    }

    LaunchedEffect(query) {
        if (resultsListState.firstVisibleItemIndex > 0) resultsListState.scrollToItem(0)
    }

    val calendarTitle = stringResource(Res.string.search_calendar)
    val tasksTitle = stringResource(Res.string.search_tasks)

    Box(modifier = modifier) {
        if (hasNoResults) {
            if (hasSettledOnNoResults) {
                Text(
                    text = stringResource(Res.string.desktop_search_no_match, query),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 20.dp, vertical = 28.dp)
                )
            }
        } else {
            LazyColumn(
                state = resultsListState,
                modifier = Modifier
                    .fillMaxSize()
                    .desktopListDragTracker(
                        dragState = dragState,
                        listState = resultsListState,
                        rowKeys = List(rowCountBeforeNotes) { null } +
                            results.map { result -> HomeItemKey.forNote(result.note.noteId) },
                        payloadForKey = { key -> key?.let { "$DRAG_PREFIX_NOTE${HomeItemKey.noteIdOf(it)}" } },
                        isDropTarget = { _, _ -> false },
                        onDrop = { _, _, _ -> },
                        onDropOutsideList = onDropOutsideList,
                        rowHeightPx = rowHeightPx
                    ),
                contentPadding = PaddingValues(start = 8.dp, end = 8.dp, top = 12.dp, bottom = 16.dp)
            ) {
                if (personResults.isNotEmpty()) {
                    item(key = "people_header") { SidebarSearchSectionTitle(stringResource(Res.string.search_people)) }
                    itemsIndexed(shownPersonResults, key = { _, personResult -> "person_${personResult.person.noteId}" }) { index, personResult ->
                        Column {
                            SidebarPersonSearchResultRow(
                                result = personResult,
                                query = query,
                                onClick = { onPersonClick(personResult.person.noteId) }
                            )
                            if (index < shownPersonResults.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f).orHighContrastLine()
                                )
                            }
                        }
                    }
                    if (isShowAllPeopleVisible) {
                        item(key = "people_show_all") {
                            Text(
                                text = pluralStringResource(Res.plurals.search_show_all_people, personResults.size, personResults.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .noRippleClickable { areAllPeopleShown = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                sidebarCalendarItemSection(
                    sectionKey = "calendar",
                    title = calendarTitle,
                    results = calendarSectionResults,
                    isShowingAll = areAllCalendarItemsShown,
                    hasSectionAbove = personResults.isNotEmpty(),
                    query = query,
                    onShowAll = { areAllCalendarItemsShown = true },
                    onCalendarItemClick = onCalendarItemClick
                )
                sidebarCalendarItemSection(
                    sectionKey = "tasks",
                    title = tasksTitle,
                    results = taskResults,
                    isShowingAll = areAllTasksShown,
                    hasSectionAbove = personResults.isNotEmpty() || calendarSectionResults.isNotEmpty(),
                    query = query,
                    onShowAll = { areAllTasksShown = true },
                    onCalendarItemClick = onCalendarItemClick
                )
                if (isNotesHeaderVisible) {
                    item(key = "notes_header") {
                        SidebarSearchSectionTitle(stringResource(Res.string.search_notes), modifier = Modifier.padding(top = 12.dp))
                    }
                }
                itemsIndexed(results, key = { _, result -> result.note.noteId }) { index, result ->
                    Column {
                        SidebarSearchResultRow(
                            result = result,
                            query = query,
                            onClick = { onResultClick(result) },
                            onOpenInSplitView = openInSplitViewActionFor(result),
                            onRename = { newTitle -> onRenameNote(result.note.noteId, newTitle) },
                            onRenameDone = { finalTitle -> onRenameNoteDone(result.note.noteId, finalTitle) },
                            onSetFavorite = { isFavorite -> onSetNoteFavorite(result.note.noteId, isFavorite) },
                            onDelete = { onTrashNote(result.note.noteId) }
                        )
                        if (index < results.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f).orHighContrastLine()
                            )
                        }
                    }
                }
            }
            EmberrVerticalScrollbar(
                listState = resultsListState,
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 4.dp)
            )
        }
    }
}

private fun shownCalendarItemResults(results: List<CalendarItemSearchResult>, isShowingAll: Boolean): List<CalendarItemSearchResult> =
    if (isShowingAll) results else results.take(COLLAPSED_CALENDAR_ITEM_RESULT_COUNT)

private fun calendarItemSectionRowCount(results: List<CalendarItemSearchResult>, isShowingAll: Boolean): Int {
    if (results.isEmpty()) return 0
    val shownResults = shownCalendarItemResults(results, isShowingAll)
    return 1 + shownResults.size + (if (shownResults.size < results.size) 1 else 0)
}

private fun LazyListScope.sidebarCalendarItemSection(
    sectionKey: String,
    title: String,
    results: List<CalendarItemSearchResult>,
    isShowingAll: Boolean,
    hasSectionAbove: Boolean,
    query: String,
    onShowAll: () -> Unit,
    onCalendarItemClick: (CalendarItem) -> Unit
) {
    if (results.isEmpty()) return
    val shownResults = shownCalendarItemResults(results, isShowingAll)
    item(key = "${sectionKey}_header") {
        SidebarSearchSectionTitle(title, modifier = if (hasSectionAbove) Modifier.padding(top = 12.dp) else Modifier)
    }
    itemsIndexed(
        shownResults,
        key = { _, calendarItemResult -> "${sectionKey}_${calendarItemResult.item.kind}_${calendarItemResult.item.id}_${calendarItemResult.item.dateString}" }
    ) { index, calendarItemResult ->
        Column {
            SidebarCalendarItemSearchResultRow(
                result = calendarItemResult,
                query = query,
                onClick = { onCalendarItemClick(calendarItemResult.item) }
            )
            if (index < shownResults.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 10.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f).orHighContrastLine()
                )
            }
        }
    }
    if (shownResults.size < results.size) {
        item(key = "${sectionKey}_show_all") {
            Text(
                text = stringResource(Res.string.search_show_all_calendar_items, results.size),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .noRippleClickable { onShowAll() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SidebarSearchSectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = modifier.padding(start = 10.dp, bottom = 4.dp)
    )
}

@Composable
private fun SidebarPersonSearchResultRow(
    result: PersonSearchResult,
    query: String,
    onClick: () -> Unit
) {
    val person = result.person
    val trimmedQuery = query.trim()
    val name = shownPersonName(person.title)
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val rowBackground by animateColorAsState(
        sidebarRowBackground(isActive = false, isSelected = false, isHovered = isHovered),
        tween(180, easing = FastOutSlowInEasing),
        label = "person_search_result_bg"
    )
    val highlightStyle = defaultHighlightStyle(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(SidebarSearchResultShape)
            .background(rowBackground)
            .noRippleClickable(interactionSource, onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        PersonAvatar(personNoteId = person.noteId, name = name, icon = person.icon, photoPath = person.coverImagePath, size = SidebarPersonResultAvatarSize)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = highlightMatches(name, trimmedQuery, highlightStyle),
                style = sidebarRowTextStyle,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            result.shownDetail?.let { detail ->
                Text(
                    text = highlightMatches(personDetailSearchLine(detail), trimmedQuery, highlightStyle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun SidebarCalendarItemSearchResultRow(
    result: CalendarItemSearchResult,
    query: String,
    onClick: () -> Unit
) {
    val item = result.item
    val trimmedQuery = query.trim()
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val rowBackground by animateColorAsState(
        sidebarRowBackground(isActive = false, isSelected = false, isHovered = isHovered),
        tween(180, easing = FastOutSlowInEasing),
        label = "calendar_search_result_bg"
    )
    val highlightStyle = defaultHighlightStyle(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    val matchingDetail = item.matchingDetail(trimmedQuery)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SidebarSearchResultShape)
            .background(rowBackground)
            .noRippleClickable(interactionSource, onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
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
            Spacer(Modifier.width(8.dp))
            Text(
                text = highlightMatches(item.titleOrUntitled(), trimmedQuery, highlightStyle),
                style = sidebarRowTextStyle,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        matchingDetail?.let { detail ->
            Text(
                text = highlightMatches(detail, trimmedQuery, highlightStyle),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 2.dp)
        ) {
            Text(
                text = item.searchResultDateLabel(LocalUsesTwentyFourHourClock.current),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            if (item.recurrenceRule != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    painter = painterResource(Res.drawable.refresh_cw),
                    contentDescription = stringResource(Res.string.search_repeats),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/** Shows one note search result with its matching text, and a right-click menu to open, rename as you type, favorite or delete it. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SidebarSearchResultRow(
    result: NoteSearchResult,
    query: String,
    onClick: () -> Unit,
    onOpenInSplitView: (() -> Unit)?,
    onRename: (String) -> Unit,
    onRenameDone: (String) -> Unit,
    onSetFavorite: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val hasContextMenu = onOpenInSplitView != null || result.canBeRenamed || result.canBeTrashed
    var showContextMenu by remember { mutableStateOf(false) }
    var showRenamePopup by remember { mutableStateOf(false) }
    var contextMenuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val hasOpenMenu = showContextMenu || showRenamePopup
    val rowBackground by animateColorAsState(
        sidebarRowBackground(isActive = false, isSelected = false, isHovered = isHovered || hasOpenMenu),
        tween(180, easing = FastOutSlowInEasing),
        label = "search_result_bg"
    )
    val highlightStyle = defaultHighlightStyle(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
    val dailyDateString = result.note.dateString?.takeIf { result.note.isDaily }
    val titleText = if (result.isPinnedBlocks) stringResource(Res.string.search_pinned) else dailyDateString ?: shownNoteTitle(result.note.title)
    val snippetText = result.matchedText.takeIf { it.isNotBlank() && it != result.note.title }

    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onPointerEvent(PointerEventType.Press) { event ->
                    if (!hasContextMenu || !event.buttons.isSecondaryPressed) return@onPointerEvent
                    val pressPosition = event.changes.first().position
                    contextMenuOffset = with(density) { DpOffset(pressPosition.x.toDp(), pressPosition.y.toDp()) }
                    showContextMenu = true
                }
                .clip(SidebarSearchResultShape)
                .background(rowBackground)
                .noRippleClickable(interactionSource, onClick)
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = highlightMatches(titleText, query, highlightStyle),
                    style = sidebarRowTextStyle,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (dailyDateString != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(Res.string.search_daily),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                    )
                }
            }
            if (snippetText != null) {
                Text(
                    text = highlightMatches(snippetText, query, highlightStyle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            result.parentTitle?.let { parentTitle ->
                Text(
                    text = stringResource(Res.string.search_in_parent, parentTitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (hasContextMenu) {
            Box(modifier = Modifier.offset(x = contextMenuOffset.x, y = contextMenuOffset.y)) {
                EmberrDesktopMenu(
                    expanded = showContextMenu,
                    onDismissRequest = { showContextMenu = false },
                    offset = DpOffset.Zero
                ) {
                    SidebarMenuItems {
                        if (onOpenInSplitView != null) {
                            SidebarMenuItem(stringResource(Res.string.desktop_split_view), Res.drawable.sidebar) {
                                showContextMenu = false
                                onOpenInSplitView()
                            }
                        }
                        if (result.canBeRenamed) {
                            SidebarMenuItem(stringResource(Res.string.search_rename), Res.drawable.pen) {
                                showContextMenu = false
                                showRenamePopup = true
                            }
                        }
                        if (result.canBeTrashed) {
                            if (result.canBeFavorited) {
                                val favoriteIcon = if (result.note.isFavorite) Res.drawable.star else Res.drawable.star_outline
                                SidebarMenuItem(result.favoriteOptionLabel, favoriteIcon) {
                                    showContextMenu = false
                                    onSetFavorite(!result.note.isFavorite)
                                }
                            }
                            SidebarMenuItem(stringResource(Res.string.common_delete), Res.drawable.trash, isDestructive = true) {
                                showContextMenu = false
                                onDelete()
                            }
                        }
                    }
                }
                EmberrDesktopMenu(
                    expanded = showRenamePopup,
                    onDismissRequest = { showRenamePopup = false },
                    modifier = Modifier.width(EmberrDesktopNameMenuWidth)
                ) {
                    DesktopNamePopup(
                        title = stringResource(Res.string.desktop_rename_note),
                        initialValue = result.note.title,
                        onNameSave = onRename,
                        onDone = { showRenamePopup = false },
                        onClose = onRenameDone
                    )
                }
            }
        }
    }
}
