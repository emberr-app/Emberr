// The What's New preview that plays the custom text color pick on desktop and phone.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.colorpicker.EmberrColorPicker
import com.emberr.presentation.shared.components.colorpicker.colorOfHex
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.colorpicker.hexOfColor
import com.emberr.presentation.shared.editor.selection.colorMenuItem
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.SlashMenuSectionData
import com.emberr.presentation.shared.editor.toolbar.FloatingTextAndBackgroundColors
import com.emberr.presentation.shared.editor.toolbar.InlineFormatButtons
import com.emberr.presentation.shared.editor.toolbar.ToolbarButton
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.textColorFor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.background_color
import emberr.shared.generated.resources.editor_formatting
import emberr.shared.generated.resources.editor_text_color
import emberr.shared.generated.resources.keyboard
import emberr.shared.generated.resources.whatsnew_preview_custom_colors_mint
import emberr.shared.generated.resources.whatsnew_preview_custom_colors_seedlings
import emberr.shared.generated.resources.whatsnew_preview_custom_colors_title
import emberr.shared.generated.resources.whatsnew_preview_custom_colors_tomatoes
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val FormattingMenuWidth = 240.dp
private val ColorSubmenuWidth = 230.dp
private val ColorSubmenuMaxHeight = 300.dp
private val ColorPickerPopupWidth = 300.dp
private val ColorPickerPopupRaise = 120.dp
private val MenuGap = 4.dp
private val RightClickPointX = 60.dp
private val RightClickPointBelowLineTop = 34.dp
private val MobilePickerShownHeight = 380.dp
private val MobileToolbarIconSize = 18.dp
private val PickedColorStepDelay = 350.milliseconds
private val PickedColorHexSteps = listOf("#0097D2", "#009FAC", "#00A388")
private const val DEFAULT_TEXT_COLOR_ROW_COUNT = 1
private const val NO_MENU_ROW_SELECTED = -1

/** Loops the custom color steps: select a line, open the Color submenu, pick a custom color. */
@Composable
internal fun CustomColorsUpdatePreview() {
    val isDarkTheme = LocalAppIsDark.current
    val startColorHex = hexOfColor(HighlightColor.defaultColor.textColorFor(isDarkTheme))

    var isLineSelected by remember { mutableStateOf(false) }
    var isLineColored by remember { mutableStateOf(false) }
    var isFormattingMenuShown by remember { mutableStateOf(false) }
    var formattingMenuSelectedIndex by remember { mutableIntStateOf(NO_MENU_ROW_SELECTED) }
    var isColorSubmenuShown by remember { mutableStateOf(false) }
    var colorSubmenuSelectedIndex by remember { mutableIntStateOf(NO_MENU_ROW_SELECTED) }
    var isColorPickerShown by remember { mutableStateOf(false) }
    var isMobileColorCardShown by remember { mutableStateOf(false) }
    var pickedColorHex by remember { mutableStateOf(startColorHex) }

    val formattingItems = formattingPreviewMenuItems()
    val colorItem = colorMenuItem(onSetTextColor = {}, onSetBackgroundColor = null)
    val formattingSections = listOf(
        SlashMenuSectionData(title = stringResource(Res.string.editor_formatting), items = formattingItems + colorItem)
    )
    val colorItemIndex = formattingItems.size
    val customColorRowIndex = DEFAULT_TEXT_COLOR_ROW_COUNT + HighlightColor.suggestedColors.size
    val colorSubmenuSections = colorItem.submenuSections.orEmpty()

    // Replays the preview steps forever while the preview is on screen.
    LaunchedEffect(startColorHex) {
        /** Moves the custom picker through a few colors, one step at a time. */
        suspend fun stepThroughPickedColors() {
            PickedColorHexSteps.forEach { colorHex ->
                pickedColorHex = colorHex
                delay(PickedColorStepDelay)
            }
        }

        while (true) {
            isLineSelected = false
            isLineColored = false
            isFormattingMenuShown = false
            formattingMenuSelectedIndex = NO_MENU_ROW_SELECTED
            isColorSubmenuShown = false
            colorSubmenuSelectedIndex = NO_MENU_ROW_SELECTED
            isColorPickerShown = false
            isMobileColorCardShown = false
            pickedColorHex = startColorHex
            delay(900.milliseconds)
            isLineSelected = true
            delay(500.milliseconds)
            if (isDesktopPlatform) {
                isFormattingMenuShown = true
                delay(650.milliseconds)
                formattingMenuSelectedIndex = colorItemIndex
                isColorSubmenuShown = true
                delay(650.milliseconds)
                colorSubmenuSelectedIndex = customColorRowIndex
                delay(450.milliseconds)
                isColorPickerShown = true
                delay(700.milliseconds)
                stepThroughPickedColors()
                delay(700.milliseconds)
                isColorPickerShown = false
                isColorSubmenuShown = false
                isFormattingMenuShown = false
                formattingMenuSelectedIndex = NO_MENU_ROW_SELECTED
                colorSubmenuSelectedIndex = NO_MENU_ROW_SELECTED
            } else {
                isMobileColorCardShown = true
                delay(1100.milliseconds)
                isMobileColorCardShown = false
                isColorPickerShown = true
                delay(800.milliseconds)
                stepThroughPickedColors()
                delay(800.milliseconds)
                isColorPickerShown = false
                delay(250.milliseconds)
            }
            isLineSelected = false
            isLineColored = true
            delay(2600.milliseconds)
        }
    }

    val textSelectionColor = LocalTextSelectionColors.current.backgroundColor
    val lineColor by animateColorAsState(
        targetValue = if (isLineColored) colorOfHex(pickedColorHex) else MaterialTheme.colorScheme.onBackground,
        animationSpec = tween(400),
        label = "custom_colors_preview_line"
    )
    val mintLineText = stringResource(Res.string.whatsnew_preview_custom_colors_mint)
    val mintLine = buildAnnotatedString {
        withStyle(SpanStyle(color = lineColor, background = if (isLineSelected) textSelectionColor else Color.Unspecified)) {
            append(mintLineText)
        }
    }
    val hazeState = remember { HazeState() }

    UpdatePreviewFrame {
        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
            UpdatePreviewNote(title = stringResource(Res.string.whatsnew_preview_custom_colors_title)) {
                Box(modifier = Modifier.zIndex(1f)) {
                    UpdatePreviewNoteLine(text = mintLine)
                    if (isDesktopPlatform) {
                        RightClickMenusBelowLineTop {
                            Row(horizontalArrangement = Arrangement.spacedBy(MenuGap)) {
                                UpdatePreviewPopupMenu(isShown = isFormattingMenuShown, width = FormattingMenuWidth) {
                                    SlashMenuList(sections = formattingSections, selectedIndex = formattingMenuSelectedIndex)
                                }
                                UpdatePreviewPopupMenu(isShown = isColorSubmenuShown, width = ColorSubmenuWidth) {
                                    SlashMenuList(sections = colorSubmenuSections, selectedIndex = colorSubmenuSelectedIndex, maxHeight = ColorSubmenuMaxHeight)
                                }
                                UpdatePreviewPopupMenu(
                                    isShown = isColorPickerShown,
                                    width = ColorPickerPopupWidth,
                                    modifier = Modifier.offset(y = -ColorPickerPopupRaise)
                                ) {
                                    EmberrColorPicker(
                                        colorHex = pickedColorHex,
                                        onColorChange = {},
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                UpdatePreviewNoteLine(text = AnnotatedString(stringResource(Res.string.whatsnew_preview_custom_colors_tomatoes)))
                UpdatePreviewNoteLine(text = AnnotatedString(stringResource(Res.string.whatsnew_preview_custom_colors_seedlings)))
            }
        }
        if (!isDesktopPlatform) {
            Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                AnimatedVisibility(
                    visible = isMobileColorCardShown,
                    enter = fadeIn(tween(200)),
                    exit = fadeOut(tween(200))
                ) {
                    Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                        FloatingTextAndBackgroundColors(
                            hazeState = hazeState,
                            onTextColorChosen = {},
                            onBackgroundColorChosen = {},
                            onClose = {},
                            showsBlockBackground = false
                        )
                    }
                }
                CustomColorsMobileToolbar(
                    isTextSelected = isLineSelected,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                )
                UpdatePreviewKeyboard()
            }
            UpdatePreviewBottomSheet(isShown = isColorPickerShown) {
                UpdatePreviewSheetHeader(title = stringResource(Res.string.editor_text_color))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(MobilePickerShownHeight)
                        .clipToBounds()
                        .padding(horizontal = 20.dp)
                ) {
                    EmberrColorPicker(
                        colorHex = pickedColorHex,
                        onColorChange = {},
                        modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true)
                    )
                }
            }
        }
    }
}

/** Places the preview menus at the right-click point under the line, without taking up layout space. */
@Composable
private fun RightClickMenusBelowLineTop(menus: @Composable () -> Unit) {
    Box(
        modifier = Modifier.layout { measurable, _ ->
            val placeable = measurable.measure(Constraints())
            layout(0, 0) {
                placeable.place(RightClickPointX.roundToPx(), RightClickPointBelowLineTop.roundToPx())
            }
        }
    ) {
        menus()
    }
}

/** The phone toolbar: the keyboard toolbar, or the text formatting bar while text is selected. */
@Composable
private fun CustomColorsMobileToolbar(isTextSelected: Boolean, modifier: Modifier = Modifier) {
    val tint = MaterialTheme.colorScheme.primary

    if (!isTextSelected) {
        UpdatePreviewKeyboardToolbar(modifier = modifier)
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .emberrBorder(UpdatePreviewToolbarShape)
            .customEmberrShadow(UpdatePreviewToolbarShape)
            .clip(UpdatePreviewToolbarShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        InlineFormatButtons(tint = tint, iconSize = MobileToolbarIconSize, onToggleFormat = {}, onHighlightClick = {})
        ToolbarButton(onClick = {}) {
            Icon(painterResource(Res.drawable.background_color), contentDescription = null, tint = tint, modifier = Modifier.size(MobileToolbarIconSize + 1.dp))
        }
        ToolbarButton(onClick = {}) {
            Icon(painterResource(Res.drawable.keyboard), contentDescription = null, tint = tint, modifier = Modifier.size(MobileToolbarIconSize))
        }
    }
}
