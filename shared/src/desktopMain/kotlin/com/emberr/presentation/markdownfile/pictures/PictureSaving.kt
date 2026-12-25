// Puts added pictures beside the text file and writes their Markdown addresses.
package com.emberr.presentation.markdownfile.pictures

import com.emberr.domain.util.media.ClipboardImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val PASTED_PICTURE_EXTENSION = "png"
private const val HEXADECIMAL = 16
private const val CHARACTERS_WITH_MEANING_IN_ADDRESSES = " ()<>[]\"%#:?\\"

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
    is ClipboardImage.FromFile -> {
        val chosenFile = File(picture.uriOrPath).canonicalFile
        if (chosenFile.startsWith(folder)) {
            chosenFile
        } else {
            filledNewFile(folder, chosenFile.nameWithoutExtension, chosenFile.extension) { file ->
                chosenFile.copyTo(file, overwrite = true)
            }
        }
    }
}

/** Creates a file with a name that isn't taken yet and fills it, or removes it again when that fails. */
private fun filledNewFile(folder: File, name: String, extension: String, fill: (File) -> Unit): File {
    var file = File(folder, "$name.$extension")
    var number = 1
    while (!file.createNewFile()) {
        file = File(folder, "$name-$number.$extension")
        number++
    }
    try {
        fill(file)
    } catch (error: IOException) {
        file.delete()
        throw error
    }
    return file
}

/** Writes a path the way Markdown needs it, with codes like %20 for spaces and other characters that mean something there. */
fun markdownAddressOf(path: String): String {
    val address = StringBuilder()
    for (character in path) {
        if (character in CHARACTERS_WITH_MEANING_IN_ADDRESSES) {
            address.append('%').append(character.code.toString(HEXADECIMAL).uppercase())
        } else {
            address.append(character)
        }
    }
    return address.toString()
}
