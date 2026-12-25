// The files picked for an import, and the readers that open them on each platform.
package com.emberr.domain.importer

import okio.Source

/** One file to import, with its path inside the picked folder or .zip. */
interface ImportFile {
    val relativePath: String
    val sizeBytes: Long
    val lastModifiedAt: Long?

    /** True for a file that was inside a picked .zip. */
    val isFromZip: Boolean get() = false

    /** Reads the whole file into memory. */
    suspend fun readBytes(): ByteArray

    /** Opens the file for reading piece by piece, for files too large to hold in memory. */
    fun openSource(): Source
}

/** The picked files, the names left out, and how their folders and file links are imported; close it to free what the files hold open. */
class PickedImportFiles(
    val pickedNames: List<String>,
    val files: List<ImportFile>,
    val skippedNames: List<String>,
    val createsFolders: Boolean = true,
    val savesFileLinkedNotesAsDocuments: Boolean = true,
    private val releaseResources: () -> Unit
) : AutoCloseable {

    /** The files that can become notes or canvases. */
    val noteFiles: List<ImportFile> get() = files.filter { file -> ImportPaths.isNoteFile(file.relativePath) }

    /** Returns the same pick with only the files picked directly, listing each .zip as skipped. */
    fun withoutZipContents(): PickedImportFiles = PickedImportFiles(
        pickedNames = pickedNames,
        files = files.filterNot { file -> file.isFromZip },
        skippedNames = (skippedNames + pickedNames.filter(ImportPaths::isZipFile)).distinct(),
        releaseResources = releaseResources
    )

    /** Returns the same pick with these files instead, whose notes all become notes in the target folder, without subfolders. */
    fun withFilesInOneFolder(files: List<ImportFile>): PickedImportFiles = PickedImportFiles(
        pickedNames = pickedNames,
        files = files,
        skippedNames = skippedNames,
        createsFolders = false,
        savesFileLinkedNotesAsDocuments = false,
        releaseResources = releaseResources
    )

    /** Closes the opened files and deletes temporary copies. */
    override fun close() = releaseResources()
}

/** Opens the files a person picked. */
interface ImportFileReader {
    /** Reads the picked files and the contents of picked .zip files; files that can't be imported are listed as skipped. */
    suspend fun readPickedFiles(pickedPaths: List<String>): PickedImportFiles
}

/** Lists the files of a folder a person picked, on platforms with a folder picker. */
interface ImportFolderReader {
    /** Lists every file in the folder and its subfolders, with paths that start with the folder's name. */
    suspend fun readPickedFolder(folderLocation: String): PickedImportFiles
}
