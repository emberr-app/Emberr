// Finds the pictures a file links to on this computer and reads how large they are.
package com.emberr.presentation.markdownfile.pictures

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import com.emberr.domain.util.media.readImagePixelSize
import com.emberr.presentation.markdownfile.links.LinkTargets
import com.emberr.presentation.markdownfile.links.localFileFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Larger files are not opened as pictures. */
internal const val LARGEST_PICTURE_BYTES = 50L * 1024 * 1024

/** The most height a picture gets, in sp. */
internal const val TALLEST_PICTURE = 480f

/** A picture on this computer; the change time and byte count tell whether it was replaced. */
data class PictureFile(val file: File, val changedAt: Long, val byteCount: Long, val pixelSize: IntSize)

/** A picture with the size it is shown at, in sp. */
data class ShownPicture(val pictureFile: PictureFile, val width: Float, val height: Float)

/** The pictures found so far, made to fit a page of the given width in sp. */
data class ShownPictures(private val filesByAddress: Map<String, PictureFile>, private val pageWidth: Float) {

    /** Gives the picture at its own size, or smaller when it is too wide or too tall, or null when there is none to show. */
    fun pictureAt(address: String): ShownPicture? {
        val pictureFile = filesByAddress[address] ?: return null
        if (pageWidth <= 0f) return null
        val pixelSize = pictureFile.pixelSize
        val scale = minOf(1f, pageWidth / pixelSize.width, TALLEST_PICTURE / pixelSize.height)
        return ShownPicture(pictureFile, pixelSize.width * scale, pixelSize.height * scale)
    }
}

/** The pictures of one text file, whose links start from the given folder. */
@Stable
class PictureFiles(private val folder: File) {
    private var filesByAddress by mutableStateOf<Map<String, PictureFile>>(emptyMap())

    /** Gives the found pictures in the size that fits the page; the width doesn't count while there are none. */
    fun fittedTo(pageWidth: Float): ShownPictures =
        ShownPictures(filesByAddress, if (filesByAddress.isEmpty()) 0f else pageWidth)

    /** Looks up every address again, reading only pictures that are new or were replaced. */
    suspend fun load(addresses: List<String>) {
        val knownFiles = filesByAddress
        filesByAddress = withContext(Dispatchers.IO) {
            val foundFiles = mutableMapOf<String, PictureFile>()
            for (address in addresses) {
                val pictureFile = readPictureFile(address, knownFiles[address])
                if (pictureFile != null) foundFiles[address] = pictureFile
            }
            foundFiles
        }
    }

    /** Reads one picture's size, or keeps the known one when the file is still the same. */
    private fun readPictureFile(address: String, knownFile: PictureFile?): PictureFile? {
        val file = localFileFor(address, folder) ?: return null
        val byteCount = file.length()
        if (!file.isFile || byteCount > LARGEST_PICTURE_BYTES) return null
        val changedAt = file.lastModified()
        if (knownFile != null && knownFile.changedAt == changedAt && knownFile.byteCount == byteCount) return knownFile
        val pixelSize = readImagePixelSize(file.path) ?: return null
        return PictureFile(file, changedAt, byteCount, pixelSize)
    }
}

/** Loads the pictures of a file, and looks again each time you come back to the window. */
@Composable
fun LoadPictures(pictureFiles: PictureFiles, linkTargets: State<LinkTargets>, currentText: () -> String) {
    val addresses by remember(currentText, linkTargets) { derivedStateOf { pictureAddressesIn(currentText(), linkTargets.value) } }
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused
    // Reads the pictures off the main thread when the links or the window's focus change.
    LaunchedEffect(pictureFiles, addresses, isWindowFocused) { pictureFiles.load(addresses) }
}
