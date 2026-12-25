// The size a text file window was last given, and how it is written in the settings.
package com.emberr.domain.textfile

private const val SEPARATOR = "x"

/** The width and height of a window in dp. */
data class TextFileWindowSize(val width: Float, val height: Float) {
    /** Writes the size as one setting, such as "900.0x800.0". */
    fun toSetting(): String = "$width$SEPARATOR$height"
}

/** Reads a saved size, or returns null when there is none or it makes no sense. */
fun textFileWindowSizeFrom(setting: String?): TextFileWindowSize? {
    if (setting == null) return null
    val width = setting.substringBefore(SEPARATOR).toFloatOrNull() ?: return null
    val height = setting.substringAfter(SEPARATOR).toFloatOrNull() ?: return null
    if (!(width > 0f && height > 0f)) return null
    return TextFileWindowSize(width, height)
}
