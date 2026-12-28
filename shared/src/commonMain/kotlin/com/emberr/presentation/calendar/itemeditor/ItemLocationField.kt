// The event location field: typed text, map links, and the place search menu on desktop or sheet on phone.
package com.emberr.presentation.calendar.itemeditor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.location.CalendarLocationSuggestions
import com.emberr.domain.location.LocationChoice
import com.emberr.domain.location.MapLinkReader
import com.emberr.domain.location.SHORTEST_ONLINE_PLACE_SEARCH
import com.emberr.domain.model.PlaceCoordinates
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrSearchTextField
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowInnerPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuRowOuterPadding
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuSectionHeading
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.LocalEmberrSheetHeaderSpace
import com.emberr.presentation.shared.components.sheets.ReportSheetContentScrolled
import com.emberr.presentation.shared.components.visuals.SelectedOptionBackground
import com.emberr.presentation.shared.components.visuals.rememberShimmerProgress
import com.emberr.presentation.shared.components.visuals.shimmer
import com.emberr.presentation.shared.components.visuals.shimmerColorsOf
import com.emberr.presentation.shared.fullKeyboardHeightPx
import com.emberr.presentation.shared.heightWhileKeyboardMoves
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add_a_location
import emberr.shared.generated.resources.calendar_could_not_search_places
import emberr.shared.generated.resources.calendar_no_places_match
import emberr.shared.generated.resources.calendar_openstreetmap_attribution
import emberr.shared.generated.resources.calendar_place_results
import emberr.shared.generated.resources.calendar_recent_places
import emberr.shared.generated.resources.calendar_search_places
import emberr.shared.generated.resources.calendar_search_places_hint
import emberr.shared.generated.resources.calendar_search_places_placeholder
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.map_pin
import emberr.shared.generated.resources.search
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private const val TYPING_PAUSE_MILLIS = 400L
private const val OPEN_STREET_MAP_COPYRIGHT_ADDRESS = "https://www.openstreetmap.org/copyright"
private const val KEYBOARD_CLOSE_WAIT_MILLIS = 400L
private const val SKELETON_ROWS = 4
private val LocationSearchButtonPadding = 4.dp
private val LocationSearchIconSize = 16.dp
private const val LOCATION_SEARCH_ICON_ALPHA = 0.6f
private val DesktopSearchWidth = 360.dp
private val DesktopResultsHeight = 320.dp
private val PhoneResultsMinHeight = 280.dp
private val PhoneResultsMaxHeight = 460.dp
private val PhoneSearchFieldSpace = 78.dp
private val ResultRowShape = RoundedCornerShape(8.dp)
private val PhoneResultRowPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
private val SkeletonLineShape = RoundedCornerShape(4.dp)

/** The location row: a text field that also reads pasted map links, with a place search button when online search is on. */
@Composable
internal fun ItemLocationField(
    value: String,
    onValueChange: (String) -> Unit,
    onChoicePicked: (text: String, coordinates: PlaceCoordinates?) -> Unit,
    onSubmit: () -> Unit
) {
    val locationSuggestions = koinInject<CalendarLocationSuggestions>()
    val isOnlineSearchOn by locationSuggestions.isOnlineSearchOnFlow.collectAsState(initial = locationSuggestions.isOnlineSearchOn())
    val latestOnChoicePicked by rememberUpdatedState(onChoicePicked)
    var isSearchOpen by remember { mutableStateOf(false) }
    var typedText by remember { mutableStateOf<String?>(null) }

    // After typing pauses, turns a pasted map link into a place with its name and coordinates.
    LaunchedEffect(typedText) {
        val text = typedText ?: return@LaunchedEffect
        if (MapLinkReader.read(text) == null) return@LaunchedEffect
        delay(TYPING_PAUSE_MILLIS)
        locationSuggestions.choiceFromMapLink(text)?.let { choice -> latestOnChoicePicked(choice.text, choice.coordinates) }
    }

    /** Closes the phone search and saves the picked place. */
    fun pick(choice: LocationChoice) {
        isSearchOpen = false
        latestOnChoicePicked(choice.text, choice.coordinates)
    }

    ItemIconRow(leading = { ItemRowIcon(Res.drawable.map_pin) }) {
        EmberrTextField(
            value = value,
            onValueChange = { text ->
                typedText = text
                onValueChange(text)
            },
            placeholder = stringResource(Res.string.calendar_add_a_location),
            hasBackground = false,
            modifier = Modifier.weight(1f),
            onSubmit = onSubmit
        )
        if (isOnlineSearchOn && isDesktopPlatform) {
            EmberrDesktopSubmenu(
                opensOnHover = false,
                menuWidthEstimate = DesktopSearchWidth,
                anchor = { openSearch, _ -> LocationSearchButton(onClick = openSearch) }
            ) { isOpen, closeSearch ->
                EmberrDesktopMenu(
                    expanded = isOpen,
                    onDismissRequest = closeSearch,
                    modifier = Modifier.width(DesktopSearchWidth)
                ) {
                    DesktopLocationSearch(
                        locationSuggestions = locationSuggestions,
                        onPick = { choice ->
                            closeSearch()
                            pick(choice)
                        },
                        onClose = closeSearch
                    )
                }
            }
        } else if (isOnlineSearchOn) {
            LocationSearchButton(onClick = { isSearchOpen = true })
        }
    }

    if (!isDesktopPlatform) {
        PhoneLocationSearchSheet(
            expanded = isSearchOpen,
            locationSuggestions = locationSuggestions,
            onPick = ::pick,
            onDismiss = { isSearchOpen = false }
        )
    }
}

/** The small search icon that opens the place search, level with the chevrons of the other rows. */
@Composable
private fun LocationSearchButton(onClick: () -> Unit) {
    val label = stringResource(Res.string.calendar_search_places)
    IconTooltip(text = label) {
        Icon(
            painter = painterResource(Res.drawable.search),
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = LOCATION_SEARCH_ICON_ALPHA),
            modifier = Modifier
                .offset(x = LocationSearchButtonPadding)
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .padding(LocationSearchButtonPadding)
                .size(LocationSearchIconSize)
        )
    }
}

/** What the place search shows: the choices, whether it is loading, and whether online results came back or failed. */
@Stable
internal class LocationSearchState {
    var choices by mutableStateOf<List<LocationChoice>?>(null)
    var isLoading by mutableStateOf(false)
    var hasOnlineChoices by mutableStateOf(false)
    var couldNotSearchOnline by mutableStateOf(false)
}

/** Searches recent places, and online places for longer queries after typing pauses, as the query changes. */
@Composable
private fun rememberLocationSearch(query: String, locationSuggestions: CalendarLocationSuggestions): LocationSearchState {
    val state = remember { LocationSearchState() }
    // Reruns the search for each new query, cancelling the one still waiting or loading.
    LaunchedEffect(query) {
        val trimmedQuery = query.trim()
        if (trimmedQuery.length < SHORTEST_ONLINE_PLACE_SEARCH) {
            state.isLoading = false
            state.hasOnlineChoices = false
            state.couldNotSearchOnline = false
            state.choices = locationSuggestions.recentChoices(trimmedQuery)
            return@LaunchedEffect
        }
        state.isLoading = true
        delay(TYPING_PAUSE_MILLIS)
        val recentChoices = locationSuggestions.recentChoices(trimmedQuery)
        val foundOnline = locationSuggestions.onlineChoices(trimmedQuery)
        val onlineChoices = foundOnline.orEmpty()
            .filter { online -> recentChoices.none { recent -> recent.text.equals(online.text, ignoreCase = true) } }
        state.choices = recentChoices + onlineChoices
        state.hasOnlineChoices = onlineChoices.isNotEmpty()
        state.couldNotSearchOnline = foundOnline == null
        state.isLoading = false
    }
    return state
}

/** The desktop place search menu: a search field with arrow-key and Enter picking, above a fixed-height results list. */
@Composable
private fun DesktopLocationSearch(
    locationSuggestions: CalendarLocationSuggestions,
    onPick: (LocationChoice) -> Unit,
    onClose: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var highlightedIndex by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val searchState = rememberLocationSearch(query, locationSuggestions)
    val visibleChoices = if (searchState.isLoading) emptyList() else searchState.choices.orEmpty()

    // Puts the cursor in the search field when the menu opens.
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    // Moves the keyboard highlight back to the first result whenever the results change.
    LaunchedEffect(searchState.choices) { highlightedIndex = 0 }

    Column {
        EmberrTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = stringResource(Res.string.calendar_search_places_placeholder),
            modifier = Modifier
                .padding(EmberrDesktopMenuFieldPadding)
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionDown -> {
                            if (visibleChoices.isNotEmpty()) highlightedIndex = (highlightedIndex + 1) % visibleChoices.size
                            true
                        }
                        Key.DirectionUp -> {
                            if (visibleChoices.isNotEmpty()) {
                                highlightedIndex = (highlightedIndex - 1 + visibleChoices.size) % visibleChoices.size
                            }
                            true
                        }
                        Key.Enter, Key.NumPadEnter -> {
                            visibleChoices.getOrNull(highlightedIndex)?.let(onPick)
                            true
                        }
                        Key.Escape -> {
                            onClose()
                            true
                        }
                        else -> false
                    }
                }
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(DesktopResultsHeight)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = if (!searchState.isLoading && searchState.choices.isNullOrEmpty()) Arrangement.Center else Arrangement.Top
        ) {
            LocationSearchResults(
                query = query,
                searchState = searchState,
                highlightedIndex = highlightedIndex,
                onHighlight = { highlightedIndex = it },
                onPick = onPick
            )
        }
    }
}

/** The phone place search sheet: results above a search field that sits over the keyboard. */
@Composable
private fun PhoneLocationSearchSheet(
    expanded: Boolean,
    locationSuggestions: CalendarLocationSuggestions,
    onPick: (LocationChoice) -> Unit,
    onDismiss: () -> Unit
) {
    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(Res.string.calendar_search_places),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { closeAnd ->
        var query by remember { mutableStateOf("") }
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val coroutineScope = rememberCoroutineScope()
        val currentKeyboardHeight by rememberUpdatedState(WindowInsets.ime.getBottom(LocalDensity.current))
        val searchState = rememberLocationSearch(query, locationSuggestions)
        var hasPicked by remember { mutableStateOf(false) }

        /** Picks the place once, after hiding the keyboard, so the sheet closes without jumping. */
        fun pickAfterKeyboardCloses(choice: LocationChoice) {
            if (hasPicked) return
            hasPicked = true
            // Waits briefly for the keyboard to finish closing, then closes the sheet and picks.
            coroutineScope.launch {
                focusManager.clearFocus()
                keyboardController?.hide()
                withTimeoutOrNull(KEYBOARD_CLOSE_WAIT_MILLIS) {
                    snapshotFlow { currentKeyboardHeight }.first { it == 0 }
                }
                closeAnd { onPick(choice) }
            }
        }

        val resultsHazeState = remember { HazeState() }
        val density = LocalDensity.current
        val fullKeyboardHeight = fullKeyboardHeightPx()
        val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
        val resultsScrollState = rememberScrollState()
        val showsMessage = !searchState.isLoading && searchState.choices.isNullOrEmpty()
        ReportSheetContentScrolled(resultsScrollState)

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val resultsMaxHeight = with(density) {
                heightWhileKeyboardMoves(PhoneResultsMaxHeight + sheetHeaderHeight, maxHeight, currentKeyboardHeight.toDp(), fullKeyboardHeight.toDp())
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = (PhoneResultsMinHeight + sheetHeaderHeight).coerceAtMost(resultsMaxHeight), max = resultsMaxHeight)
                    .hazeSource(resultsHazeState)
                    .verticalScroll(resultsScrollState)
                    .padding(start = 12.dp, end = 12.dp, top = sheetHeaderHeight + 8.dp, bottom = PhoneSearchFieldSpace)
                    .navigationBarsPadding(),
                verticalArrangement = if (showsMessage) Arrangement.Center else Arrangement.spacedBy(4.dp)
            ) {
                LocationSearchResults(
                    query = query,
                    searchState = searchState,
                    highlightedIndex = -1,
                    onHighlight = {},
                    onPick = ::pickAfterKeyboardCloses
                )
            }
            EmberrSearchTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(Res.string.calendar_search_places_placeholder),
                hazeState = resultsHazeState,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onSubmit = { focusManager.clearFocus() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            )
        }
    }
}

/** The results area: loading rows, a message when there is nothing, or the titled list of places. */
@Composable
internal fun LocationSearchResults(
    query: String,
    searchState: LocationSearchState,
    highlightedIndex: Int,
    onHighlight: (Int) -> Unit,
    onPick: (LocationChoice) -> Unit
) {
    val trimmedQuery = query.trim()
    val isOnlineSearch = trimmedQuery.length >= SHORTEST_ONLINE_PLACE_SEARCH
    val choices = searchState.choices
    when {
        searchState.isLoading -> {
            LocationSearchHeader(stringResource(Res.string.calendar_place_results))
            LocationSearchSkeleton()
        }
        choices.isNullOrEmpty() -> LocationSearchMessage(
            if (searchState.couldNotSearchOnline) {
                stringResource(Res.string.calendar_could_not_search_places)
            } else if (isOnlineSearch) {
                stringResource(Res.string.calendar_no_places_match, trimmedQuery)
            } else {
                stringResource(Res.string.calendar_search_places_hint)
            }
        )
        else -> {
            LocationSearchHeader(
                stringResource(if (isOnlineSearch) Res.string.calendar_place_results else Res.string.calendar_recent_places)
            )
            choices.forEachIndexed { index, choice ->
                LocationResultRow(
                    choice = choice,
                    isHighlighted = index == highlightedIndex,
                    onHover = { onHighlight(index) },
                    onClick = { onPick(choice) }
                )
            }
            if (searchState.hasOnlineChoices) OpenStreetMapAttribution()
        }
    }
}

/** The OpenStreetMap credit under online results, which opens its copyright page. */
@Composable
private fun OpenStreetMapAttribution() {
    val uriHandler = LocalUriHandler.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(Res.string.calendar_openstreetmap_attribution),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
            textAlign = TextAlign.Center,
            textDecoration = if (isHovered || isPressed) TextDecoration.Underline else null,
            modifier = Modifier
                .hoverable(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null) {
                    try {
                        uriHandler.openUri(OPEN_STREET_MAP_COPYRIGHT_ADDRESS)
                    } catch (_: Exception) {
                    }
                }
        )
    }
}

/** The small title above the results: the shared desktop menu heading, or the phone's own. */
@Composable
private fun LocationSearchHeader(text: String) {
    if (isDesktopPlatform) {
        EmberrDesktopMenuSectionHeading(text)
        return
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
    )
}

/** A centered faded line: the search hint, no matches, or could not search. */
@Composable
private fun LocationSearchMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)
    )
}

/** One place: a clock for recent places or a pin for found ones, with its name and address. */
@Composable
private fun LocationResultRow(
    choice: LocationChoice,
    isHighlighted: Boolean,
    onHover: () -> Unit,
    onClick: () -> Unit
) {
    val hoverSource = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    // Moves the keyboard highlight to the row the mouse is over.
    LaunchedEffect(isHovered) { if (isHovered) onHover() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isDesktopPlatform) Modifier.padding(EmberrDesktopMenuRowOuterPadding) else Modifier)
            .clip(ResultRowShape)
            .background(if (isHighlighted) SelectedOptionBackground else Color.Transparent)
            .hoverable(hoverSource)
            .clickable(onClick = onClick)
            .padding(resultRowInnerPadding()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(if (choice.isRecent) Res.drawable.clock_circle else Res.drawable.map_pin),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = choice.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (choice.address.isNotEmpty()) {
                Text(
                    text = choice.address,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Shimmering stand-in rows while the search loads. */
@Composable
private fun LocationSearchSkeleton() {
    val progress = rememberShimmerProgress()
    val textColor = MaterialTheme.colorScheme.onSurface
    val shimmerColors = shimmerColorsOf(textColor.copy(alpha = 0.06f), textColor)
    repeat(SKELETON_ROWS) { index ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isDesktopPlatform) Modifier.padding(EmberrDesktopMenuRowOuterPadding) else Modifier)
                .padding(resultRowInnerPadding()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .shimmer(progress, shimmerColors, itemIndex = index)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(14.dp)
                        .clip(SkeletonLineShape)
                        .shimmer(progress, shimmerColors, itemIndex = index)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.4f)
                        .height(10.dp)
                        .clip(SkeletonLineShape)
                        .shimmer(progress, shimmerColors, itemIndex = index)
                )
            }
        }
    }
}

/** The space inside a result row: the shared desktop menu row padding, or the phone's roomier padding. */
private fun resultRowInnerPadding(): PaddingValues =
    if (isDesktopPlatform) EmberrDesktopMenuRowInnerPadding else PhoneResultRowPadding
