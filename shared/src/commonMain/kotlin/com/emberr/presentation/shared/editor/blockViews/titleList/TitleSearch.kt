// Describes one kind of title search, so movies and books share the same search box and sheet.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource

/** What one search result row shows. */
internal data class TitleSearchResultInfo(
    val title: String,
    val secondLine: String,
    val imageUrl: String?,
    val rating: Double? = null
)

/** Everything the search box needs to know about one kind of title: how to find it, how to show it and what to say. */
@Stable
internal class TitleSearch<T>(
    val find: suspend (query: String) -> List<T>,
    val keyOf: (T) -> String,
    val infoOf: @Composable (T) -> TitleSearchResultInfo,
    val placeholderIcon: DrawableResource,
    val typingPauseMillis: Long,
    val fieldPlaceholder: StringResource,
    val sheetTitle: StringResource,
    val messageBeforeTyping: StringResource,
    val messageWithoutMatches: StringResource,
    val failureMessageOf: (Exception) -> StringResource
)
