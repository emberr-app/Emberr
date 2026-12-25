// Runs what was picked in the "/" menu: removes the typed "/" and its search, then changes the line.
package com.emberr.presentation.markdownfile.slash

import androidx.compose.ui.text.input.TextFieldValue
import com.emberr.presentation.markdownfile.editing.EditedText
import com.emberr.presentation.markdownfile.editing.MarkdownEditRules
import com.emberr.presentation.markdownfile.editing.TextEdit
import com.emberr.presentation.markdownfile.editing.textEditBetween
import com.emberr.presentation.markdownfile.editing.textWithLineType
import com.emberr.presentation.markdownfile.editing.textWithTable
import com.emberr.presentation.markdownfile.format.MarkerPair
import com.emberr.presentation.markdownfile.format.isLineEmptyAt
import com.emberr.presentation.markdownfile.format.lineFormatFor
import com.emberr.presentation.markdownfile.format.textWithLineFormat
import com.emberr.presentation.markdownfile.preview.MarkdownPreview

/** Something the "/" menu can do. */
sealed interface SlashCommand {
    /** Turns the line into a block type of the "/" menu. */
    data class ChangeLineType(val blockType: String) : SlashCommand

    /** Formats the words of the line. */
    data class FormatLine(val menuFormat: String) : SlashCommand

    /** Writes text, such as today's date. */
    data class InsertText(val text: String) : SlashCommand

    /** Adds an empty table. */
    data object InsertTable : SlashCommand
}

/** The text after a command; markersForNextWords is set when an empty line was formatted and waits for words. */
class SlashCommandResult(val editedText: EditedText, val markersForNextWords: MarkerPair? = null)

/** Formatting that waits for the next words typed at the cursor. */
data class WaitingFormat(val cursor: Int, val markers: MarkerPair)

/** Runs a command on text where the "/" and its search end at the cursor. */
fun slashCommandResult(
    text: String,
    slashIndex: Int,
    cursor: Int,
    command: SlashCommand,
    editRules: MarkdownEditRules,
    previewOf: (String) -> MarkdownPreview
): SlashCommandResult {
    val cleared = editRules.textAfter(text, TextEdit(slashIndex, cursor, inserted = ""))
    val preview = previewOf(cleared.text)
    return when (command) {
        is SlashCommand.ChangeLineType ->
            SlashCommandResult(textWithLineType(cleared.text, cleared.cursor, command.blockType, preview))
        SlashCommand.InsertTable -> SlashCommandResult(textWithTable(cleared.text, cleared.cursor, preview))
        is SlashCommand.InsertText -> {
            val insertedText = TextEdit(cleared.cursor, cleared.cursor, command.text + " ")
            SlashCommandResult(editRules.textAfter(cleared.text, insertedText))
        }
        is SlashCommand.FormatLine -> {
            val format = lineFormatFor(command.menuFormat)
            when {
                format == null -> SlashCommandResult(cleared)
                isLineEmptyAt(cleared.text, cleared.cursor, preview) -> SlashCommandResult(cleared, format.markerChoices.first())
                else -> SlashCommandResult(textWithLineFormat(cleared.text, cleared.cursor, format, previewOf))
            }
        }
    }
}

/** Puts the waiting format around words that were just typed at its place, or returns null when something else happened. */
fun valueWithWaitingFormat(oldValue: TextFieldValue, newValue: TextFieldValue, waitingFormat: WaitingFormat): TextFieldValue? {
    val edit = textEditBetween(oldValue, newValue) ?: return null
    val isTypedAtItsPlace = edit.start == waitingFormat.cursor && edit.end == waitingFormat.cursor
    val hasOnlyWords = edit.inserted.isNotEmpty() && edit.inserted.none { it.isWhitespace() } && edit.inserted != "/"
    if (!isTypedAtItsPlace || !hasOnlyWords) return null
    val textBeforeCursor = waitingFormat.markers.opening + edit.inserted
    val formattedWords = textBeforeCursor + waitingFormat.markers.closing
    val newText = oldValue.text.replaceRange(edit.start, edit.end, formattedWords)
    return EditedText(newText, edit.start + textBeforeCursor.length).toTextFieldValue()
}
