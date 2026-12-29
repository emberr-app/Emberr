// The actions of the watchlist block: its views, its titles, and each title's status.
package com.emberr.presentation.shared.editor.blockViews.movie

import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.model.MovieSearchResult
import com.emberr.domain.model.WatchState
import com.emberr.domain.model.WatchlistBlock
import com.emberr.domain.model.WatchlistView
import com.emberr.domain.model.WatchlistViewSettings
import com.emberr.domain.model.titleKey
import com.emberr.domain.movie.MovieTitleSource
import com.emberr.domain.movie.newViewWithLayout
import com.emberr.domain.movie.viewsInOrderOf
import com.emberr.domain.movie.withViewAdded
import com.emberr.domain.movie.withViewAddedAfter
import com.emberr.domain.movie.withViewChanged
import com.emberr.domain.movie.withViewRemoved
import com.emberr.domain.movie.idsOfBlocksShowingTitle
import com.emberr.domain.movie.titleKeyOfBlock
import com.emberr.domain.movie.withWatchStateOnAllCopiesOf
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.table.DeviceTableLayoutStore
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.sync.SyncCoordinator
import com.emberr.presentation.shared.components.text.VIEW_COPY_SUFFIX
import com.emberr.presentation.shared.editor.blockViews.titleList.ListTitleStore
import com.emberr.presentation.shared.editor.blockViews.titleList.showNewView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Carries out what the user does in a watchlist block. */
class WatchlistBlockEditor(
    private val repository: NoteRepository,
    private val titleSource: MovieTitleSource,
    private val webImageFetcher: WebImageFetcher,
    private val appScope: CoroutineScope,
    private val deviceTableLayoutStore: DeviceTableLayoutStore,
    private val changeWatchlistBlock: (blockId: String, change: (WatchlistBlock) -> WatchlistBlock) -> Unit
) {
    private val movieEditorsByWatchlistId = mutableMapOf<String, MovieBlockEditor>()

    private val _addingToWatchlistIds = MutableStateFlow<Set<String>>(emptySet())

    /** The watchlists a title is being added to. */
    val addingToWatchlistIds: StateFlow<Set<String>> = _addingToWatchlistIds.asStateFlow()

    private val titleStore = ListTitleStore(repository, appScope)

    /** The title added a moment ago, so the watchlist can highlight it. */
    val lastAddedBlockId: StateFlow<String?> = titleStore.lastAddedBlockId

    /** Searches movies and shows. */
    suspend fun search(query: String): List<MovieSearchResult> = titleSource.search(query)

    /** Loads the popular titles before the search opens, so they show at once. */
    fun loadSuggestionsEarly() {
        // Runs in the background; a failure only means the search loads them itself.
        appScope.launch { runCatching { titleSource.search("") } }
    }

    /** Follows the titles in a watchlist. */
    fun titlesOf(watchlistNoteId: String): Flow<List<MovieBlock>> =
        titleStore.liveTitlesOf(watchlistNoteId).map { titles -> titles.filterIsInstance<MovieBlock>().filter { it.details != null } }

    /** Returns the editor that changes titles inside a watchlist. */
    fun movieEditorFor(watchlistNoteId: String): MovieBlockEditor =
        movieEditorsByWatchlistId.getOrPut(watchlistNoteId) {
            MovieBlockEditor(titleSource, webImageFetcher, appScope, hostFor(watchlistNoteId))
        }

    /** Renames the watchlist. */
    fun rename(blockId: String, title: String) {
        changeWatchlistBlock(blockId) { block -> block.copy(title = title) }
    }

    /** Opens a view on this device. */
    fun showView(blockId: String, viewId: String) {
        deviceTableLayoutStore.setActiveViewId(blockId, viewId)
    }

    /** Saves the order of the view tabs on this device. */
    fun reorderViews(blockId: String, viewIds: List<String>) {
        deviceTableLayoutStore.setViewOrder(blockId, viewIds)
    }

    /** Adds a view with the chosen layout and opens it. */
    @OptIn(ExperimentalUuidApi::class)
    fun addView(block: WatchlistBlock, layout: WatchlistView) {
        val newView = block.newViewWithLayout(layout, Uuid.random().toString())
        val viewIdsHere = block.viewsInOrderOf(deviceTableLayoutStore.currentLayoutOf(block.id)).map { it.id }
        changeWatchlistBlock(block.id) { it.withViewAdded(newView) }
        deviceTableLayoutStore.showNewView(block.id, viewIdsHere, newView.id)
    }

    /** Copies a view and opens the copy. */
    @OptIn(ExperimentalUuidApi::class)
    fun duplicateView(block: WatchlistBlock, view: WatchlistViewSettings) {
        val copy = view.copy(id = Uuid.random().toString(), name = view.name + VIEW_COPY_SUFFIX)
        val viewIdsHere = block.viewsInOrderOf(deviceTableLayoutStore.currentLayoutOf(block.id)).map { it.id }
        changeWatchlistBlock(block.id) { it.withViewAddedAfter(copy, view.id) }
        deviceTableLayoutStore.showNewView(block.id, viewIdsHere, copy.id, afterViewId = view.id)
    }

    /** Deletes a view. */
    fun removeView(blockId: String, viewId: String) {
        changeWatchlistBlock(blockId) { it.withViewRemoved(viewId) }
    }

    /** Changes a view's settings. */
    fun changeView(blockId: String, viewId: String, change: (WatchlistViewSettings) -> WatchlistViewSettings) {
        changeWatchlistBlock(blockId) { it.withViewChanged(viewId, change) }
    }

    /** Ends the highlight of the title added last. */
    fun forgetLastAddedTitle() {
        titleStore.forgetLastAddedTitle()
    }

    /** Downloads a title's details and adds it to the watchlist. */
    @OptIn(ExperimentalUuidApi::class)
    fun addTitle(watchlistNoteId: String, result: MovieSearchResult) {
        if (watchlistNoteId in _addingToWatchlistIds.value) return
        _addingToWatchlistIds.update { it + watchlistNoteId }
        // Runs in the app's scope so the title is added even when the note is closed right away.
        appScope.launch {
            try {
                titleSource.loadDetailsWithImages(result.tmdbId, result.kind, webImageFetcher) { details ->
                    val linkedState = newestWatchState(watchlistNoteId, details)
                    val now = System.currentTimeMillis()
                    val newTitle = MovieBlock(id = Uuid.random().toString(), updatedAt = now)
                        .withChosenTitle(details, linkedState, now)
                    titleStore.rememberLastAddedTitle(newTitle.id)
                    titleStore.changeTitles(watchlistNoteId) { blocks, _ -> blocks + newTitle }
                }
            } finally {
                _addingToWatchlistIds.update { it - watchlistNoteId }
            }
        }
    }

    /** Removes titles from the watchlist. */
    fun removeTitles(watchlistNoteId: String, blockIds: Set<String>) {
        titleStore.removeTitles(watchlistNoteId, blockIds)
    }

    /** Saves changes to a title in the watchlist's hidden note. */
    private fun hostFor(watchlistNoteId: String): MovieBlockHost = object : MovieBlockHost {
        /** Changes one title. */
        override fun changeMovieBlock(blockId: String, change: (MovieBlock) -> MovieBlock) {
            // Runs in the app's scope so the change is saved even when the note is closed right away.
            appScope.launch {
                titleStore.changeTitles(watchlistNoteId) { blocks, now ->
                    blocks.map { block -> if (block.id == blockId && block is MovieBlock) change(block).copy(updatedAt = now) else block }
                }
            }
        }

        /** Updates every copy in this watchlist, then the ones in other notes. */
        override fun applyWatchStateToTitle(blockId: String, state: WatchState) {
            // Runs in the app's scope so the change is saved even when the note is closed right away.
            appScope.launch {
                titleStore.changeTitles(watchlistNoteId) { blocks, now -> blocks.withWatchStateOnAllCopiesOf(blockId, state, now) }
                shareWatchStateWithOtherNotes(watchlistNoteId, blockId, state)
            }
        }

        /** Looks through the whole space. */
        override suspend fun newestWatchStateInThisSpace(details: MovieDetails): WatchState? =
            newestWatchState(watchlistNoteId, details)
    }

    /** Gives the same title in the space's other notes the new status and rating. */
    private suspend fun shareWatchStateWithOtherNotes(watchlistNoteId: String, blockId: String, state: WatchState) {
        val blocks = repository.getNoteContent(watchlistNoteId)?.blocks.orEmpty()
        val titleKey = blocks.titleKeyOfBlock(blockId) ?: return
        val spaceId = repository.getNoteById(watchlistNoteId)?.spaceId ?: return
        SyncCoordinator.mutex.withLock {
            repository.shareWatchStateWithOtherNotes(spaceId, titleKey, state, blocks.idsOfBlocksShowingTitle(titleKey))
        }
    }

    /** Finds the newest status and rating the title already has in the space. */
    private suspend fun newestWatchState(watchlistNoteId: String, details: MovieDetails): WatchState? {
        val spaceId = repository.getNoteById(watchlistNoteId)?.spaceId ?: return null
        return repository.findNewestWatchState(spaceId, details.titleKey())
    }
}
