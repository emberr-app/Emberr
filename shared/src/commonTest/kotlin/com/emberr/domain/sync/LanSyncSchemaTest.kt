// Checks that the block format devices send each other over LAN sync only changes on purpose.
package com.emberr.domain.sync

import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.UnknownBlockSerializer
import kotlinx.serialization.descriptors.elementNames
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Compares the LAN sync format with a reviewed copy of it, and checks which versions are accepted. */
class LanSyncSchemaTest {

    private val formatChangedMessage =
        "The format that devices send each other changed. If older versions of Emberr can still read it " +
                "(a new block type, or a new field with a default value), update the reviewed list in this test. " +
                "If they cannot (a field was renamed, removed, or changed type), also raise LAN_SYNC_SCHEMA_VERSION."

    private val reviewedBlockFields = mapOf(
        "text" to "id, text, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, backgroundColorName, textColorName, isDeleted, isPinned, updatedAt",
        "heading" to "id, text, level, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, backgroundColorName, textColorName, isDeleted, isPinned, updatedAt",
        "quote" to "id, text, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, backgroundColorName, textColorName, isDeleted, isPinned, updatedAt",
        "checkbox" to "id, text, isChecked, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, backgroundColorName, textColorName, reminderTimestamp, completedAt, categoryId, durationMinutes, url, description, location, locationCoordinates, recurrenceRule, allDay, personNoteIds, priorityName, isInProgress, reminderMinutesBefore, isDeleted, isPinned, updatedAt",
        "bullet" to "id, text, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, backgroundColorName, textColorName, isDeleted, isPinned, updatedAt",
        "number" to "id, text, number, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, backgroundColorName, textColorName, isDeleted, isPinned, updatedAt",
        "toggle" to "id, text, isExpanded, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, backgroundColorName, textColorName, isDeleted, isPinned, updatedAt",
        "callout" to "id, text, calloutTypeName, isFoldable, isExpanded, indentationLevel, textAlignment, inlineSpans, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, highlightColorName, isDeleted, isPinned, updatedAt",
        "callout_box" to "id, icon, backgroundColorName, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "code" to "id, code, language, wrapsLines, showsLineNumbers, indentationLevel, textAlignment, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "bookmark" to "id, url, title, description, previewImageUrl, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "linked_note" to "id, linkedNoteId, showIcon, showCoverImage, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "image" to "id, localFilePath, sourceUrl, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "document" to "id, localFilePath, fileName, mimeType, fileSizeString, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "table" to "id, rows, cellStyles, cellSpans, rowStyles, columnStyles, columnWidths, rowIds, columnIds, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "voice" to "id, localFilePath, durationSeconds, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "canvas" to "id, canvasNoteId, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "movie" to "id, details, watchStatus, ratingHalfStars, watchStateChangedAt, addedAt, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "watchlist" to "id, watchlistNoteId, title, views, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "book" to "id, details, readingStatus, ratingHalfStars, readingStateChangedAt, addedAt, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "reading_list" to "id, readingListNoteId, title, views, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "credentials" to "id, serviceName, loginUrl, iconUrl, fields, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "property" to "id, propertyType, customPropertyId, customLabel, customValueType, text, date, endDate, time, endTime, tags, isChecked, personNoteIds, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "database" to "id, databaseId, isLinkedDatabase, title, columns, notesColumnAfterKey, customProperties, columnWidths, defaultTemplateId, calculations, formulas, numberFormats, colorRules, repeatingTemplates, isLocked, showsRowCount, views, activeViewId, cellStyles, rowStyles, columnStyles, settingTimes, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "person_detail" to "id, kind, label, value, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "solid_divider" to "id, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "dot_divider" to "id, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "columns" to "id, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt",
        "column" to "id, widthShare, indentationLevel, isBold, isItalic, isStrikeThrough, isUnderlined, isHighlighted, isDeleted, isPinned, updatedAt"
    )

    private val reviewedSyncEnvelopeFields =
        "entityId, entityType, updatedAt, isDeleted, metadataJson, contentJson, embeddedBlocksJson, canvasJson, blockPositionsJson, mergeBasesJson"

    @Test
    fun theBlockFormatSentBetweenDevicesHasNotChangedWithoutAReview() {
        val blockTypes = NoteBlock.serializer().descriptor.getElementDescriptor(1)
        val currentBlockFields = (0 until blockTypes.elementsCount)
            .filter { index -> blockTypes.getElementName(index) != UnknownBlockSerializer.descriptor.serialName }
            .associate { index ->
                blockTypes.getElementName(index) to blockTypes.getElementDescriptor(index).elementNames.joinToString(", ")
            }

        assertEquals(reviewedBlockFields, currentBlockFields, formatChangedMessage)
    }

    /** Adding a kind of synced data fails this test until the version is raised too. */
    @Test
    fun theKindsOfDataSentBetweenDevicesHaveNotChangedWithoutAReview() {
        val reviewedKinds =
            "NOTE, SPACE, DAILY_NOTE, FOLDER, CATEGORY, PROPERTY_TAG, CUSTOM_PROPERTY, EVENT_EXCEPTION, " +
                    "NOTE_TOMBSTONE, CHAT_SESSION, EXTERNAL_API_CONFIG, BOOKMARK_CATEGORY_ORDER, FAVORITE_NOTE_ORDER, CREDENTIAL_KEY, " +
                    "EVENT, EVENT_CHANGE, INBOX_ITEM_STATE, BIRTHDAY_REMINDER_SETTINGS, PLUGIN_SETTING, NEW_ITEM_DEFAULT"

        assertEquals(
            reviewedKinds,
            SyncType.entries.joinToString(", ") { it.name },
            "A kind of synced data was added, renamed, or removed. Older versions of Emberr cannot read it, " +
                    "so raise LAN_SYNC_SCHEMA_VERSION and then update the reviewed list in this test."
        )
    }

    @Test
    fun theSyncEnvelopeFormatHasNotChangedWithoutAReview() {
        val currentFields = SyncEnvelope.serializer().descriptor.elementNames.joinToString(", ")

        assertEquals(reviewedSyncEnvelopeFields, currentFields, formatChangedMessage)
    }

    /** A note sent by a version without merge bases still opens, with the field empty. */
    @Test
    fun anEnvelopeWithoutMergeBasesStillReads() {
        val envelopeFromOlderVersion =
            """{"entityId":"note-1","entityType":"NOTE","updatedAt":5,"isDeleted":false,"metadataJson":"m","contentJson":"c"}"""

        assertEquals("", Json.decodeFromString<SyncEnvelope>(envelopeFromOlderVersion).mergeBasesJson)
    }

    @Test
    fun aPeerOlderThanOurOldestSupportedVersionIsRefused() {
        assertFalse(isSupportedLanSyncSchemaVersion(OLDEST_SUPPORTED_LAN_SYNC_SCHEMA_VERSION - 1))
        assertFalse(isSupportedLanSyncSchemaVersion(0))
        assertFalse(isSupportedLanSyncSchemaVersion(-1))
    }

    @Test
    fun aPeerNewerThanUsIsRefusedBecauseWeCannotReadItYet() {
        assertFalse(isSupportedLanSyncSchemaVersion(LAN_SYNC_SCHEMA_VERSION + 1))
        assertFalse(isSupportedLanSyncSchemaVersion(99))
    }
}
