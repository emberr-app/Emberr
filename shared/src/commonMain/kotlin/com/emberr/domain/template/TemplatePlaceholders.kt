package com.emberr.domain.template

import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.InlineSpan
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NoteContent
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.QuoteBlock
import com.emberr.domain.model.TableBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.domain.util.time.weekdayName
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

const val TEMPLATE_DATE_PLACEHOLDER = "{date}"
const val TEMPLATE_TIME_PLACEHOLDER = "{time}"
const val TEMPLATE_WEEKDAY_PLACEHOLDER = "{weekday}"

data class TemplatePlaceholderValues(
    val date: String,
    val weekday: String,
    val time: String?
)

fun interface TemplatePlaceholderValuesProvider {
    fun valuesNow(): TemplatePlaceholderValues
}

val twelveHourTemplatePlaceholderValuesProvider = TemplatePlaceholderValuesProvider {
    templatePlaceholderValuesNow(usesTwentyFourHourClock = false)
}

fun templatePlaceholderValuesNow(usesTwentyFourHourClock: Boolean): TemplatePlaceholderValues {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    return TemplatePlaceholderValues(
        date = formatDate(now.date, DateTextStyle.SHORT_MONTH_DAY_YEAR),
        weekday = weekdayName(now.dayOfWeek),
        time = formatTimeOfDay(now.hour, now.minute, usesTwentyFourHourClock)
    )
}

fun templatePlaceholderValuesForDate(date: LocalDate): TemplatePlaceholderValues =
    TemplatePlaceholderValues(
        date = formatDate(date, DateTextStyle.SHORT_MONTH_DAY_YEAR),
        weekday = weekdayName(date.dayOfWeek),
        time = null
    )

private val templatePlaceholderPattern = Regex("""\{(date|time|weekday)\}""")

private fun TemplatePlaceholderValues.valueFor(placeholderName: String): String? = when (placeholderName) {
    "date" -> date
    "weekday" -> weekday
    else -> time
}

fun String.hasTemplatePlaceholder(): Boolean = templatePlaceholderPattern.containsMatchIn(this)

fun String.withTemplatePlaceholdersFilled(values: TemplatePlaceholderValues): String =
    templatePlaceholderPattern.replace(this) { match -> values.valueFor(match.groupValues[1]) ?: match.value }

private class FilledPlaceholder(val oldStart: Int, val oldEnd: Int, val newStart: Int, val newEnd: Int)

private fun List<FilledPlaceholder>.newOffsetOf(oldOffset: Int, isEndOfRange: Boolean): Int {
    val insideFilled = firstOrNull { it.oldStart < oldOffset && oldOffset < it.oldEnd }
    if (insideFilled != null) return if (isEndOfRange) insideFilled.newEnd else insideFilled.newStart
    val lastFilledBefore = lastOrNull { it.oldEnd <= oldOffset } ?: return oldOffset
    return oldOffset + (lastFilledBefore.newEnd - lastFilledBefore.oldEnd)
}

private fun filledTextWithSpans(
    text: String,
    spans: List<InlineSpan>,
    values: TemplatePlaceholderValues
): Pair<String, List<InlineSpan>> {
    val filledPlaceholders = mutableListOf<FilledPlaceholder>()
    val newText = StringBuilder()
    var copiedUpTo = 0
    for (match in templatePlaceholderPattern.findAll(text)) {
        val value = values.valueFor(match.groupValues[1]) ?: continue
        newText.append(text.substring(copiedUpTo, match.range.first))
        val newStart = newText.length
        newText.append(value)
        filledPlaceholders += FilledPlaceholder(match.range.first, match.range.last + 1, newStart, newText.length)
        copiedUpTo = match.range.last + 1
    }
    if (filledPlaceholders.isEmpty()) return text to spans
    newText.append(text.substring(copiedUpTo))
    val newSpans = spans.mapNotNull { span ->
        val newStart = filledPlaceholders.newOffsetOf(span.start, isEndOfRange = false)
        val newEnd = filledPlaceholders.newOffsetOf(span.end, isEndOfRange = true)
        if (newStart >= newEnd) null else span.copy(start = newStart, end = newEnd)
    }
    return newText.toString() to newSpans
}

private fun TableBlock.withCellPlaceholdersFilled(values: TemplatePlaceholderValues): TableBlock {
    val newCellSpans = cellSpans.toMutableMap()
    val newRows = rows.mapIndexed { rowIndex, row ->
        row.mapIndexed { columnIndex, cellText ->
            val cellKey = "$rowIndex:$columnIndex"
            val (filledText, filledSpans) = filledTextWithSpans(cellText, cellSpans[cellKey].orEmpty(), values)
            if (cellKey in newCellSpans) newCellSpans[cellKey] = filledSpans
            filledText
        }
    }
    return copy(rows = newRows, cellSpans = newCellSpans)
}

fun NoteBlock.withTemplatePlaceholdersFilled(values: TemplatePlaceholderValues): NoteBlock = when (this) {
    is TextBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is HeadingBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is QuoteBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is CheckboxBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is BulletedListBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is NumberedListBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is ToggleBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is CalloutBlock -> filledTextWithSpans(text, inlineSpans, values).let { (newText, newSpans) -> copy(text = newText, inlineSpans = newSpans) }
    is TableBlock -> withCellPlaceholdersFilled(values)
    else -> this
}

fun List<NoteBlock>.withTemplatePlaceholdersFilled(values: TemplatePlaceholderValues): List<NoteBlock> =
    map { it.withTemplatePlaceholdersFilled(values) }

fun NoteContent.withTemplatePlaceholdersFilled(values: TemplatePlaceholderValues): NoteContent =
    copy(blocks = blocks.withTemplatePlaceholdersFilled(values))
