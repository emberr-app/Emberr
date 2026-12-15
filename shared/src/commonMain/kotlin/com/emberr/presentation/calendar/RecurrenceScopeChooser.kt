@file:OptIn(ExperimentalMaterial3Api::class)

package com.emberr.presentation.calendar

import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.RecurrenceEditScope
import emberr.shared.generated.resources.calendar_scope_all_events
import emberr.shared.generated.resources.calendar_scope_all_tasks
import emberr.shared.generated.resources.calendar_scope_all_future_events
import emberr.shared.generated.resources.calendar_scope_all_future_tasks
import emberr.shared.generated.resources.calendar_scope_all_past_events
import emberr.shared.generated.resources.calendar_scope_all_past_tasks
import emberr.shared.generated.resources.calendar_scope_this_event
import emberr.shared.generated.resources.calendar_scope_this_task
import emberr.shared.generated.resources.calendar_which_events
import emberr.shared.generated.resources.calendar_which_tasks
import emberr.shared.generated.resources.common_close
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource
import androidx.compose.material3.ExperimentalMaterial3Api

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

/** The sheet that asks whether a change applies to this occurrence, future ones, past ones or all of them, worded for an event or a task. */
@Composable
fun RecurrenceScopeChooser(
    isTask: Boolean,
    onDismiss: () -> Unit,
    onScopeSelected: (RecurrenceEditScope) -> Unit
) {
    val title = if (isTask) Res.string.calendar_which_tasks else Res.string.calendar_which_events
    val thisOccurrenceLabel = if (isTask) Res.string.calendar_scope_this_task else Res.string.calendar_scope_this_event
    val allFutureLabel = if (isTask) Res.string.calendar_scope_all_future_tasks else Res.string.calendar_scope_all_future_events
    val allPastLabel = if (isTask) Res.string.calendar_scope_all_past_tasks else Res.string.calendar_scope_all_past_events
    val allLabel = if (isTask) Res.string.calendar_scope_all_tasks else Res.string.calendar_scope_all_events
    EmberrBottomSheet(expanded = true, onDismiss = onDismiss, title = stringResource(title)) { closeAnd ->
        CompositionLocalProvider(
            LocalIndication provides NoRippleIndicationNodeFactory,
            LocalRippleConfiguration provides null
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SheetOptionRow(stringResource(thisOccurrenceLabel)) { closeAnd { onScopeSelected(RecurrenceEditScope.THIS_OCCURRENCE) } }
                SheetOptionRow(stringResource(allFutureLabel)) { closeAnd { onScopeSelected(RecurrenceEditScope.ALL_FUTURE_OCCURRENCES) } }
                SheetOptionRow(stringResource(allPastLabel)) { closeAnd { onScopeSelected(RecurrenceEditScope.ALL_PAST_OCCURRENCES) } }
                SheetOptionRow(stringResource(allLabel)) { closeAnd { onScopeSelected(RecurrenceEditScope.ALL_OCCURRENCES) } }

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
