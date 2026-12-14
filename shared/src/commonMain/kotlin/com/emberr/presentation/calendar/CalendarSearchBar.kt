package com.emberr.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.calendar.CalendarItem
import com.emberr.presentation.BOTTOM_BAR_BOTTOM_PADDING
import com.emberr.presentation.EXPANDED_BOTTOM_BAR_PILL_HEIGHT
import com.emberr.presentation.search.defaultHighlightStyle
import com.emberr.presentation.search.highlightMatches
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_no_matching_results
import emberr.shared.generated.resources.calendar_past
import emberr.shared.generated.resources.calendar_repeats
import emberr.shared.generated.resources.refresh_cw
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val CalendarSearchBarReservedHeight = EXPANDED_BOTTOM_BAR_PILL_HEIGHT + BOTTOM_BAR_BOTTOM_PADDING

@Composable
internal fun calendarSearchBarBottomPadding(): Dp =
    WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + CalendarSearchBarReservedHeight

@Composable
internal fun CalendarSearchResultsList(
    query: String,
    results: CalendarSearchResults?,
    categories: List<CalendarCategory>,
    hazeState: HazeState,
    topPadding: Dp,
    onItemClick: (CalendarItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val trimmedQuery = query.trim()

    Box(
        modifier = modifier
            .fillMaxSize()
            .hazeSource(state = hazeState, zIndex = 1f)
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { }
            .imePadding()
            .navigationBarsPadding()
            .padding(bottom = CalendarSearchBarReservedHeight)
    ) {
        when {
            results == null -> Unit
            results.isEmpty -> Text(
                text = stringResource(Res.string.calendar_no_matching_results),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp)
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = topPadding + 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                searchResultSection(
                    sectionItems = results.upcomingItems,
                    keyPrefix = "upcoming",
                    query = trimmedQuery,
                    categories = categories,
                    onItemClick = onItemClick
                )
                if (results.pastItems.isNotEmpty()) {
                    item(key = "past_header") {
                        Text(
                            text = stringResource(Res.string.calendar_past),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, top = 16.dp)
                        )
                    }
                }
                searchResultSection(
                    sectionItems = results.pastItems,
                    keyPrefix = "past",
                    query = trimmedQuery,
                    categories = categories,
                    onItemClick = onItemClick
                )
            }
        }
    }
}

private fun LazyListScope.searchResultSection(
    sectionItems: List<CalendarItem>,
    keyPrefix: String,
    query: String,
    categories: List<CalendarCategory>,
    onItemClick: (CalendarItem) -> Unit
) {
    sectionItems.groupBy { it.dateString }.forEach { (dateString, itemsOnDate) ->
        item(key = "${keyPrefix}_date_$dateString") {
            Text(
                text = formatFullDate(LocalDate.parse(dateString)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 4.dp, top = 10.dp)
            )
        }
        items(itemsOnDate, key = { item -> "${keyPrefix}_${item.kind}_${item.id}_${item.dateString}" }) { item ->
            CalendarSearchResultRow(
                item = item,
                category = categories.firstOrNull { it.id == item.categoryId },
                query = query,
                onClick = { onItemClick(item) }
            )
        }
    }
}

@Composable
private fun CalendarSearchResultRow(
    item: CalendarItem,
    category: CalendarCategory?,
    query: String,
    onClick: () -> Unit
) {
    val highlightStyle = defaultHighlightStyle(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    val matchingDetail = item.matchingDetail(query)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(
                    category?.colorHex?.toCategoryColor() ?: MaterialTheme.colorScheme.outline,
                    CircleShape
                )
        )
        Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(
                text = highlightMatches(item.titleOrUntitled(), query, highlightStyle),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            matchingDetail?.let { detail ->
                Text(
                    text = highlightMatches(detail, query, highlightStyle),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (item.recurrenceRule != null) {
            Icon(
                painter = painterResource(Res.drawable.refresh_cw),
                contentDescription = stringResource(Res.string.calendar_repeats),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = item.timeOfDayLabel(LocalUsesTwentyFourHourClock.current),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
    }
}
