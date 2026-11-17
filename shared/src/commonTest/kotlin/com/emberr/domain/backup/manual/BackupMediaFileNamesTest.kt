package com.emberr.domain.backup.manual

import kotlin.test.Test
import kotlin.test.assertEquals

class BackupMediaFileNamesTest {

    @Test
    fun backupsCarryUploadedIconImagesButNotPackOrEmojiIcons() {
        val fileNames = mediaFileNamesUsedBy(
            blocks = emptyList(),
            coverImagePaths = emptyList(),
            noteIcons = listOf("image:media_icon.png", "reicon:filled:Leaf", "🌿"),
            canvasImagePaths = emptyList()
        )

        assertEquals(setOf("media_icon.png"), fileNames)
    }
}
