// The What's New preview that types /callout box, picks Callout box from the slash menu, fills the box with to-dos, then gives it an icon and colors.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.blockViews.callout.CalloutBoxIconSize
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.filteredSlashMenuSections
import com.emberr.presentation.shared.editor.slash.rememberSlashMenuLabels
import com.emberr.presentation.shared.icons.NoteIconView
import com.emberr.presentation.whatsnew.shared.UpdatePreviewBottomSheet
import com.emberr.presentation.whatsnew.shared.UpdatePreviewCloseUpDrawnWidth
import com.emberr.presentation.whatsnew.shared.UpdatePreviewFrame
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLineHeight
import com.emberr.presentation.whatsnew.shared.UpdatePreviewLongPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewMenu
import com.emberr.presentation.whatsnew.shared.UpdatePreviewNote
import com.emberr.presentation.whatsnew.shared.UpdatePreviewNoteLine
import com.emberr.presentation.whatsnew.shared.UpdatePreviewScene
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStepPause
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTargets
import com.emberr.presentation.whatsnew.shared.UpdatePreviewTodoLine
import com.emberr.presentation.whatsnew.shared.loopUpdatePreview
import com.emberr.presentation.whatsnew.shared.updatePreviewMenuPlacedToFit
import com.emberr.ui.theme.HighlightColor
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import com.emberr.ui.theme.noteHighlightColorFor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_block_callout_2
import emberr.shared.generated.resources.whatsnew_preview_callout_box_check_in
import emberr.shared.generated.resources.whatsnew_preview_callout_box_flight
import emberr.shared.generated.resources.whatsnew_preview_callout_box_passport
import emberr.shared.generated.resources.whatsnew_preview_callout_box_tickets
import emberr.shared.generated.resources.whatsnew_preview_callout_box_title
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private const val TYPED_LINE_TARGET = "typed_line"
private const val SLASH = "/"
private const val CALLOUT_ICON = "🧳"
private const val CALLOUT_ICON_FONT_SIZE = 18
private const val BOX_GROW_MILLIS = 450
private const val COLOR_CHANGE_MILLIS = 400
private const val TODOS_IN_BOX = 2
private const val SLASH_MENU_SELECTED_ROW = 0
private val TypeOneLetterPause = 80.milliseconds
private val BoxShape = RoundedCornerShape(12.dp)
private val BoxSidePadding = 16.dp
private val BoxEdgePadding = 14.dp
private val IconGap = 10.dp
private val GapAroundBox = 6.dp
private val TextCursorWidth = 1.5.dp
private val TextCursorHeight = 18.dp
private val SlashMenuGapBelowLine = 4.dp
private val SlashMenuWidth = 290.dp
private val DesktopSlashMenuMaxHeight = 104.dp
private val PhoneSlashMenuMaxHeight = 200.dp
private val PhoneSlashMenuTopGap = 8.dp
private val PickedBoxColors = listOf(HighlightColor.BLUE, HighlightColor.GREEN)

/** Loops the Callout box steps: type the slash search, pick Callout box, fill the box with two to-dos, add its icon, then try two background colors. */
@Composable
internal fun CalloutBoxUpdatePreview() {
    val isDarkTheme = LocalAppIsDark.current
    val slashQuery = stringResource(Res.string.editor_block_callout_2).lowercase()
    val latestSlashQuery by rememberUpdatedState(slashQuery)
    val contentAlpha = remember { Animatable(0f) }
    val targets = remember { UpdatePreviewTargets() }
    var typedText by remember { mutableStateOf("") }
    var isSlashMenuShown by remember { mutableStateOf(false) }
    var slashMenuAnchor by remember { mutableStateOf(DpOffset.Zero) }
    var isBoxShown by remember { mutableStateOf(false) }
    var shownTodoCount by remember { mutableIntStateOf(0) }
    var isIconShown by remember { mutableStateOf(false) }
    var boxColor by remember { mutableStateOf<HighlightColor?>(null) }

    // Replays the preview steps forever while the preview is on screen.
    LaunchedEffect(Unit) {
        loopUpdatePreview(
            contentAlpha = contentAlpha,
            reset = {
                typedText = ""
                isSlashMenuShown = false
                isBoxShown = false
                shownTodoCount = 0
                isIconShown = false
                boxColor = null
            },
            steps = {
                delay(UpdatePreviewStepPause)
                typedText = SLASH
                slashMenuAnchor = belowTypedLine(targets)
                isSlashMenuShown = true
                delay(UpdatePreviewStepPause)
                latestSlashQuery.forEach { letter ->
                    typedText += letter
                    delay(TypeOneLetterPause)
                }
                delay(UpdatePreviewLongPause)
                isSlashMenuShown = false
                typedText = ""
                isBoxShown = true
                delay(UpdatePreviewStepPause)
                repeat(TODOS_IN_BOX) {
                    shownTodoCount += 1
                    delay(UpdatePreviewStepPause)
                }
                isIconShown = true
                delay(UpdatePreviewLongPause)
                PickedBoxColors.forEach { pickedColor ->
                    boxColor = pickedColor
                    delay(UpdatePreviewLongPause)
                }
            }
        )
    }

    val surfaceColor = MaterialTheme.colorScheme.surface
    val pickedColor = boxColor
    val shownBoxColor = if (pickedColor == null) surfaceColor else noteHighlightColorFor(pickedColor.storageName, isDarkTheme)
    val boxColorNow by animateColorAsState(shownBoxColor, tween(COLOR_CHANGE_MILLIS))
    val boxAlpha by animateFloatAsState(if (isBoxShown) 1f else 0f, tween(BOX_GROW_MILLIS))
    val sidePadding by animateDpAsState(if (isBoxShown) BoxSidePadding else 0.dp, tween(BOX_GROW_MILLIS))
    val edgePadding by animateDpAsState(if (isBoxShown) BoxEdgePadding else 0.dp, tween(BOX_GROW_MILLIS))
    val iconRoom by animateDpAsState(if (isIconShown) CalloutBoxIconSize + IconGap else 0.dp, tween(BOX_GROW_MILLIS))
    val iconAlpha by animateFloatAsState(if (isIconShown) 1f else 0f, tween(BOX_GROW_MILLIS))

    UpdatePreviewFrame(desktopDrawnWidth = UpdatePreviewCloseUpDrawnWidth) {
        UpdatePreviewScene(contentAlpha = contentAlpha, targets = targets) {
            UpdatePreviewNote(title = stringResource(Res.string.whatsnew_preview_callout_box_title)) {
                UpdatePreviewNoteLine(text = AnnotatedString(stringResource(Res.string.whatsnew_preview_callout_box_flight)))
                Spacer(modifier = Modifier.height(GapAroundBox))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(boxColorNow.copy(alpha = boxColorNow.alpha * boxAlpha), BoxShape)
                        .padding(horizontal = sidePadding, vertical = edgePadding)
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier.width(iconRoom).height(UpdatePreviewLineHeight).graphicsLayer { alpha = iconAlpha }
                    ) {
                        CalloutIcon()
                    }
                    BoxLines(typedText = typedText, shownTodoCount = shownTodoCount, targets = targets)
                }
                Spacer(modifier = Modifier.height(GapAroundBox))
                UpdatePreviewNoteLine(text = AnnotatedString(stringResource(Res.string.whatsnew_preview_callout_box_check_in)))
            }
            SlashMenu(query = typedText.removePrefix(SLASH), isShown = isSlashMenuShown, anchor = slashMenuAnchor)
        }
    }
}

/** Where the desktop slash menu opens: at the start of the typed line, just under it. */
private fun belowTypedLine(targets: UpdatePreviewTargets): DpOffset {
    val lineTopLeft = targets.topLeftOf(TYPED_LINE_TARGET)
    return DpOffset(x = lineTopLeft.x, y = lineTopLeft.y + UpdatePreviewLineHeight + SlashMenuGapBelowLine)
}

/** The lines inside the box: the line being typed on until the box is made, then the to-dos typed into it. */
@Composable
private fun BoxLines(typedText: String, shownTodoCount: Int, targets: UpdatePreviewTargets) {
    Column {
        if (shownTodoCount == 0) {
            TypingLine(text = typedText, modifier = targets.targetModifier(TYPED_LINE_TARGET))
        } else {
            UpdatePreviewTodoLine(text = stringResource(Res.string.whatsnew_preview_callout_box_passport), isChecked = false)
        }
        AnimatedVisibility(visible = shownTodoCount >= TODOS_IN_BOX, enter = expandVertically() + fadeIn()) {
            UpdatePreviewTodoLine(text = stringResource(Res.string.whatsnew_preview_callout_box_tickets), isChecked = false)
        }
    }
}

/** A text line with what has been typed so far and the text cursor after it. */
@Composable
private fun TypingLine(text: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().height(UpdatePreviewLineHeight)
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        Box(
            modifier = Modifier
                .width(TextCursorWidth)
                .height(TextCursorHeight)
                .background(MaterialTheme.colorScheme.onBackground)
        )
    }
}

/** The real slash menu list filtered by the typed search: a menu under the line on desktop, the panel at the bottom on phones. */
@Composable
private fun SlashMenu(query: String, isShown: Boolean, anchor: DpOffset) {
    val labels = rememberSlashMenuLabels()
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val sections = remember(labels, query, usesTwentyFourHourClock) {
        filteredSlashMenuSections(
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
    }
    if (isDesktopPlatform) {
        UpdatePreviewMenu(isShown = isShown, desktopWidth = SlashMenuWidth, modifier = Modifier.updatePreviewMenuPlacedToFit(anchor)) {
            SlashMenuList(sections = sections, selectedIndex = SLASH_MENU_SELECTED_ROW, maxHeight = DesktopSlashMenuMaxHeight)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            UpdatePreviewBottomSheet(isShown = isShown, dimsBehind = false) {
                Spacer(modifier = Modifier.height(PhoneSlashMenuTopGap))
                SlashMenuList(sections = sections, selectedIndex = SLASH_MENU_SELECTED_ROW, maxHeight = PhoneSlashMenuMaxHeight)
            }
        }
    }
}

/** The box's emoji icon at the size a Callout box draws it. */
@Composable
private fun CalloutIcon() {
    NoteIconView(savedIcon = CALLOUT_ICON, iconSize = CalloutBoxIconSize) { emoji ->
        Text(
            text = emoji,
            style = TextStyle(fontSize = CALLOUT_ICON_FONT_SIZE.sp, textAlign = TextAlign.Center, lineHeight = CALLOUT_ICON_FONT_SIZE.sp)
        )
    }
}
