// The shared color picker: color circles, the color grid with a hex field, and the menus and sheets that hold it.
package com.emberr.presentation.shared.components.colorpicker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.triggerTickHapticFeedback
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopSubmenu
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.visuals.emberrBorder
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_custom_color
import emberr.shared.generated.resources.components_done
import emberr.shared.generated.resources.components_hex_code
import emberr.shared.generated.resources.components_hex_code_invalid
import emberr.shared.generated.resources.components_preview
import emberr.shared.generated.resources.plus
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.math.sqrt

private val ColorPickerMenuWidth = 300.dp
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
internal val ColorSwatchSize = if (isDesktopPlatform) 32.dp else 36.dp
val ColorSwatchGap = 6.dp
private val SwatchRingWidth = 2.dp
private val SwatchRingGap = 2.dp
private val NoColorOutlineWidth = 1.dp
private val NoColorSlashWidth = 1.5.dp
private val CustomColorPlusIconSize = 17.dp
private val LineHeightTrimmedToLetter = LineHeightStyle(alignment = LineHeightStyle.Alignment.Center, trim = LineHeightStyle.Trim.Both)
private val CustomColorRainbow = Brush.sweepGradient(
    listOf(Color(0xFFFF5252), Color(0xFFFFD54F), Color(0xFF66BB6A), Color(0xFF4FC3F7), Color(0xFF7E57C2), Color(0xFFF06292), Color(0xFFFF5252))
)

/** A row of suggested color circles, ending with a custom color circle that opens the color grid: a submenu on desktop, a bottom sheet on phone. */
@Composable
fun EmberrColorSwatchRow(
    suggestedColorHexes: List<String>,
    colorHex: String,
    pickerTitle: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth()
    ) {
        suggestedColorHexes.forEach { suggestedColorHex ->
            EmberrColorSwatch(
                color = colorOfHex(suggestedColorHex),
                label = suggestedColorHex,
                isSelected = suggestedColorHex == colorHex,
                onClick = { onColorChange(suggestedColorHex) }
            )
        }
        EmberrCustomColorSwatch(
            pickerTitle = pickerTitle,
            colorHex = colorHex,
            isCustomColor = colorHex !in suggestedColorHexes,
            onColorChange = onColorChange
        )
    }
}

/** Spreads color circles across the full width, and makes the row at least wide enough for circleCount circles with a ColorSwatchGap between each, so menus that size to their content grow to fit; circles that still don't fit move to a new line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmberrColorSwatchFlowRow(circleCount: Int, modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(min = colorSwatchRowMinWidth(circleCount)),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(ColorSwatchGap),
        content = content
    )
}

/** The narrowest width that fits this many color circles on one line with a ColorSwatchGap between each pair. */
private fun colorSwatchRowMinWidth(circleCount: Int): Dp = ColorSwatchSize * circleCount + ColorSwatchGap * (circleCount - 1)

/** The custom color circle that ends a color row and opens the color grid: a submenu on desktop, a bottom sheet on phone. */
@Composable
fun EmberrCustomColorSwatch(
    pickerTitle: String,
    colorHex: String,
    isCustomColor: Boolean,
    onColorChange: (String) -> Unit
) {
    val customColor = if (isCustomColor) colorOfHex(colorHex) else null
    val label = stringResource(Res.string.components_custom_color)

    if (isDesktopPlatform) {
        EmberrDesktopSubmenu(
            opensOnHover = false,
            menuWidthEstimate = ColorPickerMenuWidth,
            anchor = { openPicker, _ ->
                EmberrColorSwatch(
                    color = customColor,
                    label = label,
                    isSelected = isCustomColor,
                    onClick = openPicker,
                    isCustomColorSwatch = true
                )
            }
        ) { isOpen, closePicker ->
            ColorPickerMenu(
                expanded = isOpen,
                colorHex = colorHex,
                onColorChange = onColorChange,
                onDismiss = closePicker
            )
        }
        return
    }

    var isSheetOpen by remember { mutableStateOf(false) }
    EmberrColorSwatch(
        color = customColor,
        label = label,
        isSelected = isCustomColor,
        onClick = { isSheetOpen = true },
        isCustomColorSwatch = true
    )
    EmberrColorPickerSheet(
        expanded = isSheetOpen,
        title = pickerTitle,
        colorHex = colorHex,
        onColorChange = onColorChange,
        onDismiss = { isSheetOpen = false }
    )
}

/** The custom color circle for saved colors: it calls onColorPicked for every finished pick and shows the last picked color, starting the picker from pickerStartColor when no custom color is saved. */
@Composable
fun EmberrCustomColorSwatchSavedOnPick(
    pickerTitle: String,
    savedCustomColorHex: String?,
    pickerStartColor: Color,
    onColorPicked: (String) -> Unit
) {
    var lastPickedColorHex by remember(savedCustomColorHex) { mutableStateOf<String?>(null) }
    val shownCustomColorHex = lastPickedColorHex ?: savedCustomColorHex
    EmberrCustomColorSwatch(
        pickerTitle = pickerTitle,
        colorHex = shownCustomColorHex ?: hexOfColor(pickerStartColor),
        isCustomColor = shownCustomColorHex != null,
        onColorChange = { colorHex ->
            lastPickedColorHex = colorHex
            onColorPicked(colorHex)
        }
    )
}

/** One color circle with a ring in its own color when selected and a thin slashed circle when the color is null; the custom color swatch adds a plus, on a rainbow until a color is picked, and centerLetter shows a letter in the middle. */
@Composable
fun EmberrColorSwatch(
    color: Color?,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCustomColorSwatch: Boolean = false,
    centerLetter: String? = null
) {
    val showsRainbow = isCustomColorSwatch && color == null
    val noColorMarkColor = MaterialTheme.colorScheme.outline
    val selectedRingColor = color ?: MaterialTheme.colorScheme.outline
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(ColorSwatchSize)
            .drawBehind {
                if (isSelected) drawSelectedRing(selectedRingColor)
                when {
                    showsRainbow -> drawCircle(CustomColorRainbow, radius = swatchFillRadius())
                    color != null -> drawCircle(color, radius = swatchFillRadius())
                    else -> drawNoColorMark(noColorMarkColor)
                }
            }
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics {
                contentDescription = label
                selected = isSelected
            }
    ) {
        if (isCustomColorSwatch) CustomColorPlusIcon(drawnOn = color)
        if (centerLetter != null) {
            Text(
                text = centerLetter,
                style = MaterialTheme.typography.labelSmall.copy(lineHeightStyle = LineHeightTrimmedToLetter),
                color = color?.let(::readableTextColorOn) ?: MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** Draws the plus sign on a custom color swatch: white on the rainbow, dark or white on a picked color so it stays readable. */
@Composable
private fun CustomColorPlusIcon(drawnOn: Color?) {
    Icon(
        painter = painterResource(Res.drawable.plus),
        contentDescription = null,
        tint = drawnOn?.let(::readableTextColorOn) ?: Color.White,
        modifier = Modifier.size(CustomColorPlusIconSize)
    )
}

/** Draws the ring that marks a selected swatch, along the swatch's outer edge. */
private fun DrawScope.drawSelectedRing(color: Color) {
    val ringWidth = SwatchRingWidth.toPx()
    drawCircle(color, radius = (size.minDimension - ringWidth) / 2, style = Stroke(width = ringWidth))
}

/** The radius of a swatch's filled circle, leaving room for the selected ring and the gap inside it. */
private fun DrawScope.swatchFillRadius(): Float = size.minDimension / 2 - (SwatchRingWidth + SwatchRingGap).toPx()

/** Draws the "no color" swatch: a thin circle with a diagonal line across it. */
private fun DrawScope.drawNoColorMark(color: Color) {
    val radius = swatchFillRadius()
    val outlineWidth = NoColorOutlineWidth.toPx()
    drawCircle(color, radius = radius - outlineWidth / 2, style = Stroke(width = outlineWidth))
    val diagonalReach = radius / sqrt(2f)
    drawLine(
        color,
        start = center + Offset(diagonalReach, -diagonalReach),
        end = center + Offset(-diagonalReach, diagonalReach),
        strokeWidth = NoColorSlashWidth.toPx()
    )
}

/** Opens the color picker from any button: a menu below that button on desktop, a bottom sheet on phone. Place it in the same Box as the button. */
@Composable
fun EmberrColorPickerPopup(
    expanded: Boolean,
    title: String,
    colorHex: String,
    onColorChange: (String) -> Unit,
    onDismiss: () -> Unit,
    desktopMenuOffset: DpOffset = DpOffset.Zero
) {
    if (isDesktopPlatform) {
        ColorPickerMenu(expanded = expanded, colorHex = colorHex, onColorChange = onColorChange, onDismiss = onDismiss, offset = desktopMenuOffset)
    } else {
        EmberrColorPickerSheet(expanded = expanded, title = title, colorHex = colorHex, onColorChange = onColorChange, onDismiss = onDismiss)
    }
}

/** A desktop menu row that opens the color grid beside it on hover or click and calls onColorPicked for every finished pick, keeping the grid open. */
@Composable
fun EmberrDesktopColorPickerSubmenu(
    startColorHex: String,
    onColorPicked: (String) -> Unit,
    modifier: Modifier = Modifier,
    anchor: @Composable (openPicker: () -> Unit, isPickerOpen: Boolean) -> Unit
) {
    EmberrDesktopSubmenu(
        modifier = modifier,
        menuWidthEstimate = ColorPickerMenuWidth,
        anchor = anchor
    ) { isOpen, closePicker ->
        ColorPickerMenu(
            expanded = isOpen,
            colorHex = startColorHex,
            onColorChange = onColorPicked,
            onDismiss = closePicker
        )
    }
}

/** The desktop menu that holds the color picker. */
@Composable
private fun ColorPickerMenu(
    expanded: Boolean,
    colorHex: String,
    onColorChange: (String) -> Unit,
    onDismiss: () -> Unit,
    offset: DpOffset = DpOffset.Zero
) {
    EmberrDesktopMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.width(ColorPickerMenuWidth),
        offset = offset
    ) {
        EmberrColorPicker(
            colorHex = colorHex,
            onColorChange = onColorChange,
            modifier = Modifier.padding(EmberrDesktopMenuFieldPadding)
        )
    }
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

/** The color picker itself: a preview card, the color grid, and a field for typing a hex code; onColorChange runs for each finished pick (a tap, a drag let go, a valid typed hex code), and a drag only previews its colors until it is let go. */
@Composable
fun EmberrColorPicker(
    colorHex: String,
    onColorChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var typedHexDigits by remember { mutableStateOf<String?>(null) }
    var draggedColorHex by remember { mutableStateOf<String?>(null) }
    var lastPickedColorHex by remember(colorHex) { mutableStateOf<String?>(null) }
    val shownColorHex = draggedColorHex ?: lastPickedColorHex ?: colorHex
    val color = colorOfHex(shownColorHex)

    /** Ends a drag preview, keeps showing the picked color and reports it. */
    fun finishPick(pickedColorHex: String) {
        draggedColorHex = null
        lastPickedColorHex = pickedColorHex
        onColorChange(pickedColorHex)
    }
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
            selectedColorHex = shownColorHex,
            onDragPick = { dragColorHex ->
                typedHexDigits = null
                draggedColorHex = dragColorHex
            },
            onPick = { pickedColorHex ->
                typedHexDigits = null
                finishPick(pickedColorHex)
            },
            modifier = Modifier.padding(top = PickerSectionSpacing)
        )

        ColorPickerLabel(text = stringResource(Res.string.components_hex_code), modifier = Modifier.padding(top = PickerSectionSpacing, bottom = PickerLabelSpacing))
        EmberrTextField(
            value = typedHexDigits ?: shownColorHex.removePrefix("#"),
            onValueChange = { text ->
                val digits = text.filter { character -> character != '#' && !character.isWhitespace() }.take(HEX_DIGIT_COUNT)
                typedHexDigits = digits
                val typedColorHex = normalizedHexColorOrNull(digits)
                if (typedColorHex != null) finishPick(typedColorHex)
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

/** The 12-column grid of colors: onDragPick runs for each color a drag passes over, and onPick for a tapped color or the color a drag is let go on. */
@Composable
private fun ColorGrid(
    selectedColorHex: String,
    onDragPick: (String) -> Unit,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnDragPick by rememberUpdatedState(onDragPick)
    val latestOnPick by rememberUpdatedState(onPick)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(ColorGridShape)
            .emberrBorder(ColorGridShape)
            .drawBehind { drawGridColorsWithoutSeams() }
            .pointerInput(Unit) {
                pickColorsWhileDragging(
                    onDragPick = { colorHex -> latestOnDragPick(colorHex) },
                    onDragFinished = { colorHex -> latestOnPick(colorHex) }
                )
            }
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

/** Calls onDragPick with the color under the finger as it drags across the grid, with a small tick each time the color changes, and onDragFinished with the last color when the drag is let go. */
private suspend fun PointerInputScope.pickColorsWhileDragging(onDragPick: (String) -> Unit, onDragFinished: (String) -> Unit) {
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
                onDragPick(colorHexUnderFinger)
            }
        }
        val finalColorHex = lastPickedColorHex
        if (finalColorHex != null) onDragFinished(finalColorHex)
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
