@file:OptIn(ExperimentalLayoutApi::class)

package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.domain.database.DatabaseStyleTarget
import com.emberr.domain.database.styleOf
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCellStyle
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.TextAlignment
import com.emberr.presentation.shared.components.EmberrColorSwatch
import com.emberr.presentation.shared.components.colorSwatchRowMinWidth
import com.emberr.presentation.shared.components.label
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.palette
import emberr.shared.generated.resources.textalign_center2
import emberr.shared.generated.resources.textalign_left2
import emberr.shared.generated.resources.textalign_right2
import org.jetbrains.compose.resources.DrawableResource
import emberr.shared.generated.resources.database_align_center
import emberr.shared.generated.resources.database_align_left
import emberr.shared.generated.resources.database_align_right
import emberr.shared.generated.resources.database_alignment
import emberr.shared.generated.resources.database_default_color
import emberr.shared.generated.resources.database_style_cell
import emberr.shared.generated.resources.database_style_column
import emberr.shared.generated.resources.database_style_row
import emberr.shared.generated.resources.editor_table_background_color
import emberr.shared.generated.resources.editor_table_text_color
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun databaseTextColorNamed(colorName: String?): Color? {
    val isDarkTheme = LocalAppIsDark.current
    return HighlightColor.entries.firstOrNull { it.storageName == colorName }?.backgroundFor(!isDarkTheme)
}

@Composable
internal fun databaseBackgroundColorNamed(colorName: String?): Color? {
    val isDarkTheme = LocalAppIsDark.current
    return HighlightColor.entries.firstOrNull { it.storageName == colorName }?.backgroundFor(isDarkTheme)
}

@Composable
internal fun DatabaseStyleOptions(
    block: DatabaseBlock,
    rowNoteId: String,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor
) {
    DatabaseStyleOption(label = stringResource(Res.string.database_style_cell), target = DatabaseStyleTarget.CELL, block = block, rowNoteId = rowNoteId, column = column, editor = editor)
    DatabaseStyleOption(label = stringResource(Res.string.database_style_row), target = DatabaseStyleTarget.ROW, block = block, rowNoteId = rowNoteId, column = column, editor = editor)
    DatabaseStyleOption(label = stringResource(Res.string.database_style_column), target = DatabaseStyleTarget.COLUMN, block = block, rowNoteId = rowNoteId, column = column, editor = editor)
}

@Composable
private fun DatabaseStyleOption(
    label: String,
    target: DatabaseStyleTarget,
    block: DatabaseBlock,
    rowNoteId: String,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor
) {
    DatabaseMenuLayer(
        title = label,
        anchor = { openLayer ->
            DatabaseMenuOption(label = label, icon = { DatabaseOptionIcon(Res.drawable.palette) }, onClick = openLayer)
        }
    ) { _ ->
        DatabaseStyleChoices(block = block, target = target, rowNoteId = rowNoteId, column = column, editor = editor)
    }
}

@Composable
internal fun DatabaseStyleChoices(
    block: DatabaseBlock,
    target: DatabaseStyleTarget,
    rowNoteId: String,
    column: DatabaseColumnTarget,
    editor: DatabaseBlockEditor
) {
    val style = block.styleOf(target, rowNoteId, column)
    fun choose(newStyle: DatabaseCellStyle) = editor.setStyle(block.id, target, rowNoteId, column, newStyle)

    DatabaseMenuSectionLabel(text = stringResource(Res.string.editor_table_text_color))
    DatabaseStyleColorChoices(
        selectedColorName = style.textColorName,
        colorOf = { databaseTextColorNamed(it.storageName) },
        onColorChosen = { choose(style.copy(textColorName = it)) }
    )

    DatabaseMenuSectionDivider()
    DatabaseMenuSectionLabel(text = stringResource(Res.string.editor_table_background_color))
    DatabaseStyleColorChoices(
        selectedColorName = style.backgroundColorName,
        colorOf = { databaseBackgroundColorNamed(it.storageName) },
        onColorChosen = { choose(style.copy(backgroundColorName = it)) }
    )

    DatabaseMenuSectionDivider()
    DatabaseMenuSectionLabel(text = stringResource(Res.string.database_alignment))
    DatabaseAlignmentOptions(selectedAlignment = style.alignment) { choose(style.copy(alignment = it)) }
}

@Composable
internal fun DatabaseAlignmentOptions(selectedAlignment: TextAlignment?, onAlignmentChosen: (TextAlignment?) -> Unit) {
    DatabaseAlignmentOption(stringResource(Res.string.database_align_left), Res.drawable.textalign_left2, TextAlignment.LEFT, selectedAlignment, onAlignmentChosen)
    DatabaseAlignmentOption(stringResource(Res.string.database_align_center), Res.drawable.textalign_center2, TextAlignment.CENTER, selectedAlignment, onAlignmentChosen)
    DatabaseAlignmentOption(stringResource(Res.string.database_align_right), Res.drawable.textalign_right2, TextAlignment.RIGHT, selectedAlignment, onAlignmentChosen)
}

@Composable
private fun DatabaseAlignmentOption(
    label: String,
    icon: DrawableResource,
    alignment: TextAlignment,
    selectedAlignment: TextAlignment?,
    onAlignmentChosen: (TextAlignment?) -> Unit
) {
    val isSelected = selectedAlignment == alignment
    DatabaseMenuOption(
        label = label,
        isSelected = isSelected,
        icon = { DatabaseOptionIcon(icon) },
        onClick = { onAlignmentChosen(if (isSelected) null else alignment) }
    )
}

@Composable
internal fun DatabaseStyleColorChoices(
    selectedColorName: String?,
    colorOf: @Composable (HighlightColor) -> Color?,
    onColorChosen: (String?) -> Unit,
    customColorSwatch: (@Composable () -> Unit)? = null
) {
    val shownSuggestedColors = suggestedColorsShownWith(selectedColorName)
    val defaultColorCircleCount = 1
    val customColorCircleCount = if (customColorSwatch != null) 1 else 0
    val circleCount = defaultColorCircleCount + shownSuggestedColors.size + customColorCircleCount
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DatabaseMenuTextInset, vertical = 4.dp)
            .widthIn(min = colorSwatchRowMinWidth(circleCount)),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EmberrColorSwatch(
            color = null,
            label = stringResource(Res.string.database_default_color),
            isSelected = selectedColorName == null,
            onClick = { onColorChosen(null) }
        )
        shownSuggestedColors.forEach { highlightColor ->
            EmberrColorSwatch(
                color = colorOf(highlightColor),
                label = highlightColor.label(),
                isSelected = selectedColorName == highlightColor.storageName,
                onClick = { onColorChosen(highlightColor.storageName) }
            )
        }
        customColorSwatch?.invoke()
    }
}

private fun suggestedColorsShownWith(selectedColorName: String?): List<HighlightColor> {
    val savedColorOutsideSuggestions = HighlightColor.namedOrNull(selectedColorName)?.takeIf { it !in HighlightColor.suggestedColors }
    return HighlightColor.suggestedColors + listOfNotNull(savedColorOutsideSuggestions)
}
