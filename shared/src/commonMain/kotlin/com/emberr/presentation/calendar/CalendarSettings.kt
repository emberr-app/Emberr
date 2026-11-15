package com.emberr.presentation.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.emberr.presentation.settings.label
import com.emberr.presentation.shared.components.IconTooltip
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.FirstDayOfWeekPreference
import com.emberr.presentation.settings.SettingsChoice
import com.emberr.presentation.settings.SettingsActionRow
import com.emberr.presentation.settings.SettingsChoiceRow
import com.emberr.presentation.settings.SettingsDivider
import com.emberr.presentation.settings.SettingsGroup
import com.emberr.presentation.settings.SettingsRowIcon
import com.emberr.presentation.settings.SettingsToggleRow
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.shared.components.MinimalTimePickerDialog
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.presentation.shared.components.EmberrBlur
import com.emberr.presentation.shared.components.emberrBlur
import com.emberr.presentation.shared.components.EmberrBottomSheet
import com.emberr.presentation.shared.components.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.KmpBackHandler
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.topHeaderBarPadding
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.presentation.shared.components.orHighContrastLine
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_birthday_reminders
import emberr.shared.generated.resources.calendar_birthdays
import emberr.shared.generated.resources.calendar_close_sidebar
import emberr.shared.generated.resources.calendar_general
import emberr.shared.generated.resources.calendar_location_suggestions
import emberr.shared.generated.resources.calendar_reminder_time
import emberr.shared.generated.resources.calendar_views
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.map_pin
import emberr.shared.generated.resources.settings_first_day_of_week
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.x
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.shared.components.EmberrAlertDialog
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import org.jetbrains.compose.resources.pluralStringResource
import emberr.shared.generated.resources.calendar_mark_as_done
import emberr.shared.generated.resources.calendar_mark_as_not_done
import emberr.shared.generated.resources.calendar_mark_past_events_done
import emberr.shared.generated.resources.calendar_mark_past_events_done_question
import emberr.shared.generated.resources.calendar_mark_past_events_not_done
import emberr.shared.generated.resources.calendar_mark_past_events_not_done_question
import emberr.shared.generated.resources.calendar_no_past_events_to_change
import emberr.shared.generated.resources.calendar_past_events
import emberr.shared.generated.resources.calendar_past_events_repeating_note
import emberr.shared.generated.resources.check_square
import emberr.shared.generated.resources.undo_circle
import emberr.shared.generated.resources.common_cancel

private val SidebarShape = RoundedCornerShape(22.dp)
private val DesktopPanelShape = RoundedCornerShape(18.dp)
private val DesktopPanelEdgePadding = 16.dp
private val DesktopPanelVerticalPadding = 12.dp
private val SidebarEdgePadding = 12.dp
private val SidebarRightEdgePadding = 6.dp
private val SidebarMaxWidth = 340.dp
private val DesktopSidebarMaxWidth = 380.dp
private const val SidebarWidthFraction = 0.9f
private val SidebarSwipeCloseDistance = 80.dp
private const val SidebarScrimAlpha = 0.25f
private const val DesktopLightCardTintAlpha = 0.05f
private val SidebarContentHorizontalPadding = 8.dp
private val SidebarHeaderBlurHeight = 90.dp
private val SidebarHeaderGradientHeight = 110.dp

@Composable
fun CalendarSidebar(
    title: String,
    isOpen: Boolean,
    onClose: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    KmpBackHandler(enabled = isOpen, onBack = onClose)

    val coroutineScope = rememberCoroutineScope()
    val swipeOffsetPx = remember { Animatable(0f) }
    val swipeCloseDistancePx = with(LocalDensity.current) { SidebarSwipeCloseDistance.toPx() }
    val panelColor = when {
        isDesktopPlatform || LocalAppIsDark.current -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.background
    }

    LaunchedEffect(isOpen) {
        if (isOpen) swipeOffsetPx.snapTo(0f)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val sidebarWidth = minOf(maxWidth * SidebarWidthFraction, if (isDesktopPlatform) DesktopSidebarMaxWidth else SidebarMaxWidth)

        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = SidebarScrimAlpha))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClose
                    )
            )
        }

        AnimatedVisibility(
            visible = isOpen,
            enter = slideInHorizontally(animationSpec = tween(220, easing = FastOutSlowInEasing)) { it },
            exit = slideOutHorizontally(animationSpec = tween(200, easing = FastOutSlowInEasing)) { it },
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(swipeOffsetPx.value.roundToInt(), 0) }
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .then(if (isDesktopPlatform) Modifier.desktopFloatingPanel(hazeState, panelColor) else Modifier.androidSidebarPanel(panelColor))
                    .width(sidebarWidth)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
                    .draggable(
                        orientation = Orientation.Horizontal,
                        state = rememberDraggableState { dragAmount ->
                            coroutineScope.launch {
                                swipeOffsetPx.snapTo((swipeOffsetPx.value + dragAmount).coerceAtLeast(0f))
                            }
                        },
                        onDragStopped = {
                            if (swipeOffsetPx.value > swipeCloseDistancePx) {
                                onClose()
                            } else {
                                swipeOffsetPx.animateTo(0f)
                            }
                        }
                    )
            ) {
                val panelHazeState = remember { HazeState() }
                val panelScrollState = rememberScrollState()
                var headerHeightPx by remember { mutableFloatStateOf(0f) }
                val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }
                val headerBlurStyle = EmberrBlur.Regular.copy(
                    backgroundColor = panelColor,
                    tints = listOf(HazeTint(panelColor.copy(alpha = 0.45f))),
                    fallbackTint = HazeTint(panelColor)
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = panelHazeState)
                        .verticalScroll(panelScrollState)
                        .padding(horizontal = SidebarContentHorizontalPadding)
                        .padding(top = headerHeight, bottom = 24.dp),
                    content = content
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onGloballyPositioned { coordinates -> headerHeightPx = coordinates.size.height.toFloat() }
                ) {
                    EmberrTopHeaderBar(
                        title = title,
                        titlePlacement = TopHeaderTitlePlacement.Start,
                        showBackButton = false,
                        reserveBackButtonSpace = false,
                        showsSidebarToggle = false,
                        topEdgeColor = panelColor,
                        topEdgeBlurHeight = SidebarHeaderBlurHeight,
                        topEdgeGradientHeight = SidebarHeaderGradientHeight,
                        flatFadeHeight = headerHeight + 4.dp,
                        hazeState = panelHazeState,
                        hazeStyle = headerBlurStyle,
                        applyStatusBarPadding = false,
                        contentPadding = topHeaderBarPadding(
                            top = 8.dp,
                            horizontal = SidebarContentHorizontalPadding + 16.dp,
                            bottom = 8.dp
                        ),
                        actions = {
                            val closeLabel = stringResource(if (isDesktopPlatform) Res.string.common_close else Res.string.calendar_close_sidebar)
                            IconTooltip(text = closeLabel) {
                                Box(
                                    modifier = Modifier
                                        .size(TopHeaderBarButtonSize)
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = onClose
                                        ),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        painter = painterResource(if (isDesktopPlatform) Res.drawable.x else Res.drawable.sidebar),
                                        contentDescription = closeLabel,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.androidSidebarPanel(panelColor: Color): Modifier =
    padding(start = SidebarEdgePadding, top = SidebarEdgePadding, bottom = SidebarEdgePadding, end = SidebarRightEdgePadding)
        .emberrBorder(SidebarShape)
        .clip(SidebarShape)
        .background(panelColor)

@Composable
private fun Modifier.desktopFloatingPanel(hazeState: HazeState, panelColor: Color): Modifier =
    padding(end = DesktopPanelEdgePadding, top = DesktopPanelVerticalPadding, bottom = DesktopPanelVerticalPadding)
        .clip(DesktopPanelShape)
        .emberrBlur(
            hazeState,
            EmberrBlur.Thick.copy(
                backgroundColor = panelColor,
                tints = listOf(HazeTint(panelColor.copy(alpha = 0.85f))),
                fallbackTint = HazeTint(panelColor)
            )
        )

@Composable
fun CalendarSettingsContent(
    firstDayOfWeekPreference: FirstDayOfWeekPreference,
    onFirstDayOfWeekPreferenceChange: (FirstDayOfWeekPreference) -> Unit,
    areLocationSuggestionsOn: Boolean,
    onLocationSuggestionsOnChange: (Boolean) -> Unit,
    countPastEventsToMark: (markAsDone: Boolean, onCounted: (count: Int) -> Unit) -> Unit,
    onMarkPastEvents: (markAsDone: Boolean) -> Unit,
    categories: List<CalendarCategory>,
    onAddCategory: (name: String, colorHex: String) -> Unit,
    onUpdateCategory: (id: String, name: String, colorHex: String) -> Unit,
    onDeleteCategory: (id: String) -> Unit,
    countEventsInCategory: (id: String?, onCounted: (count: Int) -> Unit) -> Unit,
    onDeleteCategoryAndEvents: (id: String) -> Unit,
    onClearEventsInCategory: (id: String?) -> Unit,
    hiddenCategoryVisibilityKeys: Set<String>,
    onToggleCategoryVisibility: (visibilityKey: String) -> Unit,
    spaces: List<SpaceEntity>,
    areBirthdayRemindersOn: Boolean,
    onBirthdayRemindersOnChange: (Boolean) -> Unit,
    birthdayReminderMinuteOfDay: Int,
    onBirthdayReminderTimeChange: (hour: Int, minute: Int) -> Unit,
    modifier: Modifier = Modifier,
    viewMode: CalendarViewMode? = null,
    onViewModeChange: (CalendarViewMode) -> Unit = {}
) {
    var showFirstDayOfWeekOptions by remember { mutableStateOf(false) }
    var showBirthdayReminderTimePicker by remember { mutableStateOf(false) }
    var pastEventsMarkToConfirm by remember { mutableStateOf<PastEventsMarkToConfirm?>(null) }
    val noPastEventsToChange = stringResource(Res.string.calendar_no_past_events_to_change)
    val askToMarkPastEvents: (Boolean) -> Unit = { markAsDone ->
        countPastEventsToMark(markAsDone) { count ->
            if (count == 0) showNativeToast(noPastEventsToChange) else pastEventsMarkToConfirm = PastEventsMarkToConfirm(markAsDone, count)
        }
    }
    val cardColor = when {
        LocalAppIsDark.current -> MaterialTheme.colorScheme.surfaceVariant
        !isDesktopPlatform -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = DesktopLightCardTintAlpha)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (viewMode != null) {
            SettingsGroup(title = stringResource(Res.string.calendar_views), cardColor = cardColor) {
                calendarViewModeLabels.forEachIndexed { index, (mode, label) ->
                    if (index > 0) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 14.dp, end = 16.dp),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f).orHighContrastLine()
                        )
                    }
                    CalendarViewModeRow(
                        label = stringResource(label),
                        isSelected = mode == viewMode,
                        onClick = { onViewModeChange(mode) }
                    )
                }
            }
        }

        CategorySection(
            categories = categories,
            onAddCategory = onAddCategory,
            onUpdateCategory = onUpdateCategory,
            onDeleteCategory = onDeleteCategory,
            countEventsInCategory = countEventsInCategory,
            onDeleteCategoryAndEvents = onDeleteCategoryAndEvents,
            onClearEventsInCategory = onClearEventsInCategory,
            hiddenCategoryVisibilityKeys = hiddenCategoryVisibilityKeys,
            onToggleCategoryVisibility = onToggleCategoryVisibility,
            spaces = spaces,
            cardColor = cardColor
        )

        SettingsGroup(title = stringResource(Res.string.calendar_general), cardColor = cardColor) {
            if (isDesktopPlatform) {
                SettingsChoiceRow(
                    icon = painterResource(Res.drawable.calendar),
                    title = stringResource(Res.string.settings_first_day_of_week),
                    value = firstDayOfWeekPreference.label(),
                    choices = FirstDayOfWeekPreference.entries.map { option ->
                        SettingsChoice(label = option.label(), isSelected = option == firstDayOfWeekPreference) {
                            onFirstDayOfWeekPreferenceChange(option)
                        }
                    }
                )
            } else {
                FirstDayOfWeekStackedRow(
                    selectedLabel = firstDayOfWeekPreference.label(),
                    onClick = { showFirstDayOfWeekOptions = true }
                )
            }
            SettingsDivider()
            SettingsToggleRow(
                icon = painterResource(Res.drawable.map_pin),
                title = stringResource(Res.string.calendar_location_suggestions),
                isChecked = areLocationSuggestionsOn,
                onCheckedChange = onLocationSuggestionsOnChange
            )
        }

        SettingsGroup(title = stringResource(Res.string.calendar_past_events), cardColor = cardColor) {
            SettingsActionRow(
                icon = painterResource(Res.drawable.check_square),
                title = stringResource(Res.string.calendar_mark_past_events_done),
                onClick = { askToMarkPastEvents(true) }
            )
            SettingsDivider()
            SettingsActionRow(
                icon = painterResource(Res.drawable.undo_circle),
                title = stringResource(Res.string.calendar_mark_past_events_not_done),
                onClick = { askToMarkPastEvents(false) }
            )
        }

        SettingsGroup(title = stringResource(Res.string.calendar_birthdays), cardColor = cardColor) {
            SettingsToggleRow(
                icon = painterResource(Res.drawable.bell),
                title = stringResource(Res.string.calendar_birthday_reminders),
                isChecked = areBirthdayRemindersOn,
                onCheckedChange = onBirthdayRemindersOnChange
            )

            if (areBirthdayRemindersOn) {
                SettingsDivider()
                Box {
                    SettingsActionRow(
                        icon = painterResource(Res.drawable.clock_circle),
                        title = stringResource(Res.string.calendar_reminder_time),
                        trailingLabel = formatTimeOfDay(
                            hour = birthdayReminderMinuteOfDay / 60,
                            minute = birthdayReminderMinuteOfDay % 60,
                            usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
                        ),
                        onClick = { showBirthdayReminderTimePicker = true }
                    )

                    if (showBirthdayReminderTimePicker) {
                        MinimalTimePickerDialog(
                            initialTimestamp = todayAtMinuteOfDay(birthdayReminderMinuteOfDay),
                            onDismiss = { showBirthdayReminderTimePicker = false },
                            onConfirm = onBirthdayReminderTimeChange
                        )
                    }
                }
            }
        }
    }

    if (!isDesktopPlatform) {
        EmberrBottomSheet(
            expanded = showFirstDayOfWeekOptions,
            onDismiss = { showFirstDayOfWeekOptions = false },
            title = stringResource(Res.string.settings_first_day_of_week),
            contentHorizontalPadding = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                FirstDayOfWeekPreference.entries.forEach { option ->
                    EmberrBottomSheetOption(
                        label = option.label(),
                        isSelected = option == firstDayOfWeekPreference,
                        onClick = {
                            onFirstDayOfWeekPreferenceChange(option)
                            showFirstDayOfWeekOptions = false
                        }
                    )
                }

                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_close),
                    onClick = { showFirstDayOfWeekOptions = false },
                    modifier = Modifier.fillMaxWidth()
                        .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                )
            }
        }
    }

    pastEventsMarkToConfirm?.let { markToConfirm ->
        ConfirmPastEventsMarkDialog(
            markToConfirm = markToConfirm,
            onDismiss = { pastEventsMarkToConfirm = null },
            onConfirm = {
                pastEventsMarkToConfirm = null
                onMarkPastEvents(markToConfirm.markAsDone)
            }
        )
    }
}

private fun todayAtMinuteOfDay(minuteOfDay: Int): Long {
    val timeZone = TimeZone.currentSystemDefault()
    return Clock.System.todayIn(timeZone)
        .atTime(hour = minuteOfDay / 60, minute = minuteOfDay % 60)
        .toInstant(timeZone)
        .toEpochMilliseconds()
}

private class PastEventsMarkToConfirm(val markAsDone: Boolean, val count: Int)

@Composable
private fun ConfirmPastEventsMarkDialog(
    markToConfirm: PastEventsMarkToConfirm,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val question = if (markToConfirm.markAsDone) {
        Res.plurals.calendar_mark_past_events_done_question
    } else {
        Res.plurals.calendar_mark_past_events_not_done_question
    }
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = pluralStringResource(question, markToConfirm.count, markToConfirm.count)
    ) {
        Text(
            text = stringResource(Res.string.calendar_past_events_repeating_note),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(if (markToConfirm.markAsDone) Res.string.calendar_mark_as_done else Res.string.calendar_mark_as_not_done),
                onClick = onConfirm,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CalendarViewModeRow(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 17.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )

        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
            )
        }
    }
}

@Composable
private fun FirstDayOfWeekStackedRow(selectedLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SettingsRowIcon(icon = painterResource(Res.drawable.calendar))

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.settings_first_day_of_week),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = selectedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            painter = painterResource(Res.drawable.chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f),
            modifier = Modifier.size(18.dp)
        )
    }
}
