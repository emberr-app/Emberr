package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.customEmberrShadow
import com.emberr.presentation.shared.components.emberrBorder
import com.emberr.presentation.shared.components.emberrBorderWidth
import com.emberr.presentation.shared.components.emberrSoftBorderColor
import com.emberr.presentation.shared.editor.formatting.shortcutHintForFormat
import com.emberr.presentation.shared.editor.selection.colorMenuItem
import com.emberr.presentation.shared.editor.slash.SlashMenuItemData
import com.emberr.presentation.shared.editor.slash.SlashMenuLabels
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.SlashMenuSectionData
import com.emberr.presentation.shared.editor.slash.filteredSlashMenuSections
import com.emberr.presentation.shared.editor.slash.rememberSlashMenuLabels
import com.emberr.presentation.shared.editor.text.BlockBackground
import com.emberr.presentation.shared.editor.text.blockBackgroundBottomRoom
import com.emberr.presentation.shared.editor.text.blockBackgroundSideRoom
import com.emberr.presentation.shared.editor.text.blockBackgroundTopRoom
import com.emberr.presentation.shared.editor.text.drawBlockBackground
import com.emberr.presentation.shared.editor.toolbar.FloatingTextAndBackgroundColors
import com.emberr.presentation.shared.editor.toolbar.InlineFormatButtons
import com.emberr.presentation.shared.editor.toolbar.MenuDragHandle
import com.emberr.presentation.shared.editor.toolbar.ToolbarButton
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.noteTextColorFor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.background_color
import emberr.shared.generated.resources.common_color_blue
import emberr.shared.generated.resources.editor_format_bold
import emberr.shared.generated.resources.editor_format_highlight
import emberr.shared.generated.resources.editor_format_italic
import emberr.shared.generated.resources.editor_format_strikethrough
import emberr.shared.generated.resources.editor_format_underline
import emberr.shared.generated.resources.editor_formatting
import emberr.shared.generated.resources.editor_slash_blue_background
import emberr.shared.generated.resources.format_bold
import emberr.shared.generated.resources.italic
import emberr.shared.generated.resources.keyboard
import emberr.shared.generated.resources.text_highlight
import emberr.shared.generated.resources.text_x
import emberr.shared.generated.resources.underline
import emberr.shared.generated.resources.whatsnew_preview_colors_keys
import emberr.shared.generated.resources.whatsnew_preview_colors_kitchen
import emberr.shared.generated.resources.whatsnew_preview_colors_plants
import emberr.shared.generated.resources.whatsnew_preview_colors_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val FormattingPreviewMenuShape = RoundedCornerShape(18.dp)
private val FormattingPreviewMenuGrowsFromTopStart = TransformOrigin(pivotFractionX = 0f, pivotFractionY = 0f)
private val FormattingPreviewNoteMaxWidth = 520.dp
private val FormattingMenuWidth = 260.dp
private val ColorSubmenuWidth = 260.dp
private val ColorSubmenuMaxHeight = 300.dp
private val SlashPopupWidth = 290.dp
private val SlashPopupMaxHeight = 190.dp
private val MobileSlashListMaxHeight = 150.dp
private val MobileToolbarIconSize = 18.dp
private val TypingDelay = 180.milliseconds
private val NoMenuAction: () -> Unit = {}
private const val BLUE_BACKGROUND_NAME = "blue"

private enum class MobileToolbarMode { DEFAULT_ITEMS, TEXT_SELECTED, SLASH_MENU }

@Composable
internal fun ColorsUpdatePreview() {
    val isDarkTheme = LocalAppIsDark.current
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val slashMenuLabels = rememberSlashMenuLabels()
    val colorNameQuery = slashMenuLabels[Res.string.common_color_blue].lowercase()
    val blueBackgroundLabel = slashMenuLabels[Res.string.editor_slash_blue_background]
    val blueBackgroundIndex = remember(colorNameQuery, blueBackgroundLabel, usesTwentyFourHourClock) {
        slashMenuSectionsFor(slashMenuLabels, colorNameQuery, usesTwentyFourHourClock)
            .flatMap { section -> section.items }
            .indexOfFirst { item -> item.label == blueBackgroundLabel }
            .coerceAtLeast(0)
    }

    var isFirstLineSelected by remember { mutableStateOf(false) }
    var isFirstLineRed by remember { mutableStateOf(false) }
    var isFormattingMenuShown by remember { mutableStateOf(false) }
    var formattingMenuSelectedIndex by remember { mutableIntStateOf(-1) }
    var isColorSubmenuShown by remember { mutableStateOf(false) }
    var colorSubmenuSelectedIndex by remember { mutableIntStateOf(-1) }
    var isMobileColorPickerShown by remember { mutableStateOf(false) }
    var typedSlashText by remember { mutableStateOf("") }
    var slashMenuSelectedIndex by remember { mutableIntStateOf(-1) }
    var isCaretOnLastLine by remember { mutableStateOf(false) }
    var isLastLineBlue by remember { mutableStateOf(false) }
    var pressedKey by remember { mutableStateOf("") }
    var isKeyShown by remember { mutableStateOf(false) }

    val formattingItems = formattingPreviewMenuItems()
    val colorItem = colorMenuItem(onSetTextColor = {}, onSetBackgroundColor = null)
    val formattingSections = listOf(
        SlashMenuSectionData(title = stringResource(Res.string.editor_formatting), items = formattingItems + colorItem)
    )
    val colorSubmenuSections = colorItem.submenuSections.orEmpty()
    val slashQuery = typedSlashText.removePrefix("/")
    val slashMenuSections = remember(slashQuery, slashMenuLabels, usesTwentyFourHourClock) {
        slashMenuSectionsFor(slashMenuLabels, slashQuery, usesTwentyFourHourClock)
    }

    LaunchedEffect(colorNameQuery, blueBackgroundIndex) {
        suspend fun pressKey(key: String, onPress: () -> Unit = {}) {
            pressedKey = key
            isKeyShown = true
            onPress()
            delay(300.milliseconds)
            isKeyShown = false
            delay(250.milliseconds)
        }

        while (true) {
            isFirstLineSelected = false
            isFirstLineRed = false
            isCaretOnLastLine = false
            isLastLineBlue = false
            typedSlashText = ""
            slashMenuSelectedIndex = -1
            delay(900.milliseconds)
            isFirstLineSelected = true
            delay(500.milliseconds)
            if (isDesktopPlatform) {
                isFormattingMenuShown = true
                delay(650.milliseconds)
                formattingMenuSelectedIndex = formattingItems.size
                isColorSubmenuShown = true
                delay(650.milliseconds)
                colorSubmenuSelectedIndex = 1 + HighlightColor.RED.ordinal
                delay(600.milliseconds)
                isFormattingMenuShown = false
                isColorSubmenuShown = false
                formattingMenuSelectedIndex = -1
                colorSubmenuSelectedIndex = -1
            } else {
                delay(200.milliseconds)
                isMobileColorPickerShown = true
                delay(1100.milliseconds)
                isMobileColorPickerShown = false
            }
            isFirstLineSelected = false
            isFirstLineRed = true
            delay(900.milliseconds)
            isCaretOnLastLine = true
            delay(500.milliseconds)
            "/$colorNameQuery".forEach { character ->
                typedSlashText += character
                if (isDesktopPlatform) slashMenuSelectedIndex = 0
                delay(TypingDelay)
            }
            delay(700.milliseconds)
            if (isDesktopPlatform) {
                repeat(blueBackgroundIndex) {
                    pressKey("↓") { slashMenuSelectedIndex += 1 }
                }
                delay(200.milliseconds)
                pressKey("Enter")
            } else {
                slashMenuSelectedIndex = blueBackgroundIndex
                delay(450.milliseconds)
            }
            typedSlashText = ""
            slashMenuSelectedIndex = -1
            isLastLineBlue = true
            delay(2600.milliseconds)
        }
    }

    val textSelectionColor = LocalTextSelectionColors.current.backgroundColor
    val redTextColor = noteTextColorFor(HighlightColor.RED.storageName, isDarkTheme) ?: MaterialTheme.colorScheme.onBackground
    val firstLineColor by animateColorAsState(
        targetValue = if (isFirstLineRed) redTextColor else MaterialTheme.colorScheme.onBackground,
        animationSpec = tween(400),
        label = "colors_preview_first_line"
    )
    val firstLineText = stringResource(Res.string.whatsnew_preview_colors_keys)
    val firstLine = buildAnnotatedString {
        withStyle(SpanStyle(color = firstLineColor, background = if (isFirstLineSelected) textSelectionColor else Color.Unspecified)) {
            append(firstLineText)
        }
    }
    val mobileToolbarMode = when {
        isFirstLineSelected -> MobileToolbarMode.TEXT_SELECTED
        typedSlashText.isNotEmpty() -> MobileToolbarMode.SLASH_MENU
        else -> MobileToolbarMode.DEFAULT_ITEMS
    }
    val hazeState = remember { HazeState() }

    UpdatePreviewFrame {
        Box(modifier = Modifier.fillMaxSize().hazeSource(hazeState)) {
            ColorsPreviewNote(
                firstLine = firstLine,
                kitchenBackground = BlockBackground(colorName = BLUE_BACKGROUND_NAME, joinsBlockAbove = false, joinsBlockBelow = isLastLineBlue),
                typedSlashText = typedSlashText,
                lastLineBackground = if (isLastLineBlue) {
                    BlockBackground(colorName = BLUE_BACKGROUND_NAME, joinsBlockAbove = true, joinsBlockBelow = false)
                } else {
                    null
                },
                isCaretOnLastLine = isCaretOnLastLine,
                formattingMenu = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FormattingPreviewMenu(isShown = isFormattingMenuShown, width = FormattingMenuWidth) {
                            SlashMenuList(sections = formattingSections, selectedIndex = formattingMenuSelectedIndex)
                        }
                        FormattingPreviewMenu(isShown = isColorSubmenuShown, width = ColorSubmenuWidth) {
                            SlashMenuList(sections = colorSubmenuSections, selectedIndex = colorSubmenuSelectedIndex, maxHeight = ColorSubmenuMaxHeight)
                        }
                    }
                },
                slashPopup = {
                    FormattingPreviewMenu(isShown = isDesktopPlatform && typedSlashText.isNotEmpty(), width = SlashPopupWidth) {
                        SlashMenuList(sections = slashMenuSections, selectedIndex = slashMenuSelectedIndex, maxHeight = SlashPopupMaxHeight)
                    }
                }
            )
        }
        if (isDesktopPlatform) {
            UpdatePreviewKeyCaps(
                keys = listOf(pressedKey),
                isShown = isKeyShown,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 12.dp, end = 14.dp)
            )
        } else {
            Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                AnimatedVisibility(
                    visible = isMobileColorPickerShown,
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
                ColorsPreviewMobileToolbar(
                    mode = mobileToolbarMode,
                    slashMenuSections = slashMenuSections,
                    slashMenuSelectedIndex = slashMenuSelectedIndex,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                )
                UpdatePreviewKeyboard()
            }
        }
    }
}

private fun slashMenuSectionsFor(
    labels: SlashMenuLabels,
    query: String,
    usesTwentyFourHourClock: Boolean
): List<SlashMenuSectionData> = filteredSlashMenuSections(
    labels = labels,
    query = query,
    onChangeBlockType = {},
    onToggleFormat = {},
    onAdjustIndentation = {},
    onSetAlignment = {},
    onInsertMediaBlock = {},
    onInsertText = {},
    usesTwentyFourHourClock = usesTwentyFourHourClock
)

@Composable
private fun ColorsPreviewNote(
    firstLine: AnnotatedString,
    kitchenBackground: BlockBackground,
    typedSlashText: String,
    lastLineBackground: BlockBackground?,
    isCaretOnLastLine: Boolean,
    formattingMenu: @Composable () -> Unit,
    slashPopup: @Composable () -> Unit
) {
    FormattingPreviewNote(title = stringResource(Res.string.whatsnew_preview_colors_title)) {
        FormattingPreviewNoteLine(
            textBeforeAnchor = firstLine,
            modifier = Modifier.zIndex(1f),
            popupBelowAnchor = formattingMenu
        )
        FormattingPreviewNoteLine(
            textBeforeAnchor = AnnotatedString(stringResource(Res.string.whatsnew_preview_colors_kitchen)),
            background = kitchenBackground
        )
        FormattingPreviewNoteLine(
            textBeforeAnchor = AnnotatedString(stringResource(Res.string.whatsnew_preview_colors_plants)),
            textAfterAnchor = typedSlashText,
            background = lastLineBackground,
            showsCaret = isCaretOnLastLine,
            modifier = Modifier.zIndex(1f),
            popupBelowAnchor = slashPopup
        )
    }
}

@Composable
private fun ColorsPreviewMobileToolbar(
    mode: MobileToolbarMode,
    slashMenuSections: List<SlashMenuSectionData>,
    slashMenuSelectedIndex: Int,
    modifier: Modifier = Modifier
) {
    val tint = MaterialTheme.colorScheme.primary

    if (mode == MobileToolbarMode.DEFAULT_ITEMS) {
        UpdatePreviewKeyboardToolbar(modifier = modifier)
    } else {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .emberrBorder(UpdatePreviewToolbarShape)
                .customEmberrShadow(UpdatePreviewToolbarShape)
                .clip(UpdatePreviewToolbarShape)
                .background(MaterialTheme.colorScheme.surface)
        ) {
            if (mode == MobileToolbarMode.SLASH_MENU) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    MenuDragHandle(onClose = {}, modifier = Modifier.align(Alignment.TopCenter).zIndex(1f))
                    SlashMenuList(sections = slashMenuSections, selectedIndex = slashMenuSelectedIndex, maxHeight = MobileSlashListMaxHeight)
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
        }
    }
}

@Composable
internal fun formattingPreviewMenuItems(): List<SlashMenuItemData> = listOf(
    SlashMenuItemData(stringResource(Res.string.editor_format_bold), Res.drawable.format_bold, 13.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("bold")),
    SlashMenuItemData(stringResource(Res.string.editor_format_italic), Res.drawable.italic, 13.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("italic")),
    SlashMenuItemData(stringResource(Res.string.editor_format_underline), Res.drawable.underline, 15.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("underline")),
    SlashMenuItemData(stringResource(Res.string.editor_format_strikethrough), Res.drawable.text_x, 15.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("strike")),
    SlashMenuItemData(stringResource(Res.string.editor_format_highlight), Res.drawable.text_highlight, 19.dp, NoMenuAction)
        .copy(shortcutHint = shortcutHintForFormat("highlight"))
)

@Composable
internal fun FormattingPreviewMenu(isShown: Boolean, width: Dp, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.96f, transformOrigin = FormattingPreviewMenuGrowsFromTopStart),
        exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.96f, transformOrigin = FormattingPreviewMenuGrowsFromTopStart)
    ) {
        Box(
            modifier = Modifier
                .width(width)
                .customEmberrShadow(FormattingPreviewMenuShape)
                .clip(FormattingPreviewMenuShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(emberrBorderWidth, emberrSoftBorderColor, FormattingPreviewMenuShape)
                .padding(horizontal = 6.dp)
        ) {
            content()
        }
    }
}

@Composable
internal fun FormattingPreviewNote(title: String, lines: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = UpdatePreviewNoteTopPadding)
    ) {
        UpdatePreviewNoteTopButtons(modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(modifier = Modifier.height(18.dp))
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .then(if (isDesktopPlatform) Modifier.widthIn(max = FormattingPreviewNoteMaxWidth) else Modifier)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(10.dp))
            lines()
        }
    }
}

@Composable
internal fun FormattingPreviewNoteLine(
    textBeforeAnchor: AnnotatedString,
    modifier: Modifier = Modifier,
    textAfterAnchor: String = "",
    background: BlockBackground? = null,
    showsCaret: Boolean = false,
    popupBelowAnchor: @Composable () -> Unit = {}
) {
    val isDarkTheme = LocalAppIsDark.current
    var anchorXPx by remember { mutableIntStateOf(0) }
    var lineHeightPx by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBlockBackground(background, isDarkTheme, startInset = 0.dp, endInset = 0.dp)
            .padding(horizontal = blockBackgroundSideRoom(background))
            .padding(top = blockBackgroundTopRoom(background), bottom = blockBackgroundBottomRoom(background))
            .padding(vertical = 3.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.onSizeChanged { size -> lineHeightPx = size.height }
        ) {
            Text(
                text = textBeforeAnchor,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.onSizeChanged { size -> anchorXPx = size.width }
            )
            if (textAfterAnchor.isNotEmpty()) {
                Text(
                    text = textAfterAnchor,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (showsCaret) {
                UpdatePreviewCaret(height = 22.dp)
            }
        }
        Box(
            modifier = Modifier.layout { measurable, _ ->
                val popup = measurable.measure(Constraints())
                layout(0, 0) { popup.place(anchorXPx, lineHeightPx + 4.dp.roundToPx()) }
            }
        ) {
            popupBelowAnchor()
        }
    }
}
