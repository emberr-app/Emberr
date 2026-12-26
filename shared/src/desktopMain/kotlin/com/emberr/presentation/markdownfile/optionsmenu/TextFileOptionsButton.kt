// The round button with the options of a text file: search, page width, export, its folder and its word count.
package com.emberr.presentation.markdownfile.optionsmenu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.showInItsFolder
import com.emberr.domain.util.system.showNativeToast
import com.emberr.presentation.home.note.NoteWidthSlider
import com.emberr.presentation.markdownfile.export.ExportFormat
import com.emberr.presentation.markdownfile.export.FileExporter
import com.emberr.presentation.markdownfile.find.TextSearch
import com.emberr.presentation.markdownfile.pagebuttons.PageButton
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import com.emberr.presentation.markdownfile.window.TextFileWidth
import com.emberr.presentation.shared.components.menus.DesktopSubmenuItem
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuDivider
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.SquareFrameMenuIconSize
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.code
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.file_code_corner
import emberr.shared.generated.resources.file_pdf
import emberr.shared.generated.resources.file_text
import emberr.shared.generated.resources.folder_open
import emberr.shared.generated.resources.note_copy_as_markdown
import emberr.shared.generated.resources.note_copy_text
import emberr.shared.generated.resources.note_download_markdown
import emberr.shared.generated.resources.note_download_pdf
import emberr.shared.generated.resources.note_more_options
import emberr.shared.generated.resources.note_options
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.share
import emberr.shared.generated.resources.textfile_download_text
import emberr.shared.generated.resources.textfile_export
import emberr.shared.generated.resources.textfile_find
import emberr.shared.generated.resources.textfile_folder_failed
import emberr.shared.generated.resources.textfile_show_in_folder
import emberr.shared.generated.resources.textfile_width
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import java.io.File

private const val FIND_SHORTCUT_HINT = "Ctrl+F"
private val menuWidth = 240.dp
private val sliderSidePadding = 20.dp
private val sliderVerticalPadding = 8.dp

/** Shows the button and its menu. */
@Composable
fun TextFileOptionsButton(
    state: MarkdownFileState,
    search: TextSearch,
    textFile: File,
    isMarkdown: Boolean,
    exporter: FileExporter,
    textFileWidth: TextFileWidth,
    hazeState: HazeState
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val showInFolder = rememberFolderOpener(textFile)
    Box {
        PageButton(
            icon = painterResource(Res.drawable.ellipsis),
            description = stringResource(Res.string.note_options),
            tooltip = stringResource(Res.string.note_more_options),
            hazeState = hazeState,
            onClick = { isMenuOpen = true }
        )
        EmberrDesktopMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
            val closeMenu = { isMenuOpen = false }
            Column(Modifier.width(menuWidth)) {
                FindOption(onClick = { closeMenu(); search.open() })
                WidthOption(textFileWidth)
                EmberrDesktopMenuDivider()
                ExportOption(exporter, isMarkdown, closeMenu)
                EmberrDesktopMenuOption(
                    label = stringResource(Res.string.textfile_show_in_folder),
                    icon = { EmberrMenuIcon(Res.drawable.folder_open) },
                    onClick = { closeMenu(); showInFolder() }
                )
                EmberrDesktopMenuDivider()
                TextCountsLine(state.value.text, isMarkdown)
            }
        }
    }
}

/** Shows the row that opens the search, with its shortcut. */
@Composable
private fun FindOption(onClick: () -> Unit) {
    EmberrDesktopMenuOption(
        label = stringResource(Res.string.textfile_find),
        icon = { EmberrMenuIcon(Res.drawable.search) },
        trailing = {
            Text(
                text = FIND_SHORTCUT_HINT,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        },
        onClick = onClick
    )
}

/** Shows the row with the page width slider beside it, which saves once the slider is let go. */
@Composable
private fun WidthOption(textFileWidth: TextFileWidth) {
    DesktopSubmenuItem(rememberVectorPainter(Icons.Default.Straighten), stringResource(Res.string.textfile_width)) {
        NoteWidthSlider(
            noteWidth = textFileWidth.shownWidth,
            onNoteWidthChange = { newWidth -> textFileWidth.show(newWidth) },
            onNoteWidthChangeFinished = { textFileWidth.save() },
            modifier = Modifier.padding(horizontal = sliderSidePadding, vertical = sliderVerticalPadding)
        )
    }
}

/** Shows the row with the ways to copy and save the file; only a Markdown file can be copied as Markdown. */
@Composable
private fun ExportOption(exporter: FileExporter, isMarkdown: Boolean, closeMenu: () -> Unit) {
    DesktopSubmenuItem(painterResource(Res.drawable.share), stringResource(Res.string.textfile_export), iconSize = SquareFrameMenuIconSize) {
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.note_copy_text),
            icon = { EmberrMenuIcon(Res.drawable.copy) },
            onClick = { closeMenu(); exporter.copy(ExportFormat.PLAIN_TEXT) }
        )
        if (isMarkdown) {
            EmberrDesktopMenuOption(
                label = stringResource(Res.string.note_copy_as_markdown),
                icon = { EmberrMenuIcon(Res.drawable.code) },
                onClick = { closeMenu(); exporter.copy(ExportFormat.MARKDOWN) }
            )
        }
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.note_download_markdown),
            icon = { EmberrMenuIcon(Res.drawable.file_code_corner) },
            onClick = { closeMenu(); exporter.save(ExportFormat.MARKDOWN) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.textfile_download_text),
            icon = { EmberrMenuIcon(Res.drawable.file_text) },
            onClick = { closeMenu(); exporter.save(ExportFormat.PLAIN_TEXT) }
        )
        EmberrDesktopMenuOption(
            label = stringResource(Res.string.note_download_pdf),
            icon = { EmberrMenuIcon(Res.drawable.file_pdf) },
            onClick = { closeMenu(); exporter.save(ExportFormat.PDF) }
        )
    }
}

/** Returns what shows the file in the file manager, or gives a message when that fails. */
@Composable
private fun rememberFolderOpener(textFile: File): () -> Unit {
    val scope = rememberCoroutineScope()
    return remember(textFile, scope) {
        {
            // Waits for the file manager without holding up the window.
            scope.launch {
                if (!showInItsFolder(textFile)) showNativeToast(getString(Res.string.textfile_folder_failed))
            }
        }
    }
}
