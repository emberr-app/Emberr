// Keeps one open text file saved while it is edited, without overwriting changes made by other apps.
package com.emberr.domain.textfile

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

const val MARKDOWN_FILE_ENDING = ".md"
private const val LARGEST_FILE_BYTES = 1024L * 1024
private val timeBetweenAutosaves = 1.seconds

/** Why a file can't be opened. */
enum class TextFileOpenError { CANNOT_READ, NOT_TEXT, TOO_LARGE }

/** What went wrong while the file was open. */
enum class TextFileProblem { CHANGED_ELSEWHERE, SAVE_FAILED }

/** What the editor should show. */
sealed interface TextFileState {
    /** The file is still being read. */
    data object Opening : TextFileState

    /** There is no text to show, for the given reason. */
    data class CannotOpen(val error: TextFileOpenError) : TextFileState

    /** loadNumber goes up each time the text is read from the file again. */
    data class Open(val loadedText: String, val loadNumber: Int, val isReadOnly: Boolean) : TextFileState
}

/** Opens, saves and watches one file. Call it from a single thread; it moves the file work off that thread itself. */
class TextFileSession(
    private val storage: TextFileStorage,
    private val scope: CoroutineScope,
    private val fileDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    val fileName: String get() = storage.fileName
    val isMarkdown: Boolean get() = fileName.endsWith(MARKDOWN_FILE_ENDING, ignoreCase = true)

    private val mutableState = MutableStateFlow<TextFileState>(TextFileState.Opening)
    val state: StateFlow<TextFileState> = mutableState.asStateFlow()

    private val mutableProblem = MutableStateFlow<TextFileProblem?>(null)
    val problem: StateFlow<TextFileProblem?> = mutableProblem.asStateFlow()

    private val fileAccess = Mutex()
    private var savedContent: TextFileContent? = null
    private var savedBytes: ByteArray? = null
    private var editedText = ""
    private var loadNumber = 0
    private var autosaveJob: Job? = null

    private val hasUnsavedText: Boolean
        get() = savedContent.let { saved -> saved != null && saved.text != editedText }

    /** Reads the file for the first time. */
    suspend fun open() = withFileAccess { loadFromFile() }

    /** Takes the text after an edit and saves it soon. Edits made to an older load of the file are ignored. */
    fun onTextChange(text: String, editedLoadNumber: Int) {
        if (editedLoadNumber != loadNumber) return
        editedText = text
        if (autosaveJob?.isActive == true) return
        // Saves about once a second until everything typed is in the file or something goes wrong.
        autosaveJob = scope.launch {
            do {
                delay(timeBetweenAutosaves)
                save()
            } while (hasUnsavedText && mutableProblem.value == null)
        }
    }

    /** Saves unsaved text and returns whether everything typed is in the file. */
    suspend fun save(): Boolean = withFileAccess {
        if (hasUnsavedText) {
            if (mutableProblem.value != TextFileProblem.CHANGED_ELSEWHERE) saveUnlessChangedElsewhere()
        } else {
            mutableProblem.value = null
        }
        !hasUnsavedText
    }

    /** Shows changes made by another app, or reports them when there is unsaved text here too. */
    suspend fun checkForOutsideChanges() = withFileAccess {
        if (savedContent == null) return@withFileAccess
        val bytesInFile = try {
            readFile()
        } catch (_: IOException) {
            return@withFileAccess
        }
        if (bytesInFile == null || bytesInFile.contentEquals(savedBytes)) return@withFileAccess
        if (hasUnsavedText) {
            mutableProblem.value = TextFileProblem.CHANGED_ELSEWHERE
        } else {
            loadFromFile(keepsUnsavedText = true)
        }
    }

    /** Returns the bytes of a copy with other text, which has the same encoding and line endings as this file. */
    fun bytesOfCopyWith(text: String): ByteArray {
        val content = savedContent ?: return text.encodeToByteArray()
        return content.withText(text).toBytes()
    }

    /** Replaces the other app's version with the text typed here. */
    suspend fun keepMine() = withFileAccess { writeEditedText() }

    /** Drops the text typed here and shows the other app's version. */
    suspend fun useOtherVersion() = withFileAccess { loadFromFile() }

    /** Runs one piece of file work at a time and always finishes it, so the remembered bytes match the file. */
    private suspend fun <Result> withFileAccess(work: suspend () -> Result): Result =
        withContext(NonCancellable) { fileAccess.withLock { work() } }

    /** Reads the file and shows its text, unless that would drop text typed while it was read, or shows why it can't. */
    private suspend fun loadFromFile(keepsUnsavedText: Boolean = false) {
        try {
            val size = withContext(fileDispatcher) { storage.sizeInBytes() }
            if (size != null && size > LARGEST_FILE_BYTES) return showOpenError(TextFileOpenError.TOO_LARGE)
            val bytes = readFile() ?: return showOpenError(TextFileOpenError.CANNOT_READ)
            val content = textFileContentOf(bytes) ?: return showOpenError(TextFileOpenError.NOT_TEXT)
            val isReadOnly = withContext(fileDispatcher) { !storage.isWritable() }
            if (keepsUnsavedText && hasUnsavedText) {
                mutableProblem.value = TextFileProblem.CHANGED_ELSEWHERE
                return
            }
            savedBytes = bytes
            savedContent = content
            editedText = content.text
            loadNumber++
            mutableProblem.value = null
            mutableState.value = TextFileState.Open(content.text, loadNumber, isReadOnly)
        } catch (_: IOException) {
            showOpenError(TextFileOpenError.CANNOT_READ)
        }
    }

    /** Shows why the file can't be opened, unless its text is already on screen. */
    private fun showOpenError(error: TextFileOpenError) {
        if (savedContent == null) mutableState.value = TextFileState.CannotOpen(error)
    }

    /** Writes the typed text if the file still holds what was last read or saved. */
    private suspend fun saveUnlessChangedElsewhere() {
        val bytesInFile = try {
            readFile()
        } catch (_: IOException) {
            mutableProblem.value = TextFileProblem.SAVE_FAILED
            return
        }
        if (bytesInFile != null && !bytesInFile.contentEquals(savedBytes)) {
            mutableProblem.value = TextFileProblem.CHANGED_ELSEWHERE
            return
        }
        writeEditedText()
    }

    /** Writes the typed text and remembers it as saved. */
    private suspend fun writeEditedText() {
        val newContent = savedContent?.withText(editedText) ?: return
        val newBytes = newContent.toBytes()
        try {
            withContext(fileDispatcher) { storage.write(newBytes) }
            savedBytes = newBytes
            savedContent = newContent
            mutableProblem.value = null
        } catch (_: IOException) {
            mutableProblem.value = TextFileProblem.SAVE_FAILED
        }
    }

    /** Reads the file's bytes off the main thread. */
    private suspend fun readFile(): ByteArray? = withContext(fileDispatcher) { storage.read() }
}
