// The card of one open note: its icon, title, close button and a preview of what is in it.
package com.emberr.presentation.notetabs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.presentation.home.noteCardSnippet
import com.emberr.presentation.shared.canvas.CanvasPreview
import com.emberr.presentation.shared.components.input.noRippleClickable
import com.emberr.presentation.shared.components.text.shownNoteTitle
import com.emberr.presentation.shared.icons.NoteIconView
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val CardHeight = 230.dp
private val CardShape = RoundedCornerShape(16.dp)
internal val NoteTabPageCornerRadius = 10.dp
private val PreviewShape = RoundedCornerShape(topStart = NoteTabPageCornerRadius, topEnd = NoteTabPageCornerRadius)
private val LastUsedOutlineWidth = 2.dp
private val NoteIconSize = 16.dp
private val CloseButtonSize = 40.dp

/** Shows an open note as a card; the note used last has an outline. */
@Composable
internal fun NoteTabCard(
    note: NoteMetadataEntity,
    picture: ImageBitmap?,
    isLastUsed: Boolean,
    currentNoteTitleOf: (noteId: String) -> String?,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    pageModifier: Modifier = Modifier
) {
    val outline = if (isLastUsed) {
        Modifier.border(LastUsedOutlineWidth, MaterialTheme.colorScheme.primary, CardShape)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(CardHeight)
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .then(outline)
            .noRippleClickable(onOpen)
    ) {
        NoteTabCardHeader(note = note, onClose = onClose)
        NoteTabPreview(
            note = note,
            picture = picture,
            currentNoteTitleOf = currentNoteTitleOf,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp).then(pageModifier)
        )
    }
}

/** Shows the note's icon and title, with the button that closes its tab. */
@Composable
private fun NoteTabCardHeader(note: NoteMetadataEntity, onClose: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp)
    ) {
        NoteTabIcon(note)
        Spacer(Modifier.width(8.dp))
        Text(
            text = shownNoteTitle(note.title),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(CloseButtonSize).clip(CircleShape).clickable(onClick = onClose)
        ) {
            Icon(
                painter = painterResource(Res.drawable.x),
                contentDescription = stringResource(Res.string.common_close),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/** Shows the icon picked for the note, or the plain note or canvas icon. */
@Composable
private fun NoteTabIcon(note: NoteMetadataEntity) {
    val savedIcon = note.icon
    if (!savedIcon.isNullOrEmpty()) {
        NoteIconView(savedIcon = savedIcon, iconSize = NoteIconSize) { emoji ->
            Text(text = emoji, fontSize = 14.sp)
        }
        return
    }
    val plainIcon = if (note.kind == NoteKind.CANVAS) Res.drawable.group else Res.drawable.file_text
    Icon(
        painter = painterResource(plainIcon),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
        modifier = Modifier.size(NoteIconSize)
    )
}

/** Shows the picture of a note on a small page; without a picture, the drawing of a canvas or the first words of a note. */
@Composable
private fun NoteTabPreview(
    note: NoteMetadataEntity,
    picture: ImageBitmap?,
    currentNoteTitleOf: (noteId: String) -> String?,
    modifier: Modifier = Modifier
) {
    val isCanvas = note.kind == NoteKind.CANVAS
    Box(modifier = modifier.clip(PreviewShape).background(MaterialTheme.colorScheme.background)) {
        if (picture != null) {
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        } else if (isCanvas) {
            CanvasPreview(
                canvasNoteId = note.noteId,
                lastUpdatedAt = note.updatedAt,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = noteCardSnippet(note, isCanvas = false, currentNoteTitleOf),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxSize().padding(10.dp)
            )
        }
    }
}
