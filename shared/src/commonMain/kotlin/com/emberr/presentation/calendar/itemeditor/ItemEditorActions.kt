// The changes a person can make to the fields of the event and to-do sheet.
package com.emberr.presentation.calendar.itemeditor

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.model.RecurrenceRule
import kotlinx.datetime.LocalDate

/** One function per field of the sheet, bundled so the sheet's composables pass a single parameter along. */
class ItemEditorActions(
    val onNameChange: (String) -> Unit,
    val onDateChange: (LocalDate) -> Unit,
    val onTimeChange: (hour: Int, minute: Int) -> Unit,
    val onDurationChange: (minutes: Int) -> Unit,
    val onCategoryChange: (String?) -> Unit,
    val onUrlChange: (String) -> Unit,
    val onDescriptionChange: (String) -> Unit,
    val onLocationChange: (String) -> Unit,
    val onLocationChosen: (text: String, coordinates: PlaceCoordinates?) -> Unit,
    val onRecurrenceChange: (RecurrenceRule?) -> Unit,
    val onAllDayChange: (AllDaySpan?) -> Unit,
    val onRemindersChange: (minutesBefore: List<Int>) -> Unit,
    val onPeopleChange: (List<String>) -> Unit,
    val onCreatePerson: (name: String) -> Unit
)
