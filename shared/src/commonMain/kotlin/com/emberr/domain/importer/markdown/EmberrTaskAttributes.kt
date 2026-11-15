package com.emberr.domain.importer.markdown

import com.emberr.domain.model.AllDaySpan
import com.emberr.domain.model.DEFAULT_ALL_DAY_REMINDER_HOUR
import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.monthlyRepeatKindMatching
import com.emberr.domain.util.export.TASK_ATTRIBUTE_KEYS_IN_ORDER
import com.emberr.domain.util.export.TASK_DUE_KEY
import com.emberr.domain.util.export.TASK_ENDS_KEY
import com.emberr.domain.util.export.TASK_REMIND_KEY
import com.emberr.domain.util.export.TASK_DURATION_KEY
import com.emberr.domain.util.export.TASK_CATEGORY_KEY
import com.emberr.domain.util.export.TASK_REPEAT_KEY
import com.emberr.domain.util.export.TASK_LINK_KEY
import com.emberr.domain.util.export.TASK_LOCATION_KEY
import com.emberr.domain.util.export.TASK_DETAILS_KEY
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toInstant

private val groupStart = Regex("""\{(${TASK_ATTRIBUTE_KEYS_IN_ORDER.joinToString("|")}): """)
private val dueValuePattern = Regex("""^(\d{4}-\d{2}-\d{2})(?: (\d{2}):(\d{2})(?::(\d{2}))?)?$""")
private val timeValuePattern = Regex("""^(\d{2}):(\d{2})$""")
private val durationValuePattern = Regex("""^(\d+)m$""")
private const val SHORT_DAY_NAMES = "mon|tue|wed|thu|fri|sat|sun"
private val repeatValuePattern = Regex(
    "^(?:(daily|weekly|monthly|yearly)|every (\\d+) (days|weeks|months|years))" +
        "(?: on (?:the (1st|2nd|3rd|4th|last) ($SHORT_DAY_NAMES)|((?:$SHORT_DAY_NAMES)(?:,(?:$SHORT_DAY_NAMES))*)))?" +
        "(?: until (\\d{4}-\\d{2}-\\d{2}))?$"
)
private const val LAST_WEEKDAY_WORD = "last"
private val weekdayPositionsByWord = mapOf("1st" to 1, "2nd" to 2, "3rd" to 3, "4th" to 4)

internal class EmberrTaskFields(
    val styledText: StyledText,
    val reminderTimestamp: Long?,
    val allDay: AllDaySpan?,
    val durationMinutes: Int?,
    val categoryName: String?,
    val recurrenceRule: RecurrenceRule?,
    val link: String?,
    val location: String?,
    val details: String?
)

internal object EmberrTaskAttributes {

    fun read(styledText: StyledText): EmberrTaskFields? {
        val text = styledText.text
        val groupEnd = text.trimEnd().length - 1
        if (groupEnd < 0 || text[groupEnd] != '}') return null
        val groupStartIndex = groupStart.findAll(text)
            .map { match -> match.range.first }
            .lastOrNull { index -> !styledText.isEscapedAt(index) }
            ?: return null
        val values = valuesIn(styledText, groupStartIndex + 1, groupEnd) ?: return null
        val remainingText = styledText.withoutCharacterRanges(listOf(groupStartIndex..groupEnd)).trimmed()
        return fieldsFrom(values, remainingText)
    }

    private fun valuesIn(styledText: StyledText, contentStart: Int, contentEnd: Int): Map<String, String>? {
        val group = styledText.text.substring(contentStart, contentEnd)
        val values = mutableMapOf<String, String>()
        var position = 0
        var nextKeyIndex = 0
        while (position < group.length) {
            val key = TASK_ATTRIBUTE_KEYS_IN_ORDER.drop(nextKeyIndex).firstOrNull { group.startsWith("$it: ", position) } ?: return null
            nextKeyIndex = TASK_ATTRIBUTE_KEYS_IN_ORDER.indexOf(key) + 1
            val valueStart = position + key.length + 2
            val valueEnd = TASK_ATTRIBUTE_KEYS_IN_ORDER.drop(nextKeyIndex)
                .mapNotNull { laterKey -> group.indexOf("; $laterKey: ", valueStart).takeIf { it >= 0 } }
                .minOrNull() ?: group.length
            values[key] = valueWithLineBreaks(styledText, contentStart + valueStart, contentStart + valueEnd)
            position = if (valueEnd == group.length) valueEnd else valueEnd + 2
        }
        return values
    }

    private fun valueWithLineBreaks(styledText: StyledText, start: Int, end: Int): String = buildString {
        val text = styledText.text
        var index = start
        while (index < end) {
            val isLineBreakMarker = text[index] == '\\' && !styledText.isEscapedAt(index) && index + 1 < end && text[index + 1] == 'n'
            if (isLineBreakMarker) {
                append('\n')
                index += 2
            } else {
                append(text[index])
                index++
            }
        }
    }

    private fun fieldsFrom(values: Map<String, String>, remainingText: StyledText): EmberrTaskFields? {
        val dueMatch = values[TASK_DUE_KEY]?.let { dueValuePattern.matchEntire(it) ?: return null }
        val dueDate = dueMatch?.let { dateOf(it.groupValues[1]) ?: return null }
        val isAllDay = dueMatch != null && dueMatch.groupValues[2].isEmpty()
        val reminderTime = values[TASK_REMIND_KEY]?.let { timeOf(it) ?: return null }
        val endDate = values[TASK_ENDS_KEY]?.let { dateOf(it) ?: return null }
        val durationMinutes = values[TASK_DURATION_KEY]?.let { durationValuePattern.matchEntire(it)?.groupValues?.get(1)?.toIntOrNull() ?: return null }
        val recurrenceRule = values[TASK_REPEAT_KEY]?.let { writtenRule ->
            if (dueDate == null) return null
            repeatRuleOf(writtenRule, dueDate) ?: return null
        }

        val reminderTimestamp = when {
            dueDate == null || dueMatch == null -> null
            isAllDay -> timestampOf(dueDate, reminderTime ?: LocalTime(DEFAULT_ALL_DAY_REMINDER_HOUR, 0))
            else -> {
                val (_, hour, minute, second) = dueMatch.destructured
                val dueTime = runCatching { LocalTime(hour.toInt(), minute.toInt(), second.toIntOrNull() ?: 0) }.getOrNull() ?: return null
                timestampOf(dueDate, dueTime)
            }
        }
        val allDay = if (isAllDay && dueDate != null) {
            AllDaySpan(
                lengthInDays = endDate?.let { dueDate.daysUntil(it) + 1 }?.coerceAtLeast(1) ?: 1,
                isReminderOn = reminderTime != null
            )
        } else {
            null
        }

        return EmberrTaskFields(
            styledText = remainingText,
            reminderTimestamp = reminderTimestamp,
            allDay = allDay,
            durationMinutes = durationMinutes,
            categoryName = values[TASK_CATEGORY_KEY]?.trim()?.takeIf { it.isNotEmpty() },
            recurrenceRule = recurrenceRule,
            link = values[TASK_LINK_KEY]?.trim()?.takeIf { it.isNotEmpty() },
            location = values[TASK_LOCATION_KEY]?.trim()?.takeIf { it.isNotEmpty() },
            details = values[TASK_DETAILS_KEY]?.takeIf { it.isNotBlank() }
        )
    }

    private fun repeatRuleOf(writtenRule: String, startDate: LocalDate): RecurrenceRule? {
        val match = repeatValuePattern.matchEntire(writtenRule) ?: return null
        val (singleWord, writtenCount, unit, writtenPosition, positionDay, writtenDays, untilDate) = match.destructured
        val frequency = when (singleWord.ifEmpty { unit }) {
            "daily", "days" -> RecurrenceFrequency.DAILY
            "weekly", "weeks" -> RecurrenceFrequency.WEEKLY
            "monthly", "months" -> RecurrenceFrequency.MONTHLY
            else -> RecurrenceFrequency.YEARLY
        }
        val daysOfWeek = writtenDays.split(",").filter { it.isNotEmpty() }.map { shortName -> dayOfWeekNamed(shortName) }.toSet()
        if (daysOfWeek.isNotEmpty() && frequency != RecurrenceFrequency.WEEKLY) return null

        val monthlyKind = when {
            writtenPosition.isEmpty() -> MonthlyRepeatKind.DAY_OF_MONTH
            frequency != RecurrenceFrequency.MONTHLY || dayOfWeekNamed(positionDay) != startDate.dayOfWeek -> return null
            else -> monthlyRepeatKindMatching(
                weekdayPosition = weekdayPositionsByWord[writtenPosition],
                isLastWeekday = writtenPosition == LAST_WEEKDAY_WORD,
                startDate = startDate
            ) ?: return null
        }
        if (untilDate.isNotEmpty() && dateOf(untilDate) == null) return null

        return RecurrenceRule(
            frequency = frequency,
            interval = writtenCount.toIntOrNull()?.takeIf { it >= 1 } ?: 1,
            daysOfWeek = daysOfWeek,
            untilDateString = untilDate.ifEmpty { null },
            monthlyKind = monthlyKind
        )
    }

    private fun dayOfWeekNamed(shortName: String): DayOfWeek = DayOfWeek.entries.first { it.name.take(3).lowercase() == shortName }

    private fun dateOf(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()

    private fun timeOf(text: String): LocalTime? {
        val match = timeValuePattern.matchEntire(text) ?: return null
        return runCatching { LocalTime(match.groupValues[1].toInt(), match.groupValues[2].toInt()) }.getOrNull()
    }

    private fun timestampOf(date: LocalDate, time: LocalTime): Long =
        LocalDateTime(date, time).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
}
