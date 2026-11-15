package com.emberr.domain.util.export

import com.emberr.domain.model.MonthlyRepeatKind
import com.emberr.domain.model.RecurrenceFrequency
import com.emberr.domain.model.RecurrenceRule
import com.emberr.domain.model.weekdayPositionInMonth
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal const val TASK_DUE_KEY = "due"
internal const val TASK_ENDS_KEY = "ends"
internal const val TASK_REMIND_KEY = "remind"
internal const val TASK_DURATION_KEY = "for"
internal const val TASK_CATEGORY_KEY = "category"
internal const val TASK_REPEAT_KEY = "repeat"
internal const val TASK_LINK_KEY = "link"
internal const val TASK_LOCATION_KEY = "location"
internal const val TASK_DETAILS_KEY = "details"

internal val TASK_ATTRIBUTE_KEYS_IN_ORDER = listOf(
    TASK_DUE_KEY,
    TASK_ENDS_KEY,
    TASK_REMIND_KEY,
    TASK_DURATION_KEY,
    TASK_CATEGORY_KEY,
    TASK_REPEAT_KEY,
    TASK_LINK_KEY,
    TASK_LOCATION_KEY,
    TASK_DETAILS_KEY
)

data class TaskAttributes(
    val dueText: String? = null,
    val endDateText: String? = null,
    val reminderTimeText: String? = null,
    val durationMinutes: Int? = null,
    val categoryName: String? = null,
    val repeatText: String? = null,
    val link: String? = null,
    val location: String? = null,
    val details: String? = null
) {
    val isEmpty: Boolean
        get() = dueText == null && endDateText == null && reminderTimeText == null &&
            durationMinutes == null && categoryName == null &&
            repeatText == null && link == null && location == null && details == null
}

object TaskAttributesFormat {

    fun render(attributes: TaskAttributes): String? {
        if (attributes.isEmpty) return null

        val fields = mutableListOf<String>()
        attributes.dueText?.let { fields.add("$TASK_DUE_KEY: ${escapeValue(it)}") }
        attributes.endDateText?.let { fields.add("$TASK_ENDS_KEY: ${escapeValue(it)}") }
        attributes.reminderTimeText?.let { fields.add("$TASK_REMIND_KEY: ${escapeValue(it)}") }
        attributes.durationMinutes?.let { fields.add("$TASK_DURATION_KEY: ${it}m") }
        attributes.categoryName?.let { fields.add("$TASK_CATEGORY_KEY: ${escapeValue(it)}") }
        attributes.repeatText?.let { fields.add("$TASK_REPEAT_KEY: ${escapeValue(it)}") }
        attributes.link?.let { fields.add("$TASK_LINK_KEY: ${escapeValue(it)}") }
        attributes.location?.let { fields.add("$TASK_LOCATION_KEY: ${escapeValue(it)}") }
        attributes.details?.let { fields.add("$TASK_DETAILS_KEY: ${escapeValue(it)}") }

        return "{" + fields.joinToString("; ") + "}"
    }

    private fun escapeValue(value: String): String = buildString(value.length) {
        for (character in value) {
            when {
                character == '\n' -> append("\\n")
                character == '\r' -> Unit
                character == ';' || character == '{' || character == '}' || character == '\\' -> {
                    append('\\')
                    append(character)
                }
                else -> append(character)
            }
        }
    }
}

object TaskDueTimeFormat {

    fun render(epochMilliseconds: Long, timeZone: TimeZone): String {
        val local = Instant.fromEpochMilliseconds(epochMilliseconds).toLocalDateTime(timeZone)
        val date = "${pad(local.year, 4)}-${pad(local.month.number, 2)}-${pad(local.day, 2)}"
        val time = "${pad(local.hour, 2)}:${pad(local.minute, 2)}"

        return if (local.second == 0) "$date $time" else "$date $time:${pad(local.second, 2)}"
    }

    fun renderTime(epochMilliseconds: Long, timeZone: TimeZone): String {
        val local = Instant.fromEpochMilliseconds(epochMilliseconds).toLocalDateTime(timeZone)
        return "${pad(local.hour, 2)}:${pad(local.minute, 2)}"
    }

    private fun pad(value: Int, width: Int): String = value.toString().padStart(width, '0')
}

object TaskRepeatFormat {

    fun render(rule: RecurrenceRule, anchorDate: LocalDate?): String {
        val head = if (rule.interval <= 1) {
            when (rule.frequency) {
                RecurrenceFrequency.DAILY -> "daily"
                RecurrenceFrequency.WEEKLY -> "weekly"
                RecurrenceFrequency.MONTHLY -> "monthly"
                RecurrenceFrequency.YEARLY -> "yearly"
            }
        } else {
            val unit = when (rule.frequency) {
                RecurrenceFrequency.DAILY -> "days"
                RecurrenceFrequency.WEEKLY -> "weeks"
                RecurrenceFrequency.MONTHLY -> "months"
                RecurrenceFrequency.YEARLY -> "years"
            }
            "every ${rule.interval} $unit"
        }

        val days = if (rule.daysOfWeek.isEmpty()) {
            ""
        } else {
            " on " + rule.daysOfWeek.sortedBy { it.isoDayNumber }.joinToString(",") { shortDayName(it) }
        }
        val monthlyWeekday = if (rule.frequency == RecurrenceFrequency.MONTHLY && anchorDate != null) {
            when (rule.monthlyKind) {
                MonthlyRepeatKind.DAY_OF_MONTH -> ""
                MonthlyRepeatKind.WEEKDAY_POSITION ->
                    " on the ${ordinalOf(anchorDate.weekdayPositionInMonth())} ${shortDayName(anchorDate.dayOfWeek)}"
                MonthlyRepeatKind.LAST_WEEKDAY -> " on the last ${shortDayName(anchorDate.dayOfWeek)}"
            }
        } else {
            ""
        }
        val until = rule.untilDateString?.let { " until $it" }.orEmpty()

        return head + days + monthlyWeekday + until
    }

    private fun ordinalOf(position: Int): String = when (position) {
        1 -> "1st"
        2 -> "2nd"
        3 -> "3rd"
        else -> "${position}th"
    }

    private fun shortDayName(day: DayOfWeek): String = day.name.take(3).lowercase()
}
