package com.emberr.presentation.settings.data.importer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emberr.domain.importer.ics.CalendarImportResult
import com.emberr.presentation.shared.components.dialogs.EmberrAlertDialog
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import com.emberr.presentation.shared.components.controls.EmberrCheckboxOption
import com.emberr.presentation.shared.components.controls.EmberrChoiceRow
import com.emberr.presentation.shared.components.controls.EmberrTextField
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.components_select_all
import emberr.shared.generated.resources.import_calendar
import emberr.shared.generated.resources.import_calendar_added_events
import emberr.shared.generated.resources.import_calendar_all_calendars
import emberr.shared.generated.resources.import_calendar_bring_back_deleted
import emberr.shared.generated.resources.import_calendar_calendar_count
import emberr.shared.generated.resources.import_calendar_calendars_to_import
import emberr.shared.generated.resources.import_calendar_cannot_read
import emberr.shared.generated.resources.import_calendar_download
import emberr.shared.generated.resources.import_calendar_download_failed
import emberr.shared.generated.resources.import_calendar_category_line
import emberr.shared.generated.resources.import_calendar_choose_different_file
import emberr.shared.generated.resources.import_calendar_choose_file
import emberr.shared.generated.resources.import_calendar_choose_file_hint
import emberr.shared.generated.resources.import_calendar_event_count
import emberr.shared.generated.resources.import_calendar_failed
import emberr.shared.generated.resources.import_calendar_finished
import emberr.shared.generated.resources.import_calendar_free_busy_message
import emberr.shared.generated.resources.import_calendar_free_busy_secret_address
import emberr.shared.generated.resources.import_calendar_free_busy_title
import emberr.shared.generated.resources.import_calendar_import_anyway
import emberr.shared.generated.resources.import_calendar_importing
import emberr.shared.generated.resources.import_calendar_kept_deleted_events
import emberr.shared.generated.resources.import_calendar_link_placeholder
import emberr.shared.generated.resources.import_calendar_no_calendars_checked
import emberr.shared.generated.resources.import_calendar_no_connection
import emberr.shared.generated.resources.import_calendar_no_events
import emberr.shared.generated.resources.import_calendar_not_a_calendar
import emberr.shared.generated.resources.import_calendar_not_a_link
import emberr.shared.generated.resources.import_calendar_reading
import emberr.shared.generated.resources.import_calendar_some_calendars
import emberr.shared.generated.resources.import_calendar_subtitle
import emberr.shared.generated.resources.import_calendar_too_large
import emberr.shared.generated.resources.import_calendar_updated_events
import emberr.shared.generated.resources.import_nothing_added
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun CalendarImportSheet(
    pickedCalendarState: PickedCalendarState,
    importProgress: CalendarImportProgress,
    onFilePicked: (String) -> Unit,
    onLinkEntered: (String) -> Unit,
    onImportClick: (checkedCalendarIndexes: Set<Int>) -> Unit,
    onBringBackDeletedClick: () -> Unit,
    onDismiss: () -> Unit
) {
    val openFilePicker = rememberCalendarFilePicker(onFilePicked)

    EmberrBottomSheet(
        expanded = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.import_calendar),
        subtitle = stringResource(Res.string.import_calendar_subtitle),
        contentHorizontalPadding = 0.dp,
        isDismissible = importProgress != CalendarImportProgress.Importing
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            when (importProgress) {
                CalendarImportProgress.NotStarted -> CalendarChoices(
                    pickedCalendarState = pickedCalendarState,
                    onChooseFileClick = openFilePicker,
                    onFileDropped = onFilePicked,
                    onLinkEntered = onLinkEntered,
                    onImportClick = onImportClick,
                    onCloseClick = onDismiss
                )
                CalendarImportProgress.Importing -> ImportWorkingMessage(stringResource(Res.string.import_calendar_importing))
                is CalendarImportProgress.Finished -> CalendarImportFinishedMessage(
                    result = importProgress.result,
                    onBringBackDeletedClick = onBringBackDeletedClick,
                    onDoneClick = onDismiss
                )
                CalendarImportProgress.Failed -> ImportOutcomeMessage(
                    title = stringResource(Res.string.import_calendar_failed),
                    detailLines = listOf(stringResource(Res.string.import_nothing_added)),
                    errorLine = null,
                    onDoneClick = onDismiss
                )
            }
        }
    }
}

@Composable
private fun CalendarChoices(
    pickedCalendarState: PickedCalendarState,
    onChooseFileClick: () -> Unit,
    onFileDropped: (String) -> Unit,
    onLinkEntered: (String) -> Unit,
    onImportClick: (checkedCalendarIndexes: Set<Int>) -> Unit,
    onCloseClick: () -> Unit
) {
    var link by remember { mutableStateOf("") }
    val readyCalendars = (pickedCalendarState as? PickedCalendarState.Ready)?.calendars.orEmpty()
    var checkedCalendarIndexes by remember(pickedCalendarState) { mutableStateOf(readyCalendars.indices.toSet()) }
    val canDownload = link.isNotBlank() && pickedCalendarState != PickedCalendarState.Reading
    val downloadLink = { if (canDownload) onLinkEntered(link.trim()) }

    ImportChooseBox(
        isClickable = pickedCalendarState != PickedCalendarState.Reading,
        onClick = onChooseFileClick,
        onFilesDropped = { droppedPaths -> droppedPaths.firstOrNull()?.let(onFileDropped) },
        modifier = Modifier.padding(horizontal = ImportSheetContentPadding)
    ) {
        when (pickedCalendarState) {
            PickedCalendarState.NothingPicked -> ImportChoosePrompt(
                title = stringResource(Res.string.import_calendar_choose_file),
                hint = stringResource(Res.string.import_calendar_choose_file_hint)
            )
            PickedCalendarState.Reading -> ImportReadingMessage(stringResource(Res.string.import_calendar_reading))
            is PickedCalendarState.CouldNotRead -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ImportFadedLine(text = calendarReadProblemText(pickedCalendarState.problem))
                ImportFadedLine(text = importChooseAgainHint())
            }
            is PickedCalendarState.Ready -> {
                val onlyCalendar = readyCalendars.singleOrNull()
                val totalEventCount = readyCalendars.sumOf { it.eventCount }
                ImportPickedSummary(
                    pickedLabel = pickedCalendarState.pickedName,
                    countsLine = if (onlyCalendar != null) {
                        pluralStringResource(Res.plurals.import_calendar_event_count, totalEventCount, totalEventCount)
                    } else {
                        pluralStringResource(Res.plurals.import_calendar_calendar_count, readyCalendars.size, readyCalendars.size)
                    },
                    extraLines = listOf(
                        if (onlyCalendar != null) {
                            stringResource(Res.string.import_calendar_category_line, onlyCalendar.categoryName)
                        } else {
                            pluralStringResource(Res.plurals.import_calendar_event_count, totalEventCount, totalEventCount)
                        }
                    ),
                    changeHint = stringResource(Res.string.import_calendar_choose_different_file)
                )
            }
        }
    }

    if (readyCalendars.size > 1) {
        Column(modifier = Modifier.padding(top = 16.dp)) {
            EmberrChoiceRow(
                label = stringResource(Res.string.import_calendar_calendars_to_import),
                value = checkedCalendarsLabel(totalCount = readyCalendars.size, checkedCount = checkedCalendarIndexes.size),
                icon = Res.drawable.calendar
            ) {
                val allIndexes = readyCalendars.indices.toSet()
                EmberrCheckboxOption(
                    label = stringResource(Res.string.components_select_all),
                    isChecked = checkedCalendarIndexes == allIndexes,
                    onClick = { checkedCalendarIndexes = if (checkedCalendarIndexes == allIndexes) emptySet() else allIndexes }
                )
                readyCalendars.forEachIndexed { index, calendar ->
                    EmberrCheckboxOption(
                        label = calendar.categoryName,
                        isChecked = index in checkedCalendarIndexes,
                        onClick = {
                            checkedCalendarIndexes = if (index in checkedCalendarIndexes) checkedCalendarIndexes - index else checkedCalendarIndexes + index
                        }
                    )
                }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = ImportSheetContentPadding, end = ImportSheetContentPadding, top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EmberrTextField(
            value = link,
            onValueChange = { link = it },
            placeholder = stringResource(Res.string.import_calendar_link_placeholder),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            modifier = Modifier.weight(1f),
            onSubmit = downloadLink
        )
        EmberrButtonSecondary(
            text = stringResource(Res.string.import_calendar_download),
            onClick = downloadLink,
            enabled = canDownload
        )
    }

    val checkedFreeBusyCalendars = readyCalendars.filterIndexed { index, calendar ->
        index in checkedCalendarIndexes && calendar.freeBusyEventTitle != null
    }
    val freeBusyEventTitle = checkedFreeBusyCalendars.firstNotNullOfOrNull { it.freeBusyEventTitle }
    var isFreeBusyWarningShown by remember { mutableStateOf(false) }

    ImportStartButtons(
        isImportEnabled = pickedCalendarState is PickedCalendarState.Ready && checkedCalendarIndexes.isNotEmpty(),
        onImportClick = {
            if (freeBusyEventTitle != null) {
                isFreeBusyWarningShown = true
            } else {
                onImportClick(checkedCalendarIndexes)
            }
        },
        onCloseClick = onCloseClick
    )

    if (isFreeBusyWarningShown && freeBusyEventTitle != null) {
        FreeBusyWarningDialog(
            eventCount = checkedFreeBusyCalendars.sumOf { it.eventCount },
            eventTitle = freeBusyEventTitle,
            onCancel = { isFreeBusyWarningShown = false },
            onImportAnyway = {
                isFreeBusyWarningShown = false
                onImportClick(checkedCalendarIndexes)
            }
        )
    }
}

@Composable
private fun FreeBusyWarningDialog(eventCount: Int, eventTitle: String, onCancel: () -> Unit, onImportAnyway: () -> Unit) {
    EmberrAlertDialog(
        onDismissRequest = onCancel,
        title = stringResource(Res.string.import_calendar_free_busy_title)
    ) {
        Text(
            text = pluralStringResource(Res.plurals.import_calendar_free_busy_message, eventCount, eventCount, eventTitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(Res.string.import_calendar_free_busy_secret_address),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EmberrButtonSecondary(
                text = stringResource(Res.string.common_cancel),
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            )
            EmberrButtonPrimary(
                text = stringResource(Res.string.import_calendar_import_anyway),
                onClick = onImportAnyway,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun checkedCalendarsLabel(totalCount: Int, checkedCount: Int): String = when (checkedCount) {
    0 -> stringResource(Res.string.import_calendar_no_calendars_checked)
    totalCount -> pluralStringResource(Res.plurals.import_calendar_all_calendars, totalCount, totalCount)
    else -> pluralStringResource(Res.plurals.import_calendar_some_calendars, totalCount, checkedCount, totalCount)
}

@Composable
private fun calendarReadProblemText(problem: CalendarReadProblem): String = stringResource(
    when (problem) {
        CalendarReadProblem.NOT_A_CALENDAR -> Res.string.import_calendar_not_a_calendar
        CalendarReadProblem.NO_EVENTS -> Res.string.import_calendar_no_events
        CalendarReadProblem.TOO_LARGE -> Res.string.import_calendar_too_large
        CalendarReadProblem.UNREADABLE -> Res.string.import_calendar_cannot_read
        CalendarReadProblem.NOT_A_LINK -> Res.string.import_calendar_not_a_link
        CalendarReadProblem.NO_CONNECTION -> Res.string.import_calendar_no_connection
        CalendarReadProblem.DOWNLOAD_FAILED -> Res.string.import_calendar_download_failed
    }
)

@Composable
private fun CalendarImportFinishedMessage(result: CalendarImportResult, onBringBackDeletedClick: () -> Unit, onDoneClick: () -> Unit) {
    val detailLines = buildList {
        if (result.addedCount > 0) add(pluralStringResource(Res.plurals.import_calendar_added_events, result.addedCount, result.addedCount))
        if (result.updatedCount > 0) add(pluralStringResource(Res.plurals.import_calendar_updated_events, result.updatedCount, result.updatedCount))
        if (result.keptDeletedCount > 0) {
            add(pluralStringResource(Res.plurals.import_calendar_kept_deleted_events, result.keptDeletedCount, result.keptDeletedCount))
        }
    }
    ImportOutcomeMessage(
        title = stringResource(Res.string.import_calendar_finished),
        detailLines = detailLines,
        errorLine = null,
        onDoneClick = onDoneClick,
        extraButton = if (result.keptDeletedCount > 0) {
            {
                EmberrButtonSecondary(
                    text = stringResource(Res.string.import_calendar_bring_back_deleted),
                    onClick = onBringBackDeletedClick,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        } else {
            null
        }
    )
}
