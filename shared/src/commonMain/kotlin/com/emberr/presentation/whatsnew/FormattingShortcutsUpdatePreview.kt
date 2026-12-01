package com.emberr.presentation.whatsnew

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.SlashMenuSectionData
import com.emberr.ui.theme.LocalAppIsDark
import com.emberr.ui.theme.noteHighlightColorFor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_formatting
import emberr.shared.generated.resources.whatsnew_preview_shortcuts_invites
import emberr.shared.generated.resources.whatsnew_preview_shortcuts_room
import emberr.shared.generated.resources.whatsnew_preview_shortcuts_title
import emberr.shared.generated.resources.whatsnew_preview_shortcuts_typed
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val ShortcutTypingDelay = 85.milliseconds
private val ShortcutsMenuWidth = 260.dp

private enum class SelectedShortcutLine { NONE, INVITES, ROOM }

@Composable
internal fun FormattingShortcutsUpdatePreview() {
    val isDarkTheme = LocalAppIsDark.current
    val typedLineText = stringResource(Res.string.whatsnew_preview_shortcuts_typed)
    var typedText by remember { mutableStateOf("") }
    var isCaretOnTypedLine by remember { mutableStateOf(false) }
    var selectedLine by remember { mutableStateOf(SelectedShortcutLine.NONE) }
    var isInvitesLineHighlighted by remember { mutableStateOf(false) }
    var isRoomLineItalic by remember { mutableStateOf(false) }
    var isFormattingMenuShown by remember { mutableStateOf(false) }
    var pressedKeys by remember { mutableStateOf(emptyList<String>()) }
    var areKeysShown by remember { mutableStateOf(false) }

    LaunchedEffect(typedLineText) {
        suspend fun pressKeys(keys: List<String>, onPress: () -> Unit = {}) {
            pressedKeys = keys
            areKeysShown = true
            onPress()
            delay(450.milliseconds)
            areKeysShown = false
            delay(250.milliseconds)
        }

        while (true) {
            typedText = ""
            isCaretOnTypedLine = true
            selectedLine = SelectedShortcutLine.NONE
            isInvitesLineHighlighted = false
            isRoomLineItalic = false
            isFormattingMenuShown = false
            delay(900.milliseconds)
            pressKeys(listOf("Ctrl", "B"))
            typedLineText.forEach { character ->
                typedText += character
                delay(ShortcutTypingDelay)
            }
            delay(700.milliseconds)
            isCaretOnTypedLine = false
            selectedLine = SelectedShortcutLine.INVITES
            delay(600.milliseconds)
            pressKeys(listOf("Ctrl", "Shift", "H")) {
                isInvitesLineHighlighted = true
                selectedLine = SelectedShortcutLine.NONE
            }
            delay(600.milliseconds)
            selectedLine = SelectedShortcutLine.ROOM
            delay(600.milliseconds)
            pressKeys(listOf("Ctrl", "I")) { isRoomLineItalic = true }
            delay(500.milliseconds)
            isFormattingMenuShown = true
            delay(1900.milliseconds)
            isFormattingMenuShown = false
            selectedLine = SelectedShortcutLine.NONE
            delay(2200.milliseconds)
        }
    }

    val textSelectionColor = LocalTextSelectionColors.current.backgroundColor
    val formattingSections = listOf(
        SlashMenuSectionData(title = stringResource(Res.string.editor_formatting), items = formattingPreviewMenuItems())
    )

    UpdatePreviewFrame {
        FormattingPreviewNote(title = stringResource(Res.string.whatsnew_preview_shortcuts_title)) {
            FormattingPreviewNoteLine(
                textBeforeAnchor = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(typedText) }
                },
                showsCaret = isCaretOnTypedLine
            )
            FormattingPreviewNoteLine(
                textBeforeAnchor = styledLine(
                    text = stringResource(Res.string.whatsnew_preview_shortcuts_invites),
                    background = when {
                        selectedLine == SelectedShortcutLine.INVITES -> textSelectionColor
                        isInvitesLineHighlighted -> noteHighlightColorFor(null, isDarkTheme)
                        else -> Color.Unspecified
                    }
                )
            )
            FormattingPreviewNoteLine(
                textBeforeAnchor = styledLine(
                    text = stringResource(Res.string.whatsnew_preview_shortcuts_room),
                    background = if (selectedLine == SelectedShortcutLine.ROOM) textSelectionColor else Color.Unspecified,
                    isItalic = isRoomLineItalic
                ),
                modifier = Modifier.zIndex(1f),
                popupBelowAnchor = {
                    FormattingPreviewMenu(isShown = isFormattingMenuShown, width = ShortcutsMenuWidth) {
                        SlashMenuList(sections = formattingSections)
                    }
                }
            )
        }
        UpdatePreviewKeyCaps(
            keys = pressedKeys,
            isShown = areKeysShown,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 14.dp)
        )
    }
}

private fun styledLine(text: String, background: Color, isItalic: Boolean = false): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(background = background, fontStyle = if (isItalic) FontStyle.Italic else FontStyle.Normal)) {
        append(text)
    }
}
