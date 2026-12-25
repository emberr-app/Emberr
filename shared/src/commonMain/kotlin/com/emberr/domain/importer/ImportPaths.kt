// Reads the names and paths of imported files: their type, folder and title, and whether they may be imported.
package com.emberr.domain.importer

import com.emberr.domain.util.media.isImageExtension

private const val CANVAS_FILE_EXTENSION = "canvas"
private const val ZIP_FILE_EXTENSION = "zip"
private const val UNTITLED_NOTE_TITLE = "Untitled"
private val unsupportedObsidianFileEndings = listOf(".excalidraw", ".excalidraw.md", ".base")
private val ignoredNames = setOf("__MACOSX", "Thumbs.db", "desktop.ini")
private val windowsDriveAtStart = Regex("^[A-Za-z]:")

/** Answers questions about a file from its path alone, without opening it. */
object ImportPaths {

    val markdownNoteExtensions = listOf("md", "markdown", "txt")

    /** Tells whether the file is a text, Markdown or canvas file. */
    fun isNoteFile(path: String): Boolean = extensionOf(path) in markdownNoteExtensions || isCanvasFile(path)

    /** Tells whether the file is a note or canvas the importer can read. */
    fun isSupportedNoteFile(path: String): Boolean = isNoteFile(path) && !isUnsupportedObsidianFile(path)

    /** Tells whether the file is an Obsidian canvas. */
    fun isCanvasFile(path: String): Boolean = extensionOf(path) == CANVAS_FILE_EXTENSION

    /** Tells whether the file is a .zip archive. */
    fun isZipFile(path: String): Boolean = extensionOf(path) == ZIP_FILE_EXTENSION

    /** Tells whether the file is a picture the app can show. */
    fun isImageFile(path: String): Boolean = isImageExtension(extensionOf(path))

    /** Returns the path without the file name, which is empty for a file at the top. */
    fun folderOf(path: String): String = path.substringBeforeLast('/', missingDelimiterValue = "")

    /** Returns the file name without its ending, or a default title when nothing is left. */
    fun noteTitleOf(path: String): String =
        path.substringAfterLast('/').substringBeforeLast('.').trim().ifEmpty { UNTITLED_NOTE_TITLE }

    /** Tells whether the file is an Obsidian drawing or database, which can't become a note. */
    fun isUnsupportedObsidianFile(path: String): Boolean =
        unsupportedObsidianFileEndings.any { ending -> path.endsWith(ending, ignoreCase = true) }

    /** Tells whether Settings > Import accepts the file: a note, a canvas or a .zip. */
    fun isSupportedPickedFile(name: String): Boolean = isSupportedNoteFile(name) || isZipFile(name)

    /** Tells whether the path is a folder, hidden, or a file that only the operating system uses. */
    fun isIgnoredEntry(rawPath: String): Boolean {
        val normalizedPath = rawPath.replace('\\', '/')
        if (normalizedPath.endsWith('/')) return true
        return normalizedPath.split('/').any { segment -> segment in ignoredNames || isHiddenName(segment) }
    }

    /** Cleans up the path, or returns null for one that leads outside the import, such as "../file". */
    fun safeRelativePath(rawPath: String): String? {
        val normalizedPath = rawPath.replace('\\', '/')
        if (normalizedPath.startsWith('/') || windowsDriveAtStart.containsMatchIn(normalizedPath)) return null
        val segments = normalizedPath.split('/').filter { segment -> segment.isNotEmpty() && segment != "." }
        if (segments.isEmpty() || ".." in segments) return null
        return segments.joinToString("/")
    }

    /** Returns every folder that has a note somewhere inside it. */
    fun folderPathsHoldingNotes(relativePaths: List<String>): Set<String> =
        relativePaths
            .filter(::isNoteFile)
            .flatMap(::parentFolderPaths)
            .toSet()

    /** Returns the folders above the file, from the top one down. */
    private fun parentFolderPaths(path: String): List<String> {
        val folderNames = path.split('/').dropLast(1)
        return folderNames.indices.map { index -> folderNames.take(index + 1).joinToString("/") }
    }

    /** Tells whether the name starts with a dot; "." and ".." are path steps, not hidden names. */
    private fun isHiddenName(segment: String): Boolean =
        segment.startsWith('.') && segment != "." && segment != ".."

    /** Returns the file's ending in lowercase without the dot, or an empty text. */
    private fun extensionOf(path: String): String =
        path.substringAfterLast('/').substringAfterLast('.', missingDelimiterValue = "").lowercase()
}
