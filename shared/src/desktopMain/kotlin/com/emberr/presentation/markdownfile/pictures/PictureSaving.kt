// Saves pasted, picked and dropped pictures beside the text file.
package com.emberr.presentation.markdownfile.pictures

import com.emberr.domain.util.media.ClipboardImage
import com.emberr.presentation.markdownfile.files.fileOrCopyIn
import com.emberr.presentation.markdownfile.files.filledNewFile
import com.emberr.presentation.markdownfile.files.markdownAddressOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val PASTED_PICTURE_EXTENSION = "png"

/** Copies pictures into the text file's folder and returns their addresses; pictures that can't be copied are left out. */
suspend fun savePicturesBeside(textFile: File, pictures: List<ClipboardImage>): List<String> = withContext(Dispatchers.IO) {
    pictures.mapNotNull { picture ->
        try {
            val folder = textFile.canonicalFile.parentFile
            val pictureFile = pictureFileIn(folder, textFile.nameWithoutExtension, picture)
            markdownAddressOf(pictureFile.relativeTo(folder).invariantSeparatorsPath)
        } catch (_: IOException) {
            null
        }
    }
}

/** Gives the file of a picture in the folder: the picture itself when it is already there, or else a copy. */
private fun pictureFileIn(folder: File, nameForPastedPicture: String, picture: ClipboardImage): File = when (picture) {
    is ClipboardImage.FromPngBytes ->
        filledNewFile(folder, nameForPastedPicture, PASTED_PICTURE_EXTENSION) { file -> file.writeBytes(picture.bytes) }
    is ClipboardImage.FromFile -> fileOrCopyIn(folder, File(picture.uriOrPath))
}
