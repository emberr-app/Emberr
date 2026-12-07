@file:OptIn(ExperimentalMaterial3Api::class)

package com.emberr.presentation.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emberr.domain.location.MapAddresses
import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.lastDate
import com.emberr.domain.model.monthlyRepeatKindsFor
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceEditScope
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.people.BIRTHDAYS_CATEGORY_ID
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.people.PersonView
import com.emberr.presentation.shared.components.shownCategoryName
import com.emberr.presentation.shared.components.EmberrMobileMenuDivider
import com.emberr.presentation.shared.editor.components.DesktopCursor
import com.emberr.presentation.shared.editor.components.desktopPointerCursor
import com.emberr.presentation.shared.components.IconTooltip
import com.emberr.presentation.shared.components.readableTextColorOn
import com.emberr.presentation.shared.components.PeoplePicker
import com.emberr.presentation.shared.components.PersonOption
import com.emberr.presentation.shared.components.displayName
import com.emberr.presentation.shared.components.EmberrBlur
import emberr.shared.generated.resources.calendar_add
import emberr.shared.generated.resources.calendar_add_a_description
import emberr.shared.generated.resources.calendar_add_a_link
import emberr.shared.generated.resources.calendar_add_details
import emberr.shared.generated.resources.calendar_all_day
import emberr.shared.generated.resources.calendar_choose_end_date
import emberr.shared.generated.resources.calendar_custom_end_time
import emberr.shared.generated.resources.calendar_custom_repeat
import emberr.shared.generated.resources.calendar_day_count
import emberr.shared.generated.resources.calendar_decrease
import emberr.shared.generated.resources.calendar_delete_event
import emberr.shared.generated.resources.calendar_does_not_repeat
import emberr.shared.generated.resources.calendar_done
import emberr.shared.generated.resources.calendar_duration_hours
import emberr.shared.generated.resources.calendar_duration_hours_minutes
import emberr.shared.generated.resources.calendar_duration_minutes
import emberr.shared.generated.resources.calendar_edit
import emberr.shared.generated.resources.calendar_ends
import emberr.shared.generated.resources.calendar_fewer_details
import emberr.shared.generated.resources.calendar_increase
import emberr.shared.generated.resources.calendar_no_category
import emberr.shared.generated.resources.calendar_no_reminder
import emberr.shared.generated.resources.calendar_on_date
import emberr.shared.generated.resources.calendar_open_in_openstreetmap
import emberr.shared.generated.resources.calendar_on_these_days
import emberr.shared.generated.resources.calendar_people
import emberr.shared.generated.resources.calendar_people_count
import emberr.shared.generated.resources.calendar_pick_a_time
import emberr.shared.generated.resources.calendar_reminder_at_time
import emberr.shared.generated.resources.calendar_reminder_on_each_day
import emberr.shared.generated.resources.calendar_reminder_on_this_day
import emberr.shared.generated.resources.calendar_repeat_custom
import emberr.shared.generated.resources.calendar_repeat_daily
import emberr.shared.generated.resources.calendar_repeat_every
import emberr.shared.generated.resources.calendar_repeat_every_day
import emberr.shared.generated.resources.calendar_repeat_every_days
import emberr.shared.generated.resources.calendar_repeat_every_month
import emberr.shared.generated.resources.calendar_repeat_every_months
import emberr.shared.generated.resources.calendar_repeat_every_week
import emberr.shared.generated.resources.calendar_repeat_every_weeks
import emberr.shared.generated.resources.calendar_repeat_every_year
import emberr.shared.generated.resources.calendar_repeat_every_years
import emberr.shared.generated.resources.calendar_repeat_monthly
import emberr.shared.generated.resources.calendar_repeat_never
import emberr.shared.generated.resources.calendar_repeat_on_days
import emberr.shared.generated.resources.calendar_repeat_summary_until
import emberr.shared.generated.resources.calendar_repeat_until
import emberr.shared.generated.resources.calendar_repeat_weekly
import emberr.shared.generated.resources.calendar_repeat_yearly
import emberr.shared.generated.resources.calendar_scope_all_events
import emberr.shared.generated.resources.calendar_scope_all_future_events
import emberr.shared.generated.resources.calendar_scope_all_past_events
import emberr.shared.generated.resources.calendar_scope_this_event
import emberr.shared.generated.resources.calendar_unit_days
import emberr.shared.generated.resources.calendar_unit_months
import emberr.shared.generated.resources.calendar_unit_weeks
import emberr.shared.generated.resources.calendar_unit_years
import emberr.shared.generated.resources.calendar_untitled_event
import emberr.shared.generated.resources.calendar_whats_happening
import emberr.shared.generated.resources.calendar_which_events
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_delete
import emberr.shared.generated.resources.common_save
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import com.emberr.presentation.shared.components.EmberrBottomSheet
import com.emberr.presentation.shared.components.EmberrMobileMenu
import com.emberr.presentation.shared.components.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.MobileMenuAnchor
import com.emberr.presentation.shared.components.mobileMenuArea
import com.emberr.presentation.shared.components.mobileMenuTrigger
import com.emberr.presentation.shared.components.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.rememberMobileMenuAnchor
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrDesktopMenu
import com.emberr.presentation.shared.components.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.EmberrShadowElevation
import com.emberr.presentation.shared.components.EmberrTextField
import com.emberr.presentation.shared.components.DesktopDatePickerMenuWidth
import com.emberr.presentation.shared.components.DesktopTimePickerMenuWidth
import com.emberr.presentation.shared.components.MenuAtTap
import com.emberr.presentation.shared.components.MenuTapAnchor
import com.emberr.presentation.shared.components.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.MinimalTimePickerDialog
import com.emberr.presentation.shared.components.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.TopBarIconButton
import com.emberr.presentation.shared.components.menuTapAnchor
import com.emberr.presentation.shared.components.rememberMenuTapAnchor
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.bell_off2
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.doc_text
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.map_pin
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.trash
import emberr.shared.generated.resources.user2
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import kotlinx.datetime.number
import org.jetbrains.compose.resources.painterResource
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.domain.util.time.daysOfWeekStartingFrom
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.LocalFirstDayOfWeek
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.presentation.shared.components.orHighContrastLine
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.shortWeekdayName
import com.emberr.domain.util.time.weekdayLetter

private val InteractiveShape = RoundedCornerShape(12.dp)
private val EventChipShape = RoundedCornerShape(8.dp)
private val EventChipHeightForTwoLines = 52.dp
private val EventChipLabelsVerticalPadding = 4.dp
private val EventChipLabelsSpacing = 4.dp
private val DesktopResizeHandleHeight = 6.dp
internal const val MouseMoveStartSlopRatio = 0.1f
private val TouchResizeHandleHeight = 12.dp
private val ResizeDashShape = RoundedCornerShape(percent = 50)
private val ResizeDashDarkModeColor = Color(0xFFDDDDDD)
internal const val CheckedEventTitleAlpha = 0.45f
private val FieldPadding = 14.dp
private val EditorSpacing = 24.dp
private val EventTitleStyle: TextStyle
    @Composable get() = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
private val EventSheetDesktopMaxWidth = 480.dp
private val ChipShape = RoundedCornerShape(8.dp)
private val ChipSpacing = 8.dp
private val PeopleRowSpacing = 12.dp
private val ChipHorizontalPadding = 10.dp
private val ChipVerticalPadding = 5.dp
private val PillMenuGap = 6.dp
private val PillMenuMinWidth = 160.dp
private val PillMenuMaxWidth = 280.dp
private val DurationPresetsInMinutes = listOf(15, 30, 45, 60, 90, 120)

/** Draws one event box in the day or week grid, with tap, long press, move and resize gestures. */
@Composable
fun EventChip(
    text: String,
    timeText: String,
    color: Color,
    hasCategory: Boolean,
    isChecked: Boolean,
    height: Dp,
    isInResizeMode: Boolean,
    onResizeStart: (edge: EventResizeEdge, pointerInWindow: Offset) -> Unit,
    onResizeMove: (pointerInWindow: Offset) -> Unit,
    onResizeEnd: () -> Unit,
    onResizeCancel: () -> Unit,
    modifier: Modifier = Modifier,
    people: List<PersonOption> = emptyList(),
    resizableEdges: Set<EventResizeEdge> = EventResizeEdge.entries.toSet(),
    onMoveStart: ((pointerInWindow: Offset, pointerId: PointerId, cardTopLeftInWindow: Offset, cardSize: IntSize) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean = false,
    onCommandClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val textColor = if (hasCategory) readableTextColorOn(color) else MaterialTheme.colorScheme.onSurface
    val resizeDashColor = if (LocalAppIsDark.current && !hasCategory) ResizeDashDarkModeColor else textColor
    val currentOnMoveStart by rememberUpdatedState(onMoveStart)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val currentIsInResizeMode by rememberUpdatedState(isInResizeMode)
    var chipCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var wasPressedWithCommandKey by remember { mutableStateOf(false) }

    Surface(
        shape = EventChipShape,
        color = color,
        border = when {
            isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            isInResizeMode -> BorderStroke(1.5.dp, textColor)
            else -> null
        },
        modifier = modifier
            .height(height)
            .clip(EventChipShape)
            .clickable {
                val commandClick = onCommandClick
                if (wasPressedWithCommandKey && commandClick != null) commandClick() else onClick()
            }
            .onPlaced { chipCoordinates = it }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    wasPressedWithCommandKey = isDesktopPlatform &&
                        (currentEvent.keyboardModifiers.isCtrlPressed || currentEvent.keyboardModifiers.isMetaPressed)
                    if (isDesktopPlatform && !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture
                    val coordinates = chipCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    val downInWindow = coordinates.localToWindow(down.position)
                    val moveStart = when {
                        isDesktopPlatform -> awaitEventMoveStart(down, viewConfiguration.touchSlop * MouseMoveStartSlopRatio)
                        currentIsInResizeMode -> awaitEventMoveStart(down, viewConfiguration.touchSlop)
                        else -> awaitEventMoveStartAfterLongPress(down) { currentOnLongClick?.invoke() }
                    } ?: return@awaitEachGesture
                    val onStart = currentOnMoveStart ?: return@awaitEachGesture
                    onStart(downInWindow, moveStart.id, coordinates.positionInWindow(), coordinates.size)
                    drag(moveStart.id) { change -> change.consume() }
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            EventChipLabels(
                text = text,
                timeText = timeText,
                textColor = textColor,
                isChecked = isChecked,
                height = height,
                people = people,
                chipColor = color
            )

            if (isDesktopPlatform || isInResizeMode) {
                if (EventResizeEdge.TOP in resizableEdges) {
                    EventResizeHandle(
                        edge = EventResizeEdge.TOP,
                        showDash = isInResizeMode,
                        dashColor = resizeDashColor,
                        onResizeStart = onResizeStart,
                        onResizeMove = onResizeMove,
                        onResizeEnd = onResizeEnd,
                        onResizeCancel = onResizeCancel,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
                if (EventResizeEdge.BOTTOM in resizableEdges) {
                    EventResizeHandle(
                        edge = EventResizeEdge.BOTTOM,
                        showDash = isInResizeMode,
                        dashColor = resizeDashColor,
                        onResizeStart = onResizeStart,
                        onResizeMove = onResizeMove,
                        onResizeEnd = onResizeEnd,
                        onResizeCancel = onResizeCancel,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}

/** Waits until the finger has moved far enough to start moving an event, or returns null if the touch ends first. */
internal suspend fun AwaitPointerEventScope.awaitEventMoveStart(
    down: PointerInputChange,
    moveStartDistance: Float
): PointerInputChange? {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return null
        if (!change.pressed || change.isConsumed) return null
        if ((change.position - down.position).getDistance() >= moveStartDistance) {
            change.consume()
            return change
        }
    }
}

/** Waits for a long press, then for the finger to move, and returns that move so the event can be dragged. */
internal suspend fun AwaitPointerEventScope.awaitEventMoveStartAfterLongPress(
    down: PointerInputChange,
    onLongPress: () -> Unit
): PointerInputChange? {
    val longPress = awaitLongPressOrCancellation(down.id) ?: return null
    onLongPress()
    longPress.consume()
    while (true) {
        val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == longPress.id }
            ?: return null
        change.consume()
        if (!change.pressed) return null
        if ((change.position - longPress.position).getDistance() >= viewConfiguration.touchSlop) return change
    }
}

/** Draws the floating copy of an event that follows the finger while it is being moved. */
@Composable
fun EventMovePreviewChip(
    text: String,
    timeText: String,
    color: Color,
    hasCategory: Boolean,
    isChecked: Boolean,
    height: Dp,
    people: List<PersonOption>,
    modifier: Modifier = Modifier
) {
    val textColor = if (hasCategory) readableTextColorOn(color) else MaterialTheme.colorScheme.onSurface
    Surface(
        shape = EventChipShape,
        color = color,
        shadowElevation = 6.dp,
        modifier = modifier.height(height)
    ) {
        EventChipLabels(
            text = text,
            timeText = timeText,
            textColor = textColor,
            isChecked = isChecked,
            height = height,
            people = people,
            chipColor = color
        )
    }
}

/** Shows the event's title, time and people inside an event box, fitting as much as its height allows. */
@Composable
private fun EventChipLabels(
    text: String,
    timeText: String,
    textColor: Color,
    isChecked: Boolean,
    height: Dp,
    people: List<PersonOption> = emptyList(),
    chipColor: Color = Color.Unspecified
) {
    val typography = MaterialTheme.typography
    val heightForAvatars = with(LocalDensity.current) {
        EventChipLabelsVerticalPadding * 2 + typography.bodyLarge.lineHeight.toDp() + typography.labelSmall.lineHeight.toDp() +
            EventChipLabelsSpacing * 2 + EventChipAvatarSize
    }
    Column(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = EventChipLabelsVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(EventChipLabelsSpacing)
    ) {
        Text(
            text = text.ifBlank { stringResource(Res.string.calendar_untitled_event) },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Normal,
            color = if (isChecked) textColor.copy(alpha = CheckedEventTitleAlpha) else textColor,
            textDecoration = if (isChecked) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (height >= EventChipHeightForTwoLines) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.7f),
                maxLines = 1
            )
        }
        if (people.isNotEmpty() && height >= heightForAvatars) {
            EventChipAvatars(people = people, ringColor = chipColor)
        }
    }
}

/** Draws the top or bottom handle of an event box that the user drags to change its start or end time. */
@Composable
private fun EventResizeHandle(
    edge: EventResizeEdge,
    showDash: Boolean,
    dashColor: Color,
    onResizeStart: (edge: EventResizeEdge, pointerInWindow: Offset) -> Unit,
    onResizeMove: (pointerInWindow: Offset) -> Unit,
    onResizeEnd: () -> Unit,
    onResizeCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnResizeStart by rememberUpdatedState(onResizeStart)
    val currentOnResizeMove by rememberUpdatedState(onResizeMove)
    val currentOnResizeEnd by rememberUpdatedState(onResizeEnd)
    val currentOnResizeCancel by rememberUpdatedState(onResizeCancel)
    var handleCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Box(
        contentAlignment = if (edge == EventResizeEdge.TOP) Alignment.TopCenter else Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .height(if (isDesktopPlatform) DesktopResizeHandleHeight else TouchResizeHandleHeight)
            .onPlaced { handleCoordinates = it }
            .desktopPointerCursor(DesktopCursor.RESIZE_VERTICAL)
            .pointerInput(edge) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val coordinates = handleCoordinates?.takeIf { it.isAttached } ?: return@awaitEachGesture
                    down.consume()
                    currentOnResizeStart(edge, coordinates.localToWindow(down.position))
                    val released = drag(down.id) { change ->
                        change.consume()
                        currentOnResizeMove(coordinates.localToWindow(change.position))
                    }
                    if (released) currentOnResizeEnd() else currentOnResizeCancel()
                }
            }
    ) {
        if (showDash) {
            Box(
                modifier = Modifier
                    .padding(vertical = 3.dp)
                    .size(width = 18.dp, height = 3.dp)
                    .background(dashColor, ResizeDashShape)
            )
        }
    }
}

data class EventEditorState(
    val original: CalendarEvent?,
    val name: String,
    val date: LocalDate,
    val hour: Int,
    val minute: Int,
    val categoryId: String?,
    val durationMinutes: Int = 30,
    val url: String = "",
    val description: String = "",
    val location: String = "",
    val locationCoordinates: PlaceCoordinates? = null,
    val recurrenceRule: RecurrenceRule? = null,
    val allDay: AllDaySpan? = null,
    val personNoteIds: List<String> = emptyList(),
    val editScope: RecurrenceEditScope = RecurrenceEditScope.ALL_EVENTS,
    val isEditing: Boolean = original == null
)

/** Turns a saved event into the editor state that the event sheet shows and edits. */
fun CalendarEvent.toEditorState(): EventEditorState {
    val startedAt = Instant.fromEpochMilliseconds(reminderTimestamp)
        .toLocalDateTime(TimeZone.currentSystemDefault())

    return EventEditorState(
        original = this,
        name = text,
        date = startedAt.date,
        hour = startedAt.hour,
        minute = startedAt.minute,
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = url.orEmpty(),
        description = description.orEmpty(),
        location = location.orEmpty(),
        locationCoordinates = locationCoordinates,
        recurrenceRule = recurrenceRule,
        allDay = allDay,
        personNoteIds = personNoteIds
    )
}


/** Returns the event's start date and time as milliseconds since 1970, in the device's time zone. */
fun EventEditorState.toEpochMillis(): Long {
    val localDateTime = LocalDateTime(date.year, date.month.number, date.day, hour, minute)
    return localDateTime.toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
}
/** Returns the event's end time as milliseconds since 1970, by adding the duration to the start. */
fun EventEditorState.toEndEpochMillis(): Long = toEpochMillis() + durationMinutes * 60_000L

/** Returns the hour (0 to 23) when the event ends. */
fun EventEditorState.endHour(): Int {
    val startTotal = hour * 60 + minute
    return ((startTotal + durationMinutes) / 60) % 24
}

/** Returns the minute (0 to 59) when the event ends. */
fun EventEditorState.endMinute(): Int = (minute + durationMinutes) % 60

/** Returns the last day of an all-day event, or the start day if it is not all-day. */
fun EventEditorState.allDayLastDate(): LocalDate = allDay?.lastDate(date) ?: date

/** Returns true when the sheet should stay open after saving, which is false for new events and for edits that split a repeating series. */
fun EventEditorState.keepsSheetOpenAfterSave(): Boolean {
    val original = original ?: return false
    val splitsSeries = original.recurrenceRule != null &&
        (editScope == RecurrenceEditScope.ALL_FUTURE_EVENTS || editScope == RecurrenceEditScope.ALL_PAST_EVENTS)
    return !splitsSeries
}

/** Builds the view-mode state the sheet shows right after saving, or null when the sheet should close. */
fun EventEditorState.viewAfterSaving(): EventEditorState? {
    val original = original
    if (original == null || !keepsSheetOpenAfterSave()) return null
    val savedEvent = original.copy(
        text = name,
        dateString = date.toString(),
        occurrenceDateString = if (editScope == RecurrenceEditScope.THIS_EVENT) original.occurrenceDateString else date.toString(),
        reminderTimestamp = toEpochMillis(),
        categoryId = categoryId,
        durationMinutes = durationMinutes,
        url = url.trim().takeIf { it.isNotEmpty() }?.let(::normalizeEventUrl),
        description = description.trim().takeIf { it.isNotEmpty() },
        location = location.trim().takeIf { it.isNotEmpty() },
        locationCoordinates = locationCoordinates.takeIf { location.isNotBlank() },
        recurrenceRule = recurrenceRule,
        allDay = allDay,
        personNoteIds = personNoteIds
    )
    return savedEvent.toEditorState()
}

/** Returns this day at the given hour and minute as milliseconds since 1970, in the device's time zone. */
private fun LocalDate.atTimeInEpochMillis(hour: Int, minute: Int): Long =
    LocalDateTime(year, month.number, day, hour, minute).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()

/** Builds the sentence that describes how an event repeats, like "Weekly on Mon, Wed". */
@Composable
fun formatRecurrenceSummary(rule: RecurrenceRule, anchorDate: LocalDate): String {
    val interval = rule.interval
    val base = when (rule.frequency) {
        RecurrenceFrequency.DAILY -> if (interval == 1) stringResource(Res.string.calendar_repeat_daily) else pluralStringResource(Res.plurals.calendar_repeat_every_days, interval, interval)
        RecurrenceFrequency.WEEKLY -> {
            val weekly = if (interval == 1) stringResource(Res.string.calendar_repeat_weekly) else pluralStringResource(Res.plurals.calendar_repeat_every_weeks, interval, interval)
            val dayNames = rule.daysOfWeek.takeIf { it.isNotEmpty() }
                ?.sortedBy { it.isoDayNumber }
                ?.joinToString(", ") { shortWeekdayName(it) }
            if (dayNames == null) weekly else stringResource(Res.string.calendar_repeat_on_days, weekly, dayNames)
        }
        RecurrenceFrequency.MONTHLY -> {
            val monthly = if (interval == 1) stringResource(Res.string.calendar_repeat_monthly) else pluralStringResource(Res.plurals.calendar_repeat_every_months, interval, interval)
            if (rule.monthlyKind == MonthlyRepeatKind.DAY_OF_MONTH) monthly else monthlyRepeatSentence(monthly, rule.monthlyKind, anchorDate)
        }
        RecurrenceFrequency.YEARLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_yearly) else pluralStringResource(Res.plurals.calendar_repeat_every_years, interval, interval)
    }
    val untilDateString = rule.untilDateString ?: return base
    return stringResource(Res.string.calendar_repeat_until, base, formatFullDate(LocalDate.parse(untilDateString)))
}

/** Turns a number of minutes into text like "45 min", "2 hr" or "1 hr 30 min". */
@Composable
fun formatDuration(minutes: Int): String {
    val hours = minutes / 60
    val mins = minutes % 60
    return when {
        hours == 0 -> stringResource(Res.string.calendar_duration_minutes, mins)
        mins == 0 -> stringResource(Res.string.calendar_duration_hours, hours)
        else -> stringResource(Res.string.calendar_duration_hours_minutes, hours, mins)
    }
}

/** Builds the time part shown after the date in the editor: the start and end times, the last day, or "All day". */
@Composable
private fun formatEventTimeSuffix(state: EventEditorState, usesTwentyFourHourClock: Boolean): String {
    val allDay = state.allDay
    return when {
        allDay == null -> ", ${formatTimeOfDay(state.hour, state.minute, usesTwentyFourHourClock)} – " +
            formatTimeOfDay(state.endHour(), state.endMinute(), usesTwentyFourHourClock)
        allDay.lengthInDays > 1 -> " – ${formatEditorDate(state.allDayLastDate())}"
        else -> ", ${stringResource(Res.string.calendar_all_day)}"
    }
}

/** Formats a date for the editor, adding the year only when it is not this year. */
private fun formatEditorDate(date: LocalDate): String {
    val isThisYear = date.year == Clock.System.todayIn(TimeZone.currentSystemDefault()).year
    val style = if (isThisYear) DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY else DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY_YEAR
    return formatDate(date, style)
}

/** The event sheet: shows an event's details, or the fields for creating and editing one. */
@Composable
fun EventEditorSheet(
    state: EventEditorState?,
    categories: List<CalendarCategory>,
    people: List<PersonOption>,
    onNameChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDurationChange: (minutes: Int) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onUrlChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onLocationChosen: (text: String, coordinates: PlaceCoordinates?) -> Unit,
    onRecurrenceChange: (RecurrenceRule?) -> Unit,
    onAllDayChange: (AllDaySpan?) -> Unit,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit,
    onEditClick: () -> Unit,
    onCancelEdit: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
    sourceNoteTitle: String? = null,
    onOpenSourceNote: (() -> Unit)? = null
) {
    var openPersonNoteId by remember { mutableStateOf<String?>(null) }

    EmberrBottomSheet(
        expanded = state != null,
        onDismiss = onDismiss,
        desktopMaxWidth = EventSheetDesktopMaxWidth,
        desktopSubmenusOpenBesideCard = true
    ) { closeAnd ->
      CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (state != null) {
                EventEditorFields(
                    state = state,
                    categories = categories,
                    people = people,
                    onNameChange = onNameChange,
                    onDateChange = onDateChange,
                    onTimeChange = onTimeChange,
                    onDurationChange = onDurationChange,
                    onCategoryChange = onCategoryChange,
                    onUrlChange = onUrlChange,
                    onDescriptionChange = onDescriptionChange,
                    onLocationChange = onLocationChange,
                    onLocationChosen = onLocationChosen,
                    onRecurrenceChange = onRecurrenceChange,
                    onAllDayChange = onAllDayChange,
                    onPeopleChange = onPeopleChange,
                    onCreatePerson = onCreatePerson,
                    onOpenPerson = { personNoteId -> openPersonNoteId = personNoteId },
                    onEditClick = onEditClick,
                    onCancel = { if (state.isEditing && state.original != null) onCancelEdit() else closeAnd(onDismiss) },
                    onSave = { if (state.keepsSheetOpenAfterSave()) onSave() else closeAnd(onSave) },
                    onDelete = onDelete?.let { delete -> { closeAnd(delete) } },
                    sourceNoteTitle = sourceNoteTitle,
                    onOpenSourceNote = onOpenSourceNote?.let { open -> { closeAnd(open) } }
                )
            }
        }
      }
    }

    openPersonNoteId?.let { personNoteId ->
        PersonView(personNoteId = personNoteId, onDismiss = { openPersonNoteId = null })
    }
}

/** The fields for creating or editing an event: title, date, time, length, category, people, repeat and details. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventEditorFields(
    state: EventEditorState,
    categories: List<CalendarCategory>,
    people: List<PersonOption>,
    onNameChange: (String) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit,
    onDurationChange: (minutes: Int) -> Unit,
    onCategoryChange: (String?) -> Unit,
    onUrlChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onLocationChange: (String) -> Unit,
    onLocationChosen: (text: String, coordinates: PlaceCoordinates?) -> Unit,
    onRecurrenceChange: (RecurrenceRule?) -> Unit,
    onAllDayChange: (AllDaySpan?) -> Unit,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit,
    onOpenPerson: (personNoteId: String) -> Unit,
    onEditClick: () -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    onDelete: (() -> Unit)?,
    sourceNoteTitle: String?,
    onOpenSourceNote: (() -> Unit)?
) {
    val peopleById = remember(people) { people.associateBy { it.id } }
    val shownPeople = peopleShownOnEvent(state.personNoteIds, peopleById)

    if (!state.isEditing) {
        EventViewFields(
            state = state,
            categories = categories,
            shownPeople = shownPeople,
            onOpenPerson = onOpenPerson,
            onEditClick = onEditClick,
            onDelete = onDelete,
            onClose = onCancel,
            sourceNoteTitle = sourceNoteTitle,
            onOpenSourceNote = onOpenSourceNote
        )
        return
    }

    var showsDetails by remember {
        mutableStateOf(state.allDay != null || state.recurrenceRule != null || state.url.isNotBlank() || state.description.isNotBlank() || state.location.isNotBlank())
    }
    val canEditDateAndRepeat = state.editScope == RecurrenceEditScope.ALL_EVENTS
    val titleFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        if (isDesktopPlatform) titleFocusRequester.requestFocus()
    }
    val allDay = state.allDay

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(EditorSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EmberrTextField(
                value = state.name,
                onValueChange = onNameChange,
                placeholder = stringResource(Res.string.calendar_whats_happening),
                textStyle = EventTitleStyle,
                hasBackground = false,
                modifier = Modifier.weight(1f).focusRequester(titleFocusRequester),
                onSubmit = onSave
            )
            if (onDelete != null) DeleteEventButton(alignedTo = EventTitleStyle, onDelete = onDelete)
        }

        EventEditorHeader(
            state = state,
            canEditDate = canEditDateAndRepeat,
            onDateChange = onDateChange,
            onTimeChange = onTimeChange
        )

        Column(verticalArrangement = Arrangement.spacedBy(PeopleRowSpacing)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                verticalAlignment = Alignment.Top
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                    verticalArrangement = Arrangement.spacedBy(ChipSpacing)
                ) {
                    CategoryChoiceChip(categoryId = state.categoryId, categories = categories, onCategoryChange = onCategoryChange)
                    if (allDay == null) {
                        DurationChip(state = state, onDurationChange = onDurationChange)
                    } else {
                        AllDayLengthChip(state = state, allDay = allDay, onAllDayChange = onAllDayChange)
                        AllDayReminderChip(state = state, allDay = allDay, onAllDayChange = onAllDayChange, onTimeChange = onTimeChange)
                    }
                    PeopleChoiceChip(
                        personNoteIds = state.personNoteIds,
                        shownPeople = shownPeople,
                        people = people,
                        onPeopleChange = onPeopleChange,
                        onCreatePerson = onCreatePerson
                    )
                }
                DetailsTogglePill(showsDetails = showsDetails, onClick = { showsDetails = !showsDetails })
            }

            if (shownPeople.isNotEmpty()) {
                EventPeopleRow(
                    people = shownPeople,
                    onRemovePerson = { personNoteId -> onPeopleChange(state.personNoteIds - personNoteId) },
                    onOpenPerson = onOpenPerson
                )
            }
        }

        if (showsDetails) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine())

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                verticalArrangement = Arrangement.spacedBy(ChipSpacing)
            ) {
                EventEditorChip(
                    label = stringResource(Res.string.calendar_all_day),
                    icon = painterResource(Res.drawable.calendar_day),
                    isSelected = allDay != null,
                    opensMenu = false,
                    onClick = {
                        if (allDay == null) {
                            onAllDayChange(AllDaySpan())
                            onTimeChange(DEFAULT_ALL_DAY_REMINDER_HOUR, 0)
                        } else {
                            onAllDayChange(null)
                        }
                    }
                )
                RepeatChip(state = state, isEnabled = canEditDateAndRepeat, onRecurrenceChange = onRecurrenceChange)
            }

            EventDetailField(
                icon = painterResource(Res.drawable.link),
                value = state.url,
                onValueChange = onUrlChange,
                placeholder = stringResource(Res.string.calendar_add_a_link),
                onSubmit = onSave
            )

            EventLocationField(
                value = state.location,
                onValueChange = onLocationChange,
                onChoicePicked = onLocationChosen,
                onSubmit = onSave
            )

            EventDetailField(
                icon = painterResource(Res.drawable.doc_text),
                value = state.description,
                onValueChange = onDescriptionChange,
                placeholder = stringResource(Res.string.calendar_add_a_description),
                singleLine = false
            )
        }

        val saveLabel = if (state.original == null) stringResource(Res.string.calendar_add) else stringResource(Res.string.common_save)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = saveLabel, onClick = onSave, modifier = Modifier.weight(1f))
        }
    }
}

/** The date and start time line at the top of the editor, with the pickers they open. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventEditorHeader(
    state: EventEditorState,
    canEditDate: Boolean,
    onDateChange: (LocalDate) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }
    var showStartTimePicker by remember { mutableStateOf(false) }
    val dateTapAnchor = rememberMenuTapAnchor()
    val timeTapAnchor = rememberMenuTapAnchor()
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val allDay = state.allDay

    FlowRow(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.menuTapAnchor(dateTapAnchor)) {
            Text(
                text = formatEditorDate(state.date),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = if (canEditDate) Modifier.clickable { showDatePicker = true } else Modifier.alpha(0.5f)
            )
            if (showDatePicker) {
                PickerAtTap(dateTapAnchor, DesktopDatePickerMenuWidth) {
                    MinimalDatePickerDialog(
                        initialTimestamp = state.toEpochMillis(),
                        onDismiss = { showDatePicker = false },
                        onConfirm = { millis ->
                            val instant = Instant.fromEpochMilliseconds(millis)
                            onDateChange(instant.toLocalDateTime(TimeZone.currentSystemDefault()).date)
                        }
                    )
                }
            }
        }
        val timeSuffix = formatEventTimeSuffix(state, usesTwentyFourHourClock)
        when {
            allDay == null -> Box(modifier = Modifier.menuTapAnchor(timeTapAnchor)) {
                Text(
                    text = timeSuffix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clickable { showStartTimePicker = true }
                )
                if (showStartTimePicker) {
                    PickerAtTap(timeTapAnchor, DesktopTimePickerMenuWidth) {
                        MinimalTimePickerDialog(
                            initialTimestamp = state.toEpochMillis(),
                            onDismiss = { showStartTimePicker = false },
                            onConfirm = { hour, minute -> onTimeChange(hour, minute) }
                        )
                    }
                }
            }
            else -> Text(
                text = timeSuffix,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** The red trash button for deleting an event, lined up with the title's first line. */
@Composable
private fun DeleteEventButton(alignedTo: TextStyle, onDelete: () -> Unit) {
    val lineHeight = with(LocalDensity.current) { alignedTo.lineHeight.toDp() }
    Box(modifier = Modifier.height(lineHeight).wrapContentHeight(unbounded = true)) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.trash),
            contentDescription = stringResource(Res.string.common_delete),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.error,
            hazeState = remember { HazeState() },
            hazeStyle = EmberrBlur.Regular,
            shadowElevation = EmberrShadowElevation.None,
            tooltip = stringResource(Res.string.calendar_delete_event),
            onClick = onDelete
        )
    }
}

/** The chip that shows how long the event lasts and opens a menu to change it. */
@Composable
private fun DurationChip(state: EventEditorState, onDurationChange: (minutes: Int) -> Unit) {
    var showMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        EventEditorChip(
            label = formatDuration(state.durationMinutes),
            icon = painterResource(Res.drawable.clock_circle),
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor, cutoutShape = ChipShape)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showMenu = true }),
            onClick = { showMenu = true }
        )
        EventChoiceMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            onDismiss = { showMenu = false },
            choices = DurationPresetsInMinutes.map { minutes ->
                EventChoice(
                    label = formatDuration(minutes),
                    isSelected = minutes == state.durationMinutes,
                    onClick = { onDurationChange(minutes) }
                )
            },
            customTime = EventCustomTimeChoice(
                label = stringResource(Res.string.calendar_custom_end_time),
                initialTimestamp = state.toEndEpochMillis(),
                onTimeChosen = { hour, minute ->
                    val startTotal = state.hour * 60 + state.minute
                    var endTotal = hour * 60 + minute
                    if (endTotal <= startTotal) endTotal += 24 * 60
                    onDurationChange((endTotal - startTotal).coerceAtLeast(5))
                }
            )
        )
    }
}

/** The chip that shows how many days an all-day event lasts and opens a picker for its last day. */
@Composable
private fun AllDayLengthChip(state: EventEditorState, allDay: AllDaySpan, onAllDayChange: (AllDaySpan?) -> Unit) {
    var showEndDatePicker by remember { mutableStateOf(false) }
    Box {
        EventEditorChip(
            label = pluralStringResource(Res.plurals.calendar_day_count, allDay.lengthInDays, allDay.lengthInDays),
            icon = painterResource(Res.drawable.calendar),
            onClick = { showEndDatePicker = true }
        )
        if (showEndDatePicker) BelowPill {
            MinimalDatePickerDialog(
                initialTimestamp = state.allDayLastDate().atTimeInEpochMillis(state.hour, state.minute),
                onDismiss = { showEndDatePicker = false },
                onConfirm = { millis ->
                    val endDate = Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.currentSystemDefault()).date
                    onAllDayChange(allDay.copy(lengthInDays = (state.date.daysUntil(endDate) + 1).coerceAtLeast(1)))
                }
            )
        }
    }
}

/** The chip that shows when an all-day event reminds you and opens a menu to change it. */
@Composable
private fun AllDayReminderChip(
    state: EventEditorState,
    allDay: AllDaySpan,
    onAllDayChange: (AllDaySpan?) -> Unit,
    onTimeChange: (hour: Int, minute: Int) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val reminderTime = formatTimeOfDay(state.hour, state.minute, LocalUsesTwentyFourHourClock.current)

    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        EventEditorChip(
            label = if (allDay.isReminderOn) reminderTime else stringResource(Res.string.calendar_no_reminder),
            icon = painterResource(if (allDay.isReminderOn) Res.drawable.bell else Res.drawable.bell_off2),
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor, cutoutShape = ChipShape)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showMenu = true }),
            onClick = { showMenu = true }
        )
        EventChoiceMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            onDismiss = { showMenu = false },
            choices = listOf(
                EventChoice(
                    label = stringResource(Res.string.calendar_no_reminder),
                    isSelected = !allDay.isReminderOn,
                    onClick = { onAllDayChange(allDay.copy(isReminderOn = false)) }
                ),
                EventChoice(
                    label = stringResource(Res.string.calendar_reminder_at_time, reminderTime),
                    subtitle = if (allDay.lengthInDays > 1) stringResource(Res.string.calendar_reminder_on_each_day) else stringResource(Res.string.calendar_reminder_on_this_day),
                    isSelected = allDay.isReminderOn,
                    onClick = { onAllDayChange(allDay.copy(isReminderOn = true)) }
                )
            ),
            customTime = EventCustomTimeChoice(
                label = stringResource(Res.string.calendar_pick_a_time),
                initialTimestamp = state.toEpochMillis(),
                onTimeChosen = { hour, minute ->
                    onTimeChange(hour, minute)
                    onAllDayChange(allDay.copy(isReminderOn = true))
                }
            )
        )
    }
}

/** The chip that shows the event's category and opens a menu to pick another one. */
@Composable
private fun CategoryChoiceChip(
    categoryId: String?,
    categories: List<CalendarCategory>,
    onCategoryChange: (String?) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    val category = categories.firstOrNull { it.id == categoryId }
    val noCategoryColor = MaterialTheme.colorScheme.outline

    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        EventEditorChip(
            label = category?.let { shownCategoryName(it.name) } ?: stringResource(Res.string.calendar_no_category),
            dotColor = category?.colorHex?.toCategoryColor() ?: noCategoryColor,
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor, cutoutShape = ChipShape)
                .then(if (isDesktopPlatform) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showMenu = true }),
            onClick = { showMenu = true }
        )
        EventChoiceMenu(
            anchor = menuAnchor,
            expanded = showMenu,
            onDismiss = { showMenu = false },
            choices = listOf(
                EventChoice(
                    label = stringResource(Res.string.calendar_no_category),
                    isSelected = category == null,
                    dotColor = noCategoryColor,
                    onClick = { onCategoryChange(null) }
                )
            ) + categories.filterNot { choice -> choice.id == BIRTHDAYS_CATEGORY_ID }.map { choice ->
                EventChoice(
                    label = choice.name,
                    isSelected = choice.id == category?.id,
                    dotColor = choice.colorHex.toCategoryColor(),
                    onClick = { onCategoryChange(choice.id) }
                )
            }
        )
    }
}

/** The chip that shows the people linked to the event and opens a picker to change them. */
@Composable
private fun PeopleChoiceChip(
    personNoteIds: List<String>,
    shownPeople: List<PersonOption>,
    people: List<PersonOption>,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit
) {
    var showPicker by remember { mutableStateOf(false) }
    Box {
        EventEditorChip(
            label = when (shownPeople.size) {
                0 -> stringResource(Res.string.calendar_people)
                1 -> shownPeople.single().displayName()
                else -> pluralStringResource(Res.plurals.calendar_people_count, shownPeople.size, shownPeople.size)
            },
            icon = painterResource(Res.drawable.user2),
            onClick = { showPicker = true }
        )
        if (showPicker) BelowPill {
            PeoplePicker(
                personNoteIds = personNoteIds,
                people = people,
                onPeopleChange = onPeopleChange,
                onCreatePerson = onCreatePerson,
                onDismiss = { showPicker = false }
            )
        }
    }
}

/** The chip that shows how the event repeats and opens the repeat options. */
@Composable
private fun RepeatChip(state: EventEditorState, isEnabled: Boolean, onRecurrenceChange: (RecurrenceRule?) -> Unit) {
    var showRepeatMenu by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()
    Box(modifier = Modifier.mobileMenuArea(menuAnchor)) {
        EventEditorChip(
            label = state.recurrenceRule?.let { rule -> formatRecurrenceSummary(rule, state.date) } ?: stringResource(Res.string.calendar_does_not_repeat),
            icon = painterResource(Res.drawable.refresh_cw),
            isEnabled = isEnabled,
            modifier = Modifier
                .mobileMenuTrigger(menuAnchor, cutoutShape = ChipShape)
                .then(if (isDesktopPlatform || !isEnabled) Modifier else Modifier.opensMobileMenuOnHold(menuAnchor) { showRepeatMenu = true }),
            onClick = { showRepeatMenu = true }
        )
        RepeatOptionsMenu(
            anchor = menuAnchor,
            expanded = showRepeatMenu,
            initialRule = state.recurrenceRule,
            anchorDate = state.date,
            onDismiss = { showRepeatMenu = false },
            onConfirm = { rule ->
                onRecurrenceChange(rule)
                showRepeatMenu = false
            }
        )
    }
}

/** A small rounded button used for each setting in the event editor, with an optional icon or color dot. */
@Composable
internal fun EventEditorChip(
    label: String,
    onClick: (() -> Unit)?,
    icon: Painter? = null,
    dotColor: Color? = null,
    isSelected: Boolean = false,
    isEnabled: Boolean = true,
    opensMenu: Boolean = true,
    modifier: Modifier = Modifier
) {
    val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else chipContainerColor()

    Row(
        modifier = modifier
            .alpha(if (isEnabled) 1f else 0.5f)
            .clip(ChipShape)
            .background(containerColor)
            .then(if (onClick != null) Modifier.clickable(enabled = isEnabled, onClick = onClick) else Modifier)
            .padding(horizontal = ChipHorizontalPadding, vertical = ChipVerticalPadding),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = contentColor.copy(alpha = if (isSelected) 1f else 0.7f),
                modifier = Modifier.size(14.dp)
            )
        }
        if (dotColor != null) {
            ChoiceDot(dotColor)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (opensMenu) {
            Icon(
                painter = painterResource(Res.drawable.chevron_down),
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.7f),
                modifier = Modifier.padding(start = 2.dp).size(14.dp)
            )
        }
    }
}

/** Returns the background color for editor chips, which differs between desktop and phone. */
@Composable
private fun chipContainerColor(): Color = when {
    isDesktopPlatform -> MaterialTheme.colorScheme.surfaceContainerHigh
    else -> MaterialTheme.colorScheme.surfaceVariant
}

/** The small plus or minus pill that shows or hides the extra event settings below it. */
@Composable
private fun DetailsTogglePill(showsDetails: Boolean, onClick: () -> Unit) {
    val labelLineHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
    Box(
        modifier = Modifier
            .height(labelLineHeight + ChipVerticalPadding * 2)
            .clip(ChipShape)
            .background(chipContainerColor())
            .clickable(onClick = onClick)
            .padding(horizontal = ChipHorizontalPadding),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (showsDetails) Icons.Default.Remove else Icons.Default.Add,
            contentDescription = if (showsDetails) stringResource(Res.string.calendar_fewer_details) else stringResource(Res.string.calendar_add_details),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(14.dp)
        )
    }
}

/** Places a menu just below the pill or chip it belongs to. */
@Composable
private fun BoxScope.BelowPill(menu: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .offset(y = PillMenuGap)
            .size(0.dp)
    ) {
        menu()
    }
}

/** Draws a small colored circle, used for category colors in menus. */
@Composable
private fun ChoiceDot(color: Color) {
    Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
}

/** A text field with an icon in front, used for the event's link and notes. */
@Composable
private fun EventDetailField(
    icon: Painter,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    singleLine: Boolean = true,
    onSubmit: (() -> Unit)? = null
) {
    EventDetailRow(icon = icon) {
        EmberrTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            singleLine = singleLine,
            hasBackground = false,
            modifier = Modifier.weight(1f),
            onSubmit = onSubmit
        )
    }
}

/** A row with an icon on the left that lines up with the first line of the content next to it. */
@Composable
internal fun EventDetailRow(icon: Painter, content: @Composable RowScope.() -> Unit) {
    val firstLineHeight = with(LocalDensity.current) { MaterialTheme.typography.bodyLarge.lineHeight.toDp() }
    val iconSize = 16.dp

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier
                .padding(top = (firstLineHeight - iconSize) / 2)
                .size(iconSize)
        )
        Spacer(modifier = Modifier.width(12.dp))
        content()
    }
}

/** Tries each map address in order and opens the first one the device can open. */
private fun openFirstMapAddress(uriHandler: UriHandler, addresses: List<String>) {
    for (address in addresses) {
        try {
            uriHandler.openUri(address)
            return
        } catch (_: Exception) {
        }
    }
}

private class EventChoice(
    val label: String,
    val onClick: () -> Unit,
    val subtitle: String? = null,
    val isSelected: Boolean = false,
    val dotColor: Color? = null
)

private class EventCustomTimeChoice(
    val label: String,
    val initialTimestamp: Long,
    val onTimeChosen: (hour: Int, minute: Int) -> Unit
)

/** A list of choices under a chip, shown as a desktop menu or a phone menu. */
@Composable
private fun BoxScope.EventChoiceMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    choices: List<EventChoice>,
    onDismiss: () -> Unit,
    customTime: EventCustomTimeChoice? = null
) {
    if (isDesktopPlatform) {
        if (expanded) BelowPill {
            EmberrDesktopMenu(
                expanded = true,
                onDismissRequest = onDismiss,
                modifier = Modifier.widthIn(min = PillMenuMinWidth, max = PillMenuMaxWidth)
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    choices.forEach { choice ->
                        EmberrDesktopMenuOption(
                            label = choice.label,
                            subtitle = choice.subtitle,
                            isSelected = choice.isSelected,
                            icon = if (choice.dotColor != null) { { ChoiceDot(choice.dotColor) } } else null,
                            onClick = {
                                choice.onClick()
                                onDismiss()
                            }
                        )
                    }
                    if (customTime != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp, horizontal = 12.dp))
                        EmberrDesktopSubmenu(
                            menuWidthEstimate = DesktopTimePickerMenuWidth,
                            anchor = { openPicker, _ ->
                                EmberrDesktopMenuOption(label = customTime.label, onClick = openPicker)
                            }
                        ) { isPickerOpen, closePicker ->
                            MinimalTimePickerDialog(
                                expanded = isPickerOpen,
                                initialTimestamp = customTime.initialTimestamp,
                                onDismiss = closePicker,
                                onConfirm = { hour, minute ->
                                    customTime.onTimeChosen(hour, minute)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
        return
    }

    var showsCustomTimePicker by remember { mutableStateOf(false) }

    EmberrMobileMenu(anchor = anchor, expanded = expanded && !showsCustomTimePicker, onDismissRequest = onDismiss) {
        choices.forEach { choice ->
            EmberrMobileMenuOption(
                label = choice.label,
                subtitle = choice.subtitle,
                isSelected = choice.isSelected,
                icon = if (choice.dotColor != null) { { ChoiceDot(choice.dotColor) } } else null,
                onClick = {
                    choice.onClick()
                    onDismiss()
                }
            )
        }
        if (customTime != null) {
            EmberrMobileMenuDivider()
            EmberrMobileMenuOption(label = customTime.label, onClick = { showsCustomTimePicker = true })
        }
    }

    if (customTime != null && expanded && showsCustomTimePicker) {
        MinimalTimePickerDialog(
            initialTimestamp = customTime.initialTimestamp,
            onDismiss = {
                showsCustomTimePicker = false
                onDismiss()
            },
            onConfirm = { hour, minute -> customTime.onTimeChosen(hour, minute) }
        )
    }
}

/** The read-only view of an event: title, date, time, category, people, repeat, link, location and notes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventViewFields(
    state: EventEditorState,
    categories: List<CalendarCategory>,
    shownPeople: List<PersonOption>,
    onOpenPerson: (personNoteId: String) -> Unit,
    onEditClick: () -> Unit,
    onDelete: (() -> Unit)?,
    onClose: () -> Unit,
    sourceNoteTitle: String?,
    onOpenSourceNote: (() -> Unit)?
) {
    val category = categories.firstOrNull { it.id == state.categoryId }
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val allDay = state.allDay

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
        verticalArrangement = Arrangement.spacedBy(EditorSpacing)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.name.ifBlank { stringResource(Res.string.calendar_untitled_event) },
                style = EventTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (onDelete != null) DeleteEventButton(alignedTo = EventTitleStyle, onDelete = onDelete)
        }

        val timeSuffix = formatEventTimeSuffix(state, usesTwentyFourHourClock)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(formatEditorDate(state.date)) }
                append(timeSuffix)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )

        Column(verticalArrangement = Arrangement.spacedBy(PeopleRowSpacing)) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ChipSpacing),
                verticalArrangement = Arrangement.spacedBy(ChipSpacing)
            ) {
                if (category != null) {
                    EventEditorChip(
                        label = shownCategoryName(category.name),
                        dotColor = category.colorHex.toCategoryColor(),
                        opensMenu = false,
                        onClick = null
                    )
                }
                if (allDay == null) {
                    EventEditorChip(
                        label = formatDuration(state.durationMinutes),
                        icon = painterResource(Res.drawable.clock_circle),
                        opensMenu = false,
                        onClick = null
                    )
                } else {
                    EventEditorChip(
                        label = pluralStringResource(Res.plurals.calendar_day_count, allDay.lengthInDays, allDay.lengthInDays),
                        icon = painterResource(Res.drawable.calendar),
                        opensMenu = false,
                        onClick = null
                    )
                    EventEditorChip(
                        label = if (allDay.isReminderOn) formatTimeOfDay(state.hour, state.minute, usesTwentyFourHourClock) else stringResource(Res.string.calendar_no_reminder),
                        icon = painterResource(if (allDay.isReminderOn) Res.drawable.bell else Res.drawable.bell_off2),
                        opensMenu = false,
                        onClick = null
                    )
                }
                state.recurrenceRule?.let { rule ->
                    EventEditorChip(
                        label = formatRecurrenceSummary(rule, state.date),
                        icon = painterResource(Res.drawable.refresh_cw),
                        opensMenu = false,
                        onClick = null
                    )
                }
            }

            if (shownPeople.isNotEmpty()) {
                EventPeopleRow(people = shownPeople, onRemovePerson = null, onOpenPerson = onOpenPerson)
            }
        }

        if (state.url.isNotBlank()) {
            val uriHandler = LocalUriHandler.current
            EventDetailRow(icon = painterResource(Res.drawable.link)) {
                Text(
                    text = state.url,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { try { uriHandler.openUri(state.url) } catch (_: Exception) {} }
                )
            }
        }
        if (state.location.isNotBlank()) {
            val uriHandler = LocalUriHandler.current
            val locationInteractionSource = remember { MutableInteractionSource() }
            val isLocationHovered by locationInteractionSource.collectIsHoveredAsState()
            val isLocationPressed by locationInteractionSource.collectIsPressedAsState()
            EventDetailRow(icon = painterResource(Res.drawable.map_pin)) {
                Box(modifier = Modifier.weight(1f)) {
                    IconTooltip(text = stringResource(Res.string.calendar_open_in_openstreetmap).takeIf { isDesktopPlatform }) {
                        Text(
                            text = state.location,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textDecoration = if (isLocationHovered || isLocationPressed) TextDecoration.Underline else null,
                            modifier = Modifier
                                .hoverable(locationInteractionSource)
                                .clickable(interactionSource = locationInteractionSource, indication = null) {
                                    openFirstMapAddress(
                                        uriHandler = uriHandler,
                                        addresses = MapAddresses.addressesToTry(state.location, state.locationCoordinates, isDesktopPlatform)
                                    )
                                }
                        )
                    }
                }
            }
        }
        if (state.description.isNotBlank()) {
            EventDetailRow(icon = painterResource(Res.drawable.doc_text)) {
                Text(
                    text = state.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (sourceNoteTitle != null && onOpenSourceNote != null) {
            EventDetailRow(icon = painterResource(Res.drawable.file_text)) {
                Text(
                    text = sourceNoteTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(onClick = onOpenSourceNote)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_close), onClick = onClose, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.calendar_edit), onClick = onEditClick, modifier = Modifier.weight(1f))
        }
    }
}

/** A tappable row with an icon and a label, used to pick the end date of a repeat. */
@Composable
private fun EventFieldRow(
    icon: Painter,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = InteractiveShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .clip(InteractiveShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FieldPadding, vertical = FieldPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
    }
}

/** Shows a picker at the tap point on desktop, or as-is on phone, where the picker opens its own sheet. */
@Composable
private fun PickerAtTap(tapAnchor: MenuTapAnchor, desktopMenuWidth: Dp, picker: @Composable () -> Unit) {
    if (isDesktopPlatform) MenuAtTap(tapAnchor, menuWidth = desktopMenuWidth, menu = picker) else picker()
}

/** A small pill for one choice in the custom repeat form, filled with the main color when selected. */
@Composable
private fun RepeatChoiceChip(
    label: String,
    color: Color,
    hasCategory: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        hasCategory -> readableTextColorOn(color)
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = InteractiveShape,
        color = if (isSelected) MaterialTheme.colorScheme.primary else color,
        modifier = Modifier
            .clip(InteractiveShape)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = textColor,
            modifier = Modifier.padding(horizontal = FieldPadding, vertical = 8.dp)
        )
    }
}

/** A full-width tappable row with one line of text, used for the options in a sheet. */
@Composable
private fun SheetOptionRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(InteractiveShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

private val CustomRepeatMenuWidth = 340.dp

/** The desktop menu for choosing how an event repeats, including the custom repeat form. */
@Composable
private fun RepeatDesktopMenu(
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (RecurrenceRule?) -> Unit
) {
    EmberrDesktopMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = PillMenuMinWidth, max = PillMenuMaxWidth)
    ) {
        Column(modifier = Modifier.padding(vertical = 4.dp)) {
            EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_never), onClick = { onConfirm(null) })
            EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_daily), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.DAILY)) })
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.calendar_repeat_weekly),
                onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(anchorDate.dayOfWeek))) }
            )
            EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_monthly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.MONTHLY)) })
            EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_yearly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.YEARLY)) })
            EmberrDesktopSubmenu(
                menuWidthEstimate = CustomRepeatMenuWidth,
                anchor = { openCustom, _ -> EmberrDesktopMenuOption(label = stringResource(Res.string.calendar_repeat_custom), onClick = openCustom) }
            ) { isCustomOpen, closeCustom ->
                EmberrDesktopMenu(
                    expanded = isCustomOpen,
                    onDismissRequest = closeCustom,
                    modifier = Modifier.width(CustomRepeatMenuWidth)
                ) {
                    CustomRepeatForm(
                        initialRule = initialRule,
                        anchorDate = anchorDate,
                        onCancel = closeCustom,
                        onDone = onConfirm,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }
}

/** The repeat options under the repeat chip, shown as a desktop menu or a phone menu. */
@Composable
private fun BoxScope.RepeatOptionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (RecurrenceRule?) -> Unit
) {
    if (isDesktopPlatform) {
        if (expanded) BelowPill {
            RepeatDesktopMenu(
                initialRule = initialRule,
                anchorDate = anchorDate,
                onDismiss = onDismiss,
                onConfirm = onConfirm
            )
        }
        return
    }

    var showsCustomRepeat by remember { mutableStateOf(false) }

    EmberrMobileMenu(anchor = anchor, expanded = expanded && !showsCustomRepeat, onDismissRequest = onDismiss) {
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_never), onClick = { onConfirm(null) })
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_daily), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.DAILY)) })
        EmberrMobileMenuOption(
            label = stringResource(Res.string.calendar_repeat_weekly),
            onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.WEEKLY, daysOfWeek = setOf(anchorDate.dayOfWeek))) }
        )
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_monthly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.MONTHLY)) })
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_yearly), onClick = { onConfirm(RecurrenceRule(frequency = RecurrenceFrequency.YEARLY)) })
        EmberrMobileMenuDivider()
        EmberrMobileMenuOption(label = stringResource(Res.string.calendar_repeat_custom), onClick = { showsCustomRepeat = true })
    }

    if (expanded && showsCustomRepeat) {
        CustomRepeatDialog(
            initialRule = initialRule,
            anchorDate = anchorDate,
            onDismiss = {
                showsCustomRepeat = false
                onDismiss()
            },
            onConfirm = { rule ->
                showsCustomRepeat = false
                onConfirm(rule)
            }
        )
    }
}

private val EmberrCorner = RoundedCornerShape(12.dp)

/** A small faded heading above a group of settings. */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    )
}

/** A small round plus or minus button that changes a number by one. */
@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    IconTooltip(text = contentDescription) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(EmberrCorner)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.3f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** Builds the sentence that sums up the custom repeat the user is setting, like "Every 2 weeks on Mon until Jan 5". */
@Composable
private fun buildRepeatSummary(
    frequency: RecurrenceFrequency,
    interval: Int,
    daysOfWeek: Set<DayOfWeek>,
    monthlyKind: MonthlyRepeatKind,
    weekdayOrder: List<DayOfWeek>,
    anchorDate: LocalDate,
    untilDateString: String?
): String {
    val base = when (frequency) {
        RecurrenceFrequency.DAILY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_day) else pluralStringResource(Res.plurals.calendar_repeat_every_days, interval, interval)
        RecurrenceFrequency.WEEKLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_week) else pluralStringResource(Res.plurals.calendar_repeat_every_weeks, interval, interval)
        RecurrenceFrequency.MONTHLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_month) else pluralStringResource(Res.plurals.calendar_repeat_every_months, interval, interval)
        RecurrenceFrequency.YEARLY -> if (interval == 1) stringResource(Res.string.calendar_repeat_every_year) else pluralStringResource(Res.plurals.calendar_repeat_every_years, interval, interval)
    }
    val withDetail = when (frequency) {
        RecurrenceFrequency.WEEKLY -> {
            val dayNames = daysOfWeek
                .sortedBy { weekdayOrder.indexOf(it) }
                .joinToString(", ") { shortWeekdayName(it) }
            if (dayNames.isBlank()) base else stringResource(Res.string.calendar_repeat_on_days, base, dayNames)
        }
        RecurrenceFrequency.MONTHLY -> monthlyRepeatSentence(base, monthlyKind, anchorDate)
        else -> base
    }
    if (untilDateString == null) return withDetail
    return stringResource(Res.string.calendar_repeat_summary_until, withDetail, formatFullDate(LocalDate.parse(untilDateString)))
}

/** The phone sheet that holds the custom repeat form. */
@Composable
private fun CustomRepeatDialog(
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (RecurrenceRule?) -> Unit
) {
    EmberrBottomSheet(expanded = true, onDismiss = onDismiss, title = stringResource(Res.string.calendar_custom_repeat)) { closeAnd ->
        CustomRepeatForm(
            initialRule = initialRule,
            anchorDate = anchorDate,
            onCancel = { closeAnd(onDismiss) },
            onDone = { rule -> closeAnd { onConfirm(rule) } }
        )
    }
}

/** The custom repeat form: how often, every how many, which days, and when the repeat ends. */
@Composable
private fun CustomRepeatForm(
    initialRule: RecurrenceRule?,
    anchorDate: LocalDate,
    onCancel: () -> Unit,
    onDone: (RecurrenceRule) -> Unit,
    modifier: Modifier = Modifier
) {
    var frequency by remember { mutableStateOf(initialRule?.frequency ?: RecurrenceFrequency.WEEKLY) }
    var interval by remember { mutableIntStateOf(initialRule?.interval ?: 1) }
    var daysOfWeek by remember {
        mutableStateOf(initialRule?.daysOfWeek?.takeIf { it.isNotEmpty() } ?: setOf(anchorDate.dayOfWeek))
    }
    val monthlyKinds = monthlyRepeatKindsFor(anchorDate)
    var monthlyKind by remember {
        mutableStateOf(initialRule?.monthlyKind?.takeIf { it in monthlyKinds } ?: MonthlyRepeatKind.DAY_OF_MONTH)
    }
    var hasEndDate by remember { mutableStateOf(initialRule?.untilDateString != null) }
    var untilDateString by remember { mutableStateOf(initialRule?.untilDateString) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val weekdayOrder = daysOfWeekStartingFrom(LocalFirstDayOfWeek.current)

    val summary = buildRepeatSummary(
        frequency = frequency,
        interval = interval,
        daysOfWeek = daysOfWeek,
        monthlyKind = monthlyKind,
        weekdayOrder = weekdayOrder,
        anchorDate = anchorDate,
        untilDateString = if (hasEndDate) untilDateString else null
    )

    val divider = @Composable {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine())
    }

    CompositionLocalProvider(
        LocalIndication provides NoRippleIndicationNodeFactory,
        LocalRippleConfiguration provides null
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            divider()

            // Interval
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.calendar_repeat_every),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StepperButton(
                        icon = Icons.Default.Remove,
                        contentDescription = stringResource(Res.string.calendar_decrease),
                        enabled = interval > 1
                    ) { interval = (interval - 1).coerceAtLeast(1) }
                    Text(
                        text = interval.toString(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(min = 36.dp)
                    )
                    StepperButton(
                        icon = Icons.Default.Add,
                        contentDescription = stringResource(Res.string.calendar_increase),
                        enabled = interval < 99
                    ) { interval = (interval + 1).coerceAtMost(99) }
                }
            }

            // Frequency
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RecurrenceFrequency.entries.forEach { option ->
                    RepeatChoiceChip(
                        label = when (option) {
                            RecurrenceFrequency.DAILY -> stringResource(Res.string.calendar_unit_days)
                            RecurrenceFrequency.WEEKLY -> stringResource(Res.string.calendar_unit_weeks)
                            RecurrenceFrequency.MONTHLY -> stringResource(Res.string.calendar_unit_months)
                            RecurrenceFrequency.YEARLY -> stringResource(Res.string.calendar_unit_years)
                        },
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        hasCategory = false,
                        isSelected = frequency == option,
                        onClick = { frequency = option }
                    )
                }
            }

            // Weekdays
            if (frequency == RecurrenceFrequency.WEEKLY) {
                divider()

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel(stringResource(Res.string.calendar_on_these_days))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        weekdayOrder.forEach { day ->
                            val isSelected = day in daysOfWeek
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(EmberrCorner)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        daysOfWeek = if (isSelected) {
                                            (daysOfWeek - day).ifEmpty { setOf(day) }
                                        } else {
                                            daysOfWeek + day
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = weekdayLetter(day),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (frequency == RecurrenceFrequency.MONTHLY && monthlyKinds.size > 1) {
                divider()

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    monthlyKinds.forEach { kind ->
                        RepeatChoiceChip(
                            label = monthlyRepeatChoiceLabel(kind, anchorDate),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            hasCategory = false,
                            isSelected = monthlyKind == kind,
                            onClick = { monthlyKind = kind }
                        )
                    }
                }
            }

            divider()

            // End condition
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.calendar_ends),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RepeatChoiceChip(
                        label = stringResource(Res.string.calendar_repeat_never),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        hasCategory = false,
                        isSelected = !hasEndDate,
                        onClick = { hasEndDate = false }
                    )
                    RepeatChoiceChip(
                        label = stringResource(Res.string.calendar_on_date),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        hasCategory = false,
                        isSelected = hasEndDate,
                        onClick = {
                            hasEndDate = true
                            if (untilDateString == null) showEndDatePicker = true
                        }
                    )
                }
            }

            if (hasEndDate) {
                EventFieldRow(
                    icon = painterResource(Res.drawable.calendar),
                    label = untilDateString?.let { formatFullDate(LocalDate.parse(it)) }
                        ?: stringResource(Res.string.calendar_choose_end_date),
                    onClick = { showEndDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (showEndDatePicker) {
                val initialMillis = untilDateString?.let { LocalDate.parse(it) }
                    ?.atTimeInEpochMillis(0, 0)
                    ?: System.currentTimeMillis()
                MinimalDatePickerDialog(
                    initialTimestamp = initialMillis,
                    onDismiss = { showEndDatePicker = false },
                    onConfirm = { millis ->
                        untilDateString = Instant.fromEpochMilliseconds(millis)
                            .toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
                        showEndDatePicker = false
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
                EmberrButtonPrimary(
                    text = stringResource(Res.string.calendar_done),
                    onClick = {
                        onDone(
                            RecurrenceRule(
                                frequency = frequency,
                                interval = interval,
                                daysOfWeek = if (frequency == RecurrenceFrequency.WEEKLY) daysOfWeek else emptySet(),
                                untilDateString = if (hasEndDate) untilDateString else null,
                                monthlyKind = if (frequency == RecurrenceFrequency.MONTHLY) monthlyKind else MonthlyRepeatKind.DAY_OF_MONTH
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/** The sheet that asks whether a change applies to this event, future events, past events or all of them. */
@Composable
fun RecurrenceScopeChooser(
    onDismiss: () -> Unit,
    onScopeSelected: (RecurrenceEditScope) -> Unit
) {
    EmberrBottomSheet(expanded = true, onDismiss = onDismiss, title = stringResource(Res.string.calendar_which_events)) { closeAnd ->
        CompositionLocalProvider(
            LocalIndication provides NoRippleIndicationNodeFactory,
            LocalRippleConfiguration provides null
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetOptionRow(stringResource(Res.string.calendar_scope_this_event)) { closeAnd { onScopeSelected(RecurrenceEditScope.THIS_EVENT) } }
                SheetOptionRow(stringResource(Res.string.calendar_scope_all_future_events)) { closeAnd { onScopeSelected(RecurrenceEditScope.ALL_FUTURE_EVENTS) } }
                SheetOptionRow(stringResource(Res.string.calendar_scope_all_past_events)) { closeAnd { onScopeSelected(RecurrenceEditScope.ALL_PAST_EVENTS) } }
                SheetOptionRow(stringResource(Res.string.calendar_scope_all_events)) { closeAnd { onScopeSelected(RecurrenceEditScope.ALL_EVENTS) } }

                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_close),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 12.dp)
                )
            }
        }
    }
}

data class PositionedEvent(
    val event: CalendarEvent,
    val columnIndex: Int,
    val columnCount: Int
)

/** Returns when the event ends, as milliseconds since 1970. */
private fun CalendarEvent.endTimestamp(): Long = reminderTimestamp + durationMinutes * 60_000L
/** Places events side by side when their times overlap, giving each one a column and the number of columns in its group. */
fun layoutEventsForColumn(events: List<CalendarEvent>): List<PositionedEvent> {
    if (events.isEmpty()) return emptyList()
    val sorted = events.sortedBy { it.reminderTimestamp }

    val result = mutableListOf<PositionedEvent>()
    var clusterColumns = mutableListOf<MutableList<CalendarEvent>>()
    var clusterEnd = Long.MIN_VALUE

    /** Saves the events of the current overlapping group with their columns, then starts a new empty group. */
    fun flushCluster() {
        val columnCount = clusterColumns.size
        if (columnCount == 0) return
        clusterColumns.forEachIndexed { columnIndex, column ->
            column.forEach { event -> result.add(PositionedEvent(event, columnIndex, columnCount)) }
        }
        clusterColumns = mutableListOf()
        clusterEnd = Long.MIN_VALUE
    }

    for (event in sorted) {
        if (clusterColumns.isNotEmpty() && event.reminderTimestamp >= clusterEnd) {
            flushCluster()
        }
        val targetColumn = clusterColumns.firstOrNull { column -> column.last().endTimestamp() <= event.reminderTimestamp }
        if (targetColumn != null) {
            targetColumn.add(event)
        } else {
            clusterColumns.add(mutableListOf(event))
        }
        clusterEnd = maxOf(clusterEnd, event.endTimestamp())
    }
    flushCluster()

    return result
}