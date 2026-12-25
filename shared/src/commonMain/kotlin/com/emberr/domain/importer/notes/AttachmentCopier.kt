// Copies the attachments and web images of imported notes into the app's media folder and fills them into the blocks.
package com.emberr.domain.importer.notes

import com.emberr.data.local.room.entity.CanvasNodeType
import com.emberr.domain.canvas.CanvasContent
import com.emberr.domain.importer.ImportFile
import com.emberr.domain.importer.ImportProgressTracker
import com.emberr.domain.importer.canvas.ConvertedCanvas
import com.emberr.domain.importer.markdown.PendingAttachment
import com.emberr.domain.importer.markdown.PendingWebImage
import com.emberr.domain.model.DocumentBlock
import com.emberr.domain.model.ImageBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.TextBlock
import com.emberr.domain.util.media.MediaInfo
import com.emberr.domain.util.media.MediaStorageHelper
import com.emberr.domain.util.media.WebImageFetcher
import com.emberr.domain.util.media.mimeTypeForExtension
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job

private const val UNKNOWN_MIME_TYPE = "application/octet-stream"

/** Copies each attachment and web image of one import once, however many notes show it. */
internal class AttachmentCopier(
    private val mediaStorageHelper: MediaStorageHelper,
    private val webImageFetcher: WebImageFetcher,
    private val attachmentFilesByPath: Map<String, ImportFile>,
    private val progressTracker: ImportProgressTracker,
    private val createdItems: ItemsCreatedByImport,
    private val failures: ImportFailures,
    private val now: Long
) {

    private val copiedAttachments = mutableMapOf<String, MediaInfo?>()
    private val downloadedWebImages = mutableMapOf<String, MediaInfo?>()

    /** The number of files saved in the media folder so far. */
    val savedFileCount: Int
        get() = copiedAttachments.values.count { it != null } + downloadedWebImages.values.count { it != null }

    /** Points image and document blocks at their copied files; one that can't be copied becomes text with its file name. */
    suspend fun withAttachmentsCopied(blocks: List<NoteBlock>, pendingAttachments: List<PendingAttachment>): List<NoteBlock> {
        val attachmentPathsByBlockId = pendingAttachments.associate { it.blockId to it.relativePath }
        return blocks.map { block ->
            val attachmentPath = attachmentPathsByBlockId[block.id]
            if (attachmentPath == null) block else withAttachmentCopied(block, attachmentPath)
        }
    }

    /** Copies the block's attachment and returns the block that shows it. */
    private suspend fun withAttachmentCopied(block: NoteBlock, attachmentPath: String): NoteBlock {
        val mediaInfo = copiedAttachmentFor(attachmentPath)
        if (mediaInfo == null) {
            failures.add(attachmentPath)
            return textBlockInPlaceOf(block, text = attachmentPath.substringAfterLast('/'))
        }
        return when (block) {
            is ImageBlock -> block.copy(localFilePath = mediaInfo.localFileName)
            is DocumentBlock -> block.copy(
                localFilePath = mediaInfo.localFileName,
                mimeType = mediaInfo.mimeType,
                fileSizeString = mediaInfo.formattedSize
            )
            else -> block
        }
    }

    /** Points image blocks at their downloaded web images; one that can't be downloaded becomes text with its address. */
    suspend fun withWebImagesDownloaded(blocks: List<NoteBlock>, pendingWebImages: List<PendingWebImage>): List<NoteBlock> {
        val webImagesByBlockId = pendingWebImages.associateBy { it.blockId }
        return blocks.map { block ->
            val webImage = webImagesByBlockId[block.id]
            if (webImage == null) block else withWebImageDownloaded(block, webImage)
        }
    }

    /** Downloads the block's web image and returns the block that shows it. */
    private suspend fun withWebImageDownloaded(block: NoteBlock, webImage: PendingWebImage): NoteBlock {
        val mediaInfo = downloadedWebImageFor(webImage.url)
        if (mediaInfo != null && block is ImageBlock) {
            return block.copy(localFilePath = mediaInfo.localFileName, sourceUrl = webImage.url)
        }
        val hasUsefulAltText = webImage.altText.isNotBlank() && webImage.altText != webImage.url
        val text = if (hasUsefulAltText) "${webImage.altText} (${webImage.url})" else webImage.url
        return textBlockInPlaceOf(block, text)
    }

    /** Points the canvas images at their copied files; one that can't be copied becomes a text card with its file name. */
    suspend fun withCanvasImagesCopied(convertedCanvas: ConvertedCanvas): CanvasContent {
        val imagePathsByNodeId = convertedCanvas.pendingImages.associate { it.nodeId to it.relativePath }
        val nodes = convertedCanvas.content.nodes.map { node ->
            val imagePath = imagePathsByNodeId[node.nodeId] ?: return@map node
            val mediaInfo = copiedAttachmentFor(imagePath)
            if (mediaInfo == null) {
                failures.add(imagePath)
                node.copy(type = CanvasNodeType.TEXT, text = imagePath.substringAfterLast('/'))
            } else {
                node.copy(imagePath = mediaInfo.localFileName)
            }
        }
        return convertedCanvas.content.copy(nodes = nodes)
    }

    /** Returns a text block with the id and indentation of the block it replaces. */
    private fun textBlockInPlaceOf(block: NoteBlock, text: String): TextBlock =
        TextBlock(id = block.id, text = text, indentationLevel = block.indentationLevel, updatedAt = now)

    /** Returns the attachment's copy, copying it on first use, or null when that failed. */
    private suspend fun copiedAttachmentFor(attachmentPath: String): MediaInfo? {
        if (attachmentPath in copiedAttachments) return copiedAttachments[attachmentPath]
        val mediaInfo = copyAttachment(attachmentFilesByPath.getValue(attachmentPath))
        copiedAttachments[attachmentPath] = mediaInfo
        return mediaInfo
    }

    /** Returns the web image's copy, downloading it on first use, or null when that failed. */
    private suspend fun downloadedWebImageFor(url: String): MediaInfo? {
        if (url in downloadedWebImages) return downloadedWebImages[url]
        val mediaInfo = downloadWebImage(url)
        downloadedWebImages[url] = mediaInfo
        return mediaInfo
    }

    /** Copies the file into the media folder while reporting progress; stopping the import ends the copy. */
    private suspend fun copyAttachment(file: ImportFile): MediaInfo? {
        val fileName = file.relativePath.substringAfterLast('/')
        val extension = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
        val importJob = currentCoroutineContext().job
        val mediaInfo = finishEvenIfStopped {
            mediaStorageHelper.saveStreamToInternalStorage(
                openSource = file::openSource,
                extension = extension,
                mimeType = mimeTypeForExtension(extension) ?: UNKNOWN_MIME_TYPE,
                onBytesCopied = { copiedBytes ->
                    importJob.ensureActive()
                    progressTracker.attachmentCopying(fileName, copiedBytes.coerceAtMost(file.sizeBytes))
                }
            )
        }
        if (mediaInfo != null) createdItems.mediaFileNames += mediaInfo.localFileName
        progressTracker.attachmentFinished(file.sizeBytes)
        return mediaInfo
    }

    /** Downloads the web image into the media folder, showing its name as the file being copied. */
    private suspend fun downloadWebImage(url: String): MediaInfo? {
        val shownName = url.substringBefore('?').substringAfterLast('/').ifBlank { url }
        progressTracker.attachmentCopying(shownName, copiedBytes = 0L)
        val mediaInfo = webImageFetcher.fetchIntoMedia(url)
        if (mediaInfo != null) createdItems.mediaFileNames += mediaInfo.localFileName
        return mediaInfo
    }
}
