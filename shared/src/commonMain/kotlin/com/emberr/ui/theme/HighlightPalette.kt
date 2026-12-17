// The highlight colors notes can use and the shades they are drawn with.
package com.emberr.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.emberr.domain.model.GREY_HIGHLIGHT_HEX
import com.emberr.domain.model.LIME_HIGHLIGHT_HEX
import com.emberr.domain.model.PINK_HIGHLIGHT_HEX
import com.emberr.domain.model.defaultHighlightColorName
import com.emberr.presentation.shared.components.colorpicker.savedCustomColorOrNull

enum class HighlightColor(
    val storageName: String,
    val lightBackground: Color,
    val darkBackground: Color,
    val cellBackgroundHex: String
) {
    YELLOW(defaultHighlightColorName, Color(0xFFFFF176), Color(0xFF6B5F10), HighlightCellBackgroundHex),
    LIME("lime", Color(0xFFDCE775), Color(0xFF55611A), LIME_HIGHLIGHT_HEX),
    GREY("grey", Color(0xFFD9D9D9), Color(0xFF4A4A4A), GREY_HIGHLIGHT_HEX),
    RED("red", Color(0xFFFFAB91), Color(0xFF6E2C1A), "#FFAB91"),
    BLUE("blue", Color(0xFF90CAF9), Color(0xFF1E3E5F), "#90CAF9"),
    GREEN("green", Color(0xFFA5D6A7), Color(0xFF1F4A26), "#A5D6A7"),
    ORANGE("orange", Color(0xFFFFCC80), Color(0xFF6B4415), "#FFCC80"),
    PINK("pink", Color(0xFFF8BBD0), Color(0xFF5E2740), PINK_HIGHLIGHT_HEX),
    PURPLE("purple", Color(0xFFD1C4E9), Color(0xFF3E2C5A), "#D1C4E9");

    fun backgroundFor(isDarkTheme: Boolean): Color = if (isDarkTheme) darkBackground else lightBackground

    companion object {
        val defaultColor = YELLOW
        val suggestedColors = listOf(YELLOW, GREEN, BLUE, PINK)

        fun named(storageName: String?): HighlightColor = namedOrNull(storageName) ?: defaultColor

        fun namedOrNull(storageName: String?): HighlightColor? = entries.firstOrNull { color -> color.storageName == storageName }

        fun suggestedColorsShownWith(savedColorName: String?): List<HighlightColor> {
            val savedColorOutsideSuggestions = namedOrNull(savedColorName)?.takeIf { it !in suggestedColors }
            return suggestedColors + listOfNotNull(savedColorOutsideSuggestions)
        }
    }
}

fun highlightBackgroundFor(storageName: String?, isDarkTheme: Boolean): Color =
    HighlightColor.named(storageName).backgroundFor(isDarkTheme)

private const val NoteHighlightAlpha = 0.6f

fun noteHighlightColorFor(storageName: String?, isDarkTheme: Boolean): Color =
    savedCustomColorOrNull(storageName) ?: highlightBackgroundFor(storageName, isDarkTheme).copy(alpha = NoteHighlightAlpha)

/** Whether a saved color name is one a note can draw: a named highlight color or a custom "#RRGGBB" color. */
fun isShownNoteColorName(storageName: String?): Boolean =
    HighlightColor.namedOrNull(storageName) != null || savedCustomColorOrNull(storageName) != null

fun HighlightColor.swatchColorOver(noteBackground: Color, isDarkTheme: Boolean): Color =
    backgroundFor(isDarkTheme).copy(alpha = NoteHighlightAlpha).compositeOver(noteBackground)

private class TextShades(val onLightTheme: Color, val onDarkTheme: Color)

private fun HighlightColor.textShades(): TextShades = when (this) {
    HighlightColor.YELLOW -> TextShades(Color(0xFFB8860B), Color(0xFFFDD835))
    HighlightColor.LIME -> TextShades(Color(0xFF689F38), Color(0xFF9CCC65))
    HighlightColor.GREY -> TextShades(Color(0xFF757575), Color(0xFFBDBDBD))
    HighlightColor.RED -> TextShades(Color(0xFFD32F2F), Color(0xFFEF5350))
    HighlightColor.BLUE -> TextShades(Color(0xFF1976D2), Color(0xFF42A5F5))
    HighlightColor.GREEN -> TextShades(Color(0xFF388E3C), Color(0xFF66BB6A))
    HighlightColor.ORANGE -> TextShades(Color(0xFFEF6C00), Color(0xFFFFA726))
    HighlightColor.PINK -> TextShades(Color(0xFFC2185B), Color(0xFFEC407A))
    HighlightColor.PURPLE -> TextShades(Color(0xFF7B1FA2), Color(0xFFAB47BC))
}

fun HighlightColor.textColorFor(isDarkTheme: Boolean): Color {
    val shades = textShades()
    return if (isDarkTheme) shades.onDarkTheme else shades.onLightTheme
}

fun noteTextColorFor(storageName: String?, isDarkTheme: Boolean): Color? =
    savedCustomColorOrNull(storageName) ?: HighlightColor.namedOrNull(storageName)?.textColorFor(isDarkTheme)
