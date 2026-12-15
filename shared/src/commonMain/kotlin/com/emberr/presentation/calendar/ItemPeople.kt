package com.emberr.presentation.calendar

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.people.MorePeopleAvatar
import com.emberr.presentation.shared.components.people.PersonAvatar
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.people.PersonPill
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_with
import org.jetbrains.compose.resources.stringResource

internal val CalendarItemChipAvatarSize = 16.dp
private val CalendarItemChipAvatarOverlap = 5.dp
private val CalendarItemChipAvatarRingWidth = 1.5.dp
private const val MaxAvatarsOnCalendarItemChip = 3

internal fun peopleShownOnItem(personNoteIds: List<String>, peopleById: Map<String, PersonOption>): List<PersonOption> =
    personNoteIds.mapNotNull { personNoteId -> peopleById[personNoteId] }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ItemPeopleRow(
    people: List<PersonOption>,
    onRemovePerson: ((personNoteId: String) -> Unit)?,
    onOpenPerson: (personNoteId: String) -> Unit
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(Res.string.calendar_with),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier.align(Alignment.CenterVertically).padding(end = 2.dp)
        )
        people.forEach { person ->
            PersonPill(
                person = person,
                onOpen = { onOpenPerson(person.id) },
                onRemove = onRemovePerson?.let { removePerson -> { removePerson(person.id) } }
            )
        }
    }
}

@Composable
internal fun CalendarItemChipAvatars(people: List<PersonOption>, ringColor: Color) {
    val ringModifier = Modifier.border(CalendarItemChipAvatarRingWidth, ringColor, CircleShape)
    Row(horizontalArrangement = Arrangement.spacedBy(-CalendarItemChipAvatarOverlap)) {
        people.take(MaxAvatarsOnCalendarItemChip).forEach { person ->
            PersonAvatar(
                personNoteId = person.id,
                name = person.name,
                icon = person.icon,
                photoPath = person.photoPath,
                size = CalendarItemChipAvatarSize,
                modifier = ringModifier
            )
        }
        if (people.size > MaxAvatarsOnCalendarItemChip) {
            MorePeopleAvatar(hiddenCount = people.size - MaxAvatarsOnCalendarItemChip, size = CalendarItemChipAvatarSize, modifier = ringModifier)
        }
    }
}
