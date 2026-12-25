// The "/" menu of the Markdown file editor, with only the items a Markdown file can hold.
package com.emberr.presentation.markdownfile.slash

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.emberr.presentation.markdownfile.editing.markedLineAt
import com.emberr.presentation.markdownfile.editing.textEditBetween
import com.emberr.presentation.markdownfile.preview.LINE_ROOM_CHARACTER
import com.emberr.presentation.markdownfile.preview.MarkdownPreview
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.editor.slash.DesktopMenuAnchor
import com.emberr.presentation.shared.editor.slash.SlashMenuLabels
import com.emberr.presentation.shared.editor.slash.SlashMenuList
import com.emberr.presentation.shared.editor.slash.SlashMenuSectionData
import com.emberr.presentation.shared.editor.slash.buildSlashMenuSections
import com.emberr.presentation.shared.editor.slash.matchesSlashQuery
import com.emberr.presentation.shared.editor.slash.rememberSlashMenuLabels
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_block_bulleted_list
import emberr.shared.generated.resources.editor_block_callout
import emberr.shared.generated.resources.editor_block_callout_2
import emberr.shared.generated.resources.editor_block_code_block
import emberr.shared.generated.resources.editor_block_heading_1
import emberr.shared.generated.resources.editor_block_heading_2
import emberr.shared.generated.resources.editor_block_heading_3
import emberr.shared.generated.resources.editor_block_heading_4
import emberr.shared.generated.resources.editor_block_numbered_list
import emberr.shared.generated.resources.editor_block_quote
import emberr.shared.generated.resources.editor_block_simple_table
import emberr.shared.generated.resources.editor_block_text
import emberr.shared.generated.resources.editor_block_todo_list
import emberr.shared.generated.resources.editor_current_date
import emberr.shared.generated.resources.editor_current_time
import emberr.shared.generated.resources.editor_current_weekday
import emberr.shared.generated.resources.editor_divider_solid_line
import emberr.shared.generated.resources.editor_format_bold_text
import emberr.shared.generated.resources.editor_format_highlight_text
import emberr.shared.generated.resources.editor_format_italic_text
import emberr.shared.generated.resources.editor_format_strikethrough_text
import emberr.shared.generated.resources.editor_format_underline_text
import emberr.shared.generated.resources.editor_slash_section_advanced_blocks
import emberr.shared.generated.resources.editor_slash_section_basic_blocks
import emberr.shared.generated.resources.editor_slash_section_date_time
import emberr.shared.generated.resources.editor_slash_section_dividers
import emberr.shared.generated.resources.editor_slash_section_inline_formatting

private const val LONGEST_SEARCH_WITHOUT_RESULTS = 2
private val menuWidth = 290.dp
private val menuMaxHeight = 400.dp

private val itemsMarkdownCanHold = listOf(
    Res.string.editor_block_text,
    Res.string.editor_block_heading_1,
    Res.string.editor_block_heading_2,
    Res.string.editor_block_heading_3,
    Res.string.editor_block_heading_4,
    Res.string.editor_block_todo_list,
    Res.string.editor_block_bulleted_list,
    Res.string.editor_block_numbered_list,
    Res.string.editor_block_quote,
    Res.string.editor_block_callout,
    Res.string.editor_block_callout_2,
    Res.string.editor_block_code_block,
    Res.string.editor_block_simple_table,
    Res.string.editor_current_time,
    Res.string.editor_current_date,
    Res.string.editor_current_weekday,
    Res.string.editor_format_bold_text,
    Res.string.editor_format_italic_text,
    Res.string.editor_format_underline_text,
    Res.string.editor_format_strikethrough_text,
    Res.string.editor_format_highlight_text,
    Res.string.editor_divider_solid_line
)

private val sectionsMarkdownCanHold = listOf(
    Res.string.editor_slash_section_basic_blocks,
    Res.string.editor_slash_section_advanced_blocks,
    Res.string.editor_slash_section_date_time,
    Res.string.editor_slash_section_inline_formatting,
    Res.string.editor_slash_section_dividers
)

/** The "/" menu as it is for the current text; slashIndex is where its "/" is, or null when none was typed. */
class MarkdownSlashMenu(
    private val slashIndexState: MutableState<Int?>,
    private val selectedIndexState: MutableIntState,
    val sections: List<SlashMenuSectionData>,
    val isOpen: Boolean
) {
    val slashIndex: Int? get() = slashIndexState.value
    val selectedIndex: Int get() = selectedIndexState.intValue

    /** Opens the menu when a "/" was typed and forgets the "/" when the cursor leaves it. */
    fun followChange(oldValue: TextFieldValue, newValue: TextFieldValue, preview: MarkdownPreview) {
        val typedText = if (newValue.text == oldValue.text) null else textEditBetween(oldValue, newValue)?.inserted
        val slashBeforeCursor = newValue.selection.start - 1
        val currentSlashIndex = slashIndex
        if (typedText == "/" && opensMenuAt(slashBeforeCursor, newValue.text, preview)) {
            slashIndexState.value = slashBeforeCursor
        } else if (currentSlashIndex != null && !isCursorOnSearch(newValue, currentSlashIndex)) {
            close()
        }
    }

    /** Closes the menu and leaves the typed text as it is. */
    fun close() {
        slashIndexState.value = null
    }

    /** Moves through the open menu, picks from it or closes it, and returns whether the key did one of these. */
    fun handleKey(event: KeyEvent): Boolean {
        if (!isOpen) return false
        val items = sections.flatMap { it.items }
        val isKeyDown = event.type == KeyEventType.KeyDown
        when (event.key) {
            Key.Escape -> if (isKeyDown) close()
            Key.DirectionDown -> if (isKeyDown) moveSelection(1, items.size)
            Key.DirectionUp -> if (isKeyDown) moveSelection(-1, items.size)
            Key.Enter, Key.NumPadEnter -> {
                val selectedItem = items.getOrNull(selectedIndex) ?: return false
                if (isKeyDown) selectedItem.action()
            }
            else -> return false
        }
        return true
    }

    /** Selects the next or previous item and goes around at the ends. */
    private fun moveSelection(step: Int, itemCount: Int) {
        if (itemCount > 0) selectedIndexState.intValue = (selectedIndex + step).mod(itemCount)
    }
}

/** Builds the "/" menu for the current text and remembers where its "/" was typed. */
@Composable
fun rememberMarkdownSlashMenu(
    value: TextFieldValue,
    preview: MarkdownPreview,
    onCommand: (slashIndex: Int, command: SlashCommand) -> Unit
): MarkdownSlashMenu {
    val slashIndexState = remember { mutableStateOf<Int?>(null) }
    val slashIndex = slashIndexState.value
    val search = if (slashIndex == null) null else searchAfterSlash(value, slashIndex)
    val selectedIndexState = remember(search) { mutableIntStateOf(0) }
    val latestOnCommand by rememberUpdatedState(onCommand)
    val labels = rememberSlashMenuLabels()
    val usesTwentyFourHourClock = LocalUsesTwentyFourHourClock.current
    val isInsideBox = slashIndex != null && preview.linePairs.any { slashIndex in it.opening.end..it.closing.start }

    val sections = remember(search, slashIndex, isInsideBox, labels, usesTwentyFourHourClock) {
        if (search == null || slashIndex == null) {
            emptyList()
        } else {
            markdownSlashMenuSections(labels, search, isInsideBox, usesTwentyFourHourClock) { command ->
                slashIndexState.value = null
                latestOnCommand(slashIndex, command)
            }
        }
    }
    val canStillMatch = search != null && (search.length <= LONGEST_SEARCH_WITHOUT_RESULTS || sections.isNotEmpty())
    return MarkdownSlashMenu(slashIndexState, selectedIndexState, sections, isOpen = canStillMatch)
}

/** Shows the open menu beside its "/". */
@Composable
fun MarkdownSlashMenuPopup(menu: MarkdownSlashMenu, preview: MarkdownPreview, textLayout: TextLayoutResult?) {
    val slashIndex = menu.slashIndex
    if (!menu.isOpen || slashIndex == null || textLayout == null) return
    val shownSlashIndex = preview.offsetMapping.originalToTransformed(slashIndex)
    if (shownSlashIndex >= textLayout.layoutInput.text.length) return
    DesktopMenuAnchor(anchorRect = textLayout.getBoundingBox(shownSlashIndex)) {
        EmberrDesktopMenu(
            expanded = true,
            onDismissRequest = menu::close,
            properties = PopupProperties(focusable = false),
            modifier = Modifier.width(menuWidth).heightIn(max = menuMaxHeight)
        ) {
            SlashMenuList(sections = menu.sections, selectedIndex = menu.selectedIndex)
        }
    }
}

/** Lists the note editor's menu items that Markdown can hold and that match the search; a box can't hold another box. */
private fun markdownSlashMenuSections(
    labels: SlashMenuLabels,
    search: String,
    isInsideBox: Boolean,
    usesTwentyFourHourClock: Boolean,
    onCommand: (SlashCommand) -> Unit
): List<SlashMenuSectionData> {
    val shownResources = if (isInsideBox) itemsMarkdownCanHold - Res.string.editor_block_callout_2 else itemsMarkdownCanHold
    val shownLabels = shownResources.map { labels[it] }.toSet()
    val shownTitles = sectionsMarkdownCanHold.map { labels[it] }.toSet()
    return buildSlashMenuSections(
        labels = labels,
        onChangeBlockType = { blockType -> onCommand(SlashCommand.ChangeLineType(blockType)) },
        onToggleFormat = { menuFormat -> onCommand(SlashCommand.FormatLine(menuFormat)) },
        onAdjustIndentation = {},
        onSetAlignment = {},
        onInsertMediaBlock = { onCommand(SlashCommand.InsertTable) },
        onInsertText = { text -> onCommand(SlashCommand.InsertText(text)) },
        usesTwentyFourHourClock = usesTwentyFourHourClock
    ).filter { section -> section.title in shownTitles }.map { section ->
        section.copy(
            items = section.items.filter { item ->
                val isColor = item.showsOnlyWhenSearching
                (isColor || item.label in shownLabels) && item.matchesSlashQuery(search)
            }
        )
    }.filter { section -> section.items.isNotEmpty() }
}

/** Returns what is typed between the "/" and the cursor, or null when that isn't one word. */
private fun searchAfterSlash(value: TextFieldValue, slashIndex: Int): String? {
    if (!isCursorOnSearch(value, slashIndex)) return null
    val search = value.text.substring(slashIndex + 1, value.selection.start)
    return if (search.any { it.isWhitespace() }) null else search
}

/** Whether the cursor is after the "/" and still on its line. */
private fun isCursorOnSearch(value: TextFieldValue, slashIndex: Int): Boolean {
    val cursor = value.selection.start
    if (!value.selection.collapsed || cursor <= slashIndex || value.text[slashIndex] != '/') return false
    return '\n' !in value.text.substring(slashIndex, cursor)
}

/** Whether a "/" typed here opens the menu: at the start of a word, and not in code, a caption or a callout's title. */
private fun opensMenuAt(slashIndex: Int, text: String, preview: MarkdownPreview): Boolean {
    val isInLiteralText = preview.literalRanges.any { slashIndex >= it.start && slashIndex <= it.end }
    val isInCaption = preview.captionedPictureAt(slashIndex) != null
    if (isInLiteralText || isInCaption || markedLineAt(text, slashIndex, preview).isCalloutTitle) return false
    val shownSlashIndex = preview.offsetMapping.originalToTransformed(slashIndex)
    if (shownSlashIndex == 0) return true
    val characterBefore = preview.shownText[shownSlashIndex - 1]
    return characterBefore.isWhitespace() || characterBefore == LINE_ROOM_CHARACTER
}
