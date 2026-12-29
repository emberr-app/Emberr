// Finds the media files that a note's blocks still use.
package com.emberr.domain.selfhost.media

import com.emberr.domain.model.BookBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.VoiceBlock
import com.emberr.domain.model.mediaFilePaths

/** Lists media file names so sync, backup and cleanup agree on which files are in use. */
object MediaReferenceScanner {

    /** Returns the file name of every image, document, voice note, movie image and book image in blocks that are not deleted. */
    fun extractMediaFileNames(blocks: List<NoteBlock>): Set<String> {
        val fileNames = mutableSetOf<String>()
        blocks.forEach { block ->
            if (block.isDeleted) return@forEach
            when (block) {
                is ImageBlock -> block.localFilePath?.substringAfterLast("/")?.let { fileNames.add(it) }
                is DocumentBlock -> block.localFilePath?.substringAfterLast("/")?.let { fileNames.add(it) }
                is VoiceBlock -> block.localFilePath?.substringAfterLast("/")?.let { fileNames.add(it) }
                is MovieBlock -> block.mediaFilePaths().forEach { fileNames.add(it.substringAfterLast("/")) }
                is BookBlock -> block.mediaFilePaths().forEach { fileNames.add(it.substringAfterLast("/")) }
                else -> Unit
            }
        }
        return fileNames
    }
}