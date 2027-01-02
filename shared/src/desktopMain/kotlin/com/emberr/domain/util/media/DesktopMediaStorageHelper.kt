// Saves, finds and deletes media files on desktop.
package com.emberr.domain.util.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Source
import java.io.File
import java.nio.file.Files
import java.util.UUID

/** Stores the media files of one set of data in its media folder. */
class DesktopMediaStorageHelper(private val mediaDirectory: File) : MediaStorageHelper {

    init {
        mediaDirectory.mkdirs()
    }

    /** Copies a picked file into the media folder under a new name, or returns null when that fails. */
    override suspend fun copyUriToInternalStorage(uriString: String): MediaInfo? = withContext(Dispatchers.IO) {
        try {
            val sourceFile = File(uriString)
            if (!sourceFile.exists()) return@withContext null

            val extension = sourceFile.extension
            val displayName = sourceFile.name
            val size = sourceFile.length()

            val localFileName = "media_${UUID.randomUUID()}${if (extension.isNotEmpty()) ".$extension" else ""}"
            val destinationFile = File(mediaDirectory, localFileName)

            sourceFile.copyTo(destinationFile, overwrite = true)

            val mimeType = Files.probeContentType(destinationFile.toPath()) ?: "application/octet-stream"

            MediaInfo(
                localFileName = localFileName,
                originalName = displayName,
                mimeType = mimeType,
                sizeBytes = size
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /** Saves these bytes as a new media file, or returns null when that fails. */
    override suspend fun saveBytesToInternalStorage(bytes: ByteArray, extension: String, mimeType: String): MediaInfo? =
        withContext(Dispatchers.IO) {
            try {
                val localFileName = "media_${UUID.randomUUID()}${if (extension.isNotEmpty()) ".$extension" else ""}"
                val destinationFile = File(mediaDirectory, localFileName)
                destinationFile.writeBytes(bytes)

                MediaInfo(
                    localFileName = localFileName,
                    originalName = localFileName,
                    mimeType = mimeType,
                    sizeBytes = destinationFile.length()
                )
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }

    /** Saves a stream as a new media file, and leaves no half-written file when that fails. */
    override suspend fun saveStreamToInternalStorage(
        openSource: () -> Source,
        extension: String,
        mimeType: String,
        onBytesCopied: (copiedBytes: Long) -> Unit
    ): MediaInfo? =
        withContext(Dispatchers.IO) {
            val localFileName = "media_${UUID.randomUUID()}${if (extension.isNotEmpty()) ".$extension" else ""}"
            val destinationFile = File(mediaDirectory, localFileName)
            try {
                copySourceIntoFile(openSource, destinationFile, onBytesCopied)

                MediaInfo(
                    localFileName = localFileName,
                    originalName = localFileName,
                    mimeType = mimeType,
                    sizeBytes = destinationFile.length()
                )
            } catch (e: Exception) {
                e.printStackTrace()
                destinationFile.delete()
                null
            }
        }

    /** The full path of a media file, whether or not it exists. */
    override fun getAbsoluteMediaPath(fileName: String): String {
        // Clean any accidental slashes from the DB string to prevent duplicate "media/" paths
        val cleanName = mediaFileNameOnly(fileName)
        return File(mediaDirectory, cleanName).absolutePath
    }

    /** The names of all files in the media folder. */
    override fun listAllMediaFileNames(): List<String> {
        return mediaDirectory.listFiles()?.mapNotNull { if (it.isFile) it.name else null } ?: emptyList()
    }

    override suspend fun deleteMediaFile(fileName: String) {
        withContext(Dispatchers.IO) { File(getAbsoluteMediaPath(fileName)).delete() }
    }
}