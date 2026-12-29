// Checks that copying a block gives it a new id and keeps everything else.
package com.emberr.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/** Copies one block of every type. */
class NoteBlockDeepCopyTest {

    @Test
    fun everyBlockTypeGetsAFreshIdAndKeepsEverythingElse() {
        TestNoteBlocks.oneOfEveryBlockType()
            .forEach { original ->
                val copy = original.deepCopyWithNewIds()

                assertNotEquals(original.id, copy.id, "id was reused for ${original::class.simpleName}")
                assertEquals(
                    original,
                    copy.withSameIdAs(original),
                    "copying changed more than the id for ${original::class.simpleName}"
                )
            }
    }

    /** Gives a block another block's id, so the two can be compared. */
    private fun NoteBlock.withSameIdAs(other: NoteBlock): NoteBlock = when (this) {
        is TextBlock -> copy(id = other.id)
        is HeadingBlock -> copy(id = other.id)
        is QuoteBlock -> copy(id = other.id)
        is CheckboxBlock -> copy(id = other.id)
        is BulletedListBlock -> copy(id = other.id)
        is NumberedListBlock -> copy(id = other.id)
        is ToggleBlock -> copy(id = other.id)
        is CalloutBlock -> copy(id = other.id)
        is CalloutBoxBlock -> copy(id = other.id)
        is CodeBlock -> copy(id = other.id)
        is BookmarkBlock -> copy(id = other.id)
        is LinkedNoteBlock -> copy(id = other.id)
        is ImageBlock -> copy(id = other.id)
        is DocumentBlock -> copy(id = other.id)
        is TableBlock -> copy(id = other.id)
        is VoiceBlock -> copy(id = other.id)
        is CanvasBlock -> copy(id = other.id)
        is PropertyBlock -> copy(id = other.id)
        is DatabaseBlock -> copy(id = other.id)
        is MovieBlock -> copy(id = other.id)
        is WatchlistBlock -> copy(id = other.id)
        is BookBlock -> copy(id = other.id)
        is ReadingListBlock -> copy(id = other.id)
        is CredentialsBlock -> copy(id = other.id)
        is SolidDividerBlock -> copy(id = other.id)
        is ThreeDotDividerBlock -> copy(id = other.id)
        is ColumnsBlock -> copy(id = other.id)
        is ColumnBlock -> copy(id = other.id)
        is PersonDetailBlock -> copy(id = other.id)
        is UnknownBlock -> copy(id = other.id)
    }
}
