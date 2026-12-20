// Says which options a search result's menu offers and what they open or read.
package com.emberr.presentation.search

import androidx.compose.runtime.Composable
import com.emberr.domain.canvas.isEmbeddedCanvas
import com.emberr.domain.model.NoteSearchResult
import com.emberr.domain.favorites.canBeFavorited
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_unfavorite
import emberr.shared.generated.resources.note_favorite
import org.jetbrains.compose.resources.stringResource

private const val PINNED_BLOCKS_DAILY_NOTE_DATE = "global_pinned"

val NoteSearchResult.canBeRenamed: Boolean
    get() = !note.isDaily

/** True when the menu offers Move to Trash: not for daily pages or canvases that live inside another note. */
val NoteSearchResult.canBeTrashed: Boolean
    get() = !note.isDaily && !note.isEmbeddedCanvas

/** True when the menu offers Favorite: never for notes of daily pages, which no Favorites list shows. */
val NoteSearchResult.canBeFavorited: Boolean
    get() = canBeTrashed && note.canBeFavorited()

val NoteSearchResult.isPinnedBlocks: Boolean
    get() = note.isDaily && note.dateString == PINNED_BLOCKS_DAILY_NOTE_DATE

val NoteSearchResult.dailyDateToOpen: String?
    get() = when {
        !note.isDaily -> null
        isPinnedBlocks -> Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()
        else -> note.dateString
    }

val NoteSearchResult.favoriteOptionLabel: String
    @Composable get() = stringResource(
        if (note.isFavorite) Res.string.note_unfavorite else Res.string.note_favorite
    )
