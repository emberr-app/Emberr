package com.emberr.presentation.shared.components.colorpicker

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlin.math.max
import kotlin.math.min

internal val ColorGridHexRows = listOf(
    listOf("#FFFFFF", "#E8E8E8", "#D1D1D1", "#B9B9B9", "#A2A2A2", "#8B8B8B", "#747474", "#5D5D5D", "#464646", "#2E2E2E", "#171717", "#000000"),
    listOf("#551112", "#492100", "#3C2B00", "#2D3100", "#003909", "#00372C", "#00353A", "#003249", "#14295F", "#331F5A", "#451749", "#511130"),
    listOf("#79191B", "#673200", "#553E00", "#414700", "#005211", "#004E40", "#004C53", "#004867", "#1F3C86", "#492E7F", "#632267", "#731946"),
    listOf("#9E2225", "#874300", "#705300", "#575E00", "#006B19", "#006755", "#00646D", "#006086", "#2B4FB0", "#613EA6", "#822E88", "#96225C"),
    listOf("#C92F33", "#AC5700", "#906B00", "#707900", "#008A23", "#00856E", "#00818C", "#007BAB", "#3967DF", "#7D51D2", "#A53EAD", "#BF2F77"),
    listOf("#ED4A49", "#D36D00", "#B08400", "#8A9500", "#05A92E", "#00A388", "#009FAC", "#0097D2", "#5183FF", "#986BF6", "#C657CD", "#E34992"),
    listOf("#FF7871", "#FB8304", "#D29F00", "#A5B300", "#50C45A", "#00C3A3", "#00BECD", "#00B5FA", "#7DA5FF", "#B091FF", "#DF7BE5", "#FB70AD"),
    listOf("#FFA59E", "#FFAA6F", "#EAB946", "#BECB58", "#84D987", "#3ADEBC", "#00DAEB", "#72CDFF", "#A3C0FF", "#C6B3FF", "#EEA0F3", "#FF9FC5"),
    listOf("#FFC8C3", "#FFCBA9", "#F3D392", "#D5DF9A", "#B3E8B3", "#95EBD4", "#8CE9F4", "#ABE0FF", "#C5D8FF", "#DAD0FF", "#F6C4F9", "#FFC5DA"),
    listOf("#FFE4E1", "#FFE6D5", "#FBE9C6", "#EAF0CA", "#D7F5D7", "#C9F7E9", "#C5F6FB", "#D6EFFF", "#E2EBFF", "#ECE7FF", "#FDE0FE", "#FFE2EC")
)

internal val ColorGridColorRows = ColorGridHexRows.map { rowColorHexes -> rowColorHexes.map(::colorOfHex) }

private val ReadableDarkTextColor = Color(0xFF1A1A1A)
internal const val HEX_DIGIT_COUNT = 6

/** Returns the color code as "#RRGGBB" in capitals, or null if it is not exactly 6 hex digits. */
internal fun normalizedHexColorOrNull(text: String): String? {
    val digits = text.trim().removePrefix("#")
    val isHex = digits.length == HEX_DIGIT_COUNT && digits.all { it in '0'..'9' || it.lowercaseChar() in 'a'..'f' }
    return if (isHex) "#" + digits.uppercase() else null
}

/** Returns a saved color value as "#RRGGBB" when it is a custom color code, or null when it is a named color or nothing. */
internal fun savedCustomColorHexOrNull(savedColorValue: String?): String? = savedColorValue?.let(::normalizedHexColorOrNull)

/** Returns the color of a saved custom color code, or null when the saved value is a named color or nothing. */
internal fun savedCustomColorOrNull(savedColorValue: String?): Color? = savedCustomColorHexOrNull(savedColorValue)?.let(::colorOfHex)

/** Turns a "#RRGGBB" code into a color, or grey if the code is not valid. */
internal fun colorOfHex(colorHex: String): Color {
    val digits = normalizedHexColorOrNull(colorHex)?.removePrefix("#") ?: return Color.Gray
    return Color(digits.toLong(16) or 0xFF000000)
}

/** Turns a color into a "#RRGGBB" code, leaving out its transparency. */
internal fun hexOfColor(color: Color): String =
    "#" + (color.toArgb() and 0xFFFFFF).toString(16).padStart(HEX_DIGIT_COUNT, '0').uppercase()

/** Returns dark or white, whichever text color is easier to read on the given background. */
internal fun readableTextColorOn(background: Color): Color =
    if (contrastRatio(background, ReadableDarkTextColor) >= contrastRatio(background, Color.White)) ReadableDarkTextColor else Color.White

/** Returns how much two colors stand out from each other, from 1 (the same) to 21 (black and white). */
private fun contrastRatio(first: Color, second: Color): Float {
    val lighter = max(first.luminance(), second.luminance())
    val darker = min(first.luminance(), second.luminance())
    return (lighter + 0.05f) / (darker + 0.05f)
}
