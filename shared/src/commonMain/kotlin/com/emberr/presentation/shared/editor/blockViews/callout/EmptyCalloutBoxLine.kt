// The faint typing hint shown inside a Callout 2 box that has no blocks in it.
package com.emberr.presentation.shared.editor.blockViews.callout

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import com.emberr.presentation.shared.editor.text.EditorTypingHintAlpha
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_type_something
import org.jetbrains.compose.resources.stringResource

/** Shows "Type something..." in an empty Callout 2 box; a tap adds a line to type in, or selects the box while selecting. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmptyCalloutBoxLine(
    inSelectionMode: Boolean,
    onStartTyping: () -> Unit,
    onToggleSelection: () -> Unit
) {
    Text(
        text = stringResource(Res.string.editor_type_something),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = EditorTypingHintAlpha),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onClick = { if (inSelectionMode) onToggleSelection() else onStartTyping() },
                onLongClick = if (isDesktopPlatform) null else onToggleSelection
            )
            .marksBlockGutterLine()
    )
}
