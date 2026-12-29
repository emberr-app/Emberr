// Checks that every block type keeps the type name it is saved under.
package com.emberr.domain.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Compares saved type names with a fixed list, since renaming one would make old notes unreadable. */
class NoteBlockSerializationTest {

    private val repositoryJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val storedTypeNamesByBlockClass = mapOf(
        "TextBlock" to "text",
        "HeadingBlock" to "heading",
        "QuoteBlock" to "quote",
        "CheckboxBlock" to "checkbox",
        "BulletedListBlock" to "bullet",
        "NumberedListBlock" to "number",
        "ToggleBlock" to "toggle",
        "CalloutBlock" to "callout",
        "CalloutBoxBlock" to "callout_box",
        "CodeBlock" to "code",
        "BookmarkBlock" to "bookmark",
        "LinkedNoteBlock" to "linked_note",
        "ImageBlock" to "image",
        "DocumentBlock" to "document",
        "TableBlock" to "table",
        "VoiceBlock" to "voice",
        "CanvasBlock" to "canvas",
        "PropertyBlock" to "property",
        "DatabaseBlock" to "database",
        "MovieBlock" to "movie",
        "WatchlistBlock" to "watchlist",
        "BookBlock" to "book",
        "ReadingListBlock" to "reading_list",
        "CredentialsBlock" to "credentials",
        "PersonDetailBlock" to "person_detail",
        "SolidDividerBlock" to "solid_divider",
        "ThreeDotDividerBlock" to "dot_divider",
        "ColumnsBlock" to "columns",
        "ColumnBlock" to "column"
    )

    private fun storedTypeNameOf(json: Json, block: NoteBlock): String =
        json.parseToJsonElement(json.encodeToString<NoteBlock>(block))
            .jsonObject
            .getValue("type")
            .jsonPrimitive
            .content

    @Test
    fun theFixtureCoversEverySingleBlockType() {
        val coveredClasses = TestNoteBlocks.oneOfEveryBlockType()
            .map { it::class.simpleName }
            .toSet()

        assertEquals(storedTypeNamesByBlockClass.keys, coveredClasses)
    }

    @Test
    fun everyBlockTypeKeepsItsStoredTypeName() {
        TestNoteBlocks.oneOfEveryBlockType().forEach { block ->
            val className = block::class.simpleName

            assertEquals(
                storedTypeNamesByBlockClass.getValue(className!!),
                storedTypeNameOf(repositoryJson, block),
                "stored type name changed for $className"
            )
        }
    }
}
