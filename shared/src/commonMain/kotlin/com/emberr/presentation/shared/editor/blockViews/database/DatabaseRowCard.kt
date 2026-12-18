// A database row shown as a card, with its cover, icon, title and shown values, as Gallery and Board show it.
package com.emberr.presentation.shared.editor.blockViews.database

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.emberr.domain.database.DatabaseRow
import com.emberr.domain.database.visibleColumns
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCardSize
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.cover.coverAlignmentFor
import com.emberr.presentation.shared.cover.rememberSavedCoverPosition
import org.koin.compose.koinInject

internal val DatabaseCardShape = RoundedCornerShape(10.dp)
private val CardContentHorizontalPadding = 12.dp
private val CardContentVerticalPadding = 10.dp
private val CardContentGap = 6.dp
private const val EmptyCoverTintAlpha = 0.05f

/** The width, cover height and most title lines of a card at one card size. */
internal data class DatabaseCardDimensions(val width: Dp, val coverHeight: Dp, val titleMaxLines: Int)

/** Returns the card width, cover height and most title lines for this card size. */
internal fun DatabaseCardSize.dimensions(): DatabaseCardDimensions = when (this) {
    DatabaseCardSize.SMALL -> DatabaseCardDimensions(width = 130.dp, coverHeight = 72.dp, titleMaxLines = 1)
    DatabaseCardSize.MEDIUM -> DatabaseCardDimensions(width = 210.dp, coverHeight = 120.dp, titleMaxLines = 2)
    DatabaseCardSize.LARGE -> DatabaseCardDimensions(width = 320.dp, coverHeight = 190.dp, titleMaxLines = 2)
}

/** Shows a row as a card: its cover, icon and title, then the values of its shown columns. */
@Composable
internal fun DatabaseRowCard(
    block: DatabaseBlock,
    view: DatabaseView,
    row: DatabaseRow,
    dimensions: DatabaseCardDimensions,
    inSelectionMode: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    gestureModifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(DatabaseCardShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(enabled = !inSelectionMode, onClick = onOpen)
            .then(gestureModifier)
    ) {
        if (view.showsCoverImage) {
            DatabaseCardCover(noteId = row.noteId, coverImagePath = row.coverImagePath, height = dimensions.coverHeight)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardContentHorizontalPadding, vertical = CardContentVerticalPadding),
            verticalArrangement = Arrangement.spacedBy(CardContentGap)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (view.showsIcon) {
                    DatabaseRowIcon(icon = row.icon, emojiStyle = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.width(CardContentGap))
                }
                Text(
                    text = shownNoteTitle(row.title),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = if (row.title.isBlank()) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
                    maxLines = dimensions.titleMaxLines,
                    overflow = TextOverflow.Ellipsis
                )
            }
            block.visibleColumns().forEach { column ->
                DatabaseRowValue(block = block, row = row, column = column, inSelectionMode = inSelectionMode, onOpen = onOpen)
            }
        }
    }
}

/** Shows a card's cover image cropped to [height] at its saved position, or a light grey band when it has none. */
@Composable
private fun DatabaseCardCover(noteId: String, coverImagePath: String?, height: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = EmptyCoverTintAlpha))
    ) {
        if (coverImagePath != null) {
            val mediaStorageHelper: MediaStorageHelper = koinInject()
            val context = LocalPlatformContext.current
            val absolutePath = remember(coverImagePath) { mediaStorageHelper.getAbsoluteMediaPath(coverImagePath) }
            val request = remember(absolutePath) {
                ImageRequest.Builder(context)
                    .data(absolutePath)
                    .memoryCacheKey(absolutePath)
                    .diskCacheKey(absolutePath)
                    .build()
            }
            val coverPosition by rememberSavedCoverPosition(noteId, coverImagePath)
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = coverAlignmentFor(coverPosition)
            )
        }
    }
}
