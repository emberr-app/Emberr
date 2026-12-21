// The notice shown for a block type this app version doesn't know.
package com.emberr.presentation.shared.editor.blockViews

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.editor.DefaultBlockShape
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import emberr.shared.generated.resources.editor_block_needs_newer_version
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource

private val UnknownBlockOuterVerticalPadding = 4.dp
private val UnknownBlockHorizontalPadding = 16.dp
private val UnknownBlockVerticalPadding = 12.dp

/** Shows a grey notice in place of a block that only a newer app version can draw. */
@Composable
fun UnknownBlockView() {
    Text(
        text = stringResource(Res.string.editor_block_needs_newer_version),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = UnknownBlockOuterVerticalPadding)
            .clip(DefaultBlockShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = UnknownBlockHorizontalPadding, vertical = UnknownBlockVerticalPadding)
            .marksBlockGutterLine()
    )
}
