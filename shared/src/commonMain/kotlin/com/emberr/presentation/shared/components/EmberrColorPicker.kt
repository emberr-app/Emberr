package com.emberr.presentation.shared.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerTickHapticFeedback
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import emberr.shared.generated.resources.components_done
import emberr.shared.generated.resources.components_hex_code
import emberr.shared.generated.resources.components_hex_code_invalid
import emberr.shared.generated.resources.components_preview
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private val ColorPickerMenuWidth = 300.dp
private val ColorPickerMenuPadding = 16.dp
private val ColorFieldHeight = 56.dp
private val ColorFieldShape = RoundedCornerShape(12.dp)
private val ColorFieldSwatchSize = 22.dp
private val PreviewCardHeight = 56.dp
private val PreviewCardShape = RoundedCornerShape(12.dp)
private val PickerLabelInset = 4.dp
private val PickerSectionSpacing = 16.dp
private val PickerLabelSpacing = 8.dp
private val ColorGridCornerRadius = 10.dp
private val ColorGridShape = RoundedCornerShape(ColorGridCornerRadius)
private val ColorGridRowCount = ColorGridHexRows.size
private val ColorGridColumnCount = ColorGridHexRows.first().size
private val SelectedCellRingWidth = 2.dp

/** A row that shows a color and opens the color picker: a submenu on desktop, a bottom sheet on phone. */
@Composable
fun EmberrColorPickerField(
    label: String,
    colorHex: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isDesktopPlatform) {
        EmberrDesktopSubmenu(
            modifier = modifier,
            opensOnHover = false,
            menuWidthEstimate = ColorPickerMenuWidth,
            anchor = { openPicker, _ -> ColorField(label = label, colorHex = colorHex, onClick = openPicker) }
        ) { isOpen, closePicker ->
            EmberrDesktopMenu(
                expanded = isOpen,
                onDismissRequest = closePicker,
                modifier = Modifier.width(ColorPickerMenuWidth)
            ) {
                EmberrColorPicker(
                    colorHex = colorHex,
                    onColorChange = onColorChange,
                    modifier = Modifier.padding(ColorPickerMenuPadding)
                )
            }
        }
        return
    }

    var isSheetOpen by remember { mutableStateOf(false) }
    ColorField(label = label, colorHex = colorHex, onClick = { isSheetOpen = true }, modifier = modifier)
    EmberrColorPickerSheet(
        expanded = isSheetOpen,
        title = label,
        colorHex = colorHex,
        onColorChange = onColorChange,
        onDismiss = { isSheetOpen = false }
    )
}

/** A bottom sheet with the color picker and a Done button, for opening the picker from any button on phone. */
@Composable
fun EmberrColorPickerSheet(
    expanded: Boolean,
    title: String,
    colorHex: String,
    onColorChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = title
    ) { closeAnd ->
        EmberrColorPicker(colorHex = colorHex, onColorChange = onColorChange)
        EmberrButtonPrimary(
            text = stringResource(Res.string.components_done),
            onClick = { closeAnd(onDismiss) },
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        )
    }
}

/** The color picker itself: a preview card, the color grid, and a field for typing a hex code. */
@Composable
fun EmberrColorPicker(
    colorHex: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var typedHexDigits by remember { mutableStateOf<String?>(null) }
    val color = colorOfHex(colorHex)
    val currentTypedHexDigits = typedHexDigits
    val isTypedHexInvalid = currentTypedHexDigits != null && normalizedHexColorOrNull(currentTypedHexDigits) == null

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(PreviewCardHeight)
                .clip(PreviewCardShape)
                .background(color)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = stringResource(Res.string.components_preview),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = readableTextColorOn(color),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        ColorGrid(
            selectedColorHex = colorHex,
            onPick = { pickedColorHex ->
                typedHexDigits = null
                onColorChange(pickedColorHex)
            },
            modifier = Modifier.padding(top = PickerSectionSpacing)
        )

        ColorPickerLabel(text = stringResource(Res.string.components_hex_code), modifier = Modifier.padding(top = PickerSectionSpacing, bottom = PickerLabelSpacing))
        EmberrTextField(
            value = typedHexDigits ?: colorHex.removePrefix("#"),
            onValueChange = { text ->
                val digits = text.filter { character -> character != '#' && !character.isWhitespace() }.take(HEX_DIGIT_COUNT)
                typedHexDigits = digits
                normalizedHexColorOrNull(digits)?.let(onColorChange)
            },
            visualTransformation = HashPrefixTransformation,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii
            ),
            modifier = Modifier.fillMaxWidth()
        )
        if (isTypedHexInvalid) {
            ColorPickerLabel(
                text = stringResource(Res.string.components_hex_code_invalid),
                isError = true,
                modifier = Modifier.padding(top = PickerLabelSpacing)
            )
        }
    }
}

/** The 12-column grid of colors, where a tap or a drag across it picks a color. */
@Composable
private fun ColorGrid(
    selectedColorHex: String,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnPick by rememberUpdatedState(onPick)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ColorGridShape)
            .emberrBorder(ColorGridShape)
            .drawBehind { drawGridColorsWithoutSeams() }
            .pointerInput(Unit) { pickColorsWhileDragging(onPick = { colorHex -> latestOnPick(colorHex) }) }
    ) {
        ColorGridHexRows.forEachIndexed { rowIndex, rowColorHexes ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowColorHexes.forEachIndexed { columnIndex, cellColorHex ->
                    ColorGridCell(
                        colorHex = cellColorHex,
                        isSelected = cellColorHex == selectedColorHex,
                        selectedRingShape = selectedRingShapeAt(rowIndex, columnIndex),
                        onClick = { onPick(cellColorHex) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Picks the color under the finger as it drags across the grid, with a small tick each time the color changes. */
private suspend fun PointerInputScope.pickColorsWhileDragging(onPick: (String) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var isDragging = false
        var lastPickedColorHex: String? = null
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { pointerChange -> pointerChange.id == down.id } ?: break
            if (!change.pressed || (!isDragging && change.isConsumed)) break
            if (!isDragging) isDragging = (change.position - down.position).getDistance() > viewConfiguration.touchSlop
            if (!isDragging) continue
            change.consume()
            val colorHexUnderFinger = gridColorHexAt(change.position, size)
            if (colorHexUnderFinger != lastPickedColorHex) {
                triggerTickHapticFeedback()
                lastPickedColorHex = colorHexUnderFinger
                onPick(colorHexUnderFinger)
            }
        }
    }
}

/** Paints all grid colors with edges on whole pixels, so no thin lines show between cells. */
private fun DrawScope.drawGridColorsWithoutSeams() {
    ColorGridColorRows.forEachIndexed { rowIndex, rowColors ->
        val top = (size.height * rowIndex / ColorGridRowCount).roundToInt().toFloat()
        val bottom = (size.height * (rowIndex + 1) / ColorGridRowCount).roundToInt().toFloat()
        rowColors.forEachIndexed { columnIndex, cellColor ->
            val left = (size.width * columnIndex / ColorGridColumnCount).roundToInt().toFloat()
            val right = (size.width * (columnIndex + 1) / ColorGridColumnCount).roundToInt().toFloat()
            drawRect(color = cellColor, topLeft = Offset(left, top), size = Size(right - left, bottom - top))
        }
    }
}

/** Returns the hex code of the grid cell under the given point. */
private fun gridColorHexAt(position: Offset, gridSize: IntSize): String {
    val column = (position.x / gridSize.width * ColorGridColumnCount).toInt().coerceIn(0, ColorGridColumnCount - 1)
    val row = (position.y / gridSize.height * ColorGridRowCount).toInt().coerceIn(0, ColorGridRowCount - 1)
    return ColorGridHexRows[row][column]
}

/** Returns the selection border shape for a cell, rounded only on the grid's outer corners. */
private fun selectedRingShapeAt(rowIndex: Int, columnIndex: Int): Shape {
    val isTopRow = rowIndex == 0
    val isBottomRow = rowIndex == ColorGridRowCount - 1
    val isStartColumn = columnIndex == 0
    val isEndColumn = columnIndex == ColorGridColumnCount - 1
    /** Returns the grid's corner radius for a corner of the grid, and no rounding for any other corner. */
    fun cornerRadius(isGridCorner: Boolean) = if (isGridCorner) ColorGridCornerRadius else 0.dp
    return RoundedCornerShape(
        topStart = cornerRadius(isTopRow && isStartColumn),
        topEnd = cornerRadius(isTopRow && isEndColumn),
        bottomEnd = cornerRadius(isBottomRow && isEndColumn),
        bottomStart = cornerRadius(isBottomRow && isStartColumn)
    )
}

/** One grid cell: it handles taps and screen-reader labels, and draws the border when selected. */
@Composable
private fun ColorGridCell(
    colorHex: String,
    isSelected: Boolean,
    selectedRingShape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .then(
                if (isSelected) {
                    Modifier.border(SelectedCellRingWidth, readableTextColorOn(colorOfHex(colorHex)), selectedRingShape)
                } else {
                    Modifier
                }
            )
            .semantics {
                contentDescription = colorHex
                selected = isSelected
            }
            .clickable(onClick = onClick)
    )
}

private object HashPrefixTransformation : VisualTransformation {
    /** Shows a "#" in front of the typed digits without making it part of the text, so it can't be deleted. */
    override fun filter(text: AnnotatedString): TransformedText =
        TransformedText(
            AnnotatedString("#") + text,
            object : OffsetMapping {
                /** Moves a cursor position from the typed text to the shown text, which is one longer because of the "#". */
                override fun originalToTransformed(offset: Int): Int = offset + 1
                /** Moves a cursor position from the shown text back to the typed text, keeping it inside the typed digits. */
                override fun transformedToOriginal(offset: Int): Int = (offset - 1).coerceIn(0, text.length)
            }
        )
}

/** The field-styled row with a label, a color dot and an arrow that opens the picker. */
@Composable
private fun ColorField(
    label: String,
    colorHex: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(ColorFieldHeight)
            .clip(ColorFieldShape)
            .highContrastBorder(ColorFieldShape)
            .background(emberrControlContainerColor())
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(
            modifier = Modifier
                .size(ColorFieldSwatchSize)
                .background(colorOfHex(colorHex), CircleShape)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            painter = painterResource(Res.drawable.chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
    }
}

/** A small label above or below a picker section, shown in red for errors. */
@Composable
private fun ColorPickerLabel(
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = modifier.padding(start = PickerLabelInset)
    )
}
