// The calendar's settings panel that slides in from the right.
package com.emberr.presentation.calendar

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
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
import androidx.compose.runtime.derivedStateOf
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
import kotlin.math.roundToInt
import com.emberr.presentation.calendar.itemeditor.formatDuration
import com.emberr.presentation.calendar.reminders.DefaultReminderRows
import com.emberr.presentation.settings.components.label
import com.emberr.data.local.room.entity.SpaceEntity
import com.emberr.domain.model.NewItemDefaults
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.FirstDayOfWeekPreference
import com.emberr.presentation.settings.components.SettingsChoice
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsChoiceRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsRowIcon
import com.emberr.presentation.settings.components.SettingsToggleRow
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.shared.components.reminders.MinimalTimePickerDialog
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.input.KmpBackHandler
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.layout.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.presentation.shared.components.visuals.orHighContrastLine
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.bell
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.calendar_birthday_reminders
import emberr.shared.generated.resources.calendar_birthdays
import emberr.shared.generated.resources.calendar_default_duration
import emberr.shared.generated.resources.calendar_default_reminders
import emberr.shared.generated.resources.calendar_general
import emberr.shared.generated.resources.calendar_location_suggestions
import emberr.shared.generated.resources.calendar_reminder_time
import emberr.shared.generated.resources.calendar_views
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.map_pin
import emberr.shared.generated.resources.settings_first_day_of_week
import emberr.shared.generated.resources.x
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import org.jetbrains.compose.resources.pluralStringResource
import emberr.shared.generated.resources.calendar_mark_as_done
import emberr.shared.generated.resources.calendar_mark_as_not_done
import emberr.shared.generated.resources.calendar_mark_past_events_done
import emberr.shared.generated.resources.calendar_mark_past_tasks_done_question
import emberr.shared.generated.resources.calendar_mark_past_events_not_done
import emberr.shared.generated.resources.calendar_mark_past_tasks_not_done_question
import emberr.shared.generated.resources.calendar_no_past_tasks_to_change
import emberr.shared.generated.resources.calendar_past_tasks
import emberr.shared.generated.resources.calendar_past_tasks_repeating_note
import emberr.shared.generated.resources.check_square
import emberr.shared.generated.resources.undo_circle
import emberr.shared.generated.resources.common_cancel

private val DefaultDurationChoicesInMinutes = listOf(15, 30, 45, 60, 90, 120)

private val DesktopPanelShape = RoundedCornerShape(18.dp)
private val DesktopPanelEdgePadding = 16.dp
private val DesktopPanelVerticalPadding = 12.dp
private val DesktopPanelMaxWidth = 380.dp
private val AndroidPanelShape = RoundedCornerShape(22.dp)
private val AndroidPanelEdgePadding = 12.dp
private val AndroidPanelEndPadding = 6.dp
private val AndroidPanelMaxWidth = 340.dp
private val PanelSwipeCloseDistance = 80.dp
private const val PanelWidthFraction = 0.9f
private const val PanelScrimAlpha = 0.25f
private const val DesktopLightCardTintAlpha = 0.05f
private val PanelContentHorizontalPadding = 8.dp
private val PanelHeaderBlurHeight = 90.dp
private val PanelHeaderGradientHeight = 110.dp

@Composable
fun CalendarSettingsPanel(
    title: String,
    isOpen: Boolean,
    onClose: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    KmpBackHandler(enabled = isOpen, onBack = onClose)

    val swipeOffsetPx = remember { Animatable(0f) }
    val panelColor = when {
        isDesktopPlatform || LocalAppIsDark.current -> MaterialTheme.colorScheme.surface
        else -> MaterialTheme.colorScheme.background
    }

    LaunchedEffect(isOpen) {
        if (isOpen) swipeOffsetPx.snapTo(0f)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val panelWidth = minOf(maxWidth * PanelWidthFraction, if (isDesktopPlatform) DesktopPanelMaxWidth else AndroidPanelMaxWidth)

        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = PanelScrimAlpha))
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
                    .then(if (isDesktopPlatform) Modifier.desktopFloatingPanel(hazeState, panelColor) else Modifier.androidPanel(panelColor))
                    .width(panelWidth)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
                    .then(if (isDesktopPlatform) Modifier else Modifier.swipeRightToClose(swipeOffsetPx, onClose))
            ) {
                val panelHazeState = remember { HazeState() }
                val panelScrollState = rememberScrollState()
                val isPanelScrolled by remember { derivedStateOf { panelScrollState.value > 0 } }
                var headerHeightPx by remember { mutableFloatStateOf(0f) }
                val headerHeight = with(LocalDensity.current) { headerHeightPx.toDp() }
                val headerBlurStyle = EmberrBlur.Regular.copy(
                    backgroundColor = panelColor,
                    tints = listOf(HazeTint(panelColor.copy(alpha = EmberrBlur.ChromeTintAlpha))),
                    fallbackTint = HazeTint(panelColor)
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(state = panelHazeState)
                        .verticalScroll(panelScrollState)
                        .padding(horizontal = PanelContentHorizontalPadding)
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
                        showsBackgroundOnDesktop = true,
                        topEdgeFadeAlpha = if (isDesktopPlatform && !isPanelScrolled) 0f else 1f,
                        topEdgeColor = panelColor,
                        topEdgeBlurHeight = PanelHeaderBlurHeight,
                        topEdgeGradientHeight = PanelHeaderGradientHeight,
                        flatFadeHeight = headerHeight + 4.dp,
                        hazeState = panelHazeState,
                        hazeStyle = headerBlurStyle,
                        applyStatusBarPadding = false,
                        contentPadding = topHeaderBarPadding(
                            top = 16.dp,
                            horizontal = PanelContentHorizontalPadding + 16.dp,
                            bottom = 8.dp
                        ),
                        actions = {
                            val closeLabel = stringResource(Res.string.common_close)
                            TopBarIconButton(
                                icon = painterResource(Res.drawable.x),
                                contentDescription = closeLabel,
                                bgColor = Color.Transparent,
                                tint = MaterialTheme.colorScheme.primary,
                                hazeState = panelHazeState,
                                hazeStyle = EmberrBlur.Regular,
                                shadowElevation = EmberrShadowElevation.None,
                                tooltip = closeLabel,
                                onClick = onClose
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun Modifier.swipeRightToClose(swipeOffsetPx: Animatable<Float, AnimationVector1D>, onClose: () -> Unit): Modifier {
    val coroutineScope = rememberCoroutineScope()
    val swipeCloseDistancePx = with(LocalDensity.current) { PanelSwipeCloseDistance.toPx() }
    return draggable(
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
}

@Composable
private fun Modifier.androidPanel(panelColor: Color): Modifier =
    padding(start = AndroidPanelEdgePadding, top = AndroidPanelEdgePadding, bottom = AndroidPanelEdgePadding, end = AndroidPanelEndPadding)
        .emberrBorder(AndroidPanelShape)
        .clip(AndroidPanelShape)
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

/** Every calendar setting in groups: views, categories, general, default reminders, past tasks and birthdays. */
@Composable
fun CalendarSettingsContent(
    firstDayOfWeekPreference: FirstDayOfWeekPreference,
    onFirstDayOfWeekPreferenceChange: (FirstDayOfWeekPreference) -> Unit,
    areLocationSuggestionsOn: Boolean,
    onLocationSuggestionsOnChange: (Boolean) -> Unit,
    countPastTasksToMark: suspend (markAsDone: Boolean) -> Int?,
    onMarkPastTasks: (markAsDone: Boolean) -> Unit,
    categories: List<CalendarCategory>,
    onAddCategory: (name: String, colorHex: String) -> Unit,
    onUpdateCategory: (id: String, name: String, colorHex: String) -> Unit,
    onDeleteCategory: (id: String) -> Unit,
    countItemsInCategory: suspend (id: String?) -> Int?,
    onDeleteCategoryAndItems: (id: String) -> Unit,
    onClearItemsInCategory: (id: String?) -> Unit,
    countTasksToConvertInCategory: suspend (id: String) -> Int?,
    onConvertTasksInCategory: (id: String) -> Unit,
    hiddenCategoryVisibilityKeys: Set<String>,
    onToggleCategoryVisibility: (visibilityKey: String) -> Unit,
    spaces: List<SpaceEntity>,
    areBirthdayRemindersOn: Boolean,
    onBirthdayRemindersOnChange: (Boolean) -> Unit,
    birthdayReminderMinuteOfDay: Int,
    onBirthdayReminderTimeChange: (hour: Int, minute: Int) -> Unit,
    newItemDefaults: NewItemDefaults,
    onDefaultDurationChange: (durationMinutes: Int) -> Unit,
    onDefaultTimedRemindersChange: (minutesBefore: List<Int>) -> Unit,
    onDefaultAllDayRemindersChange: (minutesBefore: List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    viewMode: CalendarViewMode? = null,
    onViewModeChange: (CalendarViewMode) -> Unit = {}
) {
    var showFirstDayOfWeekOptions by remember { mutableStateOf(false) }
    var showBirthdayReminderTimePicker by remember { mutableStateOf(false) }
    var pastTasksMarkToConfirm by remember { mutableStateOf<PastTasksMarkToConfirm?>(null) }
    val noPastTasksToChange = stringResource(Res.string.calendar_no_past_tasks_to_change)
    val coroutineScope = rememberCoroutineScope()
    val askToMarkPastTasks: (Boolean) -> Unit = { markAsDone ->
        coroutineScope.launch {
            val count = countPastTasksToMark(markAsDone) ?: return@launch
            if (count == 0) showNativeToast(noPastTasksToChange) else pastTasksMarkToConfirm = PastTasksMarkToConfirm(markAsDone, count)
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
            countItemsInCategory = countItemsInCategory,
            onDeleteCategoryAndItems = onDeleteCategoryAndItems,
            onClearItemsInCategory = onClearItemsInCategory,
            countTasksToConvertInCategory = countTasksToConvertInCategory,
            onConvertTasksInCategory = onConvertTasksInCategory,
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
            SettingsDivider()
            DefaultDurationRow(
                durationMinutes = newItemDefaults.durationMinutes,
                onDurationChange = onDefaultDurationChange
            )
        }

        SettingsGroup(title = stringResource(Res.string.calendar_default_reminders), cardColor = cardColor) {
            DefaultReminderRows(
                newItemDefaults = newItemDefaults,
                onTimedRemindersChange = onDefaultTimedRemindersChange,
                onAllDayRemindersChange = onDefaultAllDayRemindersChange
            )
        }

        SettingsGroup(title = stringResource(Res.string.calendar_past_tasks), cardColor = cardColor) {
            SettingsActionRow(
                icon = painterResource(Res.drawable.check_square),
                title = stringResource(Res.string.calendar_mark_past_events_done),
                onClick = { askToMarkPastTasks(true) }
            )
            SettingsDivider()
            SettingsActionRow(
                icon = painterResource(Res.drawable.undo_circle),
                title = stringResource(Res.string.calendar_mark_past_events_not_done),
                onClick = { askToMarkPastTasks(false) }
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
            Column(modifier = Modifier.fillMaxWidth()) {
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

    pastTasksMarkToConfirm?.let { markToConfirm ->
        ConfirmPastTasksMarkDialog(
            markToConfirm = markToConfirm,
            onDismiss = { pastTasksMarkToConfirm = null },
            onConfirm = {
                pastTasksMarkToConfirm = null
                onMarkPastTasks(markToConfirm.markAsDone)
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

private class PastTasksMarkToConfirm(val markAsDone: Boolean, val count: Int)

@Composable
private fun ConfirmPastTasksMarkDialog(
    markToConfirm: PastTasksMarkToConfirm,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val question = if (markToConfirm.markAsDone) {
        Res.plurals.calendar_mark_past_tasks_done_question
    } else {
        Res.plurals.calendar_mark_past_tasks_not_done_question
    }
    EmberrAlertDialog(
        onDismissRequest = onDismiss,
        title = pluralStringResource(question, markToConfirm.count, markToConfirm.count)
    ) {
        Text(
            text = stringResource(Res.string.calendar_past_tasks_repeating_note),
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

/** The row that chooses how long new events and to-dos last. */
@Composable
private fun DefaultDurationRow(durationMinutes: Int, onDurationChange: (durationMinutes: Int) -> Unit) {
    SettingsChoiceRow(
        icon = painterResource(Res.drawable.clock_circle),
        title = stringResource(Res.string.calendar_default_duration),
        value = formatDuration(durationMinutes),
        choices = DefaultDurationChoicesInMinutes.map { choiceMinutes ->
            SettingsChoice(label = formatDuration(choiceMinutes), isSelected = choiceMinutes == durationMinutes) {
                onDurationChange(choiceMinutes)
            }
        }
    )
}
