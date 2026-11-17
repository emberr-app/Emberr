package com.emberr.presentation.shared.editor.formatting

internal const val HighlightFormatName = "highlight"
internal const val TextColorFormatName = "textcolor"
internal const val BackgroundFormatName = "background"
internal const val ColorPickerFormatName = "color"
internal const val RemoveColorKeyword = "none"

internal fun formatWithColor(formatName: String, colorName: String?): String = "$formatName:${colorName ?: RemoveColorKeyword}"
