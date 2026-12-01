package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.emberr.domain.location.LocationChoice
import com.emberr.domain.location.SHORTEST_ONLINE_PLACE_SEARCH
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.presentation.calendar.EventDetailRow
import com.emberr.presentation.calendar.EventEditorChip
import com.emberr.presentation.calendar.LocationSearchResults
import com.emberr.presentation.calendar.LocationSearchState
import com.emberr.presentation.calendar.formatDuration
import com.emberr.presentation.calendar.formatRecurrenceSummary
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrButtonSecondary
import com.emberr.presentation.shared.components.EmberrSearchTextField
import com.emberr.presentation.shared.components.EmberrTextField
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.presentation.shared.components.orHighContrastLine
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_add_a_location
import emberr.shared.generated.resources.calendar_all_day
import emberr.shared.generated.resources.calendar_day
import emberr.shared.generated.resources.calendar_edit
import emberr.shared.generated.resources.calendar_search_places
import emberr.shared.generated.resources.calendar_search_places_placeholder
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.common_cancel
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.common_save
import emberr.shared.generated.resources.map_pin
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.whatsnew_preview_calendar_event_title
import emberr.shared.generated.resources.whatsnew_preview_calendar_place_one_address
import emberr.shared.generated.resources.whatsnew_preview_calendar_place_one_name
import emberr.shared.generated.resources.whatsnew_preview_calendar_place_three_address
import emberr.shared.generated.resources.whatsnew_preview_calendar_place_three_name
import emberr.shared.generated.resources.whatsnew_preview_calendar_place_two_address
import emberr.shared.generated.resources.whatsnew_preview_calendar_place_two_name
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

private val DesktopEventCardShape = RoundedCornerShape(22.dp)
private val PhoneEventSheetShape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
private val DesktopSearchMenuShape = RoundedCornerShape(18.dp)
private val DesktopEventCardWidth = 420.dp
private val DesktopSearchMenuWidth = 340.dp
private val DesktopSearchResultsHeight = 270.dp
private val PreviewEditorSpacing = 20.dp
private val SearchMenuGrowsFromTopStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
private val TypingDelay = 180.milliseconds
private const val EVENT_START_HOUR = 19
private const val EVENT_DURATION_MINUTES = 60
private const val TYPED_QUERY_LENGTH = 5
private const val DAYS_IN_A_WEEK = 7

private class PreviewEventDetails(
    val title: String,
    val dateAndTimeLine: AnnotatedString,
    val durationLabel: String,
    val repeatLabel: String,
    val location: String
)

private fun secondSameWeekdayOfThisMonth(): LocalDate {
    val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
    val secondWeekDay = (today.day - 1) % DAYS_IN_A_WEEK + 1 + DAYS_IN_A_WEEK
    return LocalDate(today.year, today.month, secondWeekDay)
}

@Composable
internal fun CalendarUpdatePreview() {
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val eventDate = remember { secondSameWeekdayOfThisMonth() }
    val placeChoices = listOf(
        previewPlaceChoice(Res.string.whatsnew_preview_calendar_place_one_name, Res.string.whatsnew_preview_calendar_place_one_address),
        previewPlaceChoice(Res.string.whatsnew_preview_calendar_place_two_name, Res.string.whatsnew_preview_calendar_place_two_address),
        previewPlaceChoice(Res.string.whatsnew_preview_calendar_place_three_name, Res.string.whatsnew_preview_calendar_place_three_address)
    )
    val typedQuery = placeChoices.first().name.take(TYPED_QUERY_LENGTH)
    val searchState = remember { LocationSearchState() }
    var query by remember { mutableStateOf("") }
    var isSearchOpen by remember { mutableStateOf(false) }
    var highlightedIndex by remember { mutableIntStateOf(if (isDesktopPlatform) 0 else -1) }
    var pickedLocation by remember { mutableStateOf("") }
    var repeatsOnWeekday by remember { mutableStateOf(false) }
    var isSaved by remember { mutableStateOf(false) }
    var isLocationUnderlined by remember { mutableStateOf(false) }

    LaunchedEffect(placeChoices) {
        while (true) {
            query = ""
            searchState.choices = null
            searchState.isLoading = false
            searchState.hasOnlineChoices = false
            highlightedIndex = if (isDesktopPlatform) 0 else -1
            pickedLocation = ""
            repeatsOnWeekday = false
            isSaved = false
            isLocationUnderlined = false
            delay(1100.milliseconds)
            isSearchOpen = true
            delay(700.milliseconds)
            typedQuery.forEach { character ->
                query += character
                if (query.length >= SHORTEST_ONLINE_PLACE_SEARCH) searchState.isLoading = true
                delay(TypingDelay)
            }
            delay(800.milliseconds)
            searchState.choices = placeChoices
            searchState.hasOnlineChoices = true
            searchState.isLoading = false
            delay(1300.milliseconds)
            highlightedIndex = 0
            delay(300.milliseconds)
            isSearchOpen = false
            pickedLocation = placeChoices.first().text
            delay(1000.milliseconds)
            repeatsOnWeekday = true
            delay(1400.milliseconds)
            isSaved = true
            delay(1000.milliseconds)
            isLocationUnderlined = true
            delay(2200.milliseconds)
        }
    }

    val monthlyRule = RecurrenceRule(frequency = RecurrenceFrequency.MONTHLY)
    val weekdayRule = RecurrenceRule(frequency = RecurrenceFrequency.MONTHLY, monthlyKind = MonthlyRepeatKind.WEEKDAY_POSITION)
    val eventDetails = PreviewEventDetails(
        title = stringResource(Res.string.whatsnew_preview_calendar_event_title),
        dateAndTimeLine = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(formatDate(eventDate, DateTextStyle.FULL_WEEKDAY_SHORT_MONTH_DAY))
            }
            append(", ${formatTimeOfDay(EVENT_START_HOUR, 0, usesTwentyFourHourClock)} – ")
            append(formatTimeOfDay(EVENT_START_HOUR + 1, 0, usesTwentyFourHourClock))
        },
        durationLabel = formatDuration(EVENT_DURATION_MINUTES),
        repeatLabel = formatRecurrenceSummary(if (repeatsOnWeekday) weekdayRule else monthlyRule, eventDate),
        location = pickedLocation
    )

    UpdatePreviewFrame {
        Box(modifier = Modifier.fillMaxSize().focusProperties { canFocus = false }) {
            if (isDesktopPlatform) {
                DesktopCalendarScene(
                    eventDetails = eventDetails,
                    isSaved = isSaved,
                    isLocationUnderlined = isLocationUnderlined,
                    isSearchOpen = isSearchOpen,
                    query = query,
                    searchState = searchState,
                    highlightedIndex = highlightedIndex
                )
            } else {
                PhoneCalendarScene(
                    eventDetails = eventDetails,
                    isSaved = isSaved,
                    isLocationUnderlined = isLocationUnderlined,
                    isSearchOpen = isSearchOpen,
                    query = query,
                    searchState = searchState,
                    highlightedIndex = highlightedIndex
                )
            }
        }
    }
}

@Composable
private fun previewPlaceChoice(
    name: StringResource,
    address: StringResource
): LocationChoice {
    val placeName = stringResource(name)
    val placeAddress = stringResource(address)
    return LocationChoice(
        text = "$placeName, $placeAddress",
        name = placeName,
        address = placeAddress,
        coordinates = null,
        isRecent = false
    )
}

@Composable
private fun DesktopCalendarScene(
    eventDetails: PreviewEventDetails,
    isSaved: Boolean,
    isLocationUnderlined: Boolean,
    isSearchOpen: Boolean,
    query: String,
    searchState: LocationSearchState,
    highlightedIndex: Int
) {
    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(DesktopEventCardWidth)
                .animateContentSize()
                .customEmberrShadow(DesktopEventCardShape)
                .clip(DesktopEventCardShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(DesktopEventCardShape, color = emberrSoftBorderColor)
                .padding(24.dp)
        ) {
            EventCardContent(eventDetails = eventDetails, isSaved = isSaved, isLocationUnderlined = isLocationUnderlined)
        }
        Box(modifier = Modifier.width(DesktopSearchMenuWidth)) {
            androidx.compose.animation.AnimatedVisibility(
                visible = isSearchOpen,
                enter = fadeIn(tween(140)) + scaleIn(tween(140), initialScale = 0.96f, transformOrigin = SearchMenuGrowsFromTopStart),
                exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.96f, transformOrigin = SearchMenuGrowsFromTopStart)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .customEmberrShadow(DesktopSearchMenuShape)
                        .clip(DesktopSearchMenuShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .emberrBorder(DesktopSearchMenuShape, color = emberrSoftBorderColor)
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    EmberrTextField(
                        value = query,
                        onValueChange = {},
                        placeholder = stringResource(Res.string.calendar_search_places_placeholder),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth().height(DesktopSearchResultsHeight),
                        verticalArrangement = if (!searchState.isLoading && searchState.choices.isNullOrEmpty()) Arrangement.Center else Arrangement.Top
                    ) {
                        LocationSearchResults(
                            query = query,
                            searchState = searchState,
                            highlightedIndex = highlightedIndex,
                            onHighlight = {},
                            onPick = {},
                            rowVerticalPadding = 6.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneCalendarScene(
    eventDetails: PreviewEventDetails,
    isSaved: Boolean,
    isLocationUnderlined: Boolean,
    isSearchOpen: Boolean,
    query: String,
    searchState: LocationSearchState,
    highlightedIndex: Int
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .animateContentSize()
                .clip(PhoneEventSheetShape)
                .background(phoneSheetColor())
                .emberrBorder(PhoneEventSheetShape, color = emberrSoftBorderColor)
                .padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 20.dp)
        ) {
            EventCardContent(eventDetails = eventDetails, isSaved = isSaved, isLocationUnderlined = isLocationUnderlined)
        }
        AnimatedVisibility(
            visible = isSearchOpen,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.matchParentSize()
        ) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
        }
        AnimatedVisibility(
            visible = isSearchOpen,
            enter = slideInVertically(tween(260)) { fullHeight -> fullHeight },
            exit = slideOutVertically(tween(220)) { fullHeight -> fullHeight },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            PhoneSearchSheet(query = query, searchState = searchState, highlightedIndex = highlightedIndex)
        }
    }
}

@Composable
private fun PhoneSearchSheet(query: String, searchState: LocationSearchState, highlightedIndex: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PhoneEventSheetShape)
            .background(phoneSheetColor())
            .emberrBorder(PhoneEventSheetShape, color = emberrSoftBorderColor)
    ) {
        Text(
            text = stringResource(Res.string.calendar_search_places),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 28.dp, bottom = 12.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .padding(horizontal = 12.dp),
            verticalArrangement = if (!searchState.isLoading && searchState.choices.isNullOrEmpty()) Arrangement.Center else Arrangement.spacedBy(4.dp)
        ) {
            LocationSearchResults(
                query = query,
                searchState = searchState,
                highlightedIndex = highlightedIndex,
                onHighlight = {},
                onPick = {},
                rowVerticalPadding = 10.dp
            )
        }
        EmberrSearchTextField(
            value = query,
            onValueChange = {},
            placeholder = stringResource(Res.string.calendar_search_places_placeholder),
            hazeState = null,
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        )
    }
}

@Composable
private fun EventCardContent(eventDetails: PreviewEventDetails, isSaved: Boolean, isLocationUnderlined: Boolean) {
    Crossfade(targetState = isSaved, animationSpec = tween(280)) { showsSavedEvent ->
        if (showsSavedEvent) {
            SavedEventFields(eventDetails = eventDetails, isLocationUnderlined = isLocationUnderlined)
        } else {
            EditingEventFields(eventDetails = eventDetails)
        }
    }
}

@Composable
private fun EventTitleText(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun EventDateAndTimeText(eventDetails: PreviewEventDetails) {
    Text(
        text = eventDetails.dateAndTimeLine,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
private fun EditingEventFields(eventDetails: PreviewEventDetails) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PreviewEditorSpacing)
    ) {
        EventTitleText(eventDetails.title)
        EventDateAndTimeText(eventDetails)
        EventEditorChip(
            label = eventDetails.durationLabel,
            icon = painterResource(Res.drawable.clock_circle),
            onClick = {}
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventEditorChip(
                label = stringResource(Res.string.calendar_all_day),
                icon = painterResource(Res.drawable.calendar_day),
                opensMenu = false,
                onClick = {}
            )
            Box(modifier = Modifier.animateContentSize()) {
                EventEditorChip(
                    label = eventDetails.repeatLabel,
                    icon = painterResource(Res.drawable.refresh_cw),
                    onClick = {}
                )
            }
        }
        EventDetailRow(icon = painterResource(Res.drawable.map_pin)) {
            Text(
                text = eventDetails.location.ifEmpty { stringResource(Res.string.calendar_add_a_location) },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (eventDetails.location.isEmpty()) 0.65f else 1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(Res.drawable.search),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier
                    .clip(CircleShape)
                    .padding(4.dp)
                    .size(16.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_cancel), onClick = {}, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.common_save), onClick = {}, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun SavedEventFields(eventDetails: PreviewEventDetails, isLocationUnderlined: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PreviewEditorSpacing)
    ) {
        EventTitleText(eventDetails.title)
        EventDateAndTimeText(eventDetails)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            EventEditorChip(
                label = eventDetails.durationLabel,
                icon = painterResource(Res.drawable.clock_circle),
                opensMenu = false,
                onClick = null
            )
            EventEditorChip(
                label = eventDetails.repeatLabel,
                icon = painterResource(Res.drawable.refresh_cw),
                opensMenu = false,
                onClick = null
            )
        }
        EventDetailRow(icon = painterResource(Res.drawable.map_pin)) {
            Text(
                text = eventDetails.location,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = if (isLocationUnderlined) TextDecoration.Underline else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            EmberrButtonSecondary(text = stringResource(Res.string.common_close), onClick = {}, modifier = Modifier.weight(1f))
            EmberrButtonPrimary(text = stringResource(Res.string.calendar_edit), onClick = {}, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun phoneSheetColor(): Color =
    if (LocalAppIsDark.current) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.background
