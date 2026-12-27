// The phone's Tabs screen: every open note as a card, to go to it or close it.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.notetabs.NoteTabsToClose
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.MobileCardsTopPadding
import com.emberr.presentation.shared.components.layout.MobileStartTitleExtraPadding
import com.emberr.presentation.shared.components.layout.TopHeaderTitlePlacement
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import com.emberr.presentation.shared.components.visuals.EmptyStateTextColor
import com.emberr.presentation.shared.rememberStableStatusBarsPadding
import com.emberr.ui.theme.LocalAppIsDark
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_tabs_empty
import emberr.shared.generated.resources.note_tabs_title
import org.jetbrains.compose.resources.stringResource

private val CardMinWidth = 150.dp
private val CardSpacing = 12.dp
private val ScreenSidePadding = 16.dp

/** Shows the open notes of the space on screen, the last used at the bottom, and starts scrolled down to it. */
@Composable
fun NoteTabsScreen(
    viewModel: NoteTabsViewModel,
    zoom: NoteTabZoom,
    pictures: NoteTabPictures,
    bottomContentPadding: Dp,
    onOpenNote: (noteId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabNotes by viewModel.tabNotes.collectAsState()
    val noteTitles by viewModel.noteTitlesInEverySpace.collectAsState()
    val canReopenClosedTab by viewModel.canReopenClosedTab.collectAsState()

    val noteIdsOpenBeforeClosing = remember { mutableSetOf<String>() }
    val openNoteIds by rememberUpdatedState(tabNotes.map { note -> note.noteId })
    // Drops the pictures of closed tabs when the screen closes, so their cards keep them while fading out
    DisposableEffect(pictures) {
        onDispose { (noteIdsOpenBeforeClosing - openNoteIds.toSet()).forEach { noteId -> pictures.forgetPictureOf(noteId) } }
    }

    /** Closes the picked tab, or all the others. */
    fun closeTabs(pickedNoteId: String, tabsToClose: NoteTabsToClose) {
        noteIdsOpenBeforeClosing += openNoteIds
        viewModel.close(pickedNoteId, tabsToClose)
    }

    val isDark = LocalAppIsDark.current
    val hazeState = remember { HazeState() }
    val notesLastUsedAtBottom = tabNotes.asReversed()
    val lastUsedNoteId = tabNotes.firstOrNull()?.noteId
    val gridState = rememberGridStateAtLastUsedCard(tabCount = tabNotes.size)
    val topEdgeFadeAlpha by remember {
        derivedStateOf {
            if (gridState.firstVisibleItemIndex > 0 || gridState.firstVisibleItemScrollOffset > 0) 1f else 0f
        }
    }

    Box(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (tabNotes.isEmpty()) {
            Text(
                text = stringResource(Res.string.note_tabs_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = EmptyStateTextColor,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = ScreenSidePadding)
            )
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = CardMinWidth),
            contentPadding = PaddingValues(
                start = ScreenSidePadding,
                end = ScreenSidePadding,
                top = rememberStableStatusBarsPadding().calculateTopPadding() + MobileCardsTopPadding,
                bottom = bottomContentPadding + CardSpacing
            ),
            horizontalArrangement = Arrangement.spacedBy(CardSpacing),
            verticalArrangement = Arrangement.spacedBy(CardSpacing),
            modifier = Modifier.fillMaxSize().hazeSource(state = hazeState)
        ) {
            items(notesLastUsedAtBottom, key = { note -> note.noteId }) { note ->
                val picture = pictures.pictureOf(note, isDark)
                NoteTabHoldMenu(
                    hasOtherTabs = tabNotes.size > 1,
                    onClose = { tabsToClose -> closeTabs(note.noteId, tabsToClose) },
                    modifier = Modifier.animateItem()
                ) {
                    NoteTabCard(
                        note = note,
                        picture = picture,
                        isLastUsed = note.noteId == lastUsedNoteId,
                        currentNoteTitleOf = { noteId -> noteTitles[noteId] },
                        loadFirstBlocks = { noteId -> viewModel.loadFirstBlocks(noteId) },
                        onOpen = {
                            zoom.zoomedNoteId = note.noteId
                            zoom.cardPicture = picture
                            onOpenNote(note.noteId)
                        },
                        onClose = { closeTabs(note.noteId, NoteTabsToClose.THIS) },
                        pageModifier = Modifier.noteTabZoomPage(zoom, note.noteId)
                    )
                }
            }
        }

        EmberrTopHeaderBar(
            modifier = Modifier.align(Alignment.TopCenter),
            title = stringResource(Res.string.note_tabs_title),
            titlePlacement = TopHeaderTitlePlacement.Start,
            titleStyle = MaterialTheme.typography.titleLarge,
            titleColor = MaterialTheme.colorScheme.onBackground,
            titlePadding = PaddingValues(top = 10.dp, bottom = 8.dp),
            titleModifier = Modifier.padding(start = MobileStartTitleExtraPadding),
            showBackButton = false,
            reserveBackButtonSpace = false,
            hazeState = hazeState,
            contentPadding = topHeaderBarPadding(top = 8.dp, bottom = 12.dp),
            topEdgeFadeAlpha = topEdgeFadeAlpha,
            actions = {
                if (tabNotes.isNotEmpty() || canReopenClosedTab) {
                    NoteTabsMenuButton(
                        hazeState = hazeState,
                        canReopenClosedTab = canReopenClosedTab,
                        canCloseAll = tabNotes.isNotEmpty(),
                        onReopenClosedTab = { viewModel.reopenLastClosedTab() },
                        onCloseAll = {
                            noteIdsOpenBeforeClosing += openNoteIds
                            viewModel.closeAll()
                        }
                    )
                }
            }
        )
    }
}

/** Starts scrolled down to the last used card every time, instead of returning to an old scroll position. */
@Composable
private fun rememberGridStateAtLastUsedCard(tabCount: Int): LazyGridState =
    remember { LazyGridState(firstVisibleItemIndex = (tabCount - 1).coerceAtLeast(0)) }
