// The code block header: language label, copy button and the language and line option menus.
package com.emberr.presentation.shared.editor.blockViews.code

import androidx.compose.foundation.shape.CircleShape
import com.emberr.presentation.shared.editor.blockViews.movie.BlockOptionsMenuAnchorInset
import androidx.compose.foundation.LocalIndication
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.emberr.domain.code.CodeLanguages
import com.emberr.domain.code.PLAIN_TEXT_CODE_LANGUAGE
import com.emberr.domain.code.codeLanguageFor
import com.emberr.domain.code.hasShortNameStartingWith
import com.emberr.domain.code.isPlainTextCodeLanguage
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuFieldPadding
import com.emberr.presentation.shared.components.sheets.EmberrSearchSheetBody
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.input.IconTooltip
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_down
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.editor_block_code
import emberr.shared.generated.resources.editor_code_copied
import emberr.shared.generated.resources.editor_code_copy
import emberr.shared.generated.resources.editor_code_line_numbers
import emberr.shared.generated.resources.editor_code_no_languages_match
import emberr.shared.generated.resources.editor_code_options
import emberr.shared.generated.resources.editor_code_plain_text
import emberr.shared.generated.resources.editor_code_search_languages
import emberr.shared.generated.resources.editor_code_search_languages_with_dots
import emberr.shared.generated.resources.editor_code_wrap_lines
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

internal val CodeBlockSideInset = 2.dp
internal val CodeBlockVerticalInset = 4.dp
private val HeaderReachesOutward = 3.dp
private val CodeMenuWidth = 220.dp
private val CodeHeaderIconSize = if (isDesktopPlatform) 16.dp else 18.dp
private val CodeHeaderIconsOutwardShift = if (isDesktopPlatform) 0.dp else 5.dp
private val CodeLanguageMenuWidth = 280.dp
private val CodeLanguageMenuMaxHeight = 420.dp

@Composable
internal fun CodeBlockHeader(
    block: CodeBlock,
    onUpdateOptions: (language: String, wrapsLines: Boolean, showsLineNumbers: Boolean) -> Unit
) {
    var showsLanguages by remember { mutableStateOf(false) }
    var showsOptions by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val copiedMessage = stringResource(Res.string.editor_code_copied)
    val headerColor = MaterialTheme.colorScheme.outline

    Row(
        modifier = Modifier.widenedOnBothSidesBy(HeaderReachesOutward).fillMaxWidth().padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { showsLanguages = true }
                    .padding(horizontal = CodeBlockSideInset, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = codeLanguageLabel(block.language),
                    style = MaterialTheme.typography.labelSmall,
                    color = headerColor
                )
                Icon(
                    painter = painterResource(Res.drawable.chevron_down),
                    contentDescription = null,
                    tint = headerColor,
                    modifier = Modifier.padding(start = 4.dp).offset(y = 1.dp).size(14.dp)
                )
            }
            CodeLanguageMenu(
                expanded = showsLanguages,
                block = block,
                onDismiss = { showsLanguages = false },
                onUpdateOptions = onUpdateOptions
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        IconTooltip(text = stringResource(Res.string.editor_code_copy)) {
            Icon(
                painter = painterResource(Res.drawable.copy),
                contentDescription = stringResource(Res.string.editor_code_copy),
                tint = headerColor,
                modifier = Modifier
                    .offset(x = CodeHeaderIconsOutwardShift)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        clipboardManager.setText(AnnotatedString(block.code))
                        showNativeToast(copiedMessage)
                    }
                    .padding(horizontal = CodeBlockSideInset, vertical = CodeBlockVerticalInset)
                    .size(CodeHeaderIconSize)
            )
        }
        val optionsMenuAnchor = rememberMobileMenuAnchor()
        Box(modifier = if (isDesktopPlatform) Modifier else Modifier.mobileMenuArea(optionsMenuAnchor)) {
            IconTooltip(text = stringResource(Res.string.editor_code_options)) {
                Icon(
                    painter = painterResource(Res.drawable.ellipsis),
                    contentDescription = stringResource(Res.string.editor_code_options),
                    tint = headerColor,
                    modifier = Modifier
                        .offset(x = CodeHeaderIconsOutwardShift)
                        .padding(start = if (isDesktopPlatform) 20.dp else 20.dp - BlockOptionsMenuAnchorInset + CodeBlockSideInset)
                        .then(
                            if (isDesktopPlatform) {
                                Modifier
                            } else {
                                Modifier
                                    .mobileMenuTrigger(optionsMenuAnchor)
                                    .opensMobileMenuOnHold(optionsMenuAnchor) { showsOptions = true }
                            }
                        )
                        .clip(if (isDesktopPlatform) RoundedCornerShape(6.dp) else CircleShape)
                        .clickable(
                            interactionSource = null,
                            indication = if (isDesktopPlatform) LocalIndication.current else null
                        ) { showsOptions = true }
                        .then(
                            if (isDesktopPlatform) {
                                Modifier.padding(horizontal = CodeBlockSideInset, vertical = CodeBlockVerticalInset)
                            } else {
                                Modifier.padding(BlockOptionsMenuAnchorInset)
                            }
                        )
                        .size(CodeHeaderIconSize)
                )
            }
            CodeLineOptionsMenu(
                anchor = optionsMenuAnchor,
                expanded = showsOptions,
                block = block,
                onDismiss = { showsOptions = false },
                onUpdateOptions = onUpdateOptions
            )
        }
    }
}

private fun Modifier.widenedOnBothSidesBy(distance: Dp): Modifier = layout { measurable, constraints ->
    val extraWidth = distance.roundToPx()
    val placeable = measurable.measure(constraints.offset(horizontal = extraWidth * 2))
    val width = (placeable.width - extraWidth * 2).coerceIn(constraints.minWidth, constraints.maxWidth)
    layout(width, placeable.height) { placeable.place(-extraWidth, 0) }
}

@Composable
private fun codeLanguageLabel(savedLanguage: String): String = when {
    isPlainTextCodeLanguage(savedLanguage) -> stringResource(Res.string.editor_code_plain_text)
    else -> codeLanguageFor(savedLanguage)?.displayName ?: savedLanguage
}

/** Shows the searchable language list as a desktop menu or a phone sheet, with arrow keys and Enter on desktop. */
@Composable
private fun CodeLanguageMenu(
    expanded: Boolean,
    block: CodeBlock,
    onDismiss: () -> Unit,
    onUpdateOptions: (language: String, wrapsLines: Boolean, showsLineNumbers: Boolean) -> Unit
) {
    var searchText by remember(expanded) { mutableStateOf("") }
    val chosenLanguageId = if (isPlainTextCodeLanguage(block.language)) PLAIN_TEXT_CODE_LANGUAGE else codeLanguageFor(block.language)?.id
    val languageChoices = listOf(PLAIN_TEXT_CODE_LANGUAGE to stringResource(Res.string.editor_code_plain_text)) +
        CodeLanguages.map { it.id to it.displayName }
    val searchedText = searchText.trim()
    val matchingChoices = languageChoices.filter { (languageId, languageName) ->
        languageName.contains(searchedText, ignoreCase = true) || codeLanguageFor(languageId)?.hasShortNameStartingWith(searchedText) == true
    }
    val noMatchMessage = stringResource(Res.string.editor_code_no_languages_match, searchedText)
    val chooseLanguage = { languageId: String -> onUpdateOptions(languageId, block.wrapsLines, block.showsLineNumbers) }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(CodeLanguageMenuWidth).heightIn(max = CodeLanguageMenuMaxHeight)
        ) {
            val searchFocusRequester = remember { FocusRequester() }
            val chosenIndex = matchingChoices.indexOfFirst { (languageId, _) -> languageId == chosenLanguageId }.coerceAtLeast(0)
            var highlightedIndex by remember(searchText) { mutableIntStateOf(if (searchText.isBlank()) chosenIndex else 0) }
            val chooseAndClose = { languageId: String ->
                chooseLanguage(languageId)
                onDismiss()
            }
            // Puts the cursor in the search field when the menu opens.
            LaunchedEffect(Unit) { searchFocusRequester.requestFocus() }

            EmberrTextField(
                value = searchText,
                onValueChange = { searchText = it },
                placeholder = stringResource(Res.string.editor_code_search_languages_with_dots),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(EmberrDesktopMenuFieldPadding)
                    .focusRequester(searchFocusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val choiceCount = matchingChoices.size
                        when (event.key) {
                            Key.DirectionDown -> {
                                if (choiceCount > 0) highlightedIndex = (highlightedIndex + 1) % choiceCount
                                true
                            }
                            Key.DirectionUp -> {
                                if (choiceCount > 0) highlightedIndex = (highlightedIndex - 1 + choiceCount) % choiceCount
                                true
                            }
                            Key.Enter, Key.NumPadEnter -> {
                                matchingChoices.getOrNull(highlightedIndex)?.let { (languageId, _) -> chooseAndClose(languageId) }
                                true
                            }
                            Key.Escape -> {
                                onDismiss()
                                true
                            }
                            else -> false
                        }
                    }
            )
            if (matchingChoices.isEmpty()) CodeMenuMessage(noMatchMessage)
            matchingChoices.forEachIndexed { index, (languageId, languageName) ->
                val isHighlighted = index == highlightedIndex
                val rowRevealer = remember { BringIntoViewRequester() }
                // Scrolls the highlighted language into view as the arrow keys move.
                LaunchedEffect(isHighlighted) {
                    if (isHighlighted) rowRevealer.bringIntoView()
                }
                EmberrDesktopMenuOption(
                    label = languageName,
                    isSelected = languageId == chosenLanguageId,
                    isHighlighted = isHighlighted,
                    onClick = { chooseAndClose(languageId) },
                    modifier = Modifier.bringIntoViewRequester(rowRevealer)
                )
            }
        }
    } else {
        EmberrBottomSheet(
            expanded = expanded,
            onDismiss = onDismiss,
            title = stringResource(Res.string.editor_block_code),
            contentHorizontalPadding = 0.dp,
            scrollsContent = false
        ) { closeAnd ->
            EmberrSearchSheetBody(
                searchText = searchText,
                onSearchTextChange = { searchText = it },
                placeholder = stringResource(Res.string.editor_code_search_languages)
            ) {
                if (matchingChoices.isEmpty()) CodeMenuMessage(noMatchMessage)
                matchingChoices.forEach { (languageId, languageName) ->
                    EmberrBottomSheetOption(
                        label = languageName,
                        isSelected = languageId == chosenLanguageId,
                        onClick = { closeAnd { chooseLanguage(languageId) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeMenuMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
    )
}

@Composable
private fun CodeLineOptionsMenu(
    anchor: MobileMenuAnchor,
    expanded: Boolean,
    block: CodeBlock,
    onDismiss: () -> Unit,
    onUpdateOptions: (language: String, wrapsLines: Boolean, showsLineNumbers: Boolean) -> Unit
) {
    val lineNumbersLabel = stringResource(Res.string.editor_code_line_numbers)
    val wrapLinesLabel = stringResource(Res.string.editor_code_wrap_lines)
    val toggleLineNumbers = { onUpdateOptions(block.language, block.wrapsLines, !block.showsLineNumbers) }
    val toggleWrapLines = { onUpdateOptions(block.language, !block.wrapsLines, block.showsLineNumbers) }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.width(CodeMenuWidth)
        ) {
            EmberrDesktopMenuOption(label = lineNumbersLabel, onClick = toggleLineNumbers, trailing = { EmberrSwitch(isOn = block.showsLineNumbers) })
            EmberrDesktopMenuOption(label = wrapLinesLabel, onClick = toggleWrapLines, trailing = { EmberrSwitch(isOn = block.wrapsLines) })
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss, anchorVerticalInset = BlockOptionsMenuAnchorInset) {
            EmberrMobileMenuOption(label = lineNumbersLabel, onClick = toggleLineNumbers, trailing = { EmberrSwitch(isOn = block.showsLineNumbers) })
            EmberrMobileMenuOption(label = wrapLinesLabel, onClick = toggleWrapLines, trailing = { EmberrSwitch(isOn = block.wrapsLines) })
        }
    }
}
