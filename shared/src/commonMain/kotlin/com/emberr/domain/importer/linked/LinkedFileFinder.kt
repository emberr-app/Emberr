// Finds the files that links in uploaded notes point to, inside one folder and its subfolders.
package com.emberr.domain.importer.linked

import com.emberr.domain.importer.AttachmentPathFinder
import com.emberr.domain.importer.ImportFile
import com.emberr.domain.importer.ImportPaths
import com.emberr.domain.importer.NotePathFinder

/** Looks up links from a note, whose path starts at the top of the searched folder. */
interface LinkedFileFinder {
    /** Returns where the picked file sits in the searched folder. */
    fun pathOf(pickedFile: ImportFile): String

    /** Returns the attachment the link points to, or null when there is none. */
    suspend fun attachmentFor(notePath: String, link: String): ImportFile?

    /** Returns the note or canvas the link points to, or null when there is none. */
    suspend fun noteFor(notePath: String, link: String): ImportFile?
}

/** Makes a finder for the files around picked files, on platforms where the app may read them without asking. */
interface NearbyFileReader {
    /** Returns a finder for the files around the picked ones, or null when their folder can't be read. */
    suspend fun finderAround(pickedPaths: List<String>): LinkedFileFinder?
}

/** Finds links among files that were already listed. */
class ListedFileFinder(files: List<ImportFile>, private val topFolder: String) : LinkedFileFinder {

    private val filesByPath = files.associateBy { file -> file.relativePath }
    private val notePaths = filesByPath.keys.filter(ImportPaths::isSupportedNoteFile)
    private val notePathFinder = NotePathFinder(notePaths)
    private val attachmentPathFinder = AttachmentPathFinder(filesByPath.keys.filterNot(ImportPaths::isNoteFile))

    /** Recognises the picked file by its name and size; a file that isn't listed is placed at the top. */
    override fun pathOf(pickedFile: ImportFile): String {
        val fileName = pickedFile.relativePath.substringAfterLast('/')
        val sameNamePaths = notePaths
            .filter { path -> path.substringAfterLast('/') == fileName }
            .sortedBy { path -> path.count { character -> character == '/' } }
        val listedPath = sameNamePaths.firstOrNull { path -> filesByPath.getValue(path).sizeBytes == pickedFile.sizeBytes }
        return when {
            listedPath != null -> listedPath
            topFolder.isEmpty() -> fileName
            else -> "$topFolder/$fileName"
        }
    }

    /** Reads the link from the note's folder, then from the top, then by file name alone. */
    override suspend fun attachmentFor(notePath: String, link: String): ImportFile? {
        val attachmentPath = attachmentPathFinder.attachmentPathLinkedFrom(notePath, link)
        return if (attachmentPath == null) null else filesByPath[attachmentPath]
    }

    /** Reads the link the same way, also trying it with the endings of note files. */
    override suspend fun noteFor(notePath: String, link: String): ImportFile? {
        val linkedNotePath = notePathFinder.notePathLinkedFrom(notePath, link)
        return if (linkedNotePath == null) null else filesByPath[linkedNotePath]
    }
}
