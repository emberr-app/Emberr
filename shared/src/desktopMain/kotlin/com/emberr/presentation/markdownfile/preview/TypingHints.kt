// The faint hints where words can be typed: in a file without text and under a picture without a caption.
package com.emberr.presentation.markdownfile.preview

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import com.emberr.presentation.shared.editor.text.EditorTypingHintAlpha
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_empty_note_placeholder
import emberr.shared.generated.resources.textfile_add_caption
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Shows the hint about the "/" menu that empty notes have too. */
@Composable
fun EmptyFileHint(textLayout: State<TextLayoutResult?>) {
    TypingHint(stringResource(Res.string.note_empty_note_placeholder), shownOffset = 0, textLayout)
}

/** Shows that a caption can be typed under a picture. */
@Composable
fun EmptyCaptionHint(picture: PreviewPicture, textLayout: State<TextLayoutResult?>) {
    TypingHint(stringResource(Res.string.textfile_add_caption), picture.shownOffset, textLayout)
}

/** Shows a faint hint at the start of a line; clicks go through it to the text. */
@Composable
private fun TypingHint(text: String, shownOffset: Int, textLayout: State<TextLayoutResult?>) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = EditorTypingHintAlpha),
        modifier = Modifier.onBaselineOfLine(textLayout, shownOffset)
    )
}

/** Puts text on the same baseline as a line, once that line is laid out. */
private fun Modifier.onBaselineOfLine(textLayout: State<TextLayoutResult?>, shownOffset: Int): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        layout(placeable.width, placeable.height) {
            val currentLayout = textLayout.value ?: return@layout
            val top = currentLayout.getLineBaseline(currentLayout.lineAt(shownOffset)).roundToInt() - placeable[FirstBaseline]
            placeable.place(0, top)
        }
    }
