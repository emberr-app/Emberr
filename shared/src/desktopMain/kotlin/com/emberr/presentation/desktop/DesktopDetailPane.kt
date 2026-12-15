package com.emberr.presentation.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isBackPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.backup.manual.BackupContentChoice
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.reminders.ReminderClickBus
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.export.MarkdownExport
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.presentation.calendar.CalendarScreen
import com.emberr.presentation.daily.DailyEditorPane
import com.emberr.presentation.daily.DailyEditorViewModel
import com.emberr.presentation.home.note.NoteScreen
import com.emberr.presentation.home.note.NoteToOpen
import com.emberr.presentation.home.note.loadNoteToOpen
import com.emberr.presentation.home.overview.bookmarks.BookmarksScreen
import com.emberr.presentation.home.overview.documents.DocumentsScreen
import com.emberr.presentation.home.overview.documents.DocumentsViewModel
import com.emberr.presentation.home.overview.images.ImagesScreen
import com.emberr.presentation.home.overview.images.ImagesViewModel
import com.emberr.presentation.home.overview.tasks.TasksScreen
import com.emberr.presentation.people.PeopleScreen
import com.emberr.presentation.properties.PropertiesScreen
import com.emberr.presentation.settings.SettingsScreen
import com.emberr.presentation.shared.canvas.CanvasScreen
import com.emberr.presentation.shared.components.layout.DesktopSidebarToggleButton
import com.emberr.presentation.shared.components.layout.LocalDesktopSidebarToggle
import com.emberr.presentation.shared.components.layout.TopHeaderBarTopPadding
import com.emberr.presentation.sync.SyncViewModel
import com.emberr.presentation.trash.TrashScreen
import com.emberr.presentation.whatsnew.WhatsNewScreen
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_select_a_note
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DesktopDetailPane(
    pane: DetailPane?,
    hazeState: HazeState,
    isSidebarVisible: Boolean,
    isUpdatePeekShowing: Boolean,
    dailyViewModel: DailyEditorViewModel,
    syncViewModel: SyncViewModel,
    noteRepository: NoteRepository,
    navigation: DesktopNavigationState,
    onSelectionModeChange: (Boolean) -> Unit,
    onPickImage: (onPathSelected: (String) -> Unit) -> Unit,
    onTakePhoto: (onPathSelected: (String) -> Unit) -> Unit,
    onPickDocument: (onPathSelected: (String) -> Unit) -> Unit,
    onOpenFile: (filePath: String, mimeType: String) -> Unit,
    onExportMarkdown: (MarkdownExport) -> Unit,
    onExportPdf: (fileName: String, title: String, blocks: List<NoteBlock>) -> Unit,
    onExportBackup: (choice: BackupContentChoice) -> Unit,
    onExportMarkdownVault: (spaceIds: Set<String>) -> Unit
) {
    when (pane) {
        null -> Box(Modifier.fillMaxSize()) {
            PaneSidebarToggle(hazeState = hazeState)
        }
        DetailPane.Empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(Res.string.desktop_select_a_note),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
            PaneSidebarToggle(hazeState = hazeState)
        }
        is DetailPane.Daily -> Box(Modifier.fillMaxSize()) {
            DailyEditorPane(
                viewModel = dailyViewModel,
                hazeState = hazeState,
                isSidebarVisible = isSidebarVisible,
                onPickImage = onPickImage,
                onTakePhoto = onTakePhoto,
                onPickDocument = onPickDocument,
                onOpenFile = onOpenFile,
                onNavigateToEditor = navigation::openSubNote,
                onExportMarkdown = onExportMarkdown,
                onExportPdf = onExportPdf,
                onSelectionModeChange = onSelectionModeChange
            )
            PaneSidebarToggle(hazeState = hazeState)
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
                    onNavigateToEditor = navigation::openSubNote,
                    desktopTopMargin = 0.dp,
                    hideWordCount = isUpdatePeekShowing
                )
                null -> Box(Modifier.fillMaxSize())
            }
        }
        DetailPane.Settings,
        DetailPane.SelfHostSetup,
        DetailPane.EmberrCloud,
        DetailPane.About,
        DetailPane.ColorTheme,
        DetailPane.ImportNotes,
        DetailPane.OpenSourceLicenses,
        DetailPane.ThirdPartyServices -> key("settings") {
            Box(
                Modifier
                    .fillMaxSize()
                    .onPointerEvent(PointerEventType.Press) { event ->
                        if (event.buttons.isBackPressed) navigation.goBackFromSettingsSubPage()
                    }
            ) {
                SettingsScreen(
                    onNavigateBack = navigation::closeFocusedPane,
                    onExportReady = onExportBackup,
                    onExportMarkdownVaultReady = onExportMarkdownVault,
                    onNavigateToSelfHostSetup = { navigation.showPane(DetailPane.SelfHostSetup) },
                    onNavigateToEmberrCloud = { if (isDebugBuild) navigation.showPane(DetailPane.EmberrCloud) },
                    onNavigateToAbout = { navigation.showPane(DetailPane.About) },
                    onNavigateToImportNotes = { navigation.showPane(DetailPane.ImportNotes) },
                    onNavigateToColorThemeSettings = { navigation.showPane(DetailPane.ColorTheme) },
                    onOpenWhatsNew = navigation::openWhatsNew,
                    desktopSubPage = pane.settingsSubPage(),
                    onDesktopSubPageChange = { page -> navigation.showPane(page.toDetailPane()) },
                    syncViewModel = syncViewModel
                )
            }
        }
        DetailPane.Trash -> key("trash") {
            Box(Modifier.fillMaxSize()) {
                TrashScreen(onNavigateBack = navigation::closeFocusedPane)
            }
        }
        DetailPane.People -> key("people") {
            Box(Modifier.fillMaxSize()) {
                PeopleScreen(onNavigateBack = navigation::closeFocusedPane)
            }
        }
        DetailPane.Properties -> key("properties") {
            Box(Modifier.fillMaxSize()) {
                PropertiesScreen(onNavigateBack = navigation::closeFocusedPane)
            }
        }
        DetailPane.Reminders -> key("reminders") {
            Box(Modifier.fillMaxSize()) {
                TasksScreen(onNavigateBack = navigation::closeFocusedPane, onOpenFile = onOpenFile, onNavigateToEditor = navigation::openNote)
            }
        }
        DetailPane.Images -> key("images") {
            Box(Modifier.fillMaxSize()) {
                val imagesViewModel: ImagesViewModel = koinViewModel()
                ImagesScreen(
                    onNavigateBack = navigation::closeFocusedPane,
                    onTriggerImagePicker = { onPickImage { path -> imagesViewModel.createNewImageWithFile(path) } },
                    viewModel = imagesViewModel
                )
            }
        }
        DetailPane.Documents -> key("documents") {
            Box(Modifier.fillMaxSize()) {
                val documentsViewModel: DocumentsViewModel = koinViewModel()
                DocumentsScreen(
                    onNavigateBack = navigation::closeFocusedPane,
                    onTriggerDocumentPicker = { onPickDocument { path -> documentsViewModel.createNewDocumentWithFile(path) } },
                    onOpenFile = onOpenFile,
                    viewModel = documentsViewModel
                )
            }
        }
        DetailPane.Bookmarks -> key("bookmarks") {
            Box(Modifier.fillMaxSize()) {
                BookmarksScreen(onNavigateBack = navigation::closeFocusedPane)
            }
        }
        DetailPane.WhatsNew -> key("whats_new") {
            Box(
                Modifier
                    .fillMaxSize()
                    .onPointerEvent(PointerEventType.Press) { event ->
                        if (event.buttons.isBackPressed) navigation.closeWhatsNew()
                    }
            ) {
                WhatsNewScreen(onClose = navigation::closeWhatsNew)
            }
        }
        DetailPane.Calendar -> key("calendar") {
            Box(Modifier.fillMaxSize()) {
                CalendarScreen(
                    onNavigateBack = navigation::closeFocusedPane,
                    onOpenSourceNote = { task -> ReminderClickBus.requestOpen(task.id) }
                )
            }
        }
    }
}

@Composable
private fun BoxScope.PaneSidebarToggle(hazeState: HazeState) {
    val onShowSidebar = LocalDesktopSidebarToggle.current ?: return
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = 16.dp, top = TopHeaderBarTopPadding)
            .zIndex(10f)
    ) {
        DesktopSidebarToggleButton(onClick = onShowSidebar, hazeState = hazeState)
    }
}
