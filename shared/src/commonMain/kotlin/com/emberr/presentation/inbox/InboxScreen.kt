// Inbox screen and desktop side panel: update, sync status and reminder rows, filters and the empty state.
package com.emberr.presentation.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.isTask
import com.emberr.domain.inbox.ComingUpEntry
import com.emberr.domain.inbox.Inbox
import com.emberr.domain.inbox.InboxEntry
import com.emberr.domain.inbox.InboxReminder
import com.emberr.domain.inbox.InboxSyncStatus
import com.emberr.domain.inbox.SyncConnection
import com.emberr.domain.inbox.isPastDue
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.calendar.itemeditor.ItemEditorSheetHost
import com.emberr.presentation.calendar.timeOfDayLabel
import com.emberr.presentation.calendar.titleOrUntitled
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.people.shownPersonName
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.buttons.PlainIconButton
import com.emberr.presentation.shared.components.visuals.EmptyStateTextColor
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.components.layout.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_birthday_title
import emberr.shared.generated.resources.calendar_birthday_title_turning
import emberr.shared.generated.resources.chevrons_left
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.daily_today
import emberr.shared.generated.resources.daily_yesterday
import emberr.shared.generated.resources.download
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.inbox_archive_all
import emberr.shared.generated.resources.inbox_caught_up
import emberr.shared.generated.resources.inbox_coming_up
import emberr.shared.generated.resources.inbox_filter_all
import emberr.shared.generated.resources.inbox_filter_archived
import emberr.shared.generated.resources.inbox_filter_unread
import emberr.shared.generated.resources.inbox_mark_all_read
import emberr.shared.generated.resources.inbox_mark_all_unread
import emberr.shared.generated.resources.inbox_more_options
import emberr.shared.generated.resources.inbox_needs_attention
import emberr.shared.generated.resources.inbox_nothing_archived
import emberr.shared.generated.resources.inbox_open
import emberr.shared.generated.resources.inbox_open_has_new
import emberr.shared.generated.resources.inbox_open_sync_changes_waiting
import emberr.shared.generated.resources.inbox_open_sync_problem
import emberr.shared.generated.resources.inbox_sync
import emberr.shared.generated.resources.inbox_title
import emberr.shared.generated.resources.inbox_update_available
import emberr.shared.generated.resources.inbox_update_available_detail
import emberr.shared.generated.resources.square_check
import emberr.shared.generated.resources.user2
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Instant

private val SIDE_PANEL_HORIZONTAL_PADDING = 20.dp
private val DESKTOP_MENU_WIDTH = 220.dp

private enum class InboxFilter(val labelResource: StringResource) {
    ALL(Res.string.inbox_filter_all),
    UNREAD(Res.string.inbox_filter_unread),
    ARCHIVED(Res.string.inbox_filter_archived);

    fun shows(entry: InboxEntry): Boolean = when (this) {
        ALL -> !entry.isArchived
        UNREAD -> entry.isUnread
        ARCHIVED -> entry.isArchived
    }
}

private class InboxMenuAction(val label: String, val onClick: () -> Unit)

private class ShownInbox(
    val update: AvailableAppUpdate?,
    val syncStatuses: List<InboxSyncStatus>,
    val comingUpToday: List<ComingUpEntry>,
    val reminders: List<InboxEntry>
) {
    val unarchivedEntries: List<InboxEntry> = (comingUpToday.map(ComingUpEntry::entry) + reminders).filterNot(InboxEntry::isArchived)
    val isEmpty: Boolean = update == null && syncStatuses.isEmpty() && comingUpToday.isEmpty() && reminders.isEmpty()
}

private fun shownInbox(
    inbox: Inbox?,
    filter: InboxFilter,
    syncStatuses: List<InboxSyncStatus>,
    availableUpdate: AvailableAppUpdate?
) = ShownInbox(
    update = if (filter == InboxFilter.ARCHIVED) null else availableUpdate,
    syncStatuses = if (filter == InboxFilter.ALL) syncStatuses else emptyList(),
    comingUpToday = inbox?.comingUpToday.orEmpty().filter { comingUp -> filter.shows(comingUp.entry) },
    reminders = inbox?.reminders.orEmpty().filter(filter::shows)
)

@Composable
private fun inboxMenuActions(unarchivedEntries: List<InboxEntry>, viewModel: InboxViewModel): List<InboxMenuAction> {
    val unreadEntries = unarchivedEntries.filter(InboxEntry::isUnread)
    val readEntries = unarchivedEntries.filter(InboxEntry::isRead)
    val markAllReadLabel = stringResource(Res.string.inbox_mark_all_read)
    val markAllUnreadLabel = stringResource(Res.string.inbox_mark_all_unread)
    val archiveAllLabel = stringResource(Res.string.inbox_archive_all)
    val actions = mutableListOf<InboxMenuAction>()
    if (unreadEntries.isNotEmpty()) actions += InboxMenuAction(markAllReadLabel) { viewModel.setAllRead(unreadEntries, isRead = true) }
    if (readEntries.isNotEmpty()) actions += InboxMenuAction(markAllUnreadLabel) { viewModel.setAllRead(readEntries, isRead = false) }
    if (unarchivedEntries.isNotEmpty()) actions += InboxMenuAction(archiveAllLabel) { viewModel.archiveAll(unarchivedEntries) }
    return actions
}

/** Inbox list with filters and actions, shown full screen or as the desktop side panel. */
@Composable
fun InboxScreen(
    onNavigateBack: () -> Unit,
    onOpenSyncSettings: (InboxSyncStatus) -> Unit,
    isSidePanel: Boolean = false,
    viewModel: InboxViewModel = koinViewModel()
) {
    val inbox by viewModel.inbox.collectAsState()
    val syncStatuses by viewModel.syncStatuses.collectAsState()
    val availableUpdate = rememberAvailableAppUpdate()
    var selectedFilter by rememberSaveable { mutableStateOf(InboxFilter.ALL) }
    var isMoreMenuOpen by remember { mutableStateOf(false) }
    val moreMenuAnchor = rememberMobileMenuAnchor()
    var openedCalendarItem by remember { mutableStateOf<CalendarItem?>(null) }
    var openedPersonNoteId by remember { mutableStateOf<String?>(null) }

    val shown = shownInbox(inbox, selectedFilter, syncStatuses, availableUpdate)
    val moreMenuActions = inboxMenuActions(shown.unarchivedEntries, viewModel)

    val openEntry: (InboxEntry) -> Unit = { entry ->
        viewModel.setRead(entry.reminder, isRead = true)
        when (val reminder = entry.reminder) {
            is InboxReminder.OfCalendarItem -> openedCalendarItem = reminder.item
            is InboxReminder.OfBirthday -> openedPersonNoteId = reminder.birthday.personNoteId
        }
    }
    val pickFilter: (InboxFilter) -> Unit = { filter ->
        selectedFilter = filter
        isMoreMenuOpen = false
    }
    val pickMenuAction: (InboxMenuAction) -> Unit = { action ->
        isMoreMenuOpen = false
        action.onClick()
    }

    val horizontalPadding = if (isSidePanel) SIDE_PANEL_HORIZONTAL_PADDING else HORIZONTAL_PADDING
    val density = LocalDensity.current
    var topBarHeightPx by remember { mutableFloatStateOf(0f) }
    val topBarHeightDp = with(density) { topBarHeightPx.toDp() }
    val backgroundColor = if (isDesktopPlatform) Color.Transparent else MaterialTheme.colorScheme.background
    val hazeState = remember { HazeState() }
    val listState = rememberLazyListState()
    val topEdgeFadeAlpha by remember {
        derivedStateOf { if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) 1f else 0f }
    }

    Box(modifier = Modifier.fillMaxSize().mobileMenuArea(moreMenuAnchor)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = topBarHeightDp + 8.dp,
                bottom = 80.dp,
                start = horizontalPadding,
                end = horizontalPadding
            ),
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
                .background(backgroundColor)
        ) {
            shown.update?.let { update ->
                item(key = "needs_attention") { SectionHeader(stringResource(Res.string.inbox_needs_attention)) }
                item(key = "update_available") {
                    InboxRow(
                        icon = Res.drawable.download,
                        title = stringResource(Res.string.inbox_update_available, update.version),
                        detail = stringResource(Res.string.inbox_update_available_detail),
                        trailingText = null,
                        isUnread = false,
                        onClick = update.open
                    )
                }
            }

            if (shown.syncStatuses.isNotEmpty()) {
                item(key = "sync") { SectionHeader(stringResource(Res.string.inbox_sync)) }
                itemsIndexed(shown.syncStatuses, key = { _, status -> syncStatusKey(status) }) { index, status ->
                    WithDividerBelow(showsDivider = index < shown.syncStatuses.lastIndex) {
                        SyncStatusRow(
                            status = status,
                            showsSyncNowButton = status.canSyncNowFromHere(),
                            onSyncNow = { viewModel.syncNow(status) },
                            onClick = { onOpenSyncSettings(status) }
                        )
                    }
                }
            }

            if (shown.comingUpToday.isNotEmpty()) {
                item(key = "coming_up") { SectionHeader(stringResource(Res.string.inbox_coming_up)) }
                itemsIndexed(shown.comingUpToday, key = { _, comingUp -> "coming_up|${comingUp.entry.reminder.key}" }) { index, comingUp ->
                    ArchivableEntry(
                        entry = comingUp.entry,
                        showsDividerBelow = index < shown.comingUpToday.lastIndex,
                        onSetArchived = viewModel::setArchived,
                        onSetRead = viewModel::setRead
                    ) { hoverActions ->
                        InboxRow(
                            icon = calendarItemIcon(comingUp.item),
                            title = comingUp.item.titleOrUntitled(),
                            detail = null,
                            trailingText = comingUp.item.timeOfDayLabel(LocalUsesTwentyFourHourClock.current),
                            isUnread = comingUp.entry.isUnread,
                            onClick = { openEntry(comingUp.entry) },
                            hoverActions = hoverActions
                        )
                    }
                }
            }

            inbox?.let { currentInbox ->
                remindersByDay(
                    entries = shown.reminders,
                    today = currentInbox.today,
                    nowMillis = currentInbox.nowMillis,
                    onOpen = openEntry,
                    onSetArchived = viewModel::setArchived,
                    onSetRead = viewModel::setRead
                )
            }

            if (inbox != null && shown.isEmpty) {
                item(key = "empty") {
                    EmptyInboxMessage(
                        text = stringResource(if (selectedFilter == InboxFilter.ARCHIVED) Res.string.inbox_nothing_archived else Res.string.inbox_caught_up),
                        modifier = Modifier.fillParentMaxSize()
                    )
                }
            }
        }

        EmberrVerticalScrollbar(
            listState = listState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(top = topBarHeightDp + 8.dp, bottom = 24.dp)
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(10f)
                .onGloballyPositioned { coordinates -> topBarHeightPx = coordinates.size.height.toFloat() }
        ) {
            EmberrTopHeaderBar(
                title = if (isSidePanel) stringResource(Res.string.inbox_title) else "",
                titlePlacement = if (isSidePanel) TopHeaderTitlePlacement.Start else TopHeaderTitlePlacement.Center,
                centerContent = if (isSidePanel) null else {
                    {
                        Text(
                            text = stringResource(Res.string.inbox_title),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                        )
                    }
                },
                showBackButton = !isSidePanel,
                reserveBackButtonSpace = !isSidePanel,
                hazeState = hazeState,
                contentPadding = topHeaderBarPadding(horizontal = horizontalPadding, bottom = 16.dp),
                showsBackgroundOnDesktop = true,
                topEdgeFadeAlpha = topEdgeFadeAlpha,
                backTooltip = stringResource(Res.string.common_back),
                onBackClick = onNavigateBack,
                actions = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isSidePanel) {
                            PlainIconButton(
                                icon = painterResource(Res.drawable.chevrons_left),
                                contentDescription = stringResource(Res.string.common_close),
                                tint = MaterialTheme.colorScheme.primary,
                                tooltip = stringResource(Res.string.common_close),
                                onClick = onNavigateBack
                            )
                        }
                        Box(modifier = Modifier.mobileMenuTrigger(moreMenuAnchor)) {
                            TopBarIconButton(
                                icon = painterResource(Res.drawable.ellipsis),
                                contentDescription = stringResource(Res.string.inbox_more_options),
                                bgColor = Color.Transparent,
                                tint = MaterialTheme.colorScheme.primary,
                                hazeState = hazeState,
                                hazeStyle = EmberrBlur.Regular,
                                tooltip = stringResource(Res.string.inbox_more_options),
                                onClick = { isMoreMenuOpen = true }
                            )
                            if (isDesktopPlatform) {
                                EmberrDesktopMenu(
                                    expanded = isMoreMenuOpen,
                                    onDismissRequest = { isMoreMenuOpen = false },
                                    modifier = Modifier.width(DESKTOP_MENU_WIDTH)
                                ) {
                                    InboxMenuItems(selectedFilter, moreMenuActions, pickFilter, pickMenuAction) { label, isSelected, onClick ->
                                        EmberrDesktopMenuOption(label = label, isSelected = isSelected, onClick = onClick)
                                    }
                                }
                            }
                        }
                    }
                }
            )
        }

        if (!isDesktopPlatform) {
            EmberrMobileMenu(anchor = moreMenuAnchor, expanded = isMoreMenuOpen, onDismissRequest = { isMoreMenuOpen = false }) {
                InboxMenuItems(selectedFilter, moreMenuActions, pickFilter, pickMenuAction) { label, isSelected, onClick ->
                    EmberrMobileMenuOption(label = label, isSelected = isSelected, onClick = onClick)
                }
            }
        }
    }

    ItemEditorSheetHost(
        targetItemId = openedCalendarItem?.id,
        targetOccurrenceDate = openedCalendarItem?.takeIf { item -> item.recurrenceRule != null }?.dateString,
        onDismissTarget = { openedCalendarItem = null }
    )

    openedPersonNoteId?.let { personNoteId ->
        PersonView(personNoteId = personNoteId, onDismiss = { openedPersonNoteId = null })
    }
}

@Composable
private fun InboxMenuItems(
    selectedFilter: InboxFilter,
    actions: List<InboxMenuAction>,
    onPickFilter: (InboxFilter) -> Unit,
    onPickAction: (InboxMenuAction) -> Unit,
    option: @Composable (label: String, isSelected: Boolean, onClick: () -> Unit) -> Unit
) {
    InboxFilter.entries.forEach { filter ->
        option(stringResource(filter.labelResource), filter == selectedFilter) { onPickFilter(filter) }
    }
    if (actions.isNotEmpty()) InboxMenuDivider()
    actions.forEach { action ->
        option(action.label, false) { onPickAction(action) }
    }
}

private fun LazyListScope.remindersByDay(
    entries: List<InboxEntry>,
    today: LocalDate,
    nowMillis: Long,
    onOpen: (InboxEntry) -> Unit,
    onSetArchived: (InboxReminder, Boolean) -> Unit,
    onSetRead: (InboxReminder, Boolean) -> Unit
) {
    entries.groupBy { entry -> entry.reminder.shownDate }.forEach { (date, entriesOnDate) ->
        item(key = "day|$date") { SectionHeader(dayLabel(date, today)) }
        itemsIndexed(entriesOnDate, key = { _, entry -> entry.reminder.key }) { index, entry ->
            ArchivableEntry(
                entry = entry,
                showsDividerBelow = index < entriesOnDate.lastIndex,
                onSetArchived = onSetArchived,
                onSetRead = onSetRead
            ) { hoverActions ->
                ReminderRow(entry = entry, today = today, nowMillis = nowMillis, hoverActions = hoverActions, onClick = { onOpen(entry) })
            }
        }
    }
}

/** The line above the menu's actions: the shared desktop menu divider, or the phone's own. */
@Composable
private fun InboxMenuDivider() {
    if (isDesktopPlatform) {
        EmberrDesktopMenuDivider()
        return
    }
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()
    )
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(start = 4.dp, top = 28.dp, bottom = 4.dp)
    )
}

/** Muted message centred in the space it is given, shown when the inbox has no rows. */
@Composable
private fun EmptyInboxMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = EmptyStateTextColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ReminderRow(entry: InboxEntry, today: LocalDate, nowMillis: Long, hoverActions: List<RowAction>, onClick: () -> Unit) {
    val trailingText = timeOfDayText(entry.reminder.timestamp, LocalUsesTwentyFourHourClock.current)
    when (val reminder = entry.reminder) {
        is InboxReminder.OfCalendarItem -> InboxRow(
            icon = calendarItemIcon(reminder.item),
            title = reminder.item.titleOrUntitled(),
            detail = null,
            trailingText = trailingText,
            isTrailingTextOverdue = reminder.item.isPastDue(nowMillis, today),
            isUnread = entry.isUnread,
            onClick = onClick,
            hoverActions = hoverActions
        )
        is InboxReminder.OfBirthday -> {
            val name = shownPersonName(reminder.birthday.personName)
            val turningAge = reminder.birthday.turningAge
            InboxRow(
                icon = Res.drawable.user2,
                title = if (turningAge != null) {
                    stringResource(Res.string.calendar_birthday_title_turning, name, turningAge)
                } else {
                    stringResource(Res.string.calendar_birthday_title, name)
                },
                detail = null,
                trailingText = trailingText,
                isUnread = entry.isUnread,
                onClick = onClick,
                hoverActions = hoverActions
            )
        }
    }
}

@Composable
private fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(Res.string.daily_today)
    today.minus(1, DateTimeUnit.DAY) -> stringResource(Res.string.daily_yesterday)
    else -> formatDate(date, DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY)
}

private fun calendarItemIcon(item: CalendarItem): DrawableResource =
    if (item.isTask) Res.drawable.square_check else Res.drawable.calendar

private fun timeOfDayText(timestamp: Long, usesTwentyFourHourClock: Boolean): String {
    val time = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(TimeZone.currentSystemDefault())
    return formatTimeOfDay(time.hour, time.minute, usesTwentyFourHourClock)
}

fun InboxDot.openInboxDescription(): StringResource = when (this) {
    InboxDot.NONE -> Res.string.inbox_open
    InboxDot.NEW_ITEMS -> Res.string.inbox_open_has_new
    InboxDot.SYNC_CHANGES_WAITING -> Res.string.inbox_open_sync_changes_waiting
    InboxDot.SYNC_NOT_CONNECTED -> Res.string.inbox_open_sync_problem
}

@Composable
fun InboxDot.syncDotColor(): Color? = when (this) {
    InboxDot.NONE, InboxDot.NEW_ITEMS -> null
    InboxDot.SYNC_CHANGES_WAITING -> SyncConnection.CHANGES_WAITING.dotColor()
    InboxDot.SYNC_NOT_CONNECTED -> SyncConnection.NOT_CONNECTED.dotColor()
}
