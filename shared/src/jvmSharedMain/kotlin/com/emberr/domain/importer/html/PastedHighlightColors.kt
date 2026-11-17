package com.emberr.domain.importer.html

private const val LIGHTEST_CHANNEL_OF_PAGE_BACKGROUND = 235
private const val DARKEST_CHANNEL_OF_PAGE_BACKGROUND = 40
private const val GREY_SATURATION_LIMIT = 0.15
private const val INVISIBLE_ALPHA_LIMIT = 0.1

private val hexColor = Regex("#([0-9a-fA-F]{3,8})\\b")
private val functionalColor = Regex("rgba?\\(([^)]*)\\)")
private val namedColors = mapOf(
    "yellow" to Triple(255, 255, 0),
    "lime" to Triple(0, 255, 0),
    "red" to Triple(255, 0, 0),
    "blue" to Triple(0, 0, 255),
    "green" to Triple(0, 128, 0),
    "orange" to Triple(255, 165, 0),
    "pink" to Triple(255, 192, 203),
    "purple" to Triple(128, 0, 128),
    "violet" to Triple(238, 130, 238),
    "magenta" to Triple(255, 0, 255),
    "cyan" to Triple(0, 255, 255),
    "gray" to Triple(128, 128, 128),
    "grey" to Triple(128, 128, 128)
)

private class ParsedColor(val red: Int, val green: Int, val blue: Int, val alpha: Double)

internal object PastedHighlightColors {

    fun nearestHighlightColorName(cssValue: String): String? {
        val color = parse(cssValue) ?: return null
        if (color.alpha < INVISIBLE_ALPHA_LIMIT) return null
        val brightest = maxOf(color.red, color.green, color.blue)
        val darkest = minOf(color.red, color.green, color.blue)
        if (darkest >= LIGHTEST_CHANNEL_OF_PAGE_BACKGROUND || brightest <= DARKEST_CHANNEL_OF_PAGE_BACKGROUND) return null
        val saturation = (brightest - darkest).toDouble() / brightest
        if (saturation < GREY_SATURATION_LIMIT) return "grey"
        val hue = hueOf(color, brightest, darkest)
        return when {
            hue < 15 || hue >= 345 -> "red"
            hue < 40 -> "orange"
            hue < 65 -> "yellow"
            hue < 85 -> "lime"
            hue < 165 -> "green"
            hue < 255 -> "blue"
            hue < 290 -> "purple"
            else -> "pink"
        }
    }

    private fun hueOf(color: ParsedColor, brightest: Int, darkest: Int): Double {
        val range = (brightest - darkest).toDouble()
        val sixthOfCircle = when (brightest) {
            color.red -> (color.green - color.blue) / range
            color.green -> 2 + (color.blue - color.red) / range
            else -> 4 + (color.red - color.green) / range
        }
        return (sixthOfCircle * 60 + 360) % 360
    }

    private fun parse(cssValue: String): ParsedColor? {
        hexColor.find(cssValue)?.let { match -> return parseHex(match.groupValues[1]) }
        functionalColor.find(cssValue)?.let { match -> return parseFunctional(match.groupValues[1]) }
        val namedColor = cssValue.split(' ', ',').firstNotNullOfOrNull { word -> namedColors[word.trim()] } ?: return null
        return ParsedColor(namedColor.first, namedColor.second, namedColor.third, alpha = 1.0)
    }

    private fun parseHex(digits: String): ParsedColor? {
        val fullDigits = when (digits.length) {
            3, 4 -> digits.map { "$it$it" }.joinToString("")
            6, 8 -> digits
            else -> return null
        }
        val channels = fullDigits.chunked(2).map { it.toInt(16) }
        return ParsedColor(channels[0], channels[1], channels[2], alpha = channels.getOrNull(3)?.div(255.0) ?: 1.0)
    }

    private fun parseFunctional(arguments: String): ParsedColor? {
        val parts = arguments.split(',', ' ', '/').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.size < 3) return null
        val channels = parts.take(3).map { part ->
            if (part.endsWith('%')) (part.removeSuffix("%").toDoubleOrNull() ?: return null) * 255 / 100
            else part.toDoubleOrNull() ?: return null
        }
        val alpha = parts.getOrNull(3)?.let { part ->
            if (part.endsWith('%')) part.removeSuffix("%").toDoubleOrNull()?.div(100) else part.toDoubleOrNull()
        } ?: 1.0
        return ParsedColor(channels[0].toInt(), channels[1].toInt(), channels[2].toInt(), alpha)
    }
}
