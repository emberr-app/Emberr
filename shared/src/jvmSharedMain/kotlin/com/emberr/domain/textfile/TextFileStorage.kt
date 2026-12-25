// Reads and writes one text file, wherever the platform keeps it.
package com.emberr.domain.textfile

import java.io.IOException

/** Gives access to one file; its functions block and should run off the main thread. */
interface TextFileStorage {

    val fileName: String

    /** Whether this app is allowed to write to the file. */
    fun isWritable(): Boolean

    /** Returns the file's size in bytes, or null when it doesn't exist. */
    @Throws(IOException::class)
    fun sizeInBytes(): Long?

    /** Returns the file's bytes, or null when it doesn't exist. */
    @Throws(IOException::class)
    fun read(): ByteArray?

    /** Replaces the file's bytes, creating the file when it's gone. */
    @Throws(IOException::class)
    fun write(bytes: ByteArray)
}
