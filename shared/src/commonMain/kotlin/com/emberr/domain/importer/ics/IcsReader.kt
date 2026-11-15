package com.emberr.domain.importer.ics

import com.emberr.domain.model.PlaceCoordinates
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private const val CALENDAR_COMPONENT = "VCALENDAR"
private const val EVENT_COMPONENT = "VEVENT"
private const val ALARM_COMPONENT = "VALARM"
private const val ALARM_TRIGGER_LINE = "ALARM-TRIGGER"
private const val DATE_VALUE_LENGTH = 8
private val dateValuePattern = Regex("""^(\d{4})(\d{2})(\d{2})$""")
private val dateTimeValuePattern = Regex("""^(\d{4})(\d{2})(\d{2})T(\d{2})(\d{2})(\d{2})(Z?)$""")
private val durationValuePattern = Regex("""^([+-])?P(?:(\d+)W)?(?:(\d+)D)?(?:T(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?)?$""")
private val weekdayValuePattern = Regex("""^([+-]?\d{1,2})?(MO|TU|WE|TH|FR|SA|SU)$""")
private val weekdaysByCode = mapOf(
    "MO" to DayOfWeek.MONDAY,
    "TU" to DayOfWeek.TUESDAY,
    "WE" to DayOfWeek.WEDNESDAY,
    "TH" to DayOfWeek.THURSDAY,
    "FR" to DayOfWeek.FRIDAY,
    "SA" to DayOfWeek.SATURDAY,
    "SU" to DayOfWeek.SUNDAY
)
private val readRepeatParts = setOf("FREQ", "INTERVAL", "COUNT", "UNTIL", "BYDAY", "BYMONTHDAY", "BYMONTH", "BYSETPOS", "WKST")

private class ContentLine(val name: String, val parameters: Map<String, String>, val value: String)

object IcsReader {

    fun read(icsText: String): IcsCalendar {
        var calendarName: String? = null
        val events = mutableListOf<IcsEvent>()
        val openComponents = ArrayDeque<String>()
        var eventLines = mutableListOf<ContentLine>()

        unfoldedLinesOf(icsText).forEach { rawLine ->
            val line = contentLineOf(rawLine) ?: return@forEach
            when (line.name) {
                "BEGIN" -> {
                    openComponents.addLast(line.value.trim().uppercase())
                    if (openComponents.lastOrNull() == EVENT_COMPONENT) eventLines = mutableListOf()
                }
                "END" -> {
                    if (openComponents.lastOrNull() == EVENT_COMPONENT) eventOf(eventLines)?.let(events::add)
                    openComponents.removeLastOrNull()
                }
                else -> when (openComponents.lastOrNull()) {
                    EVENT_COMPONENT -> eventLines += line
                    ALARM_COMPONENT -> if (line.name == "TRIGGER" && openComponents.getOrNull(openComponents.lastIndex - 1) == EVENT_COMPONENT) {
                        eventLines += ContentLine(ALARM_TRIGGER_LINE, line.parameters, line.value)
                    }
                    CALENDAR_COMPONENT -> if (line.name == "X-WR-CALNAME" && calendarName == null) {
                        calendarName = unescapedText(line.value).trim().takeIf { it.isNotEmpty() }
                    }
                }
            }
        }
        return IcsCalendar(name = calendarName, events = events)
    }

    private fun unfoldedLinesOf(icsText: String): List<String> {
        val lines = mutableListOf<String>()
        icsText.replace("\r\n", "\n").replace('\r', '\n').split('\n').forEach { line ->
            if ((line.startsWith(' ') || line.startsWith('\t')) && lines.isNotEmpty()) {
                lines[lines.lastIndex] = lines.last() + line.substring(1)
            } else if (line.isNotBlank()) {
                lines += line
            }
        }
        return lines
    }

    private fun contentLineOf(rawLine: String): ContentLine? {
        var isInsideQuotes = false
        val valueSeparator = rawLine.indices.firstOrNull { index ->
            val character = rawLine[index]
            if (character == '"') isInsideQuotes = !isInsideQuotes
            character == ':' && !isInsideQuotes
        } ?: return null

        val nameAndParameters = splitOutsideQuotes(rawLine.substring(0, valueSeparator), ';')
        val parameters = nameAndParameters.drop(1).mapNotNull { parameter ->
            val equalsIndex = parameter.indexOf('=')
            if (equalsIndex < 0) null else parameter.substring(0, equalsIndex).uppercase() to parameter.substring(equalsIndex + 1).trim('"')
        }.toMap()
        return ContentLine(nameAndParameters.first().trim().uppercase(), parameters, rawLine.substring(valueSeparator + 1))
    }

    private fun splitOutsideQuotes(text: String, separator: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var isInsideQuotes = false
        text.forEach { character ->
            when {
                character == '"' -> {
                    isInsideQuotes = !isInsideQuotes
                    current.append(character)
                }
                character == separator && !isInsideQuotes -> {
                    parts += current.toString()
                    current.clear()
                }
                else -> current.append(character)
            }
        }
        parts += current.toString()
        return parts
    }

    private fun eventOf(lines: List<ContentLine>): IcsEvent? {
        fun first(name: String): ContentLine? = lines.firstOrNull { it.name == name }
        fun text(name: String): String? = first(name)?.let { unescapedText(it.value).trim() }?.takeIf { it.isNotEmpty() }

        val start = first("DTSTART")?.let(::timeOf) ?: return null
        return IcsEvent(
            uid = text("UID"),
            summary = text("SUMMARY"),
            description = text("DESCRIPTION"),
            location = text("LOCATION"),
            url = first("URL")?.value?.trim()?.takeIf { it.isNotEmpty() },
            categories = lines.filter { it.name == "CATEGORIES" }
                .flatMap { line -> splitUnescaped(line.value, ',') }
                .map { unescapedText(it).trim() }
                .filter { it.isNotEmpty() },
            coordinates = first("GEO")?.value?.let(::coordinatesOf),
            start = start,
            end = first("DTEND")?.let(::timeOf),
            duration = first("DURATION")?.value?.let(::durationOf),
            repeatRule = first("RRULE")?.let(::repeatRuleOf),
            excludedStarts = lines.filter { it.name == "EXDATE" }.flatMap { line ->
                line.value.split(',').mapNotNull { value -> timeOf(ContentLine(line.name, line.parameters, value)) }
            },
            recurrenceId = first("RECURRENCE-ID")?.let(::timeOf),
            isCancelled = first("STATUS")?.value?.trim()?.equals("CANCELLED", ignoreCase = true) == true,
            alarms = lines.filter { it.name == ALARM_TRIGGER_LINE }.mapNotNull(::alarmOf)
        )
    }

    private fun timeOf(line: ContentLine): IcsTime? {
        val value = line.value.trim()
        val isDateOnly = line.parameters["VALUE"].equals("DATE", ignoreCase = true) || value.length == DATE_VALUE_LENGTH
        if (isDateOnly) {
            val (year, month, day) = dateValuePattern.matchEntire(value)?.destructured ?: return null
            return runCatching { IcsTime.AllDay(LocalDate(year.toInt(), month.toInt(), day.toInt())) }.getOrNull()
        }

        val match = dateTimeValuePattern.matchEntire(value) ?: return null
        val (year, month, day, hour, minute, second, utcMarker) = match.destructured
        val timeZone = when {
            utcMarker == "Z" -> TimeZone.UTC
            line.parameters["TZID"] != null -> IcsTimeZones.zoneNamed(line.parameters.getValue("TZID"))
            else -> TimeZone.currentSystemDefault()
        }
        return runCatching {
            val localDateTime = LocalDateTime(year.toInt(), month.toInt(), day.toInt(), hour.toInt(), minute.toInt(), second.toInt().coerceAtMost(59))
            IcsTime.Timed(localDateTime.toInstant(timeZone))
        }.getOrNull()
    }

    private fun alarmOf(line: ContentLine): IcsAlarm? {
        if (line.parameters["VALUE"].equals("DATE-TIME", ignoreCase = true)) {
            return timeOf(line)?.let { IcsAlarm.AtTime(it) }
        }
        val offset = durationOf(line.value) ?: return null
        return IcsAlarm.Relative(offset, isFromEnd = line.parameters["RELATED"].equals("END", ignoreCase = true))
    }

    private fun durationOf(value: String): Duration? {
        val match = durationValuePattern.matchEntire(value.trim()) ?: return null
        val (sign, weeks, days, hours, minutes, seconds) = match.destructured
        val total = (weeks.toLongOrNull() ?: 0L).days * 7 +
            (days.toLongOrNull() ?: 0L).days +
            (hours.toLongOrNull() ?: 0L).hours +
            (minutes.toLongOrNull() ?: 0L).minutes +
            (seconds.toLongOrNull() ?: 0L).seconds
        return if (sign == "-") -total else total
    }

    private fun coordinatesOf(value: String): PlaceCoordinates? {
        val parts = value.split(';', ',')
        if (parts.size != 2) return null
        val latitude = parts[0].trim().toDoubleOrNull() ?: return null
        val longitude = parts[1].trim().toDoubleOrNull() ?: return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return PlaceCoordinates(latitude, longitude)
    }

    private fun repeatRuleOf(line: ContentLine): IcsRepeatRule? {
        val parts = line.value.trim().split(';').mapNotNull { part ->
            val equalsIndex = part.indexOf('=')
            if (equalsIndex < 0) null else part.substring(0, equalsIndex).trim().uppercase() to part.substring(equalsIndex + 1).trim()
        }.toMap()
        val frequency = parts["FREQ"]?.uppercase() ?: return null

        fun numbers(key: String): List<Int> = parts[key]?.split(',')?.mapNotNull { it.trim().toIntOrNull() }.orEmpty()

        return IcsRepeatRule(
            frequency = frequency,
            interval = parts["INTERVAL"]?.toIntOrNull()?.takeIf { it >= 1 } ?: 1,
            count = parts["COUNT"]?.toIntOrNull()?.takeIf { it >= 1 },
            until = parts["UNTIL"]?.let { untilValue -> timeOf(ContentLine("UNTIL", emptyMap(), untilValue)) },
            byDay = parts["BYDAY"]?.split(',')?.mapNotNull { code ->
                val match = weekdayValuePattern.matchEntire(code.trim().uppercase()) ?: return@mapNotNull null
                IcsWeekday(day = weekdaysByCode.getValue(match.groupValues[2]), position = match.groupValues[1].toIntOrNull())
            }.orEmpty(),
            byMonthDay = numbers("BYMONTHDAY"),
            byMonth = numbers("BYMONTH"),
            bySetPosition = numbers("BYSETPOS"),
            otherParts = parts.keys - readRepeatParts
        )
    }

    private fun splitUnescaped(value: String, separator: Char): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0
        while (index < value.length) {
            val character = value[index]
            if (character == '\\' && index + 1 < value.length) {
                current.append(character).append(value[index + 1])
                index += 2
                continue
            }
            if (character == separator) {
                parts += current.toString()
                current.clear()
            } else {
                current.append(character)
            }
            index++
        }
        parts += current.toString()
        return parts
    }

    private fun unescapedText(value: String): String = buildString {
        var index = 0
        while (index < value.length) {
            val character = value[index]
            val next = value.getOrNull(index + 1)
            if (character == '\\' && next != null) {
                append(if (next == 'n' || next == 'N') '\n' else next)
                index += 2
            } else {
                append(character)
                index++
            }
        }
    }
}
