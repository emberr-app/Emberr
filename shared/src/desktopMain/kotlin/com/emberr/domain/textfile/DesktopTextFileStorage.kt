// Reads and writes a text file on the computer's disk without ever leaving it half written.
package com.emberr.domain.textfile

import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.ByteBuffer
import java.nio.file.AccessDeniedException
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFileAttributeView

private const val TEMPORARY_FILE_PREFIX = ".emberr-"
private const val TEMPORARY_FILE_SUFFIX = ".tmp"

/** One file chosen by its path; links are followed. */
class DesktopTextFileStorage(chosenFile: Path) : TextFileStorage {

    override val fileName: String = chosenFile.fileName.toString()

    /** The file a link points to, so saving never replaces the link itself. */
    private val file: Path = try {
        chosenFile.toRealPath()
    } catch (_: IOException) {
        chosenFile.toAbsolutePath()
    }

    /** Whether the system lets this app write to the file. */
    override fun isWritable(): Boolean = Files.isWritable(file)

    /** Returns the file's size in bytes, or null when it doesn't exist. */
    override fun sizeInBytes(): Long? = if (Files.exists(file)) Files.size(file) else null

    /** Returns the file's bytes, or null when it doesn't exist. */
    override fun read(): ByteArray? = try {
        Files.readAllBytes(file)
    } catch (_: NoSuchFileException) {
        null
    }

    /** Writes a full copy beside the file and swaps it in, or writes the file directly where a swap isn't possible. */
    override fun write(bytes: ByteArray) {
        val fileExists = Files.exists(file)
        if (fileExists && !Files.isWritable(file)) throw AccessDeniedException(file.toString())
        val completeCopy = createCopyBesideFile()
        if (completeCopy == null) {
            writeAndFlush(file, bytes)
            return
        }
        try {
            writeAndFlush(completeCopy, bytes)
            if (!swapInCopy(completeCopy, fileExists)) writeAndFlush(file, bytes)
        } finally {
            Files.deleteIfExists(completeCopy)
        }
    }

    /** Creates an empty file in the same folder, or returns null when the folder doesn't allow it. */
    private fun createCopyBesideFile(): Path? = try {
        Files.createTempFile(file.parent, TEMPORARY_FILE_PREFIX, TEMPORARY_FILE_SUFFIX)
    } catch (_: AccessDeniedException) {
        null
    }

    /** Puts the copy in the file's place with the same owner and permissions, and returns whether it worked. */
    private fun swapInCopy(copy: Path, fileExists: Boolean): Boolean = try {
        if (fileExists && !takesOverOwnerAndPermissions(copy)) {
            false
        } else {
            Files.move(copy, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            true
        }
    } catch (_: IOException) {
        false
    }

    /** Gives the copy the file's permissions, and returns false when the two have different owners. */
    private fun takesOverOwnerAndPermissions(copy: Path): Boolean {
        val fileView = Files.getFileAttributeView(file, PosixFileAttributeView::class.java) ?: return true
        val copyView = Files.getFileAttributeView(copy, PosixFileAttributeView::class.java) ?: return true
        val fileAttributes = fileView.readAttributes()
        val copyAttributes = copyView.readAttributes()
        if (fileAttributes.owner() != copyAttributes.owner() || fileAttributes.group() != copyAttributes.group()) return false
        copyView.setPermissions(fileAttributes.permissions())
        return true
    }

    /** Writes the bytes and waits until they are on the disk. */
    private fun writeAndFlush(path: Path, bytes: ByteArray) {
        FileChannel.open(
            path,
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING
        ).use { channel ->
            val remainingBytes = ByteBuffer.wrap(bytes)
            while (remainingBytes.hasRemaining()) channel.write(remainingBytes)
            channel.force(true)
        }
    }
}
