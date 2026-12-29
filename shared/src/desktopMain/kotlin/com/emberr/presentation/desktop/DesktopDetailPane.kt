// Picks and shows the screen for one right-side pane on desktop.
package com.emberr.presentation.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.reminders.ReminderClickBus
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.presentation.calendar.CalendarScreen
import com.emberr.presentation.daily.DailyEditorPane
import com.emberr.presentation.daily.DailyEditorViewModel
import com.emberr.presentation.daily.DailyEmptyDayMessage
import com.emberr.presentation.home.note.NoteScreen
import com.emberr.presentation.home.note.NoteToOpen
import com.emberr.presentation.home.note.loadNoteToOpen
import com.emberr.presentation.home.overview.bookmarks.BookmarksScreen
import com.emberr.presentation.home.overview.documents.DocumentsScreen
import com.emberr.presentation.home.overview.documents.DocumentsViewModel
import com.emberr.presentation.home.overview.images.ImagesScreen
import com.emberr.presentation.home.overview.images.ImagesViewModel
import com.emberr.presentation.home.overview.tasks.TasksScreen
import com.emberr.presentation.markdownfile.page.LocalOpenTextFiles
import com.emberr.presentation.markdownfile.page.TextFilePage
import com.emberr.presentation.people.PeopleScreen
import com.emberr.presentation.properties.PropertiesScreen
import com.emberr.presentation.shared.canvas.CanvasScreen
import com.emberr.presentation.shared.components.layout.PageHeaderTopPadding
import com.emberr.presentation.shared.components.layout.pageHasBackButton
import com.emberr.presentation.trash.TrashScreen
import com.emberr.presentation.whatsnew.DesktopWhatsNewPages
import com.emberr.presentation.whatsnew.WhatsNewScreen
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_select_a_note
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/** Shows the screen for one right-side pane, picked by its pane type. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopDetailPane(
    pane: DetailPane?,
    hazeState: HazeState,
    isUpdatePeekShowing: Boolean,
    dailyViewModel: DailyEditorViewModel,
    noteRepository: NoteRepository,
    navigation: DesktopNavigationState,
    onSelectionModeChange: (Boolean) -> Unit,
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit,
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit,
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit,
    onOpenFile: (filePath: String, mimeType: String) -> Unit,
    onExportMarkdown: (MarkdownExport) -> Unit,
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit
) {
    when (pane) {
        null -> Box(Modifier.fillMaxSize())
        DetailPane.Empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            EmptyPaneMessage(today = navigation.today)
        }
        is DetailPane.Daily -> Box(Modifier.fillMaxSize()) {
            DailyEditorPane(
                viewModel = dailyViewModel,
                hazeState = hazeState,
                onPickImage = onPickImage,
                onTakePhoto = onTakePhoto,
                onPickDocument = onPickDocument,
                onOpenFile = onOpenFile,
                onNavigateToEditor = navigation::openNote,
                onExportMarkdown = onExportMarkdown,
                onExportPdf = onExportPdf,
                onSelectionModeChange = onSelectionModeChange
            )
        }
        is DetailPane.Note -> key(pane.noteId) {
            val noteToOpen by produceState<NoteToOpen?>(initialValue = null) {
                value = loadNoteToOpen(noteRepository, pane.noteId)
            }
            when (noteToOpen?.kind) {
                NoteKind.CANVAS -> CanvasScreen(
                    noteId = pane.noteId,
                    onNavigateBack = { navigation.closePane(pane) }
                )
                NoteKind.NOTE, NoteKind.DATABASE, NoteKind.PERSON -> NoteScreen(
                    noteId = pane.noteId,
                    preloadedNote = noteToOpen?.preloadedNote,
                    onNavigateBack = { navigation.closePane(pane) },
                    onSelectionModeChange = onSelectionModeChange,
                    onPickImage = onPickImage, onTakePhoto = onTakePhoto, onPickDocument = onPickDocument,
                    onOpenFile = onOpenFile, onExportMarkdown = onExportMarkdown, onExportPdf = onExportPdf,
                    onNavigateToEditor = navigation::openNote,
                    showBackButton = pageHasBackButton(),
                    headerTopPadding = PageHeaderTopPadding,
                    hideWordCount = isUpdatePeekShowing
                )
                null -> Box(Modifier.fillMaxSize())
            }
        }
        is DetailPane.TextFile -> key(pane.path) {
            val openTextFiles = LocalOpenTextFiles.current
            val openFile = remember(openTextFiles) { openTextFiles.fileAt(pane.path) }
            TextFilePage(
                openFile = openFile,
                onNavigateBack = { navigation.closePane(pane) },
                onOpenFile = { linkedFile -> openTextFiles.requestTab(linkedFile.toPath()) },
                onCloseWithoutSaving = {
                    openTextFiles.forget(openFile)
                    navigation.closePanesWhere { openPane -> openPane == pane }
                }
            )
        }
        DetailPane.Trash -> key("trash") {
            Box(Modifier.fillMaxSize()) {
                TrashScreen(onNavigateBack = { navigation.closePane(pane) })
            }
        }
        DetailPane.People -> key("people") {
            Box(Modifier.fillMaxSize()) {
                PeopleScreen(onNavigateBack = { navigation.closePane(pane) })
            }
        }
        DetailPane.Properties -> key("properties") {
            Box(Modifier.fillMaxSize()) {
                PropertiesScreen(onNavigateBack = { navigation.closePane(pane) })
            }
        }
        DetailPane.Reminders -> key("reminders") {
            Box(Modifier.fillMaxSize()) {
                TasksScreen(
                    onNavigateBack = { navigation.closePane(pane) },
                    onOpenFile = onOpenFile,
                    onNavigateToEditor = navigation::openNote
                )
            }
        }
        DetailPane.Images -> key("images") {
            Box(Modifier.fillMaxSize()) {
                val imagesViewModel: ImagesViewModel = koinViewModel()
                ImagesScreen(
                    onNavigateBack = { navigation.closePane(pane) },
                    onTriggerImagePicker = { onPickImage { path -> imagesViewModel.createNewImageWithFile(path) } },
                    viewModel = imagesViewModel
                )
            }
        }
        DetailPane.Documents -> key("documents") {
            Box(Modifier.fillMaxSize()) {
                val documentsViewModel: DocumentsViewModel = koinViewModel()
                DocumentsScreen(
                    onNavigateBack = { navigation.closePane(pane) },
                    onTriggerDocumentPicker = { onPickDocument { path -> documentsViewModel.createNewDocumentWithFile(path) } },
                    onOpenFile = onOpenFile,
                    viewModel = documentsViewModel
                )
            }
        }
        DetailPane.Bookmarks -> key("bookmarks") {
            Box(Modifier.fillMaxSize()) {
                BookmarksScreen(onNavigateBack = { navigation.closePane(pane) })
            }
        }
        DetailPane.WhatsNew -> key("whats_new") {
            Box(
                Modifier
                    .fillMaxSize()
                    .onPointerEvent(PointerEventType.Press) { event ->
                        if (event.isMouseBackButtonPress) navigation.closeWhatsNew()
                    }
            ) {
                WhatsNewScreen(pages = DesktopWhatsNewPages, onClose = navigation::closeWhatsNew)
            }
        }
        DetailPane.Calendar -> key("calendar") {
            Box(Modifier.fillMaxSize()) {
                CalendarScreen(
                    onNavigateBack = { navigation.closePane(pane) },
                    onOpenSourceNote = { task -> ReminderClickBus.requestOpen(task.id) }
                )
            }
        }
    }
}

/** Shows the quote of the day, or a hint to pick a note when the quote is turned off. */
@Composable
private fun EmptyPaneMessage(today: LocalDate) {
    val settingsManager: SettingsManager = koinInject()
    val isDailyQuoteVisible by settingsManager.dailyQuoteVisibleFlow.collectAsState(
        initial = settingsManager.isDailyQuoteVisible()
    )
    if (isDailyQuoteVisible) {
        DailyEmptyDayMessage(date = today)
    } else {
        Text(
            text = stringResource(Res.string.desktop_select_a_note),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
        )
    }
}
