// The last line of a text file's options menu, with how many words and characters the file has.
package com.emberr.presentation.markdownfile.optionsmenu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import com.emberr.presentation.markdownfile.export.TextCounts
import com.emberr.presentation.markdownfile.export.textCountsOf
import com.emberr.presentation.shared.components.menus.desktopMenuTextPadding
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_word_count
import emberr.shared.generated.resources.textfile_character_count
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource

/** Counts when the menu opens; the line keeps its height while a long file is still being counted. */
@Composable
fun TextCountsLine(fileText: String, isMarkdown: Boolean) {
    val counts by produceState<TextCounts?>(initialValue = null, fileText, isMarkdown) {
        value = withContext(Dispatchers.Default) { textCountsOf(fileText, isMarkdown) }
    }
    val words = counts?.let { known -> pluralStringResource(Res.plurals.note_word_count, known.words, known.words) }
    val characters = counts?.let { known ->
        pluralStringResource(Res.plurals.textfile_character_count, known.characters, known.characters)
    }
    Row(Modifier.fillMaxWidth().desktopMenuTextPadding(), horizontalArrangement = Arrangement.SpaceBetween) {
        CountText(words.orEmpty())
        CountText(characters.orEmpty())
    }
}

/** Shows one count in small, muted letters. */
@Composable
private fun CountText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1,
        autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall)
    )
}
