// A small window on desktop that shows one note or canvas.
package com.emberr.presentation.desktop.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.rememberWindowState
import com.emberr.data.local.room.entity.NoteKind
import com.emberr.domain.repository.NoteRepository
import com.emberr.domain.util.export.DesktopExportThreads
import com.emberr.domain.util.export.handleExportMarkdown
import com.emberr.domain.util.export.handleExportPdf
import com.emberr.domain.util.language.appliedAppLanguageTag
import com.emberr.domain.util.language.stringInAppLanguage
import com.emberr.presentation.LocalImagePicker
import com.emberr.presentation.desktop.dataside.DataSideStage
import com.emberr.presentation.desktop.dataside.DesktopDataSideSwitcher
import com.emberr.presentation.desktop.dataside.SideScreen
import com.emberr.presentation.home.note.NoteScreen
import com.emberr.presentation.shared.StickyNoteWindowBus
import com.emberr.presentation.shared.canvas.CanvasScreen
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.desktop_select_document
import emberr.shared.generated.resources.desktop_select_image
import emberr.shared.generated.resources.desktop_sticky_note
import org.jetbrains.compose.resources.stringResource
import org.koin.core.context.GlobalContext
import java.awt.Frame
import java.io.File

private val STICKY_NOTE_WIDTH = 320.dp
private val STICKY_NOTE_HEIGHT = 360.dp

/** Shows one note in its own window until that window is closed. */
@Composable
fun StickyNoteWindow(
    noteId: String,
    dataSideSwitcher: DesktopDataSideSwitcher,
    usesCustomWindowFrame: Boolean,
    autoHideTitleBar: Boolean
) {
    val dataSession = dataSideSwitcher.session
    val windowState = rememberWindowState(width = STICKY_NOTE_WIDTH, height = STICKY_NOTE_HEIGHT)

    Window(
        onCloseRequest = { StickyNoteWindowBus.close(noteId) },
        title = stringInAppLanguage(Res.string.desktop_sticky_note),
        state = windowState,
        undecorated = usesCustomWindowFrame,
        transparent = usesCustomWindowFrame,
        icon = painterResource("app_icon.png"),
        onPreviewKeyEvent = { event ->
            dataSideSwitcher.stage != DataSideStage.OPEN || handleInterfaceScaleShortcut(event, dataSession.settingsManager)
        }
    ) {
        key(appliedAppLanguageTag) {
            DesktopWindowTheme(window, windowState) {
                EmberrWindowFrame(
                    windowState = windowState,
                    isEnabled = usesCustomWindowFrame,
                    windowTitle = stringResource(Res.string.desktop_sticky_note),
                    frameSize = WindowFrameSize.Compact,
                    autoHideTitleBar = autoHideTitleBar,
                    onCloseRequest = { StickyNoteWindowBus.close(noteId) }
                ) {
                    SideScreen(dataSideSwitcher) {
                        StickyNoteContent(noteId, window, mediaDirectory = dataSession.storage.mediaDirectory)
                    }
                }
            }
        }
    }
}

/** Shows the canvas or the note editor, once it is known which of them the note needs. */
@Composable
private fun StickyNoteContent(noteId: String, window: Frame, mediaDirectory: File) {
    val selectImageTitle = stringResource(Res.string.desktop_select_image)
    val selectDocumentTitle = stringResource(Res.string.desktop_select_document)
    val messageScope = rememberCoroutineScope()
    val noteKind by produceState<NoteKind?>(initialValue = null, noteId) {
        value = GlobalContext.get().get<NoteRepository>().getNoteById(noteId)?.kind ?: NoteKind.NOTE
    }
    val pickImageForNote: (onPathSelected: (String) -> Unit) -> Unit = { onPathSelected ->
        pickImage(window, selectImageTitle, onPathSelected)
    }

    CompositionLocalProvider(LocalImagePicker provides pickImageForNote) {
        when (noteKind) {
            NoteKind.CANVAS -> CanvasScreen(noteId = noteId, isStickyNote = true)
            NoteKind.NOTE, NoteKind.DATABASE, NoteKind.PERSON -> NoteScreen(
                noteId = noteId,
                isStickyNote = true,
                showBackButton = false,
                onNavigateBack = {},
                onPickImage = pickImageForNote,
                onPickDocument = { onPathSelected -> pickDocument(window, selectDocumentTitle, onPathSelected) },
                onOpenFile = { path, _ -> openFileOrTellWhy(path, mediaDirectory, window, messageScope) },
                onExportMarkdown = { export ->
                    DesktopExportThreads.start { handleExportMarkdown(window, export) }
                },
                onExportPdf = { fileName, title, blocks ->
                    DesktopExportThreads.start { handleExportPdf(window, fileName, title, blocks) }
                }
            )
            null -> Unit
        }
    }
}
