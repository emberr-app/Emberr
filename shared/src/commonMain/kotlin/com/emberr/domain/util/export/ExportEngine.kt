// Turns a note's blocks into plain text or Markdown for export and sharing.
package com.emberr.domain.util.export

import com.emberr.domain.model.*

/** Writes blocks as plain text or Markdown. */
object ExportEngine {

    fun generatePlainText(blocks: List<NoteBlock>, title: String? = null, personNamesById: Map<String, String> = emptyMap()): String {
        val builder = StringBuilder()
        if (!title.isNullOrBlank()) {
            builder.appendLine(title)
            builder.appendLine()
        }
        buildPlainText(blocks, builder, personNamesById)
        return builder.toString().trim()
    }

    fun generateMarkdown(
        blocks: List<NoteBlock>,
        title: String? = null,
        noteTitlesById: Map<String, String> = emptyMap(),
        categoryNamesById: Map<String, String> = emptyMap(),
        attachmentPathsByStoredName: Map<String, String> = emptyMap(),
        personNamesById: Map<String, String> = emptyMap(),
        canvasPathsByNoteId: Map<String, String> = emptyMap(),
        vaultLinks: VaultLinks? = null
    ): String = NoteMarkdownWriter.writeMarkdown(
        blocks = blocks,
        title = title,
        noteTitlesById = noteTitlesById,
        categoryNamesById = categoryNamesById,
        attachmentPathsByStoredName = attachmentPathsByStoredName,
        personNamesById = personNamesById,
        canvasPathsByNoteId = canvasPathsByNoteId,
        vaultLinks = vaultLinks
    )

    /** Adds one or more lines of plain text for each block that is not deleted. */
    private fun buildPlainText(blocks: List<NoteBlock>, builder: StringBuilder, personNamesById: Map<String, String>) {
        blocks.filter { !it.isDeleted }.withColumnRowsStacked().forEach { block ->
            val indent = "\t".repeat(block.indentationLevel)

            when (block) {
                is TextBlock -> {
                    if (block.text.isNotBlank()) builder.appendLine("$indent${block.text}")
                    else builder.appendLine()
                }
                is HeadingBlock -> builder.appendLine("$indent${block.text}")
                is CheckboxBlock -> builder.appendLine("$indent${if (block.isChecked) "[x]" else "[ ]"} ${block.text}")
                is BulletedListBlock -> builder.appendLine("$indent• ${block.text}")
                is NumberedListBlock -> builder.appendLine("$indent${block.number}. ${block.text}")
                is ToggleBlock -> builder.appendLine("$indent▶ ${block.text}")
                is CalloutBlock -> builder.appendLine("$indent[${block.calloutType.label}] ${block.text}".trimEnd())
                is QuoteBlock -> builder.appendLine("$indent\"${block.text}\"")
                is CodeBlock -> builder.appendLine("$indent${block.code}")
                is SolidDividerBlock, is ThreeDotDividerBlock -> builder.appendLine("$indent---")
                is BookmarkBlock -> builder.appendLine("$indent${block.title ?: block.url}\n$indent${block.url}")
                is ImageBlock -> builder.appendLine("${indent}[Image]")
                is DocumentBlock -> builder.appendLine("$indent[File: ${block.fileName}]")
                is TableBlock -> {
                    block.rows.forEach { row ->
                        builder.appendLine("$indent  ${row.joinToString(" | ")}")
                    }
                }
                is VoiceBlock -> { /* Ignored */ }
                is CanvasBlock -> builder.appendLine("${indent}[Canvas]")
                is PropertyBlock -> builder.appendLine("$indent${block.label}: ${block.valueAsText { personNamesById[it] }}")
                is DatabaseBlock -> block.title.takeIf { it.isNotBlank() }?.let { builder.appendLine("$indent$it") }
                is MovieBlock -> block.summaryLine()?.let { builder.appendLine("$indent$it") }
                is WatchlistBlock -> block.title.takeIf { it.isNotBlank() }?.let { builder.appendLine("$indent$it") }
                is BookBlock -> block.summaryLine()?.let { builder.appendLine("$indent$it") }
                is ReadingListBlock -> {
                    if (block.title.isNotBlank()) builder.appendLine("$indent${block.title}")
                }
                is CredentialsBlock -> block.searchableText().takeIf { it.isNotBlank() }?.let { builder.appendLine("$indent$it") }
                is LinkedNoteBlock -> { /* Ignored - only linkedNoteId is available here, no title to render */ }
                is PersonDetailBlock -> builder.appendLine("$indent${block.plainLine()}")
                is UnknownBlock -> {}
                is ColumnsBlock, is ColumnBlock, is CalloutBoxBlock -> {}
            }
        }
    }
}
