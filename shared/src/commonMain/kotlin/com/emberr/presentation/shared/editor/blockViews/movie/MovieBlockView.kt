// The movie or show block: its title search, loading card and ticket card.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.emberr.domain.model.MovieBlock
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.MovieTicketCard
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.MovieTicketLoading
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleBlockFrame
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleBlockPart
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleSearchBox
import emberr.shared.generated.resources.search
import kotlinx.coroutines.flow.MutableStateFlow

private val noLoadingBlocks = MutableStateFlow(emptySet<String>())

/** Shows a movie or show block: a search box until a title is chosen, then its ticket card. */
@Composable
fun MovieBlockView(
    block: MovieBlock,
    editor: MovieBlockEditor?,
    inSelectionMode: Boolean,
    onToggleSelection: () -> Unit,
    onDelete: () -> Unit,
    focusRequestNonce: String? = null,
    runAfterKeyboardCloses: (() -> Unit) -> Unit = { it() }
) {
    val loadingBlockIds by (editor?.loadingBlockIds ?: noLoadingBlocks).collectAsState()
    val shownPart = when {
        block.id in loadingBlockIds -> TitleBlockPart.LOADING
        block.details != null -> TitleBlockPart.CARD
        editor != null -> TitleBlockPart.SEARCH
        else -> TitleBlockPart.NOTHING
    }

    TitleBlockFrame(shownPart = shownPart, inSelectionMode = inSelectionMode, onToggleSelection = onToggleSelection) { part ->
        when (part) {
            TitleBlockPart.LOADING -> MovieTicketLoading()
            TitleBlockPart.CARD -> block.details?.let { shownDetails ->
                MovieTicketCard(
                    block = block,
                    details = shownDetails,
                    editor = editor,
                    inBlockSelectionMode = inSelectionMode,
                    onToggleBlockSelection = onToggleSelection,
                    onDelete = onDelete,
                    runAfterKeyboardCloses = runAfterKeyboardCloses
                )
            }
            TitleBlockPart.SEARCH -> editor?.let {
                TitleSearchBox(
                    titleSearch = remember(it) { movieTitleSearch(it::search) },
                    onChoose = { result -> it.chooseTitle(block.id, result) },
                    focusRequestNonce = focusRequestNonce,
                    modifier = Modifier.marksBlockGutterLine()
                )
            }
            TitleBlockPart.NOTHING -> Unit
        }
    }
}
