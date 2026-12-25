// Finds the files that uploaded notes link to on the computer's disk, only inside the notes' folder or its Obsidian vault.
package com.emberr.domain.importer.linked

import com.emberr.domain.importer.ImportFile
import com.emberr.domain.importer.ImportPaths
import com.emberr.domain.importer.LocalImportFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.Files

private const val OBSIDIAN_SETTINGS_FOLDER_NAME = ".obsidian"
private const val MOST_FILES_TO_LIST = 100_000

/** Looks for linked files on the computer's disk. */
class DesktopNearbyFileReader : NearbyFileReader {

    /** Returns a finder for the vault that holds the picked files, or for their own folder. */
    override suspend fun finderAround(pickedPaths: List<String>): LinkedFileFinder? = withContext(Dispatchers.IO) {
        val noteFolder = try {
            File(pickedPaths.first()).canonicalFile.parentFile
        } catch (error: IOException) {
            error.printStackTrace()
            return@withContext null
        }
        DiskFileFinder(searchFolder = vaultFolderOf(noteFolder) ?: noteFolder, noteFolder = noteFolder)
    }

    /** Returns the closest folder above the notes that Obsidian uses as a vault. */
    private fun vaultFolderOf(noteFolder: File): File? =
        generateSequence(noteFolder) { folder -> folder.parentFile }
            .firstOrNull { folder -> File(folder, OBSIDIAN_SETTINGS_FOLDER_NAME).isDirectory }
}

/** Tries a link's path directly first, and lists the whole folder only when that finds nothing. */
private class DiskFileFinder(private val searchFolder: File, noteFolder: File) : LinkedFileFinder {

    private val noteFolderPath = noteFolder.relativeTo(searchFolder).invariantSeparatorsPath
    private val everyFile by lazy { ListedFileFinder(listFiles(), topFolder = "") }

    /** Places the picked file in the notes' folder. */
    override fun pathOf(pickedFile: ImportFile): String =
        if (noteFolderPath.isEmpty()) pickedFile.relativePath else "$noteFolderPath/${pickedFile.relativePath}"

    /** Finds the attachment by its path, or by its name anywhere in the folder. */
    override suspend fun attachmentFor(notePath: String, link: String): ImportFile? = withContext(Dispatchers.IO) {
        val directFile = fileAtPath(notePath, link)
        if (directFile != null && !ImportPaths.isNoteFile(directFile.relativePath)) {
            directFile
        } else {
            onlyIfAllowed(everyFile.attachmentFor(notePath, link))
        }
    }

    /** Finds the note by its path with or without its ending, or by its name anywhere in the folder. */
    override suspend fun noteFor(notePath: String, link: String): ImportFile? = withContext(Dispatchers.IO) {
        val possibleLinks = listOf(link) + ImportPaths.markdownNoteExtensions.map { extension -> "$link.$extension" }
        for (possibleLink in possibleLinks.filter(ImportPaths::isSupportedNoteFile)) {
            val directFile = fileAtPath(notePath, possibleLink)
            if (directFile != null) return@withContext directFile
        }
        onlyIfAllowed(everyFile.noteFor(notePath, link))
    }

    /** Returns the file at the link's path, read from the note's folder and then from the top. */
    private fun fileAtPath(notePath: String, link: String): ImportFile? {
        val folderOfNote = File(searchFolder, ImportPaths.folderOf(notePath))
        for (possibleFile in listOf(File(folderOfNote, link), File(searchFolder, link))) {
            val file = possibleFile.normalize()
            if (isAllowedFile(file)) return importFileOf(file)
        }
        return null
    }

    /** Returns the listed file, or null when its real location is outside the search folder or hidden. */
    private fun onlyIfAllowed(listedFile: ImportFile?): ImportFile? {
        if (listedFile == null || !isAllowedFile(File(searchFolder, listedFile.relativePath))) return null
        return listedFile
    }

    /** Lists the files in the folder and its subfolders, skipping hidden folders and shortcuts to other folders; real locations aren't checked here. */
    private fun listFiles(): List<ImportFile> =
        searchFolder.walkTopDown()
            .onEnter { folder -> folder == searchFolder || isSearchable(folder) }
            .filter { file -> file.isFile }
            .take(MOST_FILES_TO_LIST)
            .map(::importFileOf)
            .toList()

    /** Tells whether the search may go into the folder. */
    private fun isSearchable(folder: File): Boolean =
        !ImportPaths.isIgnoredEntry(folder.name) && !Files.isSymbolicLink(folder.toPath())

    /** Tells whether the file exists and both its path and its real location are visible places inside the search folder. */
    private fun isAllowedFile(file: File): Boolean {
        if (!file.isFile) return false
        val realFile = try {
            file.canonicalFile
        } catch (_: IOException) {
            return false
        }
        return isVisibleInside(file) && isVisibleInside(realFile)
    }

    /** Tells whether the path is inside the search folder and doesn't go through a hidden folder. */
    private fun isVisibleInside(file: File): Boolean =
        file.startsWith(searchFolder) && !ImportPaths.isIgnoredEntry(file.relativeTo(searchFolder).invariantSeparatorsPath)

    /** Wraps the file for the importer with its path inside the search folder. */
    private fun importFileOf(file: File): ImportFile =
        LocalImportFile(relativePath = file.relativeTo(searchFolder).invariantSeparatorsPath, file = file)
}
