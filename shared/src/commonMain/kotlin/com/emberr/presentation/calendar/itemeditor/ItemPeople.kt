// The people linked to an event or to-do: their row in the sheet and their small photos on calendar cards.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.people.MorePeopleAvatar
import com.emberr.presentation.shared.components.people.PersonAvatar
import com.emberr.presentation.shared.components.people.PersonOption
import com.emberr.presentation.shared.components.people.displayName
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_people
import emberr.shared.generated.resources.user2
import org.jetbrains.compose.resources.stringResource

internal val CalendarItemChipAvatarSize = 16.dp
private val CalendarItemChipAvatarOverlap = 5.dp
private val CalendarItemChipAvatarRingWidth = 1.5.dp
private const val MaxAvatarsOnCalendarItemChip = 3
private val PersonRowAvatarSize = 20.dp
private val PersonRowSpacing = 10.dp
private val PersonNameGap = 8.dp

/** Finds the people linked to an item, leaving out the ones that no longer exist. */
internal fun peopleShownOnItem(personNoteIds: List<String>, peopleById: Map<String, PersonOption>): List<PersonOption> =
    personNoteIds.mapNotNull { personNoteId -> peopleById[personNoteId] }

/** The read-only row that lists the people linked to an item, each opening that person. */
@Composable
internal fun ItemPeopleRow(people: List<PersonOption>, onOpenPerson: (personNoteId: String) -> Unit) {
    ItemIconRow(
        iconDescription = stringResource(Res.string.calendar_people),
        leading = { ItemRowIcon(Res.drawable.user2) }
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PersonRowSpacing)) {
            people.forEach { person ->
                Row(
                    modifier = Modifier.clickable { onOpenPerson(person.id) },
                    horizontalArrangement = Arrangement.spacedBy(PersonNameGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PersonAvatar(
                        personNoteId = person.id,
                        name = person.name,
                        icon = person.icon,
                        photoPath = person.photoPath,
                        size = PersonRowAvatarSize
                    )
                    Text(
                        text = person.displayName(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** The small overlapping photos of an item's people on its calendar card, with a count for the ones that don't fit. */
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
