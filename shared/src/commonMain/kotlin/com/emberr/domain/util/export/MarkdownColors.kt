package com.emberr.domain.util.export

private const val ExportedHighlightAlpha = "0.2"
private val CustomColorHexPattern = Regex("#[0-9A-Fa-f]{6}")

private val highlightRedGreenBlueByColorName = mapOf(
    "yellow" to "255, 241, 118",
    "lime" to "220, 231, 117",
    "grey" to "217, 217, 217",
    "red" to "255, 171, 145",
    "blue" to "144, 202, 249",
    "green" to "165, 214, 167",
    "orange" to "255, 204, 128",
    "pink" to "248, 187, 208",
    "purple" to "209, 196, 233"
)

private val textColorHexByColorName = mapOf(
    "yellow" to "#B7950B",
    "lime" to "#7CB342",
    "grey" to "#8C8C8C",
    "red" to "#E53935",
    "blue" to "#1E88E5",
    "green" to "#43A047",
    "orange" to "#F57C00",
    "pink" to "#D81B60",
    "purple" to "#8E24AA"
)

internal fun customColorHexOrNull(text: String): String? = text.takeIf(CustomColorHexPattern::matches)?.uppercase()

internal fun markdownHighlightBackgroundFor(colorName: String): String? =
    highlightRedGreenBlueByColorName[colorName]?.let { redGreenBlue -> "rgba($redGreenBlue, $ExportedHighlightAlpha)" }
        ?: customColorHexOrNull(colorName)

internal fun markdownTextColorHexFor(colorName: String): String? = textColorHexByColorName[colorName] ?: customColorHexOrNull(colorName)

internal fun textColorNameForMarkdownHex(hex: String): String? =
    textColorHexByColorName.entries.firstOrNull { (_, colorHex) -> colorHex.equals(hex, ignoreCase = true) }?.key
        ?: customColorHexOrNull(hex)
