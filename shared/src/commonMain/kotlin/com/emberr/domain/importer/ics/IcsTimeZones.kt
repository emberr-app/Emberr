package com.emberr.domain.importer.ics

import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset

private val ianaZonesByWindowsName = mapOf(
    "Dateline Standard Time" to "Etc/GMT+12",
    "UTC-11" to "Etc/GMT+11",
    "Hawaiian Standard Time" to "Pacific/Honolulu",
    "Alaskan Standard Time" to "America/Anchorage",
    "Pacific Standard Time" to "America/Los_Angeles",
    "US Mountain Standard Time" to "America/Phoenix",
    "Mountain Standard Time" to "America/Denver",
    "Central America Standard Time" to "America/Guatemala",
    "Central Standard Time" to "America/Chicago",
    "Central Standard Time (Mexico)" to "America/Mexico_City",
    "Canada Central Standard Time" to "America/Regina",
    "SA Pacific Standard Time" to "America/Bogota",
    "Eastern Standard Time" to "America/New_York",
    "Atlantic Standard Time" to "America/Halifax",
    "Newfoundland Standard Time" to "America/St_Johns",
    "E. South America Standard Time" to "America/Sao_Paulo",
    "Argentina Standard Time" to "America/Argentina/Buenos_Aires",
    "SA Western Standard Time" to "America/La_Paz",
    "UTC" to "Etc/UTC",
    "GMT Standard Time" to "Europe/London",
    "Greenwich Standard Time" to "Atlantic/Reykjavik",
    "W. Europe Standard Time" to "Europe/Berlin",
    "Central Europe Standard Time" to "Europe/Budapest",
    "Romance Standard Time" to "Europe/Paris",
    "Central European Standard Time" to "Europe/Warsaw",
    "W. Central Africa Standard Time" to "Africa/Lagos",
    "GTB Standard Time" to "Europe/Bucharest",
    "E. Europe Standard Time" to "Europe/Chisinau",
    "FLE Standard Time" to "Europe/Kiev",
    "Israel Standard Time" to "Asia/Jerusalem",
    "Egypt Standard Time" to "Africa/Cairo",
    "South Africa Standard Time" to "Africa/Johannesburg",
    "Turkey Standard Time" to "Europe/Istanbul",
    "Russian Standard Time" to "Europe/Moscow",
    "Arab Standard Time" to "Asia/Riyadh",
    "Arabian Standard Time" to "Asia/Dubai",
    "Iran Standard Time" to "Asia/Tehran",
    "Pakistan Standard Time" to "Asia/Karachi",
    "India Standard Time" to "Asia/Kolkata",
    "Nepal Standard Time" to "Asia/Katmandu",
    "Bangladesh Standard Time" to "Asia/Dhaka",
    "SE Asia Standard Time" to "Asia/Bangkok",
    "China Standard Time" to "Asia/Shanghai",
    "Singapore Standard Time" to "Asia/Singapore",
    "Taipei Standard Time" to "Asia/Taipei",
    "W. Australia Standard Time" to "Australia/Perth",
    "Tokyo Standard Time" to "Asia/Tokyo",
    "Korea Standard Time" to "Asia/Seoul",
    "Cen. Australia Standard Time" to "Australia/Adelaide",
    "AUS Eastern Standard Time" to "Australia/Sydney",
    "E. Australia Standard Time" to "Australia/Brisbane",
    "New Zealand Standard Time" to "Pacific/Auckland"
)

private val utcOffsetInDisplayName = Regex("""\(UTC([+-])(\d{2}):(\d{2})\)""")

internal object IcsTimeZones {

    fun zoneNamed(zoneName: String): TimeZone {
        val trimmedName = zoneName.trim().removePrefix("\"").removeSuffix("\"")
        timeZoneOrNull(trimmedName)?.let { return it }
        ianaZonesByWindowsName[trimmedName]?.let(::timeZoneOrNull)?.let { return it }
        utcOffsetInDisplayName.find(trimmedName)?.let { match ->
            val (sign, hours, minutes) = match.destructured
            val direction = if (sign == "-") -1 else 1
            return FixedOffsetTimeZone(UtcOffset(hours = direction * hours.toInt(), minutes = direction * minutes.toInt()))
        }
        return TimeZone.currentSystemDefault()
    }

    private fun timeZoneOrNull(zoneName: String): TimeZone? =
        try {
            TimeZone.of(zoneName)
        } catch (_: Exception) {
            null
        }
}
