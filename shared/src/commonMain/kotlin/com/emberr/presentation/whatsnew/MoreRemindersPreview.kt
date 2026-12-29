// The What's New preview where a to-do gets several reminders, and its notification finishes it.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.MINUTES_BEFORE_WHEN_IT_STARTS
import com.emberr.domain.util.time.MINUTES_PER_HOUR
import com.emberr.presentation.calendar.itemeditor.CategoryChoiceRow
import com.emberr.presentation.calendar.itemeditor.DateAndAllDayRows
import com.emberr.presentation.calendar.itemeditor.DetailFields
import com.emberr.presentation.calendar.itemeditor.ItemEditorState
import com.emberr.presentation.calendar.itemeditor.ItemGroupDivider
import com.emberr.presentation.calendar.itemeditor.ItemSheetLayout
import com.emberr.presentation.calendar.itemeditor.ItemTimeEditor
import com.emberr.presentation.calendar.itemeditor.ItemTitleStyle
import com.emberr.presentation.calendar.itemeditor.PeopleChoiceRow
import com.emberr.presentation.calendar.itemeditor.RepeatChoiceRow
import com.emberr.presentation.calendar.itemeditor.toEpochMillis
import com.emberr.presentation.calendar.reminders.ItemReminderChoiceRow
import com.emberr.presentation.calendar.reminders.ReminderMenuContent
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.whatsnew.shared.UPDATE_PREVIEW_POINTER_MOVE_MILLIS
import com.emberr.presentation.whatsnew.shared.UpdatePreviewBehindMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewNote
import com.emberr.presentation.whatsnew.shared.UpdatePreviewPointerPosition
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewSheet
import com.emberr.presentation.whatsnew.shared.UpdatePreviewShortPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTapPoint
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTodo
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.moveTo
import com.emberr.presentation.whatsnew.shared.pauseUpdatePreview
import com.emberr.presentation.whatsnew.shared.updatePreviewMenuDroppedFrom
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.whatsnew_preview_events_plants
import emberr.shared.generated.resources.whatsnew_preview_inbox_bank
import emberr.shared.generated.resources.whatsnew_preview_priorities_gift
import emberr.shared.generated.resources.whatsnew_preview_weekend_title
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

private const val REMINDER_ROW_TARGET = "reminder_row"
private const val REMINDER_MENU_TARGET = "reminder_menu"
private const val DONE_BUTTON_TARGET = "done_button"
private const val TODO_HOUR = 9
private const val MENU_ROWS_TALL = 7.15f
private const val TEN_MINUTES_MENU_ROW = 2
private const val ONE_HOUR_MENU_ROW = 4
private const val TEN_MINUTES = 10
private val MenuShiftFromRow = 30.dp
private val PointerRestX = 300.dp
private val PointerRestY = 470.dp

/** How far down the reminder menu the middle of a row is. */
private fun menuRowYShare(rowIndex: Int): Float = (rowIndex + 0.5f) / MENU_ROWS_TALL

/** Loops the to-do: two more reminders are ticked, the sheet closes, and the notification arrives; Done on it ticks the to-do. */
@Composable
internal fun MoreRemindersPreview(notificationHasButtons: Boolean) {
    val contentAlpha = remember { Animatable(0f) }
    val pointer = remember { UpdatePreviewPointerPosition() }
    val blurSource = remember { HazeState() }
    val targets = remember { UpdatePreviewTargets() }
    var isPointerShown by remember { mutableStateOf(false) }
    var isSheetShown by remember { mutableStateOf(true) }
    var isMenuShown by remember { mutableStateOf(false) }
    var isNotificationShown by remember { mutableStateOf(false) }
    var isTodoDone by remember { mutableStateOf(false) }
    var reminders by remember { mutableStateOf(listOf(MINUTES_BEFORE_WHEN_IT_STARTS)) }

    // Replays the preview steps while the page is on screen.
    LaunchedEffect(notificationHasButtons) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                isSheetShown = true
                isMenuShown = false
                isNotificationShown = false
                isTodoDone = false
                reminders = listOf(MINUTES_BEFORE_WHEN_IT_STARTS)
                pointer.snapTo(PointerRestX, PointerRestY)
            },
            steps = {
                pauseUpdatePreview(UpdatePreviewLongPause)
                isPointerShown = true
                pointer.moveTo(targets.pointIn(REMINDER_ROW_TARGET))
                pauseUpdatePreview(UpdatePreviewShortPause)
                isMenuShown = true
                pauseUpdatePreview(UpdatePreviewStepPause)
                pointer.moveTo(targets.pointIn(REMINDER_MENU_TARGET, yShare = menuRowYShare(TEN_MINUTES_MENU_ROW)))
                pauseUpdatePreview(UpdatePreviewShortPause)
                reminders = reminders + TEN_MINUTES
                pauseUpdatePreview(UpdatePreviewShortPause)
                pointer.moveTo(targets.pointIn(REMINDER_MENU_TARGET, yShare = menuRowYShare(ONE_HOUR_MENU_ROW)))
                pauseUpdatePreview(UpdatePreviewShortPause)
                reminders = reminders + MINUTES_PER_HOUR
                pauseUpdatePreview(UpdatePreviewStepPause)
                isPointerShown = false
                isMenuShown = false
                pauseUpdatePreview(UpdatePreviewLongPause)
                isSheetShown = false
                pauseUpdatePreview(UpdatePreviewStepPause)
                isNotificationShown = true
                if (notificationHasButtons) {
                    pauseUpdatePreview(UpdatePreviewLongPause)
                    isPointerShown = true
                    pointer.moveTo(targets.pointIn(DONE_BUTTON_TARGET))
                    pauseUpdatePreview(UpdatePreviewShortPause)
                    isNotificationShown = false
                    isTodoDone = true
                    pauseUpdatePreview(UpdatePreviewShortPause)
                    pointer.moveTo(PointerRestX, PointerRestY, UPDATE_PREVIEW_POINTER_MOVE_MILLIS)
                    isPointerShown = false
                }
            }
        )
    }

    val noteTitle = stringResource(Res.string.whatsnew_preview_weekend_title)
    val state = sampleEditorState(reminders)
    UpdatePreviewFrame {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            UpdatePreviewBehindMenu(blurSource) {
                UpdatePreviewNote(title = noteTitle) {
                    UpdatePreviewTodo(
                        CheckboxBlock(id = "plants", text = state.name, isChecked = isTodoDone, reminderTimestamp = state.toEpochMillis())
                    )
                    UpdatePreviewTodo(CheckboxBlock(id = "gift", text = stringResource(Res.string.whatsnew_preview_priorities_gift)))
                    UpdatePreviewTodo(CheckboxBlock(id = "bank", text = stringResource(Res.string.whatsnew_preview_inbox_bank)))
                }
                UpdatePreviewSheet(isShown = isSheetShown) {
                    SampleItemEditor(state = state, reminderRowModifier = targets.targetModifier(REMINDER_ROW_TARGET))
                }
            }
            ReminderMenu(isShown = isMenuShown, blurSource = blurSource, pickedReminders = reminders, targets = targets)
            ReminderNotification(
                isShown = isNotificationShown,
                title = noteTitle,
                text = state.name,
                hasButtons = notificationHasButtons,
                doneButtonModifier = targets.targetModifier(DONE_BUTTON_TARGET)
            )
            UpdatePreviewTapPoint(position = pointer, isShown = isPointerShown)
        }
    }
}

/** The to-do as its sheet edits it: today at nine, with the reminders picked so far. */
@Composable
private fun sampleEditorState(reminders: List<Int>): ItemEditorState = ItemEditorState(
    original = null,
    name = stringResource(Res.string.whatsnew_preview_events_plants),
    date = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
    hour = TODO_HOUR,
    minute = 0,
    categoryId = null,
    reminderMinutesBefore = reminders
)

/** The app's own event and to-do fields, in the order its sheet has them. */
@Composable
private fun SampleItemEditor(state: ItemEditorState, reminderRowModifier: Modifier) {
    ItemSheetLayout(
        isTask = true,
        onDelete = {},
        title = {
            Text(
                text = state.name,
                style = ItemTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
        },
        buttons = {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = {}, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = {}, modifier = Modifier.weight(1f))
        }
    ) {
        ItemTimeEditor(
            state = state,
            canEditDate = true,
            onDateChange = {},
            onTimeChange = { _, _ -> },
            onDurationChange = {},
            onAllDayChange = {}
        )
        Column {
            DateAndAllDayRows(state = state, canEditDate = true, onDateChange = {}, onAllDayChange = {})
            ItemGroupDivider()
            RepeatChoiceRow(state = state, isEnabled = true, onRecurrenceChange = {})
            Box(modifier = reminderRowModifier) {
                ItemReminderChoiceRow(state = state, onRemindersChange = {}, onTimeChange = { _, _ -> })
            }
            CategoryChoiceRow(categoryId = null, categories = emptyList(), onCategoryChange = {})
            PeopleChoiceRow(
                personNoteIds = emptyList(),
                shownPeople = emptyList(),
                people = emptyList(),
                onPeopleChange = {},
                onCreatePerson = {}
            )
            ItemGroupDivider()
            DetailFields(
                state = state,
                onUrlChange = {},
                onLocationChange = {},
                onLocationChosen = { _, _ -> },
                onDescriptionChange = {},
                onSubmit = {}
            )
        }
    }
}

/** The app's own reminder menu, opened from the reminder row. */
@Composable
private fun BoxScope.ReminderMenu(isShown: Boolean, blurSource: HazeState, pickedReminders: List<Int>, targets: UpdatePreviewTargets) {
    val rowTop = targets.topLeftOf(REMINDER_ROW_TARGET)
    val rowBottom = targets.bottomLeftOf(REMINDER_ROW_TARGET)
    UpdatePreviewMenu(
        isShown = isShown,
        blurSource = blurSource,
        modifier = Modifier
            .updatePreviewMenuDroppedFrom(anchorX = rowTop.x + MenuShiftFromRow, belowY = rowBottom.y, aboveY = rowTop.y)
            .then(targets.targetModifier(REMINDER_MENU_TARGET))
    ) {
        ReminderMenuContent(
            pickedMinutesBefore = pickedReminders,
            allDay = null,
            addedMinutesBefore = emptySet(),
            onRemindersChange = {},
            onAddCustom = {}
        )
    }
}
