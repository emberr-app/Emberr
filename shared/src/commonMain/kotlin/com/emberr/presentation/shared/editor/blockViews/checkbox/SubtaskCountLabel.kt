// The small "2/5" count beside a to-do that shows how many of its subtasks are done.
package com.emberr.presentation.shared.editor.blockViews.checkbox

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_subtask_count
import emberr.shared.generated.resources.editor_subtasks_done
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private const val CountTextAlpha = 0.5f

/** The done and total subtask counts, read out in full by screen readers. */
@Composable
internal fun SubtaskCountLabel(progress: SubtaskProgress, modifier: Modifier = Modifier) {
    val description = pluralStringResource(Res.plurals.editor_subtasks_done, progress.totalCount, progress.doneCount, progress.totalCount)
    Text(
        text = stringResource(Res.string.editor_subtask_count, progress.doneCount, progress.totalCount),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = CountTextAlpha),
        maxLines = 1,
        modifier = modifier.clearAndSetSemantics { contentDescription = description }
    )
}
