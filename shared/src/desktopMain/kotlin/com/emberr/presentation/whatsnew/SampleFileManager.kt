// A GNOME-style file manager window for the What's New preview about opening files from the computer.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.home_breadcrumb_home
import emberr.shared.generated.resources.overview_section_documents
import emberr.shared.generated.resources.overview_section_images
import emberr.shared.generated.resources.whatsnew_adwaita_documents
import emberr.shared.generated.resources.whatsnew_adwaita_folder
import emberr.shared.generated.resources.whatsnew_adwaita_home
import emberr.shared.generated.resources.whatsnew_adwaita_pictures
import emberr.shared.generated.resources.whatsnew_adwaita_text_file
import emberr.shared.generated.resources.whatsnew_preview_move_notes_packing
import emberr.shared.generated.resources.whatsnew_preview_move_notes_trips
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val TEXT_FILE_ENDING = ".txt"
private const val SELECTION_ALPHA = 0.08f
private const val MAX_NAME_LINES = 2
private val SidePanelWidth = 176.dp
private val PanelPadding = 12.dp
private val PlaceShape = RoundedCornerShape(8.dp)
private val PlacePadding = 10.dp
private val PlaceIconSize = 18.dp
private val PlaceGap = 2.dp
private val TitleRowPadding = 20.dp
private val CloseIconSize = 14.dp
private val FileWidth = 128.dp
private val FileShape = RoundedCornerShape(12.dp)
private val FilePadding = 12.dp
private val FileIconSize = 72.dp
private val FileIconToNameGap = 10.dp
private val FilesGap = 12.dp

/** Shows the Documents folder with a folder, a text file and the Markdown file. */
@Composable
internal fun SampleFileManager(markdownFileName: String, isMarkdownFileSelected: Boolean, markdownFileModifier: Modifier) {
    Row(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        PlacesPanel()
        Column(modifier = Modifier.weight(1f)) {
            FolderTitleRow()
            Row(horizontalArrangement = Arrangement.spacedBy(FilesGap), modifier = Modifier.padding(horizontal = PanelPadding)) {
                FileItem(name = stringResource(Res.string.whatsnew_preview_move_notes_trips), icon = Res.drawable.whatsnew_adwaita_folder)
                FileItem(
                    name = stringResource(Res.string.whatsnew_preview_move_notes_packing) + TEXT_FILE_ENDING,
                    icon = Res.drawable.whatsnew_adwaita_text_file
                )
                FileItem(
                    name = markdownFileName,
                    icon = Res.drawable.whatsnew_adwaita_text_file,
                    isSelected = isMarkdownFileSelected,
                    modifier = markdownFileModifier
                )
            }
        }
    }
}

/** The list of folders on the left, with Documents open. */
@Composable
private fun PlacesPanel() {
    Column(
        verticalArrangement = Arrangement.spacedBy(PlaceGap),
        modifier = Modifier
            .width(SidePanelWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(PanelPadding)
    ) {
        PlaceRow(name = stringResource(Res.string.home_breadcrumb_home), icon = Res.drawable.whatsnew_adwaita_home, isOpen = false)
        PlaceRow(name = stringResource(Res.string.overview_section_documents), icon = Res.drawable.whatsnew_adwaita_documents, isOpen = true)
        PlaceRow(name = stringResource(Res.string.overview_section_images), icon = Res.drawable.whatsnew_adwaita_pictures, isOpen = false)
    }
}

/** One folder in the list on the left. */
@Composable
private fun PlaceRow(name: String, icon: DrawableResource, isOpen: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(PlacePadding),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().background(selectionColor(isOpen), PlaceShape).padding(PlacePadding)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(PlaceIconSize)
        )
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The open folder's name and the window's close button. */
@Composable
private fun FolderTitleRow() {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(TitleRowPadding)) {
        Text(
            text = stringResource(Res.string.overview_section_documents),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            painter = painterResource(Res.drawable.x),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(CloseIconSize)
        )
    }
}

/** A file or folder with its name below its icon, filled while it is selected. */
@Composable
private fun FileItem(name: String, icon: DrawableResource, modifier: Modifier = Modifier, isSelected: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(FileIconToNameGap),
        modifier = modifier.width(FileWidth).background(selectionColor(isSelected), FileShape).padding(FilePadding)
    ) {
        Image(painter = painterResource(icon), contentDescription = null, modifier = Modifier.size(FileIconSize))
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = MAX_NAME_LINES,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** A soft fill for the selected item, and none for the others. */
@Composable
private fun selectionColor(isSelected: Boolean): Color =
    if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = SELECTION_ALPHA) else Color.Transparent
