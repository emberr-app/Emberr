// The calendar screen: day, week and month views, and the rows and boxes that show events and to-dos in them.
package com.emberr.presentation.calendar

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.emberr.domain.util.eventbus.WidgetCalendarDateBus
import com.emberr.domain.util.eventbus.WidgetCalendarItemBus
import com.emberr.domain.calendar.CalendarItem
import com.emberr.domain.calendar.datesShownOn
import com.emberr.domain.calendar.isTask
import com.emberr.domain.util.eventbus.WidgetComposeRequest
import com.emberr.domain.util.eventbus.WidgetComposeRequestBus
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerHapticFeedback
import com.emberr.presentation.calendar.itemeditor.ItemEditorState
import com.emberr.presentation.calendar.itemeditor.SavingItemEditorSheet
import com.emberr.presentation.calendar.itemeditor.newItemEditorState
import com.emberr.presentation.calendar.itemeditor.peopleShownOnItem
import com.emberr.presentation.calendar.itemeditor.toEditorState
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.layout.EmberrFloatingSearchBar
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.controls.EmberrChoiceMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.layout.LocalTopHeaderButtonTint
import com.emberr.presentation.shared.components.visuals.flippedHorizontally
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import com.emberr.presentation.shared.components.layout.TopEdgeBlurHeight
import com.emberr.presentation.shared.components.layout.TopEdgeGradientHeight
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.controls.EmberrSelectionPill
import com.emberr.presentation.shared.components.controls.SelectionPillAction
import com.emberr.presentation.shared.components.tasks.TaskStatusCheckbox
import com.emberr.presentation.shared.components.tasks.showsInProgressMark
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add_event
import emberr.shared.generated.resources.calendar_calendar_settings
import emberr.shared.generated.resources.calendar_hide_panel
import emberr.shared.generated.resources.calendar_nothing_planned
import emberr.shared.generated.resources.calendar_search_calendar
import emberr.shared.generated.resources.calendar_settings
import emberr.shared.generated.resources.calendar_show_panel
import emberr.shared.generated.resources.calendar_view_day
import emberr.shared.generated.resources.calendar_view_month
import emberr.shared.generated.resources.calendar_view_three_day
import emberr.shared.generated.resources.calendar_view_week
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.cog
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.components_select_all
import emberr.shared.generated.resources.select_all
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.sidebar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.number
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.milliseconds
import com.emberr.domain.util.time.formatHourLabel
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.domain.util.time.monthGridDates
import com.emberr.domain.util.time.startOfWeek
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import com.emberr.presentation.shared.components.menus.menuTapAnchor
import com.emberr.presentation.shared.components.menus.rememberMenuTapAnchor
import com.emberr.presentation.shared.components.layout.rememberShrinkOnScrollState
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.weekdayName
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.domain.util.time.weekdayLetter

enum class CalendarViewMode { DAY, THREE_DAY, WEEK, MONTH }

internal val calendarViewModeLabels = listOf(
    CalendarViewMode.DAY to Res.string.calendar_view_day,
    CalendarViewMode.THREE_DAY to Res.string.calendar_view_three_day,
    CalendarViewMode.WEEK to Res.string.calendar_view_week,
    CalendarViewMode.MONTH to Res.string.calendar_view_month
)

private val CalendarTitleHeight = 52.dp
private const val SidePanelAnimationMillis = 280
private val DayCalendarTitleHeight = 72.dp

/** Shows the calendar in the chosen view, with its search, event editor and settings panel. */
@Composable
fun CalendarScreen(
    onNavigateBack: () -> Unit = {},
    onOpenSourceNote: ((CalendarItem) -> Unit)? = null,
    viewModel: CalendarViewModel = koinViewModel()
) {
    val internalHazeState = remember { HazeState() }

    var showSettingsPanel by remember { mutableStateOf(false) }
    val viewMode by viewModel.viewMode.collectAsState()
    var selectedDate by remember { mutableStateOf(Clock.System.todayIn(TimeZone.currentSystemDefault())) }
    val categories by viewModel.categories.collectAsState()
    val people by viewModel.people.collectAsState()
    val peopleById = remember(people) { people.associateBy { it.id } }
    val hiddenCategoryVisibilityKeys by viewModel.hiddenCategoryVisibilityKeys.collectAsState()
    val spaces by viewModel.spaces.collectAsState()
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    val items by remember(selectedDate) { viewModel.itemsForDate(selectedDate.toString()) }
        .collectAsState(initial = emptyList())
    val timeGridItems by remember(selectedDate) { viewModel.timeGridItemsForDate(selectedDate) }
        .collectAsState(initial = emptyList())
    var itemEditorState by remember { mutableStateOf<ItemEditorState?>(null) }
    var openedBirthdayPersonNoteId by remember { mutableStateOf<String?>(null) }
    val openItem: (CalendarItem) -> Unit = { item ->
        val birthdayPersonNoteId = item.birthdayPersonNoteId
        if (birthdayPersonNoteId != null) openedBirthdayPersonNoteId = birthdayPersonNoteId else itemEditorState = item.toEditorState()
    }
    val shownItem = itemEditorState?.original
    val sourceNoteTitle by produceState<String?>(null, shownItem?.id, shownItem?.kind) {
        value = shownItem?.let { item -> viewModel.sourceNoteTitle(item) }
    }
    var pendingScopeAction by remember { mutableStateOf<PendingScopeAction?>(null) }
    val itemResizeState = remember { ItemResizeState() }
    val itemMoveTracker = remember { ItemMoveTracker() }
    val allDayDragState = remember { AllDayDragState() }
    val itemSelection = remember { ItemSelectionState() }
    var selectedItemsToDelete by remember { mutableStateOf<List<CalendarItem>?>(null) }
    LaunchedEffect(selectedDate, viewMode) {
        itemResizeState.itemInResizeMode = null
        allDayDragState.selectedItem = null
        itemSelection.clear()
    }
    LaunchedEffect(itemSelection.selectedItemsByKey) {
        if (!isDesktopPlatform) itemResizeState.itemInResizeMode = itemSelection.selectedItems.singleOrNull()
    }
    var slideDirection by remember { mutableStateOf(AnimatedContentTransitionScope.SlideDirection.Left) }

    val searchQuery by viewModel.searchQuery.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    val areSearchResultsVisible = isSearchOpen && searchQuery.isNotBlank()
    val showsTimelineHeader = viewMode != CalendarViewMode.MONTH && !areSearchResultsVisible
    val focusManager = LocalFocusManager.current
    val searchBarShrinkState = rememberShrinkOnScrollState()
    val closeSearch: () -> Unit = {
        focusManager.clearFocus()
        viewModel.onSearchQueryChange("")
        isSearchOpen = false
        searchBarShrinkState.expand()
    }
    LaunchedEffect(viewMode) { searchBarShrinkState.expand() }

    val scrollState = remember(viewMode) { ScrollState(0) }
    val topEdgeFadeAlpha by remember(scrollState) {
        derivedStateOf { if (scrollState.value > 0) 1f else 0f }
    }

    val density = LocalDensity.current
    var previousFrameTopBarHeightPx by remember { mutableFloatStateOf(0f) }
    val previousFrameTopBarHeightDp = with(density) { previousFrameTopBarHeightPx.toDp() }
    var allDayListDate by remember { mutableStateOf<LocalDate?>(null) }

    LaunchedEffect(Unit) {
        WidgetCalendarItemBus.requestedItems.collect { request ->
            WidgetCalendarItemBus.consumeRequestedItem()
            if (request.birthdayPersonNoteId != null) {
                openedBirthdayPersonNoteId = request.birthdayPersonNoteId
                return@collect
            }
            val item = viewModel.itemWithId(request.itemId, request.shownDateString).first()
            if (item != null) {
                selectedDate = LocalDate.parse(item.dateString)
                itemEditorState = item.toEditorState()
            }
        }
    }

    // Opens a new event when the calendar was opened from the widget's add button.
    LaunchedEffect(Unit) {
        if (WidgetComposeRequestBus.consume(WidgetComposeRequest.NEW_EVENT)) {
            val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
            selectedDate = now.date
            itemEditorState = newItemEditorState(
                date = now.date,
                hour = now.hour,
                minute = 0,
                newItemDefaults = viewModel.loadNewItemDefaults()
            )
        }
    }

    LaunchedEffect(Unit) {
        WidgetCalendarDateBus.requestedDates.collect { requestedDate ->
            WidgetCalendarDateBus.consumeRequestedDate()
            try {
                selectedDate = LocalDate.parse(requestedDate)
                viewModel.setViewMode(CalendarViewMode.DAY)
            } catch (cause: IllegalArgumentException) {
                cause.printStackTrace()
            }
        }
    }

    val dayCount = if (viewMode == CalendarViewMode.THREE_DAY) 3 else 7
    val multiDayDates = remember(selectedDate, dayCount, firstDayOfWeek) {
        val anchor = if (dayCount == 7) selectedDate.startOfWeek(firstDayOfWeek) else selectedDate
        (0 until dayCount).map { offset -> anchor.plus(offset.toLong(), DateTimeUnit.DAY) }
    }
    SideEffect {
        itemMoveTracker.visibleDates = if (viewMode == CalendarViewMode.DAY) listOf(selectedDate) else multiDayDates
    }
    val isSidePanelVisible by viewModel.isSidePanelVisible.collectAsState()
    val sidebarIcon = painterResource(Res.drawable.sidebar)
    val sidePanelIcon = remember(sidebarIcon) { sidebarIcon.flippedHorizontally() }
    val showsSidePanel = isDesktopPlatform && isSidePanelVisible
    val sidePanelSpace by animateDpAsState(
        targetValue = when {
            showsSidePanel -> CalendarSidePanelWidth + CalendarSidePanelContentGap
            isDesktopPlatform -> CalendarSidePanelContentGap
            else -> 0.dp
        },
        animationSpec = tween(SidePanelAnimationMillis, easing = FastOutSlowInEasing),
        label = "CalendarSidePanelSpace"
    )

    val onTaskDoneChange: (CalendarItem, Boolean) -> Unit = viewModel::setTaskDone

    val onItemMove: (ItemMovePreview) -> Unit = { move ->
        val targetDateString = move.targetDate.toString()
        val allDay = if (move.becomesAllDay) AllDaySpan() else null
        if (move.item.recurrenceRule == null) {
            viewModel.moveItem(move.item, targetDateString, move.timeRange, allDay = allDay)
        } else {
            pendingScopeAction = PendingScopeAction(isTask = move.item.isTask) { scope ->
                viewModel.moveItem(move.item, targetDateString, move.timeRange, scope, allDay)
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0)
    ) { paddingValues ->
        CalendarLayers(
            timelineHeaderStartPadding = sidePanelSpace,
            showsTimelineHeader = showsTimelineHeader,
            timelineHeader = {
                TimelineHeader(
                    dates = if (viewMode == CalendarViewMode.DAY) listOf(selectedDate) else multiDayDates,
                    showsDayLabels = viewMode != CalendarViewMode.DAY,
                    slideDirection = slideDirection,
                    viewModel = viewModel,
                    categories = categories,
                    onItemClick = openItem,
                    onTaskDoneChange = onTaskDoneChange,
                    onEmptyAllDayClick = { date ->
                        itemEditorState = newItemEditorState(
                            date = date,
                            hour = DEFAULT_ALL_DAY_REMINDER_HOUR,
                            minute = 0,
                            newItemDefaults = viewModel.newItemDefaults.value,
                            allDay = AllDaySpan()
                        )
                    },
                    onMoreAllDayClick = { date -> allDayListDate = date },
                    allDayDragState = allDayDragState,
                    moveTracker = itemMoveTracker,
                    onDropIntoTimeline = onItemMove,
                    onAllDaySpanChange = { change ->
                        if (change.item.recurrenceRule == null) {
                            viewModel.changeAllDaySpan(change.item, change.startDate, change.lengthInDays)
                        } else {
                            pendingScopeAction = PendingScopeAction(isTask = change.item.isTask) { scope ->
                                viewModel.changeAllDaySpan(change.item, change.startDate, change.lengthInDays, scope)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            topBar = { timelineHeaderHeightDp ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { size -> previousFrameTopBarHeightPx = size.height.toFloat() }
                        .pointerInput(Unit) { detectTapGestures {} }
                ) {
                    EmberrTopHeaderBar(
                        hazeState = internalHazeState,
                        showsBackgroundOnDesktop = true,
                        topEdgeFadeAlpha = topEdgeFadeAlpha,
                        topEdgeBlurHeight = if (viewMode != CalendarViewMode.MONTH) {
                            previousFrameTopBarHeightDp + timelineHeaderHeightDp + 48.dp
                        } else {
                            TopEdgeBlurHeight
                        },
                        topEdgeGradientHeight = if (viewMode != CalendarViewMode.MONTH) {
                            previousFrameTopBarHeightDp + timelineHeaderHeightDp + 108.dp
                        } else {
                            TopEdgeGradientHeight
                        },
                        flatFadeExtendsBelowBy = if (showsTimelineHeader) {
                            timelineHeaderHeightDp
                        } else {
                            null
                        },
                        contentPadding = topHeaderBarPadding(top = PageHeaderTopPadding, bottom = 16.dp),
                        verticalAlignment = Alignment.Top,
                        showBackButton = pageHasBackButton(),
                        reserveBackButtonSpace = false,
                        backTooltip = stringResource(Res.string.common_back),
                        onBackClick = onNavigateBack,
                        centerContent = {
                            if (isDesktopPlatform) {
                                Box(
                                    modifier = Modifier.weight(1f).padding(start = 24.dp, end = 16.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    CalendarTitle(
                                        selectedDate = selectedDate,
                                        viewMode = viewMode
                                    )
                                }
                            } else {
                                CalendarTitle(
                                    selectedDate = selectedDate,
                                    viewMode = viewMode
                                )
                            }
                        },
                        actions = {
                            Row(horizontalArrangement = Arrangement.spacedBy(if (isDesktopPlatform) 12.dp else 8.dp)) {
                                if (viewMode == CalendarViewMode.MONTH) {
                                    TopBarIconButton(
                                        icon = painterResource(Res.drawable.plus),
                                        contentDescription = stringResource(Res.string.calendar_add_event),
                                        bgColor = Color.Transparent,
                                        tint = MaterialTheme.colorScheme.primary,
                                        hazeState = internalHazeState,
                                        hazeStyle = EmberrBlur.Regular,
                                        tooltip = stringResource(Res.string.calendar_add_event),
                                        onClick = {
                                            itemEditorState = newItemEditorState(
                                                date = selectedDate,
                                                hour = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour,
                                                minute = 0,
                                                newItemDefaults = viewModel.newItemDefaults.value
                                            )
                                        }
                                    )
                                }
                                if (isDesktopPlatform) {
                                    CalendarViewModeSwitcher(
                                        viewMode = viewMode,
                                        onViewModeChange = viewModel::setViewMode,
                                        hazeState = internalHazeState
                                    )
                                    TopBarIconButton(
                                        icon = sidePanelIcon,
                                        contentDescription = if (isSidePanelVisible) stringResource(Res.string.calendar_hide_panel) else stringResource(Res.string.calendar_show_panel),
                                        bgColor = Color.Transparent,
                                        tint = MaterialTheme.colorScheme.primary,
                                        hazeState = internalHazeState,
                                        hazeStyle = EmberrBlur.Regular,
                                        tooltip = if (isSidePanelVisible) stringResource(Res.string.calendar_hide_panel) else stringResource(Res.string.calendar_show_panel),
                                        onClick = viewModel::toggleSidePanel
                                    )
                                }
                                TopBarIconButton(
                                    icon = painterResource(Res.drawable.cog),
                                    contentDescription = stringResource(Res.string.calendar_calendar_settings),
                                    bgColor = Color.Transparent,
                                    tint = MaterialTheme.colorScheme.primary,
                                    hazeState = internalHazeState,
                                    hazeStyle = EmberrBlur.Regular,
                                    tooltip = stringResource(Res.string.calendar_calendar_settings),
                                    onClick = { showSettingsPanel = true }
                                )
                            }
                        }
                    )
                }
            },
            body = { topBarHeightDp, timelineHeaderHeightDp ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(searchBarShrinkState.nestedScrollConnection)
                        .hazeSource(state = internalHazeState)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(start = sidePanelSpace)
                ) {
                    val onItemClick: (CalendarItem) -> Unit = openItem
                    val onItemResize: (CalendarItem, ItemTimeRange) -> Unit = { item, newTimeRange ->
                        if (item.recurrenceRule == null) {
                            viewModel.resizeItem(item, newTimeRange)
                        } else {
                            pendingScopeAction = PendingScopeAction(isTask = item.isTask) { scope -> viewModel.resizeItem(item, newTimeRange, scope) }
                        }
                    }

                    when (viewMode) {
                        CalendarViewMode.DAY -> {
                            CalendarTimeGrid(
                                selectedDate = selectedDate,
                                slideDirection = slideDirection,
                                items = timeGridItems,
                                categories = categories,
                                peopleById = peopleById,
                                scrollState = scrollState,
                                topBarHeightDp = topBarHeightDp,
                                headerHeight = timelineHeaderHeightDp,
                                onSwipePreviousDay = {
                                    slideDirection = AnimatedContentTransitionScope.SlideDirection.Right
                                    selectedDate = selectedDate.plus(-1, DateTimeUnit.DAY)
                                },
                                onSwipeNextDay = {
                                    slideDirection = AnimatedContentTransitionScope.SlideDirection.Left
                                    selectedDate = selectedDate.plus(1, DateTimeUnit.DAY)
                                },
                                onHourClick = { hour ->
                                    itemEditorState = newItemEditorState(
                                        date = selectedDate,
                                        hour = hour,
                                        minute = 0,
                                        newItemDefaults = viewModel.newItemDefaults.value
                                    )
                                },
                                resizeState = itemResizeState,
                                moveTracker = itemMoveTracker,
                                itemSelection = itemSelection,
                                onDeleteSelectedItems = { selectedItemsToDelete = itemSelection.selectedItems },
                                onItemClick = onItemClick,
                                onItemResize = onItemResize,
                                onItemMove = onItemMove,
                                onTaskDoneChange = onTaskDoneChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                        CalendarViewMode.MONTH -> {
                            MonthView(
                                selectedDate = selectedDate,
                                slideDirection = slideDirection,
                                viewModel = viewModel,
                                categories = categories,
                                selectedDateItems = items,
                                onSwipePreviousMonth = {
                                    slideDirection = AnimatedContentTransitionScope.SlideDirection.Right
                                    selectedDate =
                                        LocalDate(selectedDate.year, selectedDate.month, 1).plus(-1, DateTimeUnit.MONTH)
                                },
                                onSwipeNextMonth = {
                                    slideDirection = AnimatedContentTransitionScope.SlideDirection.Left
                                    selectedDate =
                                        LocalDate(selectedDate.year, selectedDate.month, 1).plus(1, DateTimeUnit.MONTH)
                                },
                                onDayClick = { date ->
                                    slideDirection = if (date < selectedDate) {
                                        AnimatedContentTransitionScope.SlideDirection.Right
                                    } else {
                                        AnimatedContentTransitionScope.SlideDirection.Left
                                    }
                                    selectedDate = date
                                },
                                onItemClick = onItemClick,
                                onTaskDoneChange = onTaskDoneChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(top = topBarHeightDp)
                            )
                        }
                        else -> {
                            MultiDayTimeGrid(
                                startDate = selectedDate,
                                dayCount = dayCount,
                                slideDirection = slideDirection,
                                viewModel = viewModel,
                                categories = categories,
                                peopleById = peopleById,
                                scrollState = scrollState,
                                topBarHeightDp = topBarHeightDp,
                                headerHeight = timelineHeaderHeightDp,
                                onSwipePrevious = {
                                    slideDirection = AnimatedContentTransitionScope.SlideDirection.Right
                                    selectedDate = selectedDate.plus(-dayCount.toLong(), DateTimeUnit.DAY)
                                },
                                onSwipeNext = {
                                    slideDirection = AnimatedContentTransitionScope.SlideDirection.Left
                                    selectedDate = selectedDate.plus(dayCount.toLong(), DateTimeUnit.DAY)
                                },
                                onHourClick = { date, hour ->
                                    itemEditorState = newItemEditorState(
                                        date = date,
                                        hour = hour,
                                        minute = 0,
                                        newItemDefaults = viewModel.newItemDefaults.value
                                    )
                                },
                                resizeState = itemResizeState,
                                moveTracker = itemMoveTracker,
                                itemSelection = itemSelection,
                                onDeleteSelectedItems = { selectedItemsToDelete = itemSelection.selectedItems },
                                onItemClick = onItemClick,
                                onItemResize = onItemResize,
                                onItemMove = onItemMove,
                                onTaskDoneChange = onTaskDoneChange,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }
                }

                if (!isDesktopPlatform) {
                    AnimatedVisibility(
                        visible = areSearchResultsVisible,
                        enter = fadeIn(tween(150)),
                        exit = fadeOut(tween(150)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CalendarSearchResultsList(
                            query = searchQuery,
                            results = searchResults,
                            categories = categories,
                            hazeState = internalHazeState,
                            topPadding = topBarHeightDp,
                            onItemClick = { item ->
                                closeSearch()
                                val itemDate = LocalDate.parse(item.dateString)
                                slideDirection = if (itemDate < selectedDate) {
                                    AnimatedContentTransitionScope.SlideDirection.Right
                                } else {
                                    AnimatedContentTransitionScope.SlideDirection.Left
                                }
                                selectedDate = itemDate
                                openItem(item)
                            }
                        )
                    }
                }
            },
            overlays = { topBarHeightDp ->
                AnimatedVisibility(
                    visible = showsSidePanel,
                    enter = slideInHorizontally(tween(SidePanelAnimationMillis, easing = FastOutSlowInEasing)) { width -> -width } +
                            fadeIn(tween(SidePanelAnimationMillis)),
                    exit = slideOutHorizontally(tween(SidePanelAnimationMillis, easing = FastOutSlowInEasing)) { width -> -width } +
                            fadeOut(tween(SidePanelAnimationMillis)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = topBarHeightDp)
                ) {
                    CalendarSidePanel(
                        selectedDate = selectedDate,
                        visibleDates = when (viewMode) {
                            CalendarViewMode.DAY, CalendarViewMode.MONTH -> listOf(selectedDate)
                            else -> multiDayDates
                        },
                        categories = categories,
                        hiddenCategoryVisibilityKeys = hiddenCategoryVisibilityKeys,
                        spaces = spaces,
                        onDateClick = { date ->
                            slideDirection = if (date < selectedDate) {
                                AnimatedContentTransitionScope.SlideDirection.Right
                            } else {
                                AnimatedContentTransitionScope.SlideDirection.Left
                            }
                            selectedDate = date
                        },
                        onToggleVisibility = viewModel::toggleCategoryVisibility
                    )
                }

                if (!isDesktopPlatform) {
                    EmberrSelectionPill(
                        isVisible = itemSelection.hasSelection,
                        selectedCount = itemSelection.selectedItemsByKey.size,
                        onClearSelection = itemSelection::clear,
                        actions = listOf(
                            SelectionPillAction(Res.drawable.select_all, stringResource(Res.string.components_select_all), itemSelection::selectAllShownItems),
                            SelectionPillAction(Res.drawable.trash, stringResource(Res.string.common_delete)) {
                                selectedItemsToDelete = itemSelection.selectedItems
                            }
                        ),
                        hazeState = internalHazeState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .zIndex(21f)
                    )
                    KmpBackHandler(enabled = itemSelection.hasSelection, onBack = itemSelection::clear)

                    if (!itemSelection.hasSelection) {
                        EmberrFloatingSearchBar(
                            isOpen = isSearchOpen,
                            query = searchQuery,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onOpen = { isSearchOpen = true },
                            onClose = closeSearch,
                            placeholder = stringResource(Res.string.calendar_search_calendar),
                            hazeState = internalHazeState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .zIndex(20f)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            isCompactWhenClosed = true,
                            isShrunk = searchBarShrinkState.isShrunk
                        )
                    }
                    KmpBackHandler(enabled = isSearchOpen, onBack = closeSearch)
                }

                CalendarSettingsPanel(
                    title = stringResource(Res.string.calendar_settings),
                    isOpen = showSettingsPanel,
                    onClose = { showSettingsPanel = false },
                    hazeState = internalHazeState,
                    modifier = Modifier.zIndex(30f)
                ) {
                    CalendarSettingsFromViewModel(
                        viewModel = viewModel,
                        viewMode = if (isDesktopPlatform) null else viewMode,
                        onViewModeChange = { mode ->
                            viewModel.setViewMode(mode)
                            showSettingsPanel = false
                        }
                    )
                }
            },
            modifier = Modifier
                .padding(paddingValues)
                .consumeWindowInsets(paddingValues)
        )
    }

    SavingItemEditorSheet(
        state = itemEditorState,
        onStateChange = { newState -> itemEditorState = newState },
        onChooseScope = { runWithScope ->
            pendingScopeAction = PendingScopeAction(isTask = itemEditorState?.original?.isTask == true, runWithScope = runWithScope)
        },
        onDismiss = { itemEditorState = null },
        calendarViewModel = viewModel,
        sourceNoteTitle = sourceNoteTitle,
        onOpenSourceNote = onOpenSourceNote?.let { openSourceNote ->
            shownItem?.let { item ->
                {
                    itemEditorState = null
                    openSourceNote(item)
                }
            }
        },
        offersConvertToEvent = true
    )

    val allDayListItems by remember(allDayListDate) {
        allDayListDate?.let { date -> viewModel.itemsForDate(date.toString()) } ?: flowOf(emptyList<CalendarItem>())
    }.collectAsState(initial = emptyList())
    AllDayItemsSheet(
        date = allDayListDate,
        items = allDayListItems.filter { it.allDay != null },
        categories = categories,
        onItemClick = openItem,
        onTaskDoneChange = onTaskDoneChange,
        onDismiss = { allDayListDate = null }
    )

    openedBirthdayPersonNoteId?.let { personNoteId ->
        PersonView(personNoteId = personNoteId, onDismiss = { openedBirthdayPersonNoteId = null })
    }

    pendingScopeAction?.let { pending ->
        RecurrenceScopeChooser(
            isTask = pending.isTask,
            onDismiss = {
                if (pendingScopeAction != null) {
                    itemResizeState.preview = null
                    itemMoveTracker.preview = null
                    allDayDragState.preview = null
                }
                pendingScopeAction = null
            },
            onScopeSelected = { scope ->
                pendingScopeAction = null
                pending.runWithScope(scope)
            }
        )
    }

    selectedItemsToDelete?.let { items ->
        ConfirmSelectedItemsDeletionDialog(
            items = items,
            onDismiss = { selectedItemsToDelete = null },
            onDelete = { deletesWholeSeries ->
                selectedItemsToDelete = null
                itemSelection.clear()
                viewModel.deleteItems(items, deletesWholeSeries)
            }
        )
    }
}

@Composable
private fun CalendarTitle(
    selectedDate: LocalDate,
    viewMode: CalendarViewMode
) {
    val titleColor = MaterialTheme.colorScheme.onSurface

    AnimatedContent(
        targetState = selectedDate,
        transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
        contentKey = { date -> if (viewMode == CalendarViewMode.MONTH) monthKey(date) else date },
        label = "CalendarTitleTransition",
        modifier = Modifier.height(
            if (viewMode == CalendarViewMode.DAY && !isDesktopPlatform) DayCalendarTitleHeight else CalendarTitleHeight
        )
    ) { date ->
        if (isDesktopPlatform) {
            DesktopCalendarTitleLine(date = date, viewMode = viewMode, titleColor = titleColor)
        } else Box(
            modifier = Modifier.fillMaxHeight(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (viewMode == CalendarViewMode.MONTH) {
                Text(
                    text = formatMonthYear(date),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(
                        text = formatSelectedDateTitle(date),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = formatDayOfWeek(date),
                        style = MaterialTheme.typography.labelSmall,
                        color = titleColor.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopCalendarTitleLine(
    date: LocalDate,
    viewMode: CalendarViewMode,
    titleColor: Color
) {
    Box(modifier = Modifier.fillMaxHeight(), contentAlignment = Alignment.TopStart) {
        Row(
            modifier = Modifier.height(TopHeaderBarButtonSize),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (viewMode == CalendarViewMode.MONTH) formatMonthYear(date) else formatLongDate(date),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                maxLines = 1
            )
            if (viewMode != CalendarViewMode.MONTH) {
                Text(
                    text = formatDayOfWeek(date),
                    style = MaterialTheme.typography.bodyLarge,
                    color = titleColor.copy(alpha = 0.6f),
                    maxLines = 1,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}

private fun formatLongDate(date: LocalDate): String = formatDate(date, DateTextStyle.FULL_MONTH_DAY_YEAR)

/** The day names and all-day events above the hours. */
@Composable
private fun TimelineHeader(
    dates: List<LocalDate>,
    showsDayLabels: Boolean,
    slideDirection: AnimatedContentTransitionScope.SlideDirection,
    viewModel: CalendarViewModel,
    categories: List<CalendarCategory>,
    onItemClick: (CalendarItem) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit,
    onEmptyAllDayClick: (LocalDate) -> Unit,
    onMoreAllDayClick: (LocalDate) -> Unit,
    allDayDragState: AllDayDragState,
    moveTracker: ItemMoveTracker,
    onDropIntoTimeline: (ItemMovePreview) -> Unit,
    onAllDaySpanChange: (AllDaySpanPreview) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.onPlaced { moveTracker.allDayDropZone = it }) {
        AnimatedContent(
            targetState = dates,
            transitionSpec = {
                (slideIntoContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeIn(tween(300))) togetherWith
                        (slideOutOfContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(300)))
            },
            label = "TimelineHeaderTransition"
        ) { windowDates ->
          Column {
            if (showsDayLabels) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.width(56.dp))
                windowDates.forEachIndexed { index, date ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (windowDates.size >= 7) formatSingleLetterDayLabel(date) else formatShortDayLabel(date),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (date.dayOfWeek == DayOfWeek.SUNDAY) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                    }
                    if (index != windowDates.lastIndex) {
                        VerticalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(),
                            modifier = Modifier.fillMaxHeight()
                        )
                    }
                }
            }
            val windowItems by remember(windowDates) { viewModel.itemsInRange(windowDates.first(), windowDates.last()) }
                .collectAsState(initial = emptyList())
            AllDayStrip(
                windowDates = windowDates,
                items = windowItems,
                categories = categories,
                dragState = allDayDragState,
                moveTracker = moveTracker,
                onItemClick = onItemClick,
                onTaskDoneChange = onTaskDoneChange,
                onEmptyDateClick = onEmptyAllDayClick,
                onMoreClick = onMoreAllDayClick,
                onDropIntoTimeline = onDropIntoTimeline,
                onAllDaySpanChange = onAllDaySpanChange
            )
          }
        }
        HorizontalDivider(
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(),
            thickness = 1.dp,
            modifier = Modifier.padding(start = 56.dp)
        )
    }
}

internal fun formatFullDate(date: LocalDate): String = formatDate(date, DateTextStyle.SHORT_MONTH_DAY_YEAR)

private fun formatSelectedDateTitle(date: LocalDate): String = formatFullDate(date)

private fun formatDayOfWeek(date: LocalDate): String = weekdayName(date.dayOfWeek)

internal fun formatMonthYear(date: LocalDate): String = formatDate(date, DateTextStyle.MONTH_YEAR)

@Composable
private fun CalendarSettingsFromViewModel(
    viewModel: CalendarViewModel,
    viewMode: CalendarViewMode?,
    onViewModeChange: (CalendarViewMode) -> Unit
) {
    val categories by viewModel.categories.collectAsState()
    val hiddenCategoryVisibilityKeys by viewModel.hiddenCategoryVisibilityKeys.collectAsState()
    val spaces by viewModel.spaces.collectAsState()
    val firstDayOfWeekPreference by viewModel.firstDayOfWeekPreference.collectAsState()
    val areLocationSuggestionsOn by viewModel.areLocationSuggestionsOn.collectAsState()
    val areBirthdayRemindersOn by viewModel.areBirthdayRemindersOn.collectAsState()
    val birthdayReminderMinuteOfDay by viewModel.birthdayReminderMinuteOfDay.collectAsState()
    val newItemDefaults by viewModel.newItemDefaults.collectAsState()

    CalendarSettingsContent(
        viewMode = viewMode,
        onViewModeChange = onViewModeChange,
        firstDayOfWeekPreference = firstDayOfWeekPreference,
        onFirstDayOfWeekPreferenceChange = viewModel::setFirstDayOfWeekPreference,
        areLocationSuggestionsOn = areLocationSuggestionsOn,
        onLocationSuggestionsOnChange = viewModel::setLocationSuggestionsOn,
        countPastTasksToMark = viewModel::countPastTasksToMark,
        onMarkPastTasks = viewModel::markPastTasks,
        categories = categories,
        onAddCategory = viewModel::addCategory,
        onUpdateCategory = viewModel::updateCategory,
        onDeleteCategory = viewModel::deleteCategory,
        countItemsInCategory = viewModel::countItemsInCategory,
        onDeleteCategoryAndItems = viewModel::deleteCategoryAndItems,
        onClearItemsInCategory = viewModel::clearItemsInCategory,
        countTasksToConvertInCategory = viewModel::countTasksToConvertInCategory,
        onConvertTasksInCategory = viewModel::convertTasksInCategoryToEvents,
        hiddenCategoryVisibilityKeys = hiddenCategoryVisibilityKeys,
        onToggleCategoryVisibility = viewModel::toggleCategoryVisibility,
        spaces = spaces,
        areBirthdayRemindersOn = areBirthdayRemindersOn,
        onBirthdayRemindersOnChange = viewModel::setBirthdayRemindersOn,
        birthdayReminderMinuteOfDay = birthdayReminderMinuteOfDay,
        onBirthdayReminderTimeChange = viewModel::setBirthdayReminderTime,
        newItemDefaults = newItemDefaults,
        onDefaultDurationChange = viewModel::setDefaultDuration,
        onDefaultTimedRemindersChange = viewModel::setDefaultTimedReminders,
        onDefaultAllDayRemindersChange = viewModel::setDefaultAllDayReminders
    )
}

@Composable
private fun CalendarTimeGrid(
    selectedDate: LocalDate,
    slideDirection: AnimatedContentTransitionScope.SlideDirection,
    items: List<CalendarItem>,
    categories: List<CalendarCategory>,
    peopleById: Map<String, PersonOption>,
    scrollState: ScrollState,
    topBarHeightDp: Dp,
    headerHeight: Dp,
    onSwipePreviousDay: () -> Unit,
    onSwipeNextDay: () -> Unit,
    resizeState: ItemResizeState,
    moveTracker: ItemMoveTracker,
    itemSelection: ItemSelectionState,
    onDeleteSelectedItems: () -> Unit,
    onHourClick: (hour: Int) -> Unit,
    onItemClick: (item: CalendarItem) -> Unit,
    onItemResize: (item: CalendarItem, newTimeRange: ItemTimeRange) -> Unit,
    onItemMove: (move: ItemMovePreview) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectionMenuAnchor = rememberMenuTapAnchor()
    var accumulatedDragPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 80.dp.toPx() }
    val nowMillis = rememberNowMillis()
    val currentOnItemMove by rememberUpdatedState(onItemMove)
    ItemMoveFrameEffect(moveTracker, onHoldAtPreviousEdge = onSwipePreviousDay, onHoldAtNextEdge = onSwipeNextDay)

    Box(
        modifier = modifier
            .swipeDatesWithTrackpad(onSwipePrevious = onSwipePreviousDay, onSwipeNext = onSwipeNextDay)
            .pointerInput(Unit) {
                if (isDesktopPlatform) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDragPx = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDragPx += dragAmount
                    },
                    onDragEnd = {
                        if (accumulatedDragPx <= -swipeThresholdPx) {
                            onSwipeNextDay()
                        } else if (accumulatedDragPx >= swipeThresholdPx) {
                            onSwipePreviousDay()
                        }
                        accumulatedDragPx = 0f
                    },
                    onDragCancel = { accumulatedDragPx = 0f }
                )
            }
            .onPlaced { moveTracker.gridCoordinates = it }
            .pointerInput(moveTracker) { followItemMovePointer(moveTracker) { move -> currentOnItemMove(move) } }
            .menuTapAnchor(selectionMenuAnchor)
            .opensItemSelectionMenuOnRightClick(itemSelection, selectionMenuAnchor)
            .clearsItemSelectionOnEscape(itemSelection)
    ) {
        AnimatedContent(
            targetState = selectedDate,
            transitionSpec = {
                (slideIntoContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeIn(tween(300))) togetherWith
                        (slideOutOfContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(300)))
            },
            label = "CalendarDayGridTransition",
            modifier = Modifier.fillMaxSize()
        ) { date ->
            DayHourGrid(
                date = date,
                items = items,
                categories = categories,
                peopleById = peopleById,
                nowMillis = nowMillis,
                scrollState = scrollState,
                topBarHeightDp = topBarHeightDp,
                headerHeight = headerHeight,
                resizeState = resizeState,
                moveTracker = moveTracker,
                itemSelection = itemSelection,
                onHourClick = onHourClick,
                onItemClick = onItemClick,
                onItemResize = onItemResize,
                onTaskDoneChange = onTaskDoneChange
            )
        }
        FloatingMovedItemCard(tracker = moveTracker, categories = categories, peopleById = peopleById)
        ItemSelectionMenu(itemSelection, selectionMenuAnchor, onDeleteSelectedItems)
    }
}

@Composable
private fun DayHourGrid(
    date: LocalDate,
    items: List<CalendarItem>,
    categories: List<CalendarCategory>,
    peopleById: Map<String, PersonOption>,
    nowMillis: Long,
    scrollState: ScrollState,
    topBarHeightDp: Dp,
    headerHeight: Dp,
    resizeState: ItemResizeState,
    moveTracker: ItemMoveTracker,
    itemSelection: ItemSelectionState,
    onHourClick: (hour: Int) -> Unit,
    onItemClick: (item: CalendarItem) -> Unit,
    onItemResize: (item: CalendarItem, newTimeRange: ItemTimeRange) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit
) {
    val hourHeight = 72.dp
    val hours = remember { 0..23 }
    val density = LocalDensity.current
    val hourHeightPx = with(density) { hourHeight.toPx() }
    val bottomPadding = if (isDesktopPlatform) 0.dp else calendarSearchBarBottomPadding()
    val resizeAutoScroll = rememberItemResizeAutoScroll(scrollState, topBarHeightDp + headerHeight, bottomPadding)
    SideEffect {
        moveTracker.autoScroll = resizeAutoScroll
        moveTracker.hourHeightPx = hourHeightPx
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .onPlaced { resizeAutoScroll.viewportCoordinates = it }
            .verticalScroll(scrollState)
            .selectItemsWithBox(itemSelection) { triggerHapticFeedback() }
            .padding(top = topBarHeightDp + headerHeight, bottom = bottomPadding)
    ) {
        HourLabelColumn(hours = hours, hourHeight = hourHeight)

        Box(modifier = Modifier.fillMaxWidth().height(hourHeight * hours.count())) {
            DayColumnBody(
                date = date,
                hours = hours,
                hourHeight = hourHeight,
                hourHeightPx = hourHeightPx,
                items = items,
                categories = categories,
                peopleById = peopleById,
                nowMillis = nowMillis,
                resizeState = resizeState,
                resizeAutoScroll = resizeAutoScroll,
                moveTracker = moveTracker,
                itemSelection = itemSelection,
                onHourClick = onHourClick,
                onItemClick = onItemClick,
                onItemResize = onItemResize,
                onTaskDoneChange = onTaskDoneChange
            )
        }
    }

        EmberrVerticalScrollbar(
            scrollState = scrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(top = topBarHeightDp + headerHeight, bottom = if (isDesktopPlatform) 0.dp else calendarSearchBarBottomPadding())
        )
    }
}

@Composable
private fun HourLabelColumn(hours: IntRange, hourHeight: Dp) {
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    Column(modifier = Modifier.width(56.dp)) {
        hours.forEach { hour ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(hourHeight),
                contentAlignment = Alignment.TopCenter
            ) {
                Text(
                    text = formatHourLabel(hour, usesTwentyFourHourClock),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

private class PendingScopeAction(val isTask: Boolean, val runWithScope: (RecurrenceEditScope) -> Unit)

private class ActiveItemResize(
    val item: CalendarItem,
    val edge: ItemResizeEdge,
    val startYInColumn: Float,
    var pointerInWindow: Offset,
    val daysAfterStart: Int
) {
    var hasMoved = false
}

/** Draws one day's column in the day or week grid with its timed events and to-dos, and their move and resize previews. */
@Composable
private fun DayColumnBody(
    date: LocalDate,
    hours: IntRange,
    hourHeight: Dp,
    hourHeightPx: Float,
    items: List<CalendarItem>,
    categories: List<CalendarCategory>,
    peopleById: Map<String, PersonOption>,
    nowMillis: Long,
    resizeState: ItemResizeState,
    resizeAutoScroll: ItemResizeAutoScroll,
    moveTracker: ItemMoveTracker,
    itemSelection: ItemSelectionState,
    onHourClick: (hour: Int) -> Unit,
    onItemClick: (item: CalendarItem) -> Unit,
    onItemResize: (item: CalendarItem, newTimeRange: ItemTimeRange) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit
) {
    var columnCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var activeResize by remember { mutableStateOf<ActiveItemResize?>(null) }

    /** Shows the item's new start or end time under the pointer while its edge is dragged. */
    fun showResizePreview(resize: ActiveItemResize) {
        val pointerYInColumn = columnCoordinates?.takeIf { it.isAttached }
            ?.windowToLocal(resize.pointerInWindow)?.y ?: return
        val draggedMinutes = (pointerYInColumn - resize.startYInColumn) / hourHeightPx * 60f
        val originalTimeRange = resize.item.timeRange()
        resizeState.preview = ItemResizePreview(
            item = resize.item,
            timeRange = if (resize.daysAfterStart > 0) {
                resizeOvernightItemEnd(originalTimeRange, draggedMinutes)
            } else {
                resizeItemTimeRange(originalTimeRange, resize.edge, draggedMinutes)
            }
        )
    }

    // Clears the resize and move previews once the saved item shows up in its new place
    LaunchedEffect(items) {
        val resizedItem = resizeState.preview?.item
        if (resizedItem != null && (resizedItem.dateString == date.toString() || resizedItem.continuesInto(date))) {
            resizeState.preview = null
        }
        val movePreview = moveTracker.preview
        if (movePreview != null && moveTracker.activeMove == null) {
            val hasLandedHere = movePreview.targetDate == date ||
                (movePreview.timeRange.crossesMidnight && movePreview.targetDate.plus(1, DateTimeUnit.DAY) == date)
            val wasShownHere = movePreview.item.dateString == date.toString() || movePreview.item.continuesInto(date)
            val hasLeftHere = wasShownHere && items.none { it == movePreview.item }
            if (hasLandedHere || hasLeftHere) moveTracker.preview = null
        }
    }

    // Lets the move tracker know where this day's column is, so a moved item can land on it
    DisposableEffect(date, columnCoordinates) {
        val coordinates = columnCoordinates
        if (coordinates != null) moveTracker.registerColumn(date, coordinates)
        onDispose { moveTracker.unregisterColumn(date, coordinates) }
    }

    // Scrolls the grid every frame while an edge is dragged near the top or bottom, and moves the preview along
    LaunchedEffect(activeResize) {
        val resize = activeResize ?: return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            if (resize.hasMoved && resizeAutoScroll.scrollTowards(resize.pointerInWindow)) showResizePreview(resize)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(hourHeight * hours.count())
            .onPlaced { columnCoordinates = it }
            .pointerInput(hourHeightPx) {
                detectTapGestures { offset ->
                    if (itemSelection.hasSelection) {
                        itemSelection.clear()
                    } else if (resizeState.itemInResizeMode != null) {
                        resizeState.itemInResizeMode = null
                    } else {
                        val hour = (offset.y / hourHeightPx).toInt().coerceIn(0, 23)
                        onHourClick(hour)
                    }
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            hours.forEach { _ ->
                Box(modifier = Modifier.fillMaxWidth().height(hourHeight)) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(),
                        thickness = 1.dp
                    )
                }
            }
        }

        val horizontalInset = 6.dp
        val chipGap = 4.dp
        val availableWidth = maxWidth - horizontalInset * 2
        val positionedItems = remember(items) { layoutItemsForColumn(items.filter { it.allDay == null }) }
        val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current

        positionedItems.forEach { positioned ->
            val item = positioned.item
            key(item.kind, item.id, item.occurrenceDateString) {
                val cardKey = "${item.kind}|${item.id}|${item.occurrenceDateString}|$date"
                // Forgets this box's place for drag selection when it leaves the screen
                DisposableEffect(cardKey) { onDispose { itemSelection.removeCard(cardKey) } }
                val fullTimeRange = resizeState.preview?.takeIf { item.isSameOccurrenceAs(it.item) }?.timeRange
                    ?: item.timeRange()
                val daysAfterStart = item.daysAfterStart(date)
                val timeRange = fullTimeRange.partOnDay(daysAfterStart)
                val resizableEdges = when {
                    daysAfterStart > 0 -> setOf(ItemResizeEdge.BOTTOM)
                    item.crossesMidnight() -> setOf(ItemResizeEdge.TOP)
                    else -> ItemResizeEdge.entries.toSet()
                }
                val topOffset = hourHeight * (timeRange.startMinuteOfDay / 60f)
                val chipHeight = maxOf(24.dp, hourHeight * (timeRange.durationMinutes / 60f))
                val category = categories.firstOrNull { it.id == item.categoryId }

                val chipWidth = (availableWidth - chipGap * (positioned.columnCount - 1)) / positioned.columnCount
                val xOffset = horizontalInset + (chipWidth + chipGap) * positioned.columnIndex

                CalendarItemChip(
                    text = item.title,
                    people = peopleShownOnItem(item.personNoteIds, peopleById),
                    timeText = formatItemTimeRange(fullTimeRange, usesTwentyFourHourClock),
                    color = category?.colorHex?.toCategoryColor() ?: MaterialTheme.colorScheme.surface,
                    hasCategory = category != null,
                    isTask = item.isTask,
                    isDone = item.isDone,
                    taskPriority = item.taskPriority,
                    taskIsInProgress = item.taskIsInProgress,
                    height = chipHeight,
                    resizableEdges = resizableEdges,
                    isInResizeMode = item.isSameOccurrenceAs(resizeState.itemInResizeMode),
                    onResizeStart = { edge, pointerInWindow ->
                        columnCoordinates?.takeIf { it.isAttached }?.windowToLocal(pointerInWindow)?.y?.let { startY ->
                            activeResize = ActiveItemResize(item, edge, startY, pointerInWindow, daysAfterStart)
                        }
                    },
                    onResizeMove = { pointerInWindow ->
                        activeResize?.let { resize ->
                            resize.pointerInWindow = pointerInWindow
                            resize.hasMoved = true
                            showResizePreview(resize)
                        }
                    },
                    onResizeEnd = {
                        activeResize = null
                        val newTimeRange = resizeState.preview?.takeIf { item.isSameOccurrenceAs(it.item) }?.timeRange
                        if (newTimeRange == null || newTimeRange == item.timeRange()) {
                            resizeState.preview = null
                        } else {
                            onItemResize(item, newTimeRange)
                        }
                    },
                    onResizeCancel = {
                        activeResize = null
                        resizeState.preview = null
                    },
                    onMoveStart = { pointerInWindow, pointerId, cardTopLeftInWindow, cardSize ->
                        if (!isDesktopPlatform) itemSelection.selectOnly(item)
                        columnCoordinates?.takeIf { it.isAttached }?.let { column ->
                            moveTracker.start(
                                item = item,
                                pointerId = pointerId,
                                pointerInWindow = pointerInWindow,
                                cardTopLeftInWindow = cardTopLeftInWindow,
                                cardSize = cardSize,
                                sourceColumn = column,
                                hourHeightPx = hourHeightPx,
                                daysAfterStart = daysAfterStart
                            )
                        }
                    },
                    onLongClick = if (isDesktopPlatform) null else {
                        {
                            triggerHapticFeedback()
                            if (itemSelection.hasSelection) itemSelection.toggle(item) else itemSelection.selectOnly(item)
                        }
                    },
                    isSelected = itemSelection.isSelected(item),
                    onCommandClick = { itemSelection.toggle(item) },
                    onDoneChange = { isDone -> onTaskDoneChange(item, isDone) },
                    onClick = {
                        if (!isDesktopPlatform && itemSelection.hasSelection) {
                            itemSelection.toggle(item)
                        } else {
                            itemSelection.clear()
                            resizeState.itemInResizeMode = null
                            onItemClick(item)
                        }
                    },
                    modifier = Modifier
                        .width(chipWidth)
                        .padding(top = topOffset)
                        .offset(x = xOffset)
                        .onGloballyPositioned { coordinates -> itemSelection.placeCard(cardKey, item, coordinates) }
                        .alpha(if (item.isSameOccurrenceAs(moveTracker.preview?.item)) MovedItemOriginalAlpha else 1f)
                )
            }
        }

        moveTracker.preview?.takeIf { moveTracker.activeMove == null && !it.becomesAllDay }?.let { preview ->
            val daysAfterStart = when {
                preview.targetDate == date -> 0
                preview.timeRange.crossesMidnight && preview.targetDate.plus(1, DateTimeUnit.DAY) == date -> 1
                else -> return@let
            }
            val partOnThisDay = preview.timeRange.partOnDay(daysAfterStart)
            val category = categories.firstOrNull { it.id == preview.item.categoryId }
            CalendarItemMovePreviewChip(
                text = preview.item.title,
                timeText = formatItemTimeRange(preview.timeRange, usesTwentyFourHourClock),
                color = category?.colorHex?.toCategoryColor() ?: MaterialTheme.colorScheme.surface,
                hasCategory = category != null,
                isTask = preview.item.isTask,
                isDone = preview.item.isDone,
                taskPriority = preview.item.taskPriority,
                taskIsInProgress = preview.item.taskIsInProgress,
                height = maxOf(24.dp, hourHeight * (partOnThisDay.durationMinutes / 60f)),
                people = peopleShownOnItem(preview.item.personNoteIds, peopleById),
                modifier = Modifier
                    .width(availableWidth)
                    .padding(top = hourHeight * (partOnThisDay.startMinuteOfDay / 60f))
                    .offset(x = horizontalInset)
            )
        }

        val nowDt = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(TimeZone.currentSystemDefault())
        if (date == nowDt.date) {
            val nowOffset = hourHeight * nowDt.hour + hourHeight * (nowDt.minute / 60f)
            CurrentTimeLine(modifier = Modifier.fillMaxWidth().padding(top = nowOffset))
        }
    }
}

@Composable
private fun rememberNowMillis(): Long {
    var nowMillis by remember { mutableLongStateOf(Clock.System.now().toEpochMilliseconds()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000.milliseconds)
            nowMillis = Clock.System.now().toEpochMilliseconds()
        }
    }
    return nowMillis
}

@Composable
private fun CurrentTimeLine(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(2.dp)
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

private fun formatShortDayLabel(date: LocalDate): String = "${shortWeekdayName(date.dayOfWeek)} ${date.day}"

private fun formatSingleLetterDayLabel(date: LocalDate): String = "${weekdayLetter(date.dayOfWeek)} ${date.day}"

@Composable
private fun MultiDayTimeGrid(
    startDate: LocalDate,
    dayCount: Int,
    slideDirection: AnimatedContentTransitionScope.SlideDirection,
    viewModel: CalendarViewModel,
    categories: List<CalendarCategory>,
    peopleById: Map<String, PersonOption>,
    scrollState: ScrollState,
    topBarHeightDp: Dp,
    headerHeight: Dp,
    onSwipePrevious: () -> Unit,
    onSwipeNext: () -> Unit,
    resizeState: ItemResizeState,
    moveTracker: ItemMoveTracker,
    itemSelection: ItemSelectionState,
    onDeleteSelectedItems: () -> Unit,
    onHourClick: (date: LocalDate, hour: Int) -> Unit,
    onItemClick: (item: CalendarItem) -> Unit,
    onItemResize: (item: CalendarItem, newTimeRange: ItemTimeRange) -> Unit,
    onItemMove: (move: ItemMovePreview) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectionMenuAnchor = rememberMenuTapAnchor()
    var accumulatedDragPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 80.dp.toPx() }
    val nowMillis = rememberNowMillis()
    val currentOnItemMove by rememberUpdatedState(onItemMove)
    ItemMoveFrameEffect(moveTracker, onHoldAtPreviousEdge = onSwipePrevious, onHoldAtNextEdge = onSwipeNext)

    Box(
        modifier = modifier
            .fillMaxSize()
            .swipeDatesWithTrackpad(onSwipePrevious = onSwipePrevious, onSwipeNext = onSwipeNext)
            .pointerInput(dayCount) {
                if (isDesktopPlatform) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDragPx = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDragPx += dragAmount
                    },
                    onDragEnd = {
                        if (accumulatedDragPx <= -swipeThresholdPx) {
                            onSwipeNext()
                        } else if (accumulatedDragPx >= swipeThresholdPx) {
                            onSwipePrevious()
                        }
                        accumulatedDragPx = 0f
                    },
                    onDragCancel = { accumulatedDragPx = 0f }
                )
            }
            .onPlaced { moveTracker.gridCoordinates = it }
            .pointerInput(moveTracker) { followItemMovePointer(moveTracker) { move -> currentOnItemMove(move) } }
            .menuTapAnchor(selectionMenuAnchor)
            .opensItemSelectionMenuOnRightClick(itemSelection, selectionMenuAnchor)
            .clearsItemSelectionOnEscape(itemSelection)
    ) {
        AnimatedContent(
            targetState = startDate,
            transitionSpec = {
                (slideIntoContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeIn(tween(300))) togetherWith
                        (slideOutOfContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(300)))
            },
            label = "MultiDayGridTransition",
            modifier = Modifier.fillMaxSize()
        ) { windowStart ->
            MultiDayGridContent(
                windowStart = windowStart,
                dayCount = dayCount,
                viewModel = viewModel,
                categories = categories,
                peopleById = peopleById,
                nowMillis = nowMillis,
                scrollState = scrollState,
                topBarHeightDp = topBarHeightDp,
                headerHeight = headerHeight,
                resizeState = resizeState,
                moveTracker = moveTracker,
                itemSelection = itemSelection,
                onHourClick = onHourClick,
                onItemClick = onItemClick,
                onItemResize = onItemResize,
                onTaskDoneChange = onTaskDoneChange
            )
        }
        FloatingMovedItemCard(tracker = moveTracker, categories = categories, peopleById = peopleById)
        ItemSelectionMenu(itemSelection, selectionMenuAnchor, onDeleteSelectedItems)
    }
}

@Composable
private fun MultiDayGridContent(
    windowStart: LocalDate,
    dayCount: Int,
    viewModel: CalendarViewModel,
    categories: List<CalendarCategory>,
    peopleById: Map<String, PersonOption>,
    nowMillis: Long,
    scrollState: ScrollState,
    topBarHeightDp: Dp,
    headerHeight: Dp,
    resizeState: ItemResizeState,
    moveTracker: ItemMoveTracker,
    itemSelection: ItemSelectionState,
    onHourClick: (date: LocalDate, hour: Int) -> Unit,
    onItemClick: (item: CalendarItem) -> Unit,
    onItemResize: (item: CalendarItem, newTimeRange: ItemTimeRange) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit
) {
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    val dates = remember(windowStart, dayCount, firstDayOfWeek) {
        val anchor = if (dayCount == 7) windowStart.startOfWeek(firstDayOfWeek) else windowStart
        (0 until dayCount).map { offset -> anchor.plus(offset.toLong(), DateTimeUnit.DAY) }
    }
    val itemsByDate = dates.associateWith { date ->
        val state by remember(date) { viewModel.timeGridItemsForDate(date) }
            .collectAsState(initial = emptyList())
        state
    }

    val hourHeight = 72.dp
    val hours = remember { 0..23 }
    val density = LocalDensity.current
    val hourHeightPx = with(density) { hourHeight.toPx() }
    val bottomPadding = if (isDesktopPlatform) 0.dp else calendarSearchBarBottomPadding()
    val resizeAutoScroll = rememberItemResizeAutoScroll(scrollState, topBarHeightDp + headerHeight, bottomPadding)
    SideEffect {
        moveTracker.autoScroll = resizeAutoScroll
        moveTracker.hourHeightPx = hourHeightPx
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .onPlaced { resizeAutoScroll.viewportCoordinates = it }
            .verticalScroll(scrollState)
            .selectItemsWithBox(itemSelection) { triggerHapticFeedback() }
            .padding(top = topBarHeightDp + headerHeight, bottom = bottomPadding)
    ) {
        HourLabelColumn(hours = hours, hourHeight = hourHeight)

        dates.forEachIndexed { index, date ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(hourHeight * hours.count())
            ) {
                DayColumnBody(
                    date = date,
                    hours = hours,
                    hourHeight = hourHeight,
                    hourHeightPx = hourHeightPx,
                    items = itemsByDate[date] ?: emptyList(),
                    categories = categories,
                    peopleById = peopleById,
                    nowMillis = nowMillis,
                    resizeState = resizeState,
                    resizeAutoScroll = resizeAutoScroll,
                    moveTracker = moveTracker,
                    itemSelection = itemSelection,
                    onHourClick = { hour -> onHourClick(date, hour) },
                    onItemClick = onItemClick,
                    onItemResize = onItemResize,
                    onTaskDoneChange = onTaskDoneChange
                )
            }
            if (index != dates.lastIndex) {
                VerticalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f).orHighContrastLine(),
                    modifier = Modifier.height(hourHeight * hours.count())
                )
            }
        }
    }

        EmberrVerticalScrollbar(
            scrollState = scrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .padding(top = topBarHeightDp + headerHeight, bottom = if (isDesktopPlatform) 0.dp else calendarSearchBarBottomPadding())
        )
    }
}

@Composable
private fun MonthView(
    selectedDate: LocalDate,
    slideDirection: AnimatedContentTransitionScope.SlideDirection,
    viewModel: CalendarViewModel,
    categories: List<CalendarCategory>,
    selectedDateItems: List<CalendarItem>,
    onSwipePreviousMonth: () -> Unit,
    onSwipeNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    onItemClick: (CalendarItem) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isDesktopPlatform) {
        Row(modifier = modifier) {
            MonthGrid(
                selectedDate = selectedDate,
                slideDirection = slideDirection,
                viewModel = viewModel,
                categories = categories,
                onSwipePreviousMonth = onSwipePreviousMonth,
                onSwipeNextMonth = onSwipeNextMonth,
                onDayClick = onDayClick,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            MonthItemList(
                dayItems = selectedDateItems,
                categories = categories,
                onItemClick = onItemClick,
                onTaskDoneChange = onTaskDoneChange,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
        }
    } else {
        Column(modifier = modifier) {
            MonthGrid(
                selectedDate = selectedDate,
                slideDirection = slideDirection,
                viewModel = viewModel,
                categories = categories,
                onSwipePreviousMonth = onSwipePreviousMonth,
                onSwipeNextMonth = onSwipeNextMonth,
                onDayClick = onDayClick,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
            MonthItemList(
                dayItems = selectedDateItems,
                categories = categories,
                onItemClick = onItemClick,
                onTaskDoneChange = onTaskDoneChange,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}

@Composable
private fun MonthGrid(
    selectedDate: LocalDate,
    slideDirection: AnimatedContentTransitionScope.SlideDirection,
    viewModel: CalendarViewModel,
    categories: List<CalendarCategory>,
    onSwipePreviousMonth: () -> Unit,
    onSwipeNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier
) {
    var accumulatedDragPx by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 80.dp.toPx() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .swipeDatesWithTrackpad(onSwipePrevious = onSwipePreviousMonth, onSwipeNext = onSwipeNextMonth)
            .pointerInput(Unit) {
                if (isDesktopPlatform) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { accumulatedDragPx = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        accumulatedDragPx += dragAmount
                    },
                    onDragEnd = {
                        if (accumulatedDragPx <= -swipeThresholdPx) {
                            onSwipeNextMonth()
                        } else if (accumulatedDragPx >= swipeThresholdPx) {
                            onSwipePreviousMonth()
                        }
                        accumulatedDragPx = 0f
                    },
                    onDragCancel = { accumulatedDragPx = 0f }
                )
            }
    ) {
        AnimatedContent(
            targetState = selectedDate,
            transitionSpec = {
                (slideIntoContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeIn(tween(300))) togetherWith
                        (slideOutOfContainer(slideDirection, tween(300, easing = FastOutSlowInEasing)) + fadeOut(tween(300)))
            },
            contentKey = { date -> monthKey(date) },
            label = "MonthGridTransition",
            modifier = Modifier.fillMaxSize()
        ) { date ->
            MonthGridContent(
                selectedDate = date,
                viewModel = viewModel,
                categories = categories,
                onDayClick = onDayClick
            )
        }
    }
}

private fun monthKey(date: LocalDate): String = "${date.year}-${date.month.number}"

/** Shows the month view's grid of days with the events and to-dos on each day. */
@Composable
private fun MonthGridContent(
    selectedDate: LocalDate,
    viewModel: CalendarViewModel,
    categories: List<CalendarCategory>,
    onDayClick: (LocalDate) -> Unit
) {
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val firstDayOfWeek = LocalFirstDayOfWeek.current
    val gridDates = remember(selectedDate.year, selectedDate.month, firstDayOfWeek) {
        monthGridDates(selectedDate, firstDayOfWeek)
    }
    val yearMonth = remember(selectedDate.year, selectedDate.month) {
        "${selectedDate.year}-${selectedDate.month.number.toString().padStart(2, '0')}"
    }
    val monthItems by remember(yearMonth) { viewModel.itemsForMonth(yearMonth) }
        .collectAsState(initial = emptyList())
    val itemsByDate = remember(monthItems) {
        monthItems
            .flatMap { item -> item.datesShownOn().map { date -> date.toString() to item } }
            .groupBy({ (dateString, _) -> dateString }, { (_, item) -> item })
    }
    val weekRows = remember(gridDates) { gridDates.chunked(7) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp).padding(bottom = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            daysOfWeekStartingFrom(firstDayOfWeek).forEach { day ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = weekdayLetter(day),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (day == DayOfWeek.SUNDAY) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        }
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            weekRows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { date ->
                        MonthDayCell(
                            date = date,
                            isCurrentMonth = date.month == selectedDate.month,
                            isToday = date == today,
                            isSelected = date == selectedDate,
                            items = itemsByDate[date.toString()] ?: emptyList(),
                            categories = categories,
                            onClick = { onDayClick(date) },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthItemList(
    dayItems: List<CalendarItem>,
    categories: List<CalendarCategory>,
    onItemClick: (CalendarItem) -> Unit,
    onTaskDoneChange: (CalendarItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val sortedItems = remember(dayItems) { dayItems.sortedWith(compareBy({ it.allDay == null }, { it.startTimestamp })) }
    val bottomPadding = if (isDesktopPlatform) {
        16.dp
    } else {
        calendarSearchBarBottomPadding() + 4.dp
    }

    Box(modifier = modifier) {
        if (sortedItems.isEmpty()) {
            Text(
                text = stringResource(Res.string.calendar_nothing_planned),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.align(Alignment.Center).padding(bottom = bottomPadding)
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(sortedItems) { item ->
                    MonthItemRow(
                        item = item,
                        category = categories.firstOrNull { it.id == item.categoryId },
                        onClick = { onItemClick(item) },
                        onDoneChange = { isDone -> onTaskDoneChange(item, isDone) }
                    )
                }
            }

            EmberrVerticalScrollbar(
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .padding(bottom = bottomPadding)
            )
        }
    }
}

/** One event or to-do as a list row: category dot, checkbox for to-dos, title and time. */
@Composable
internal fun MonthItemRow(
    item: CalendarItem,
    category: CalendarCategory?,
    onClick: () -> Unit,
    onDoneChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    category?.colorHex?.toCategoryColor() ?: MaterialTheme.colorScheme.outline,
                    CircleShape
                )
        )
        if (item.isTask) {
            TaskStatusCheckbox(
                isChecked = item.isDone,
                isInProgress = showsInProgressMark(item.taskIsInProgress),
                priority = item.taskPriority,
                canChangeStatus = false,
                onCheckedChange = onDoneChange,
                onInProgressChange = null,
                modifier = Modifier.padding(start = 12.dp)
            )
        }
        Text(
            text = item.titleOrUntitled(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (item.isDone) CheckedTaskTitleAlpha else 1f),
            textDecoration = if (item.isDone) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
        )
        Text(
            text = item.timeOfDayLabel(LocalUsesTwentyFourHourClock.current),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}

@Composable
private fun MonthDayCell(
    date: LocalDate,
    isCurrentMonth: Boolean,
    isToday: Boolean,
    isSelected: Boolean,
    items: List<CalendarItem>,
    categories: List<CalendarCategory>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cellShape = RoundedCornerShape(8.dp)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val cellColor = if (isCurrentMonth) surfaceColor else surfaceColor.copy(alpha = 0.5f)
    val itemColors = items.take(3).map { item ->
        categories.firstOrNull { it.id == item.categoryId }?.colorHex?.toCategoryColor()
            ?: MaterialTheme.colorScheme.outline
    }
    val dayNumberColor = if (date.dayOfWeek == DayOfWeek.SUNDAY) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = modifier
            .clip(cellShape)
            .background(cellColor)
            .then(if (itemColors.isNotEmpty()) Modifier.background(itemColors.first().copy(alpha = 0.15f)) else Modifier)
            .then(if (isSelected) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, cellShape) else Modifier)
            .clickable(onClick = onClick)
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .then(
                    if (isToday) Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.day.toString(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = when {
                    isToday -> MaterialTheme.colorScheme.onPrimary
                    isCurrentMonth -> dayNumberColor
                    else -> dayNumberColor.copy(alpha = 0.3f)
                }
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(top = 4.dp).height(5.dp)
        ) {
            itemColors.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .background(color, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun CalendarViewModeSwitcher(
    viewMode: CalendarViewMode,
    onViewModeChange: (CalendarViewMode) -> Unit,
    hazeState: HazeState
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val currentLabel = stringResource(calendarViewModeLabels.first { (mode, _) -> mode == viewMode }.second)
    val headerTint = LocalTopHeaderButtonTint.current
    val pillBlurStyle = if (headerTint.fadeProgress > 0f) {
        EmberrBlur.headerFadeTint(headerTint.fadeProgress, headerTint.fullTintAlpha)
    } else {
        EmberrBlur.Regular
    }

    EmberrChoiceMenu(
        isMenuOpen = isMenuOpen,
        onMenuOpenChange = { isOpen -> isMenuOpen = isOpen },
        anchor = {
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .height(TopHeaderBarButtonSize)
                    .emberrBorder(CircleShape)
                    .customEmberrShadow(CircleShape, elevation = EmberrShadowElevation.Standard)
                    .clip(CircleShape)
                    .emberrBlur(hazeState, pillBlurStyle)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { isMenuOpen = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxHeight().padding(start = 18.dp, end = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = currentLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Icon(
                        painter = painterResource(Res.drawable.chevron_down),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 10.dp).offset(y = 1.dp).size(16.dp)
                    )
                }
            }
        }
    ) { closeMenuAnd ->
        calendarViewModeLabels.forEach { (mode, label) ->
            EmberrDesktopMenuOption(
                label = stringResource(label),
                isSelected = mode == viewMode,
                onClick = { closeMenuAnd { onViewModeChange(mode) } }
            )
        }
    }
}

