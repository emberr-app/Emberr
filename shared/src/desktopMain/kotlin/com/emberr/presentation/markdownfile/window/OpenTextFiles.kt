// Keeps track of the text files that are open in their own windows.
package com.emberr.presentation.markdownfile.window

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.emberr.domain.textfile.DesktopTextFileStorage
import com.emberr.domain.textfile.TextFileProblem
import com.emberr.domain.textfile.TextFileSession
import kotlinx.coroutines.CoroutineScope
import java.io.IOException
import java.nio.file.Path

/** One open file; realFile is where links lead, so a file is recognized however it was opened. */
class OpenTextFile(chosenFile: Path, val realFile: Path, scope: CoroutineScope) {
    val session = TextFileSession(DesktopTextFileStorage(chosenFile), scope)
    var showsNotSavedDialog by mutableStateOf(false)

    /** Goes up each time the window should come to the front. */
    var raiseCount by mutableIntStateOf(0)
        private set

    /** Asks the window to come to the front. */
    fun raise() {
        raiseCount++
    }

    /** Saves the last edits and returns whether the window may close; when saving fails, it shows a dialog. */
    suspend fun saveBeforeClosing(): Boolean {
        val isEverythingSaved = session.save()
        showsNotSavedDialog = !isEverythingSaved && session.problem.value == TextFileProblem.SAVE_FAILED
        return isEverythingSaved
    }
}

/** All open files; the scope must outlive their windows, because it runs their autosaves. */
class OpenTextFiles(private val scope: CoroutineScope) {
    private val openFiles = mutableStateListOf<OpenTextFile>()
    val files: List<OpenTextFile> get() = openFiles

    /** Opens a file in a window, or brings its window to the front when it is already open. */
    fun open(chosenFile: Path) {
        val realFile = realFileOf(chosenFile)
        val alreadyOpenFile = openFiles.firstOrNull { openFile -> openFile.realFile == realFile }
        if (alreadyOpenFile == null) {
            openFiles += OpenTextFile(chosenFile, realFile, scope)
        } else {
            alreadyOpenFile.raise()
        }
    }

    /** Removes a file, which closes its window. */
    fun close(openFile: OpenTextFile) {
        openFiles -= openFile
    }

    /** Saves every file and returns whether all worked; a window that couldn't save comes to the front. */
    suspend fun saveAll(): Boolean {
        var isEverythingSaved = true
        for (openFile in openFiles.toList()) {
            if (openFile.saveBeforeClosing()) continue
            openFile.raise()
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
