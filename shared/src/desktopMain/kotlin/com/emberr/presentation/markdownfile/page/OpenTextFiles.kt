// Keeps track of the text files that are open in the tabs of the main window.
package com.emberr.presentation.markdownfile.page

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.emberr.domain.textfile.DesktopTextFileStorage
import com.emberr.domain.textfile.TextFileProblem
import com.emberr.domain.textfile.TextFileSession
import com.emberr.domain.textfile.TextFileState
import com.emberr.presentation.markdownfile.find.TextSearch
import com.emberr.presentation.markdownfile.pictures.PictureFiles
import com.emberr.presentation.markdownfile.sections.MarkdownFileState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import java.io.File
import java.io.IOException
import java.nio.file.Path

/** Gives the screens of the main window the open text files. */
val LocalOpenTextFiles = staticCompositionLocalOf<OpenTextFiles> { error("The open text files are not provided") }

/** One open file with its text, cursor, undo steps and pictures, which stay here while another tab is on screen. */
class OpenTextFile(val path: String, val scope: CoroutineScope) {
    val file = File(path)
    val session = TextFileSession(DesktopTextFileStorage(file.toPath()), scope)
    val pictureFiles = PictureFiles(file.parentFile)
    val search = TextSearch()
    var showsNotSavedDialog by mutableStateOf(false)
    private var editorState: MarkdownFileState? = null

    /** Reads the file, or only looks for changes made by other apps when its text is here already. */
    suspend fun readLatest() {
        if (session.state.value is TextFileState.Open) session.checkForOutsideChanges() else session.open()
    }

    /** Returns what the editor shows, which starts with the text that was read first. */
    fun editorStateFor(openState: TextFileState.Open): MarkdownFileState {
        val existingState = editorState
        if (existingState != null) return existingState
        val createdState = MarkdownFileState(openState.loadedText, openState.loadNumber, session.isMarkdown) { text, loadNumber ->
            session.onTextChange(text, loadNumber)
        }
        editorState = createdState
        return createdState
    }

    /** Saves the last edits and returns whether the file may close; when saving fails, it shows a dialog. */
    suspend fun saveBeforeClosing(): Boolean {
        val isEverythingSaved = session.save()
        showsNotSavedDialog = !isEverythingSaved && session.problem.value == TextFileProblem.SAVE_FAILED
        return isEverythingSaved
    }
}

/** All open files; the scope must outlive the main window, because it runs their autosaves. */
class OpenTextFiles(private val scope: CoroutineScope) {
    private val openFileByPath = mutableMapOf<String, OpenTextFile>()
    private val tabRequests = Channel<String>(Channel.UNLIMITED)

    /** The paths of the files whose tab should come to the screen; they wait here until the main screen is ready. */
    val requestedPaths: Flow<String> = tabRequests.receiveAsFlow()

    /** Asks for the tab of a file; links lead to the file itself, so it is recognized however it was opened. */
    fun requestTab(chosenFile: Path) {
        tabRequests.trySend(realFileOf(chosenFile).toString())
    }

    /** Returns the open file with this path, and opens it when it isn't open yet. */
    fun fileAt(path: String): OpenTextFile = openFileByPath.getOrPut(path) { OpenTextFile(path, scope) }

    /** Forgets a file without saving it. */
    fun forget(openFile: OpenTextFile) {
        openFileByPath.remove(openFile.path)
    }

    /** Saves and forgets the files whose tab is gone; the tab of a file that couldn't be saved comes back. */
    suspend fun closeFilesWithoutTab(hasTab: (path: String) -> Boolean) {
        for (openFile in openFileByPath.values.toList()) {
            if (hasTab(openFile.path)) continue
            val isEverythingSaved = openFile.saveBeforeClosing()
            val wasOpenedAgain = hasTab(openFile.path)
            when {
                wasOpenedAgain -> Unit
                isEverythingSaved -> forget(openFile)
                else -> tabRequests.trySend(openFile.path)
            }
        }
    }

    /** Saves every file and returns whether all worked; the tab of a file that couldn't be saved comes to the screen. */
    suspend fun saveAll(): Boolean {
        var isEverythingSaved = true
        for (openFile in openFileByPath.values.toList()) {
            if (openFile.saveBeforeClosing()) continue
            tabRequests.trySend(openFile.path)
            isEverythingSaved = false
        }
        return isEverythingSaved
    }
}

/** Follows links to the file itself, or only completes the path when the file can't be reached. */
private fun realFileOf(chosenFile: Path): Path = try {
    chosenFile.toRealPath()
} catch (_: IOException) {
    chosenFile.toAbsolutePath().normalize()
}
