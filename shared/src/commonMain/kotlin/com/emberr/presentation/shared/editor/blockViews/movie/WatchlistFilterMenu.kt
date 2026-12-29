// The Filter menu of a watchlist or reading list, and the chips that show active filters.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.HALF_STARS_PER_STAR
import com.emberr.domain.model.WatchlistFilterCondition
import com.emberr.domain.movie.TitleFilterValues
import com.emberr.domain.movie.withCondition
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.controls.compactFieldBox
import com.emberr.presentation.shared.components.buttons.MenuChoiceButton
import com.emberr.presentation.shared.components.reminders.MinimalDatePickerDialog
import com.emberr.presentation.shared.components.visuals.SelectedOptionBackground
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.buttons.subtleFillColor
import com.emberr.presentation.shared.editor.blockViews.titleList.ShownFilter
import com.emberr.presentation.shared.editor.blockViews.titleList.StarRatingPicker
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleListActions
import com.emberr.presentation.shared.editor.blockViews.titleList.WatchlistCloseButton
import com.emberr.presentation.shared.editor.blockViews.titleList.chipText
import com.emberr.presentation.shared.editor.blockViews.titleList.numberText
import com.emberr.presentation.shared.editor.blockViews.titleList.pickedNamesOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.plus
import emberr.shared.generated.resources.x
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.painterResource
import kotlin.time.Instant
import emberr.shared.generated.resources.movie_sort_year
import emberr.shared.generated.resources.movie_watchlist_add_filter
import emberr.shared.generated.resources.movie_watchlist_date_from
import emberr.shared.generated.resources.movie_watchlist_date_to
import emberr.shared.generated.resources.movie_watchlist_filter
import emberr.shared.generated.resources.movie_watchlist_filter_by
import emberr.shared.generated.resources.movie_watchlist_number_of_days
import emberr.shared.generated.resources.movie_watchlist_number_of_years
import emberr.shared.generated.resources.movie_watchlist_pick_a_date
import emberr.shared.generated.resources.movie_watchlist_pick_options
import emberr.shared.generated.resources.movie_watchlist_remove_filter
import emberr.shared.generated.resources.movie_watchlist_unit_days
import emberr.shared.generated.resources.movie_watchlist_unit_years
import org.jetbrains.compose.resources.stringResource

private val FilterValueShape = RoundedCornerShape(12.dp)
private val PhoneFilterValueHorizontalPadding = 12.dp
private val PhoneFilterValueVerticalPadding = 10.dp
private const val LATEST_FILTER_YEAR = 9999.0

/** The open view's Filter menu: pick a first filter, or edit each filter with Add filter below. */
@Composable
internal fun TitleFilterMenu(
    expanded: Boolean,
    filters: List<ShownFilter>,
    fieldNames: List<String>,
    actions: TitleListActions,
    onDismiss: () -> Unit
) {
    MovieMenu(expanded = expanded, title = stringResource(Res.string.movie_watchlist_filter), onDismiss = onDismiss) { _ ->
        if (filters.isEmpty()) {
            MovieMenuSectionLabel(stringResource(Res.string.movie_watchlist_filter_by))
            FilterFieldChoices(fieldNames = fieldNames, onPick = { fieldIndex -> actions.addFilter(fieldIndex) })
        } else {
            filters.forEachIndexed { index, filter ->
                key(filter.id) {
                    if (index > 0) MovieMenuDivider()
                    MovieMenuSectionLabel(filter.fieldName)
                    FilterEditor(
                        filter = filter,
                        onChange = { change -> actions.changeFilter(filter.id, change) },
                        onRemove = { actions.removeFilter(filter.id) }
                    )
                }
            }
            MovieMenuDivider()
            MovieMenuLayer(
                title = stringResource(Res.string.movie_watchlist_add_filter),
                anchor = { openLayer -> MovieMenuOption(label = stringResource(Res.string.movie_watchlist_add_filter), icon = Res.drawable.plus, onClick = openLayer) }
            ) { closeLayerAnd ->
                FilterFieldChoices(fieldNames = fieldNames, onPick = { fieldIndex -> closeLayerAnd { actions.addFilter(fieldIndex) } })
            }
        }
    }
}

/** One row for each field a filter can use. */
@Composable
private fun FilterFieldChoices(fieldNames: List<String>, onPick: (fieldIndex: Int) -> Unit) {
    fieldNames.forEachIndexed { fieldIndex, fieldName ->
        MovieMenuOption(label = fieldName, onClick = { onPick(fieldIndex) })
    }
}

/** One filter: its condition (a choice button when there are several), a remove button, and its value below. */
@Composable
private fun FilterEditor(
    filter: ShownFilter,
    onChange: ((TitleFilterValues) -> TitleFilterValues) -> Unit,
    onRemove: () -> Unit
) {
    MovieMenuContent {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (filter.conditions.size > 1) {
                MovieMenuLayer(
                    title = filter.fieldName,
                    anchorIsMenuRow = false,
                    anchor = { openLayer -> MenuChoiceButton(text = filter.values.condition.displayName(), onClick = openLayer) }
                ) { closeLayerAnd ->
                    filter.conditions.forEach { condition ->
                        MovieMenuOption(
                            label = condition.displayName(),
                            isSelected = condition == filter.values.condition,
                            onClick = { closeLayerAnd { onChange { it.withCondition(condition) } } }
                        )
                    }
                }
            } else {
                Text(
                    text = filter.values.condition.displayName(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 5.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            WatchlistCloseButton(label = stringResource(Res.string.movie_watchlist_remove_filter), touchPadding = 4.dp, onClick = onRemove)
        }
        FilterValue(filter = filter, onChange = onChange)
    }
}

/** The value part of a filter that fits its condition: picks, one or two dates, a number, or stars. */
@Composable
private fun FilterValue(
    filter: ShownFilter,
    onChange: ((TitleFilterValues) -> TitleFilterValues) -> Unit
) {
    val values = filter.values
    val valueModifier = Modifier.padding(top = 8.dp, bottom = 8.dp)
    when (values.condition) {
        WatchlistFilterCondition.IS,
        WatchlistFilterCondition.IS_ANY_OF,
        WatchlistFilterCondition.HAS_ANY_OF,
        WatchlistFilterCondition.HAS_NONE_OF -> Box(modifier = valueModifier) {
            FilterPicksValue(
                filter = filter,
                picksOnlyOne = values.condition == WatchlistFilterCondition.IS,
                onChange = onChange
            )
        }
        WatchlistFilterCondition.BEFORE,
        WatchlistFilterCondition.AFTER,
        WatchlistFilterCondition.ON_OR_AFTER -> Box(modifier = valueModifier) {
            FilterDayValue(
                date = values.date,
                placeholder = stringResource(if (filter.picksYears) Res.string.movie_sort_year else Res.string.movie_watchlist_pick_a_date),
                picksYears = filter.picksYears
            ) { date -> onChange { it.copy(date = date) } }
        }
        WatchlistFilterCondition.BETWEEN -> Column(modifier = valueModifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterDayValue(date = values.date, placeholder = stringResource(Res.string.movie_watchlist_date_from), picksYears = filter.picksYears) { date ->
                onChange { it.copy(date = date) }
            }
            FilterDayValue(date = values.endDate, placeholder = stringResource(Res.string.movie_watchlist_date_to), picksYears = filter.picksYears, isRangeEnd = true) { date ->
                onChange { it.copy(endDate = date) }
            }
        }
        WatchlistFilterCondition.WITHIN_PAST_DAYS -> Box(modifier = valueModifier) {
            WatchlistFilterNumberValue(
                number = values.number,
                placeholder = stringResource(Res.string.movie_watchlist_number_of_days),
                unit = stringResource(Res.string.movie_watchlist_unit_days)
            ) { number ->
                onChange { it.copy(number = number) }
            }
        }
        WatchlistFilterCondition.WITHIN_PAST_YEARS -> Box(modifier = valueModifier) {
            WatchlistFilterNumberValue(
                number = values.number,
                placeholder = stringResource(Res.string.movie_watchlist_number_of_years),
                unit = stringResource(Res.string.movie_watchlist_unit_years)
            ) { number ->
                onChange { it.copy(number = number) }
            }
        }
        WatchlistFilterCondition.SHORTER_THAN,
        WatchlistFilterCondition.LONGER_THAN,
        WatchlistFilterCondition.AT_LEAST,
        WatchlistFilterCondition.AT_MOST -> Box(modifier = valueModifier) {
            if (filter.numberField == null) {
                StarRatingPicker(
                    ratingHalfStars = values.number?.let { stars -> (stars * HALF_STARS_PER_STAR).toInt() },
                    emptyColor = chipContainerColor(),
                    onRate = { halfStars -> onChange { it.copy(number = halfStars?.let { half -> half.toDouble() / HALF_STARS_PER_STAR }) } }
                )
            } else {
                WatchlistFilterNumberValue(
                    number = values.number,
                    placeholder = filter.numberField.placeholder,
                    unit = filter.numberField.unit,
                    highestNumber = filter.numberField.highestNumber
                ) { number -> onChange { it.copy(number = number) } }
            }
        }
        WatchlistFilterCondition.NOT_RATED_YET,
        WatchlistFilterCondition.STILL_AIRING,
        WatchlistFilterCondition.ENDED -> Spacer(modifier = Modifier.height(4.dp))
    }
}

/** A box with the picked options that opens a menu of choices, closing after one pick when only one is allowed. */
@Composable
private fun FilterPicksValue(
    filter: ShownFilter,
    picksOnlyOne: Boolean,
    onChange: ((TitleFilterValues) -> TitleFilterValues) -> Unit
) {
    val shownValue = filter.pickedNames()
    MovieMenuLayer(
        title = filter.fieldName,
        anchorIsMenuRow = false,
        anchor = { openLayer ->
            WatchlistFilterValueBox(onClick = openLayer) {
                WatchlistFilterValueText(text = shownValue.ifEmpty { stringResource(Res.string.movie_watchlist_pick_options) }, isPlaceholder = shownValue.isEmpty())
            }
        }
    ) { closeLayerAnd ->
        if (filter.picks.isEmpty()) {
            MovieMenuContent {
                Text(
                    text = filter.noPicksMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        }
        filter.picks.forEach { pick ->
            MovieMenuOption(
                label = pick.name,
                isSelected = pick.value in filter.values.picks,
                onClick = {
                    if (picksOnlyOne) {
                        closeLayerAnd { onChange { it.copy(picks = listOf(pick.value)) } }
                    } else {
                        onChange { current ->
                            current.copy(picks = if (pick.value in current.picks) current.picks - pick.value else current.picks + pick.value)
                        }
                    }
                }
            )
        }
    }
}

/** The value of a day filter: a typed year when the field only knows years, else a date from the picker. */
@Composable
private fun FilterDayValue(
    date: LocalDate?,
    placeholder: String,
    picksYears: Boolean,
    isRangeEnd: Boolean = false,
    onDateChosen: (LocalDate?) -> Unit
) {
    if (!picksYears) {
        WatchlistFilterDateValue(date = date, placeholder = placeholder, onDateChosen = onDateChosen)
        return
    }
    WatchlistFilterNumberValue(
        number = date?.year?.toDouble(),
        placeholder = placeholder,
        unit = "",
        highestNumber = LATEST_FILTER_YEAR
    ) { year -> onDateChosen(year?.let { edgeOfYear(it.toInt(), isRangeEnd) }) }
}

/** Returns the last day of the year for the end of a range, else its first day. */
private fun edgeOfYear(year: Int, isRangeEnd: Boolean): LocalDate =
    if (isRangeEnd) LocalDate(year, Month.DECEMBER, 31) else LocalDate(year, Month.JANUARY, 1)

/** A box with the chosen date that opens the date picker. */
@Composable
private fun WatchlistFilterDateValue(date: LocalDate?, placeholder: String, onDateChosen: (LocalDate) -> Unit) {
    var showsDatePicker by remember { mutableStateOf(false) }
    val timeZone = TimeZone.currentSystemDefault()

    WatchlistFilterValueBox(onClick = { showsDatePicker = true }) {
        WatchlistFilterValueText(text = date?.let(::releaseDateText) ?: placeholder, isPlaceholder = date == null)
    }

    if (showsDatePicker) {
        MinimalDatePickerDialog(
            initialTimestamp = date?.atStartOfDayIn(timeZone)?.toEpochMilliseconds(),
            onDismiss = { showsDatePicker = false },
            onConfirm = { selectedMillis ->
                onDateChosen(Instant.fromEpochMilliseconds(selectedMillis).toLocalDateTime(timeZone).date)
                showsDatePicker = false
            }
        )
    }
}

/** A number field with its unit; only zero or more, up to highestNumber when given, is saved. */
@Composable
private fun WatchlistFilterNumberValue(
    number: Double?,
    placeholder: String,
    unit: String,
    highestNumber: Double? = null,
    onNumberChange: (Double?) -> Unit
) {
    var text by remember { mutableStateOf(number?.let(::numberText).orEmpty()) }
    EmberrTextField(
        value = text,
        onValueChange = { newText ->
            text = newText
            val typedNumber = newText.replace(',', '.').toDoubleOrNull()
            onNumberChange(typedNumber?.takeIf { it >= 0 && (highestNumber == null || it <= highestNumber) })
        },
        placeholder = placeholder,
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        trailingIcon = {
            Text(text = unit, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
        }
    )
}

/** A box showing a filter's value that opens its picker; on desktop it matches the compact number fields beside it. */
@Composable
private fun WatchlistFilterValueBox(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        modifier = if (isDesktopPlatform) {
            Modifier
                .fillMaxWidth()
                .clip(FilterValueShape)
                .clickable(onClick = onClick)
                .compactFieldBox()
        } else {
            Modifier
                .fillMaxWidth()
                .clip(FilterValueShape)
                .background(subtleFillColor())
                .clickable(onClick = onClick)
                .padding(horizontal = PhoneFilterValueHorizontalPadding, vertical = PhoneFilterValueVerticalPadding)
        }
    ) {
        content()
    }
}

/** The text in a value box, faded while it shows the placeholder. */
@Composable
private fun WatchlistFilterValueText(text: String, isPlaceholder: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = if (isPlaceholder) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface
    )
}

/** The wrapping row of chips for the view's filters; tapping one removes it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterChips(filters: List<ShownFilter>, onRemove: (filterId: String) -> Unit, isEnabled: Boolean) {
    if (filters.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        filters.forEach { filter ->
            key(filter.id) {
                FilterChip(label = filter.chipText, isEnabled = isEnabled, onRemove = { onRemove(filter.id) })
            }
        }
    }
}

/** One filter chip with a small cross. */
@Composable
private fun FilterChip(label: String, isEnabled: Boolean, onRemove: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(SmallRoundedCornerShape)
            .background(SelectedOptionBackground)
            .clickable(enabled = isEnabled, onClick = onRemove)
            .padding(start = 10.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        Icon(
            painter = painterResource(Res.drawable.x),
            contentDescription = stringResource(Res.string.movie_watchlist_remove_filter),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            modifier = Modifier.size(12.dp)
        )
    }
}

/** The names of the picked options, separated by commas. */
private fun ShownFilter.pickedNames(): String = pickedNamesOf(picks, values)
