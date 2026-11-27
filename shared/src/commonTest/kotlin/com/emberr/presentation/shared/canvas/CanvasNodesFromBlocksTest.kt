package com.emberr.presentation.shared.canvas

import androidx.compose.ui.unit.IntSize
import com.emberr.data.local.room.entity.CanvasNodeType
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.model.BookmarkBlock
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import kotlin.test.Test
import kotlin.test.assertEquals

class CanvasNodesFromBlocksTest {

    private fun nodesFrom(vararg blocks: NoteBlock) = canvasNodesFromBlocks(
        blocks = blocks.toList(),
        canvasNoteId = "canvas-1",
        savedViewPosition = null,
        existingContent = CanvasContent(),
        now = 5L
    ) { IntSize(800, 600) }

    @Test
    fun sharedImageTextAndLinkBlocksBecomeCardsThatKeepTheBlockIdAndContent() {
        val nodes = nodesFrom(
            ImageBlock(id = "image-1", localFilePath = "media_photo.jpg"),
            TextBlock(id = "text-1", text = "Shared note"),
            BookmarkBlock(id = "link-1", url = "https://example.com")
        )

        assertEquals(listOf("image-1", "text-1", "link-1"), nodes.map { it.nodeId })
        assertEquals(listOf("canvas-1"), nodes.map { it.noteId }.distinct())
        assertEquals(CanvasNodeType.IMAGE, nodes[0].type)
        assertEquals("media_photo.jpg", nodes[0].imagePath)
        assertEquals(CanvasNodeType.TEXT, nodes[1].type)
        assertEquals("Shared note", nodes[1].text)
        assertEquals("https://example.com", nodes[2].text)
    }

    @Test
    fun documentsDeletedBlocksAndImagesWithoutAFileAreLeftAlone() {
        val nodes = nodesFrom(
            DocumentBlock(id = "document-1", localFilePath = "media_file.pdf"),
            ImageBlock(id = "deleted-image", localFilePath = "media_old.jpg", isDeleted = true),
            ImageBlock(id = "remote-image", sourceUrl = "https://example.com/photo.jpg")
        )

        assertEquals(emptyList(), nodes)
    }
}
