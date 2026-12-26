// Puts added files into the text file's folder and writes their Markdown addresses.
package com.emberr.presentation.markdownfile.files

import java.io.File
import java.io.IOException

private const val HEXADECIMAL = 16
private const val CHARACTERS_WITH_MEANING_IN_ADDRESSES = " ()<>[]\"%#:?\\"

/** Returns a chosen file itself when it is already in the folder, or else a copy of it there. */
internal fun fileOrCopyIn(folder: File, chosenFile: File): File {
    val originalFile = chosenFile.canonicalFile
    if (originalFile.startsWith(folder)) return originalFile
    return filledNewFile(folder, originalFile.nameWithoutExtension, originalFile.extension) { file ->
        originalFile.copyTo(file, overwrite = true)
    }
}

/** Creates a file with a name that isn't taken yet and fills it, or removes it again when that fails. */
internal fun filledNewFile(folder: File, name: String, extension: String, fill: (File) -> Unit): File {
    val ending = if (extension.isEmpty()) "" else ".$extension"
    var file = File(folder, "$name$ending")
    var number = 1
    while (!file.createNewFile()) {
        file = File(folder, "$name-$number$ending")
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
