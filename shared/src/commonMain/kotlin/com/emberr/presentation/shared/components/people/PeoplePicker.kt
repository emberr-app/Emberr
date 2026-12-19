// The people picker (a desktop menu or a phone sheet with search and Create) and the person pills it adds.
package com.emberr.presentation.shared.components.people

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.people.PeopleRepository
import com.emberr.domain.people.personDisplayName
import com.emberr.domain.util.system.showNativeToast
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.controls.EmberrSearchTextField
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.desktopMenuTextPadding
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.LocalEmberrSheetHeaderSpace
import com.emberr.presentation.shared.components.sheets.ReportSheetContentScrolled
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.fullKeyboardHeightPx
import com.emberr.presentation.shared.heightWhileKeyboardMoves
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.check
import emberr.shared.generated.resources.components_people_add_people
import emberr.shared.generated.resources.components_people_create_failed
import emberr.shared.generated.resources.components_people_create_named
import emberr.shared.generated.resources.components_people_remove
import emberr.shared.generated.resources.components_people_remove_named
import emberr.shared.generated.resources.components_people_search_placeholder
import emberr.shared.generated.resources.components_people_selected
import emberr.shared.generated.resources.components_people_type_name_hint
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.x
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val PeoplePickerDesktopWidth = 280.dp
private val PeoplePickerListMaxHeight = 460.dp
private val PeoplePickerListMinHeight = 280.dp
private val PhoneSearchFieldSpace = 78.dp
private val PeoplePickerRowShape = RoundedCornerShape(10.dp)
private val PeoplePickerAvatarSize = 24.dp
private val PersonPillAvatarSize = 20.dp
private val PhonePickerRowMinHeight = 48.dp
private val PhonePickerRowVerticalPadding = 8.dp
private val PhoneHintVerticalPadding = 10.dp
private val PickerSmallIconSize = 16.dp
private val PickedCheckStartGap = 8.dp

/** A person the picker can show: their note id, name, icon and photo. */
data class PersonOption(
    val id: String,
    val name: String,
    val icon: String? = null,
    val photoPath: String? = null
)

/** The person's trimmed name, or "Untitled" when it is blank. */
fun PersonOption.displayName(): String = personDisplayName(name)

private val LocalPeopleToPick = staticCompositionLocalOf<State<List<PersonOption>?>?> { null }

/** Watches the saved people and turns them into picker options; null until the first load. */
@Composable
private fun collectPeopleToPick(): State<List<PersonOption>?> {
    val peopleRepository = koinInject<PeopleRepository>()
    return remember(peopleRepository) {
        peopleRepository.observePeople().map { personNotes ->
            personNotes.map { person -> PersonOption(id = person.noteId, name = person.title, icon = person.icon, photoPath = person.coverImagePath) }
        }
    }.collectAsState(initial = null)
}

/** Loads the people once for everything inside, so many pickers don't each watch the database. */
@Composable
fun ProvidePeopleToPick(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPeopleToPick provides collectPeopleToPick(), content = content)
}

/** The people to pick from, taken from ProvidePeopleToPick when there is one, else loaded here. */
@Composable
fun rememberPeopleToPick(): List<PersonOption>? {
    val providedPeople = LocalPeopleToPick.current
    if (providedPeople != null) return providedPeople.value
    return collectPeopleToPick().value
}

/** A function that saves a new person by name and hands back their note id, with a toast if saving fails. */
@Composable
fun rememberPersonCreator(): (name: String, onCreated: (personNoteId: String) -> Unit) -> Unit {
    val peopleRepository = koinInject<PeopleRepository>()
    val coroutineScope = rememberCoroutineScope()
    return remember(peopleRepository, coroutineScope) {
        { name, onCreated ->
            // Saves the new person off the main thread and reports back when done.
            coroutineScope.launch {
                try {
                    onCreated(peopleRepository.createPerson(name))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    e.printStackTrace()
                    showNativeToast(getString(Res.string.components_people_create_failed))
                }
            }
        }
    }
}

/** Picks people for an item: a desktop menu or a phone sheet with search, check marks and Create from the typed name. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeoplePicker(
    personNoteIds: List<String>,
    people: List<PersonOption>,
    onPeopleChange: (List<String>) -> Unit,
    onCreatePerson: (name: String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchText by remember { mutableStateOf("") }
    val query = searchText.trim()
    val matchingPeople = people.filter { person -> query.isEmpty() || person.name.contains(query, ignoreCase = true) }
    val canCreatePerson = query.isNotEmpty() && people.none { person -> person.name.trim().equals(query, ignoreCase = true) }

    /** Adds or removes the person and clears the search. */
    fun togglePerson(personNoteId: String) {
        onPeopleChange(if (personNoteId in personNoteIds) personNoteIds - personNoteId else personNoteIds + personNoteId)
        searchText = ""
    }

    /** Makes a new person from the typed name and clears the search. */
    fun createPersonFromSearch() {
        onCreatePerson(query)
        searchText = ""
    }

    /** On Enter: creates the typed person if they're new, else picks the first match. */
    fun submitSearch() {
        when {
            canCreatePerson -> createPersonFromSearch()
            matchingPeople.isNotEmpty() -> togglePerson(matchingPeople.first().id)
        }
    }

    val peopleRows = @Composable {
        matchingPeople.forEach { person ->
            PeoplePickerRow(
                person = person,
                isSelected = person.id in personNoteIds,
                onClick = { togglePerson(person.id) }
            )
        }

        if (canCreatePerson) {
            CreatePersonRow(name = query, onClick = { createPersonFromSearch() })
        }

        if (matchingPeople.isEmpty() && !canCreatePerson) {
            Text(
                text = stringResource(Res.string.components_people_type_name_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = if (isDesktopPlatform) {
                    Modifier.desktopMenuTextPadding()
                } else {
                    Modifier.padding(vertical = PhoneHintVerticalPadding)
                }
            )
        }
    }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = true,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(PeoplePickerDesktopWidth)
        ) {
            val searchFocusRequester = remember { FocusRequester() }
            EmberrTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = stringResource(Res.string.components_people_search_placeholder),
                modifier = Modifier.padding(EmberrDesktopMenuFieldPadding).focusRequester(searchFocusRequester).fillMaxWidth(),
                onSubmit = { submitSearch() }
            )
            peopleRows()
            // Puts the cursor in the search field when the menu opens.
            LaunchedEffect(Unit) {
                runCatching { searchFocusRequester.requestFocus() }
            }
        }
        return
    }

    EmberrBottomSheet(
        expanded = true,
        onDismiss = onDismiss,
        title = stringResource(Res.string.components_people_add_people),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { _ ->
        val listHazeState = remember { HazeState() }
        val density = LocalDensity.current
        val keyboardHeightNow = WindowInsets.ime.getBottom(density)
        val fullKeyboardHeight = fullKeyboardHeightPx()
        val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
        val listScrollState = rememberScrollState()
        ReportSheetContentScrolled(listScrollState)
        CompositionLocalProvider(
            LocalIndication provides NoRippleIndicationNodeFactory,
            LocalRippleConfiguration provides null
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val listMaxHeight = with(density) {
                    heightWhileKeyboardMoves(PeoplePickerListMaxHeight + sheetHeaderHeight, maxHeight, keyboardHeightNow.toDp(), fullKeyboardHeight.toDp())
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = (PeoplePickerListMinHeight + sheetHeaderHeight).coerceAtMost(listMaxHeight), max = listMaxHeight)
                        .hazeSource(listHazeState)
                        .verticalScroll(listScrollState)
                        .padding(start = 20.dp, end = 20.dp, top = sheetHeaderHeight + 8.dp, bottom = PhoneSearchFieldSpace)
                        .navigationBarsPadding()
                ) {
                    peopleRows()
                }
                EmberrSearchTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = stringResource(Res.string.components_people_search_placeholder),
                    hazeState = listHazeState,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    onSubmit = { submitSearch() },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                        .hidesEditorToolbarWhileFocused()
                )
            }
        }
    }
}

/** One person to pick, with a check when picked: the shared desktop menu row, or the phone's own row. */
@Composable
private fun PeoplePickerRow(person: PersonOption, isSelected: Boolean, onClick: () -> Unit) {
    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(
            label = person.displayName(),
            onClick = onClick,
            icon = { PeoplePickerAvatar(person) },
            trailing = if (isSelected) ({ PickedPersonCheck() }) else null
        )
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PhonePickerRowMinHeight)
            .clip(PeoplePickerRowShape)
            .clickable(onClick = onClick)
            .padding(vertical = PhonePickerRowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PeoplePickerAvatar(person)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = person.displayName(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            PickedPersonCheck(modifier = Modifier.padding(start = PickedCheckStartGap))
        }
    }
}

/** The person's avatar at the picker's row size. */
@Composable
private fun PeoplePickerAvatar(person: PersonOption) {
    PersonAvatar(personNoteId = person.id, name = person.name, icon = person.icon, photoPath = person.photoPath, size = PeoplePickerAvatarSize)
}

/** The check at the end of a picked person's row. */
@Composable
private fun PickedPersonCheck(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(Res.drawable.check),
        contentDescription = stringResource(Res.string.components_people_selected),
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.size(PickerSmallIconSize)
    )
}

/** The row that makes a new person from the typed name: the shared desktop menu row, or the phone's own row. */
@Composable
private fun CreatePersonRow(name: String, onClick: () -> Unit) {
    val label = stringResource(Res.string.components_people_create_named, name)
    if (isDesktopPlatform) {
        EmberrDesktopMenuOption(label = label, onClick = onClick, icon = { CreatePersonIcon() })
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PhonePickerRowMinHeight)
            .clip(PeoplePickerRowShape)
            .clickable(onClick = onClick)
            .padding(vertical = PhonePickerRowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CreatePersonIcon()
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

/** A plus in a box the size of an avatar, so it lines up with the people above it. */
@Composable
private fun CreatePersonIcon() {
    Box(modifier = Modifier.size(PeoplePickerAvatarSize), contentAlignment = Alignment.Center) {
        Icon(
            painter = painterResource(Res.drawable.plus),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(PickerSmallIconSize)
        )
    }
}

/** A round chip with the person's avatar and name that opens them, plus an optional remove button. */
@Composable
fun PersonPill(person: PersonOption, onOpen: () -> Unit, onRemove: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .emberrBorder(CircleShape)
            .clickable(onClick = onOpen)
            .padding(start = 3.dp, top = 3.dp, bottom = 3.dp, end = if (onRemove != null) 3.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PersonAvatar(personNoteId = person.id, name = person.name, icon = person.icon, photoPath = person.photoPath, size = PersonPillAvatarSize)
        Text(
            text = person.displayName(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (onRemove != null) {
            IconTooltip(text = stringResource(Res.string.components_people_remove)) {
                Icon(
                    painter = painterResource(Res.drawable.x),
                    contentDescription = stringResource(Res.string.components_people_remove_named, person.displayName()),
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onRemove)
                        .padding(3.dp)
                        .size(14.dp)
                )
            }
        }
    }
}
