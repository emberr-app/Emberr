// The blocks a note is made of and how they are saved as JSON.
package com.emberr.domain.model

import androidx.compose.runtime.Immutable
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.domain.database.withDatabasePropertyDeleted
import com.emberr.domain.database.withDatabasePropertyRenamed
import com.emberr.domain.database.withSettingTimesStamped
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.plus
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.util.UUID

const val DEFAULT_TASK_DURATION_MINUTES = 30

/**
 * The root container for a saved note.
 * It holds a list of blocks and a version number so I can handle migrations easily if the structure changes later.
 */

@Immutable
@Serializable
data class NoteContent(
    val version: Int = 1,
    val blocks: List<@Serializable(with = NoteBlockSerializer::class) NoteBlock>
)

/**
 * A single cross-note search hit. [matchedText] is whichever snippet actually contains the
 * query - the note's own snippet/title for a metadata match, or the flattened text of the
 * first matching block for a content-only match - so the UI has one field to highlight.
 */
@Immutable
data class NoteSearchResult(
    val note: NoteMetadataEntity,
    val matchedText: String,
    val parentTitle: String? = null
)

/**
 * The base class for everything in the editor.
 * The editor is block-based, meaning every paragraph, image, or list item is its own distinct, serializable block.
 */

@Immutable
@Serializable
sealed class NoteBlock {
    abstract val id: String
    abstract val indentationLevel: Int
    abstract val isBold: Boolean
    abstract val isItalic: Boolean
    abstract val isStrikeThrough: Boolean
    abstract val isUnderlined: Boolean
    abstract val isHighlighted: Boolean
    abstract val isDeleted: Boolean
    abstract val isPinned: Boolean
    abstract val updatedAt: Long
}

/** Paragraph alignment for the text-bearing block types - never applies to media blocks. */
@Serializable
enum class TextAlignment { LEFT, RIGHT, CENTER, JUSTIFY }

/**
 * A character-range formatting run within a block's text, e.g. bolding just the word "urgent" in
 * "call the plumber, urgent" instead of the whole line. [start]/[end] are indices into that block's
 * own `text` (end-exclusive) - see NoteBlockItem's RichTextVisualTransformation for how these get
 * rendered, and BaseEditorViewModel.shiftSpansForEdit for how they stay valid as the text is edited.
 */
const val defaultHighlightColorName = "yellow"

@Immutable
@Serializable
data class InlineSpan(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strikeThrough: Boolean = false,
    val underline: Boolean = false,
    val highlight: Boolean = false,
    val highlightColorName: String? = null,
    val textColorName: String? = null
)

@Immutable
@Serializable
@SerialName("text")
data class TextBlock(
    override val id: String,
    val text: String = "",
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    val backgroundColorName: String? = null,
    val textColorName: String? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("heading")
data class HeadingBlock(
    override val id: String,
    val text: String = "",
    val level: Int = 1,
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    val backgroundColorName: String? = null,
    val textColorName: String? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("quote")
data class QuoteBlock(
    override val id: String,
    val text: String = "",
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    val backgroundColorName: String? = null,
    val textColorName: String? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

/** A to-do: a checkbox with text, plus its optional date, reminders (null means one at its time, empty means none), repeat, priority and in-progress mark. */
@Immutable
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@SerialName("checkbox")
data class CheckboxBlock(
    override val id: String,
    val text: String = "",
    val isChecked: Boolean = false,
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    val backgroundColorName: String? = null,
    val textColorName: String? = null,
    val reminderTimestamp: Long? = null,
    val completedAt: Long? = null,
    val categoryId: String? = null,
    val durationMinutes: Int = DEFAULT_TASK_DURATION_MINUTES,
    val url: String? = null,
    val description: String? = null,
    val location: String? = null,
    val locationCoordinates: PlaceCoordinates? = null,
    val recurrenceRule: RecurrenceRule? = null,
    val allDay: AllDaySpan? = null,
    val personNoteIds: List<String> = emptyList(),
    val priorityName: String = TaskPriority.NONE.name,
    val isInProgress: Boolean = false,
    @EncodeDefault(EncodeDefault.Mode.NEVER) val reminderMinutesBefore: List<Int>? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L,
    @Transient val isShownFromAnotherNote: Boolean = false
) : NoteBlock() {
    val priority: TaskPriority get() = TaskPriority.named(priorityName)

    /** Whether the to-do shows as in progress: marked so and not repeating; a repeating to-do keeps its mark hidden. */
    val countsAsInProgress: Boolean get() = isInProgress && recurrenceRule == null

    /** This to-do on another date; its first date brings the default duration and reminders, and switching all-day brings the default reminders again. */
    fun withReminderDate(timestamp: Long?, allDay: AllDaySpan?, newItemDefaults: NewItemDefaults): CheckboxBlock {
        if (timestamp == null) return withoutReminderDate()
        val getsFirstDate = reminderTimestamp == null
        val switchesAllDay = isAllDaySwitched(from = this.allDay, to = allDay)
        if (!getsFirstDate && !switchesAllDay) return copy(reminderTimestamp = timestamp, allDay = allDay)
        return copy(
            reminderTimestamp = timestamp,
            allDay = newItemDefaults.withReminderSwitch(allDay),
            reminderMinutesBefore = newItemDefaults.minutesToSaveFor(allDay),
            durationMinutes = if (getsFirstDate) newItemDefaults.durationMinutes else durationMinutes
        )
    }

    /** This to-do without a date, all-day span or reminders. */
    fun withoutReminderDate(): CheckboxBlock = copy(reminderTimestamp = null, allDay = null, reminderMinutesBefore = null)

    /** This to-do checked or unchecked; checking it ends "in progress", and unchecking it clears its completion time. */
    fun withChecked(isChecked: Boolean): CheckboxBlock {
        val shownCompletedAt = if (isChecked) completedAt else null
        return copy(isChecked = isChecked, isInProgress = isInProgress && !isChecked, completedAt = shownCompletedAt)
    }

    /** This to-do marked in progress or not started; marking a done to-do in progress unchecks it the same way withChecked does. */
    fun withInProgress(isInProgress: Boolean): CheckboxBlock {
        val staysChecked = isChecked && !isInProgress
        return withChecked(staysChecked).copy(isInProgress = isInProgress)
    }
}

@Immutable
@Serializable
@SerialName("bullet")
data class BulletedListBlock(
    override val id: String,
    val text: String = "",
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    val backgroundColorName: String? = null,
    val textColorName: String? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("number")
data class NumberedListBlock(
    override val id: String,
    val text: String = "",
    val number: Int = 1,
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    val backgroundColorName: String? = null,
    val textColorName: String? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("toggle")
data class ToggleBlock(
    override val id: String,
    val text: String = "",
    val isExpanded: Boolean = true,
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    val backgroundColorName: String? = null,
    val textColorName: String? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

enum class CalloutType(val label: String) {
    NOTE("Note"),
    ABSTRACT("Abstract"),
    INFO("Info"),
    TODO("Todo"),
    TIP("Tip"),
    SUCCESS("Success"),
    QUESTION("Question"),
    WARNING("Warning"),
    FAILURE("Failure"),
    DANGER("Danger"),
    BUG("Bug"),
    EXAMPLE("Example"),
    QUOTE("Quote")
}

@Immutable
@Serializable
@SerialName("callout")
data class CalloutBlock(
    override val id: String,
    val text: String = "",
    val calloutTypeName: String = CalloutType.NOTE.name,
    val isFoldable: Boolean = false,
    val isExpanded: Boolean = true,
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    val inlineSpans: List<InlineSpan> = emptyList(),
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    val highlightColorName: String? = null,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock() {
    val calloutType: CalloutType get() = CalloutType.entries.firstOrNull { it.name == calloutTypeName } ?: CalloutType.NOTE
    val showsBody: Boolean get() = !isFoldable || isExpanded
}

/** A colored box with an optional icon around the blocks indented under it; it has no text of its own. */
@Immutable
@Serializable
@SerialName("callout_box")
data class CalloutBoxBlock(
    override val id: String,
    val icon: String? = null,
    val backgroundColorName: String? = null,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("code")
data class CodeBlock(
    override val id: String,
    val code: String = "",
    val language: String = "plaintext",
    val wrapsLines: Boolean = true,
    val showsLineNumbers: Boolean = false,
    override val indentationLevel: Int = 0,
    val textAlignment: TextAlignment = TextAlignment.LEFT,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("bookmark")
data class BookmarkBlock(
    override val id: String,
    val url: String = "",
    val title: String? = null,
    val description: String? = null,
    val previewImageUrl: String? = null,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("linked_note")
data class LinkedNoteBlock(
    override val id: String,
    val linkedNoteId: String,
    val showIcon: Boolean = true,
    val showCoverImage: Boolean = false,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("image")
data class ImageBlock(
    override val id: String,
    val localFilePath: String? = null,
    val sourceUrl: String? = null,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("document")
data class DocumentBlock(
    override val id: String,
    val localFilePath: String? = null,
    val fileName: String = "Unknown Document",
    val mimeType: String = "application/octet-stream",
    val fileSizeString: String = "",
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

enum class TableCellContentType { NONE, LINK, PHONE, EMAIL }

/**
 * Free-form styling for a table cell/row/column. Kept as one flat object (rather than per-field
 * overrides) since [TableBlock] resolves style by precedence - cell wins over row wins over
 * column - so a "reset" is just deleting the map entry instead of unwinding partial field merges.
 */
@Immutable
@Serializable
data class TableCellStyle(
    val backgroundColorHex: String? = null,
    val textColorHex: String? = null,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderlined: Boolean = false,
    val isStrikeThrough: Boolean = false,
    val isCode: Boolean = false,
    val contentType: TableCellContentType = TableCellContentType.NONE,
    val alignment: TextAlignment? = null
)

@Immutable
@Serializable
@SerialName("table")
data class TableBlock(
    override val id: String,
    val rows: List<List<String>> = listOf(listOf("", ""), listOf("", "")),
    val cellStyles: Map<String, TableCellStyle> = emptyMap(),
    val cellSpans: Map<String, List<InlineSpan>> = emptyMap(),
    val rowStyles: Map<String, TableCellStyle> = emptyMap(),
    val columnStyles: Map<String, TableCellStyle> = emptyMap(),
    val columnWidths: Map<String, Int> = emptyMap(),
    val rowIds: List<String> = emptyList(),
    val columnIds: List<String> = emptyList(),
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("voice")
data class VoiceBlock(
    override val id: String,
    val localFilePath: String? = null,
    val durationSeconds: Int = 0,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("canvas")
data class CanvasBlock(
    override val id: String,
    val canvasNoteId: String,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Serializable
enum class PropertyValueType(val label: String) {
    TEXT("Text"),
    PHONE("Phone"),
    EMAIL("Email"),
    LINK("Link"),
    DATE("Date"),
    SINGLE_CHOICE("Single choice"),
    TAGS("Tags"),
    PERSON("Person"),
    CHECKBOX("Checkbox"),
    NUMBER("Number"),
    FORMULA("Formula");

    val holdsDate: Boolean get() = this == DATE
    val holdsCheck: Boolean get() = this == CHECKBOX
    val holdsNumber: Boolean get() = this == NUMBER
    val holdsFormula: Boolean get() = this == FORMULA
    val holdsPeople: Boolean get() = this == PERSON
    val isOnlyForDatabases: Boolean get() = this == FORMULA
    val holdsTags: Boolean get() = this == SINGLE_CHOICE || this == TAGS
    val allowsManyTags: Boolean get() = this == TAGS
}

@Serializable
enum class PropertyType(val label: String, val valueType: PropertyValueType) {
    NAME("Name", PropertyValueType.TEXT),
    PHONE("Phone", PropertyValueType.PHONE),
    EMAIL("Email", PropertyValueType.EMAIL),
    DATE("Date", PropertyValueType.DATE),
    STATUS("Status", PropertyValueType.SINGLE_CHOICE),
    TAGS("Tags", PropertyValueType.TAGS),
    PEOPLE("People", PropertyValueType.PERSON),
    LINK("Link", PropertyValueType.LINK),
    DESCRIPTION("Description", PropertyValueType.TEXT),
    DUE_DATE("Due Date", PropertyValueType.DATE),
    CHECKBOX("Checkbox", PropertyValueType.CHECKBOX),
    NUMBER("Number", PropertyValueType.NUMBER),
    FORMULA("Formula", PropertyValueType.FORMULA);

    val isOnlyForDatabases: Boolean get() = valueType.isOnlyForDatabases
}

@Immutable
@Serializable
@SerialName("property")
data class PropertyBlock(
    override val id: String,
    val propertyType: PropertyType? = null,
    val customPropertyId: String? = null,
    val customLabel: String = "",
    val customValueType: PropertyValueType = PropertyValueType.TEXT,
    val text: String = "",
    val date: LocalDate? = null,
    val endDate: LocalDate? = null,
    val time: LocalTime? = null,
    val endTime: LocalTime? = null,
    val tags: List<String> = emptyList(),
    val isChecked: Boolean = false,
    val personNoteIds: List<String> = emptyList(),
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock() {
    val label: String get() = propertyType?.label ?: customLabel
    val valueType: PropertyValueType get() = propertyType?.valueType ?: customValueType
    val tagPoolKey: String get() = propertyType?.name ?: customPropertyId.orEmpty()
    val dateRange: PropertyDateRange get() = PropertyDateRange(start = date, end = endDate, startTime = time, endTime = endTime)
}

const val CHECKED_PROPERTY_TEXT = "Yes"

fun PropertyBlock.withDateRange(range: PropertyDateRange): PropertyBlock {
    val orderedRange = range.inOrder()
    return copy(date = orderedRange.start, endDate = orderedRange.end, time = orderedRange.startTime, endTime = orderedRange.endTime)
}

fun PropertyBlock.withStartDateMovedTo(newStart: LocalDate?): PropertyBlock {
    val oldStart = date
    if (newStart == null || oldStart == null) return withDateRange(PropertyDateRange(start = newStart))
    return copy(date = newStart, endDate = endDate?.plus(oldStart.daysUntil(newStart), DateTimeUnit.DAY))
}

fun PropertyBlock.valueAsText(personNameOf: (personNoteId: String) -> String? = { null }): String = when {
    valueType.holdsDate -> dateRange.asText()
    valueType.holdsTags -> tags.joinToString(", ")
    valueType.holdsPeople -> personNoteIds.mapNotNull(personNameOf).joinToString(", ")
    valueType.holdsCheck -> if (isChecked) CHECKED_PROPERTY_TEXT else ""
    else -> text
}

private val numberBeingTyped = Regex("-?\\d*\\.?\\d*")

fun isNumberBeingTyped(text: String): Boolean = numberBeingTyped.matches(text)

fun PropertyBlock.numberOrNull(): Double? = if (valueType.holdsNumber) text.trim().toDoubleOrNull() else null

fun cleanPropertyTagName(rawName: String): String =
    rawName.replace(",", " ").trim().replace(Regex("\\s+"), " ")

fun NoteBlock.withPropertyTagReplaced(tagPoolKey: String, oldName: String, newName: String?, now: Long): NoteBlock {
    if (this is DatabaseBlock) return withFilterTagReplaced(tagPoolKey, oldName, newName, now)
    if (this !is PropertyBlock || isDeleted || this.tagPoolKey != tagPoolKey) return this
    val updatedTags = if (newName == null) {
        tags.filterNot { it.equals(oldName, ignoreCase = true) }
    } else {
        tags.map { if (it.equals(oldName, ignoreCase = true)) newName else it }.distinctBy { it.lowercase() }
    }
    return if (updatedTags == tags) this else copy(tags = updatedTags, updatedAt = now)
}

private fun DatabaseBlock.withFilterTagReplaced(tagPoolKey: String, oldName: String, newName: String?, now: Long): DatabaseBlock {
    if (isDeleted) return this
    fun usesTheTag(filter: DatabaseFilter): Boolean =
        filter.target.tagPoolKey == tagPoolKey && filter.tagName.equals(oldName, ignoreCase = true)
    if (views.none { view -> view.filters.any(::usesTheTag) } && colorRules.none { usesTheTag(it.condition) }) return this
    val updatedViews = views.map { view ->
        val updatedFilters = if (newName == null) {
            view.filters.filterNot(::usesTheTag)
        } else {
            view.filters.map { if (usesTheTag(it)) it.copy(tagName = newName) else it }
        }
        view.copy(filters = updatedFilters)
    }
    val updatedColorRules = if (newName == null) {
        colorRules.filterNot { usesTheTag(it.condition) }
    } else {
        colorRules.map { rule -> if (usesTheTag(rule.condition)) rule.copy(condition = rule.condition.copy(tagName = newName)) else rule }
    }
    return copy(views = updatedViews, colorRules = updatedColorRules, updatedAt = now).withSettingTimesStamped(before = this, now)
}

fun NoteBlock.withCustomPropertyRenamed(customPropertyId: String, newLabel: String, now: Long): NoteBlock {
    if (this is DatabaseBlock) return withDatabaseChangeStamped(withDatabasePropertyRenamed(customPropertyId, newLabel), now)
    if (this !is PropertyBlock || isDeleted || this.customPropertyId != customPropertyId) return this
    return if (customLabel == newLabel) this else copy(customLabel = newLabel, updatedAt = now)
}

fun NoteBlock.withCustomPropertyRemoved(customPropertyId: String, now: Long): NoteBlock {
    if (this is DatabaseBlock) return withDatabaseChangeStamped(withDatabasePropertyDeleted(customPropertyId), now)
    if (this !is PropertyBlock || isDeleted || this.customPropertyId != customPropertyId) return this
    return copy(isDeleted = true, updatedAt = now)
}

private fun DatabaseBlock.withDatabaseChangeStamped(changed: DatabaseBlock, now: Long): DatabaseBlock {
    if (isDeleted || changed == this) return this
    return changed.copy(updatedAt = now).withSettingTimesStamped(before = this, now)
}

@Immutable
@Serializable
@SerialName("database")
data class DatabaseBlock(
    override val id: String,
    val databaseId: String,
    val isLinkedDatabase: Boolean = false,
    val title: String = "",
    val columns: List<DatabaseColumnTarget> = emptyList(),
    val notesColumnAfterKey: String? = null,
    val customProperties: List<DatabaseCustomProperty> = emptyList(),
    val columnWidths: Map<String, Int> = emptyMap(),
    val defaultTemplateId: String? = null,
    val calculations: Map<String, DatabaseCalculation> = emptyMap(),
    val formulas: Map<String, String> = emptyMap(),
    val numberFormats: Map<String, DatabaseNumberFormat> = emptyMap(),
    val colorRules: List<DatabaseColorRule> = emptyList(),
    val repeatingTemplates: Map<String, DatabaseTemplateRepeat> = emptyMap(),
    val isLocked: Boolean = false,
    val showsRowCount: Boolean = false,
    val views: List<DatabaseView> = emptyList(),
    val activeViewId: String? = null,
    val cellStyles: Map<String, DatabaseCellStyle> = emptyMap(),
    val rowStyles: Map<String, DatabaseCellStyle> = emptyMap(),
    val columnStyles: Map<String, DatabaseCellStyle> = emptyMap(),
    val settingTimes: Map<String, DatabaseSettingTime> = emptyMap(),
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("solid_divider")
data class SolidDividerBlock(
    override val id: String,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("dot_divider")
data class ThreeDotDividerBlock(
    override val id: String,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("columns")
data class ColumnsBlock(
    override val id: String,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Immutable
@Serializable
@SerialName("column")
data class ColumnBlock(
    override val id: String,
    val widthShare: Float? = null,
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

@Serializable
enum class PersonDetailKind(val label: String) {
    PHONE("Phone"),
    EMAIL("Email"),
    BIRTHDAY("Birthday"),
    ADDRESS("Address"),
    COMPANY("Company"),
    ROLE("Role"),
    WEBSITE("Website"),
    SOCIAL("Social"),
    RELATIONSHIP("Relationship"),
    CUSTOM("Custom")
}

@Immutable
@Serializable
@SerialName("person_detail")
data class PersonDetailBlock(
    override val id: String,
    val kind: PersonDetailKind,
    val label: String? = null,
    val value: String = "",
    override val indentationLevel: Int = 0,
    override val isBold: Boolean = false,
    override val isItalic: Boolean = false,
    override val isStrikeThrough: Boolean = false,
    override val isUnderlined: Boolean = false,
    override val isHighlighted: Boolean = false,
    override val isDeleted: Boolean = false,
    override val isPinned: Boolean = false,
    override val updatedAt: Long = 0L
) : NoteBlock()

fun PersonDetailBlock.plainLine(): String {
    val name = label?.takeIf { it.isNotBlank() }
    val heading = when {
        kind == PersonDetailKind.CUSTOM && name != null -> name
        name != null -> "${kind.label} ($name)"
        else -> kind.label
    }
    return "$heading: $value"
}

/** Marks the block as deleted while keeping it, so sync can tell other devices. */
fun NoteBlock.markDeleted(): NoteBlock = when (this) {
    is TextBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is HeadingBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is CheckboxBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is BulletedListBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is NumberedListBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is ToggleBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is CalloutBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is CalloutBoxBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is CodeBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is BookmarkBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is LinkedNoteBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is ImageBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is DocumentBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is TableBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is VoiceBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is CanvasBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is PropertyBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is DatabaseBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is MovieBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is WatchlistBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is BookBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is ReadingListBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is CredentialsBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is PersonDetailBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is QuoteBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is SolidDividerBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is ThreeDotDividerBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is ColumnsBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is ColumnBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
    is UnknownBlock -> copy(isDeleted = true, updatedAt = System.currentTimeMillis())
}

fun NoteBlock.textAlignmentOrNull(): TextAlignment? = when (this) {
    is TextBlock -> textAlignment
    is HeadingBlock -> textAlignment
    is QuoteBlock -> textAlignment
    is CheckboxBlock -> textAlignment
    is BulletedListBlock -> textAlignment
    is NumberedListBlock -> textAlignment
    is ToggleBlock -> textAlignment
    is CalloutBlock -> textAlignment
    is CodeBlock -> textAlignment
    else -> null
}

fun NoteBlock.withTextAlignment(alignment: TextAlignment, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(textAlignment = alignment, updatedAt = now)
    is HeadingBlock -> copy(textAlignment = alignment, updatedAt = now)
    is QuoteBlock -> copy(textAlignment = alignment, updatedAt = now)
    is CheckboxBlock -> copy(textAlignment = alignment, updatedAt = now)
    is BulletedListBlock -> copy(textAlignment = alignment, updatedAt = now)
    is NumberedListBlock -> copy(textAlignment = alignment, updatedAt = now)
    is ToggleBlock -> copy(textAlignment = alignment, updatedAt = now)
    is CalloutBlock -> copy(textAlignment = alignment, updatedAt = now)
    is CodeBlock -> copy(textAlignment = alignment, updatedAt = now)
    else -> this
}

fun NoteBlock.inlineSpansOrEmpty(): List<InlineSpan> = when (this) {
    is TextBlock -> inlineSpans
    is HeadingBlock -> inlineSpans
    is QuoteBlock -> inlineSpans
    is CheckboxBlock -> inlineSpans
    is BulletedListBlock -> inlineSpans
    is NumberedListBlock -> inlineSpans
    is ToggleBlock -> inlineSpans
    is CalloutBlock -> inlineSpans
    else -> emptyList()
}

fun NoteBlock.editableTextOrNull(): String? = when (this) {
    is TextBlock -> text
    is HeadingBlock -> text
    is QuoteBlock -> text
    is CheckboxBlock -> text
    is BulletedListBlock -> text
    is NumberedListBlock -> text
    is ToggleBlock -> text
    is CalloutBlock -> text
    is CodeBlock -> code
    else -> null
}

fun NoteBlock.mergeableTextOrNull(): String? = when (this) {
    is PropertyBlock -> text.takeIf { valueType == PropertyValueType.TEXT }
    else -> editableTextOrNull()
}

fun NoteBlock.withMergedText(newText: String, spans: List<InlineSpan>, now: Long): NoteBlock = when (this) {
    is PropertyBlock -> copy(text = newText, updatedAt = now)
    else -> withEditableText(newText, spans, now)
}

fun NoteBlock.withEditableText(newText: String, spans: List<InlineSpan>, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is HeadingBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is QuoteBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is CheckboxBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is BulletedListBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is NumberedListBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is ToggleBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is CalloutBlock -> copy(text = newText, inlineSpans = spans, updatedAt = now)
    is CodeBlock -> copy(code = newText, updatedAt = now)
    else -> this
}

fun NoteBlock.highlightColorNameOrNull(): String? = when (this) {
    is TextBlock -> highlightColorName
    is HeadingBlock -> highlightColorName
    is QuoteBlock -> highlightColorName
    is CheckboxBlock -> highlightColorName
    is BulletedListBlock -> highlightColorName
    is NumberedListBlock -> highlightColorName
    is ToggleBlock -> highlightColorName
    is CalloutBlock -> highlightColorName
    else -> null
}

fun NoteBlock.withHighlight(isHighlighted: Boolean, colorName: String?, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    is HeadingBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    is QuoteBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    is CheckboxBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    is BulletedListBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    is NumberedListBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    is ToggleBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    is CalloutBlock -> copy(isHighlighted = isHighlighted, highlightColorName = colorName, updatedAt = now)
    else -> this
}

/** Whether the Color menu applies to the block; for a Callout 2 the background colors the box and the text color goes to its top row. */
fun NoteBlock.canHaveBlockColors(): Boolean =
    this is TextBlock || this is HeadingBlock || this is QuoteBlock || this is CheckboxBlock ||
        this is BulletedListBlock || this is NumberedListBlock || this is ToggleBlock || this is CalloutBoxBlock

fun NoteBlock.backgroundColorNameOrNull(): String? = when (this) {
    is TextBlock -> backgroundColorName
    is HeadingBlock -> backgroundColorName
    is QuoteBlock -> backgroundColorName
    is CheckboxBlock -> backgroundColorName
    is BulletedListBlock -> backgroundColorName
    is NumberedListBlock -> backgroundColorName
    is ToggleBlock -> backgroundColorName
    is CalloutBoxBlock -> backgroundColorName
    else -> null
}

fun NoteBlock.withBackgroundColor(colorName: String?, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    is HeadingBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    is QuoteBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    is CheckboxBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    is BulletedListBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    is NumberedListBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    is ToggleBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    is CalloutBoxBlock -> copy(backgroundColorName = colorName, updatedAt = now)
    else -> this
}

fun NoteBlock.textColorNameOrNull(): String? = when (this) {
    is TextBlock -> textColorName
    is HeadingBlock -> textColorName
    is QuoteBlock -> textColorName
    is CheckboxBlock -> textColorName
    is BulletedListBlock -> textColorName
    is NumberedListBlock -> textColorName
    is ToggleBlock -> textColorName
    else -> null
}

fun NoteBlock.withTextColor(colorName: String?, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(textColorName = colorName, updatedAt = now)
    is HeadingBlock -> copy(textColorName = colorName, updatedAt = now)
    is QuoteBlock -> copy(textColorName = colorName, updatedAt = now)
    is CheckboxBlock -> copy(textColorName = colorName, updatedAt = now)
    is BulletedListBlock -> copy(textColorName = colorName, updatedAt = now)
    is NumberedListBlock -> copy(textColorName = colorName, updatedAt = now)
    is ToggleBlock -> copy(textColorName = colorName, updatedAt = now)
    else -> this
}

fun NoteBlock.withBlockColorsOf(source: NoteBlock, now: Long): NoteBlock =
    withBackgroundColor(source.backgroundColorNameOrNull(), now).withTextColor(source.textColorNameOrNull(), now)

fun NoteBlock.withInlineSpans(spans: List<InlineSpan>, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(inlineSpans = spans, updatedAt = now)
    is HeadingBlock -> copy(inlineSpans = spans, updatedAt = now)
    is QuoteBlock -> copy(inlineSpans = spans, updatedAt = now)
    is CheckboxBlock -> copy(inlineSpans = spans, updatedAt = now)
    is BulletedListBlock -> copy(inlineSpans = spans, updatedAt = now)
    is NumberedListBlock -> copy(inlineSpans = spans, updatedAt = now)
    is ToggleBlock -> copy(inlineSpans = spans, updatedAt = now)
    is CalloutBlock -> copy(inlineSpans = spans, updatedAt = now)
    else -> this
}

/** Pins the block to the top of its note, or unpins it. */
fun NoteBlock.withPin(pinned: Boolean, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(isPinned = pinned, updatedAt = now)
    is HeadingBlock -> copy(isPinned = pinned, updatedAt = now)
    is CheckboxBlock -> copy(isPinned = pinned, updatedAt = now)
    is BulletedListBlock -> copy(isPinned = pinned, updatedAt = now)
    is NumberedListBlock -> copy(isPinned = pinned, updatedAt = now)
    is ToggleBlock -> copy(isPinned = pinned, updatedAt = now)
    is CalloutBlock -> copy(isPinned = pinned, updatedAt = now)
    is CalloutBoxBlock -> copy(isPinned = pinned, updatedAt = now)
    is CodeBlock -> copy(isPinned = pinned, updatedAt = now)
    is BookmarkBlock -> copy(isPinned = pinned, updatedAt = now)
    is LinkedNoteBlock -> copy(isPinned = pinned, updatedAt = now)
    is ImageBlock -> copy(isPinned = pinned, updatedAt = now)
    is DocumentBlock -> copy(isPinned = pinned, updatedAt = now)
    is TableBlock -> copy(isPinned = pinned, updatedAt = now)
    is VoiceBlock -> copy(isPinned = pinned, updatedAt = now)
    is CanvasBlock -> copy(isPinned = pinned, updatedAt = now)
    is PropertyBlock -> copy(isPinned = pinned, updatedAt = now)
    is DatabaseBlock -> copy(isPinned = pinned, updatedAt = now)
    is MovieBlock -> copy(isPinned = pinned, updatedAt = now)
    is WatchlistBlock -> copy(isPinned = pinned, updatedAt = now)
    is BookBlock -> copy(isPinned = pinned, updatedAt = now)
    is ReadingListBlock -> copy(isPinned = pinned, updatedAt = now)
    is CredentialsBlock -> copy(isPinned = pinned, updatedAt = now)
    is PersonDetailBlock -> copy(isPinned = pinned, updatedAt = now)
    is QuoteBlock -> copy(isPinned = pinned, updatedAt = now)
    is SolidDividerBlock -> copy(isPinned = pinned, updatedAt = now)
    is ThreeDotDividerBlock -> copy(isPinned = pinned, updatedAt = now)
    is ColumnsBlock -> copy(isPinned = pinned, updatedAt = now)
    is ColumnBlock -> copy(isPinned = pinned, updatedAt = now)
    is UnknownBlock -> copy(isPinned = pinned, updatedAt = now)
}

/** Records when the block was last edited, which sync uses to pick the newer copy. */
fun NoteBlock.withUpdatedAt(now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(updatedAt = now)
    is HeadingBlock -> copy(updatedAt = now)
    is CheckboxBlock -> copy(updatedAt = now)
    is BulletedListBlock -> copy(updatedAt = now)
    is NumberedListBlock -> copy(updatedAt = now)
    is ToggleBlock -> copy(updatedAt = now)
    is CalloutBlock -> copy(updatedAt = now)
    is CalloutBoxBlock -> copy(updatedAt = now)
    is CodeBlock -> copy(updatedAt = now)
    is BookmarkBlock -> copy(updatedAt = now)
    is LinkedNoteBlock -> copy(updatedAt = now)
    is ImageBlock -> copy(updatedAt = now)
    is DocumentBlock -> copy(updatedAt = now)
    is TableBlock -> copy(updatedAt = now)
    is VoiceBlock -> copy(updatedAt = now)
    is CanvasBlock -> copy(updatedAt = now)
    is PropertyBlock -> copy(updatedAt = now)
    is DatabaseBlock -> copy(updatedAt = now)
    is MovieBlock -> copy(updatedAt = now)
    is WatchlistBlock -> copy(updatedAt = now)
    is BookBlock -> copy(updatedAt = now)
    is ReadingListBlock -> copy(updatedAt = now)
    is CredentialsBlock -> copy(updatedAt = now)
    is PersonDetailBlock -> copy(updatedAt = now)
    is QuoteBlock -> copy(updatedAt = now)
    is SolidDividerBlock -> copy(updatedAt = now)
    is ThreeDotDividerBlock -> copy(updatedAt = now)
    is ColumnsBlock -> copy(updatedAt = now)
    is ColumnBlock -> copy(updatedAt = now)
    is UnknownBlock -> copy(updatedAt = now)
}

/** Marks the block as deleted or brings it back, recording when that happened. */
fun NoteBlock.withDeleted(deleted: Boolean, now: Long): NoteBlock = when (this) {
    is TextBlock -> copy(isDeleted = deleted, updatedAt = now)
    is HeadingBlock -> copy(isDeleted = deleted, updatedAt = now)
    is CheckboxBlock -> copy(isDeleted = deleted, updatedAt = now)
    is BulletedListBlock -> copy(isDeleted = deleted, updatedAt = now)
    is NumberedListBlock -> copy(isDeleted = deleted, updatedAt = now)
    is ToggleBlock -> copy(isDeleted = deleted, updatedAt = now)
    is CalloutBlock -> copy(isDeleted = deleted, updatedAt = now)
    is CalloutBoxBlock -> copy(isDeleted = deleted, updatedAt = now)
    is CodeBlock -> copy(isDeleted = deleted, updatedAt = now)
    is BookmarkBlock -> copy(isDeleted = deleted, updatedAt = now)
    is LinkedNoteBlock -> copy(isDeleted = deleted, updatedAt = now)
    is ImageBlock -> copy(isDeleted = deleted, updatedAt = now)
    is DocumentBlock -> copy(isDeleted = deleted, updatedAt = now)
    is TableBlock -> copy(isDeleted = deleted, updatedAt = now)
    is VoiceBlock -> copy(isDeleted = deleted, updatedAt = now)
    is CanvasBlock -> copy(isDeleted = deleted, updatedAt = now)
    is PropertyBlock -> copy(isDeleted = deleted, updatedAt = now)
    is DatabaseBlock -> copy(isDeleted = deleted, updatedAt = now)
    is MovieBlock -> copy(isDeleted = deleted, updatedAt = now)
    is WatchlistBlock -> copy(isDeleted = deleted, updatedAt = now)
    is BookBlock -> copy(isDeleted = deleted, updatedAt = now)
    is ReadingListBlock -> copy(isDeleted = deleted, updatedAt = now)
    is CredentialsBlock -> copy(isDeleted = deleted, updatedAt = now)
    is PersonDetailBlock -> copy(isDeleted = deleted, updatedAt = now)
    is QuoteBlock -> copy(isDeleted = deleted, updatedAt = now)
    is SolidDividerBlock -> copy(isDeleted = deleted, updatedAt = now)
    is ThreeDotDividerBlock -> copy(isDeleted = deleted, updatedAt = now)
    is ColumnsBlock -> copy(isDeleted = deleted, updatedAt = now)
    is ColumnBlock -> copy(isDeleted = deleted, updatedAt = now)
    is UnknownBlock -> copy(isDeleted = deleted, updatedAt = now)
}

// Rebuilds an entire note's content with fresh ids on every block - used when a note is
// created from a template so the copy never collides with the template's own rows in Room
// (block ids are primary keys there).
fun NoteContent.deepCopyWithNewIds(): NoteContent = copy(blocks = blocks.map { it.deepCopyWithNewIds() })

// Gives a single block a new id.
fun NoteBlock.deepCopyWithNewIds(): NoteBlock = withId(UUID.randomUUID().toString())

/** Moves the block to another indentation level. */
fun NoteBlock.withIndentationLevel(level: Int): NoteBlock = when (this) {
    is TextBlock -> copy(indentationLevel = level)
    is HeadingBlock -> copy(indentationLevel = level)
    is QuoteBlock -> copy(indentationLevel = level)
    is CheckboxBlock -> copy(indentationLevel = level)
    is BulletedListBlock -> copy(indentationLevel = level)
    is NumberedListBlock -> copy(indentationLevel = level)
    is ToggleBlock -> copy(indentationLevel = level)
    is CalloutBlock -> copy(indentationLevel = level)
    is CalloutBoxBlock -> copy(indentationLevel = level)
    is CodeBlock -> copy(indentationLevel = level)
    is BookmarkBlock -> copy(indentationLevel = level)
    is LinkedNoteBlock -> copy(indentationLevel = level)
    is ImageBlock -> copy(indentationLevel = level)
    is DocumentBlock -> copy(indentationLevel = level)
    is TableBlock -> copy(indentationLevel = level)
    is VoiceBlock -> copy(indentationLevel = level)
    is CanvasBlock -> copy(indentationLevel = level)
    is PropertyBlock -> copy(indentationLevel = level)
    is DatabaseBlock -> copy(indentationLevel = level)
    is MovieBlock -> copy(indentationLevel = level)
    is WatchlistBlock -> copy(indentationLevel = level)
    is BookBlock -> copy(indentationLevel = level)
    is ReadingListBlock -> copy(indentationLevel = level)
    is CredentialsBlock -> copy(indentationLevel = level)
    is PersonDetailBlock -> copy(indentationLevel = level)
    is SolidDividerBlock -> copy(indentationLevel = level)
    is ThreeDotDividerBlock -> copy(indentationLevel = level)
    is ColumnsBlock -> copy(indentationLevel = level)
    is ColumnBlock -> copy(indentationLevel = level)
    is UnknownBlock -> copy(indentationLevel = level)
}

/** Returns the same block under another id. */
fun NoteBlock.withId(newId: String): NoteBlock {
    return when (this) {
        is TextBlock -> copy(id = newId)
        is HeadingBlock -> copy(id = newId)
        is QuoteBlock -> copy(id = newId)
        is CheckboxBlock -> copy(id = newId)
        is BulletedListBlock -> copy(id = newId)
        is NumberedListBlock -> copy(id = newId)
        is ToggleBlock -> copy(id = newId)
        is CalloutBlock -> copy(id = newId)
        is CalloutBoxBlock -> copy(id = newId)
        is CodeBlock -> copy(id = newId)
        is BookmarkBlock -> copy(id = newId)
        is LinkedNoteBlock -> copy(id = newId)
        is ImageBlock -> copy(id = newId)
        is DocumentBlock -> copy(id = newId)
        is TableBlock -> copy(id = newId)
        is VoiceBlock -> copy(id = newId)
        is CanvasBlock -> copy(id = newId)
        is PropertyBlock -> copy(id = newId)
        is DatabaseBlock -> copy(id = newId)
        is MovieBlock -> copy(id = newId)
        is WatchlistBlock -> copy(id = newId)
        is BookBlock -> copy(id = newId)
        is ReadingListBlock -> copy(id = newId)
        is CredentialsBlock -> copy(id = newId)
        is PersonDetailBlock -> copy(id = newId)
        is SolidDividerBlock -> copy(id = newId)
        is ThreeDotDividerBlock -> copy(id = newId)
        is ColumnsBlock -> copy(id = newId)
        is ColumnBlock -> copy(id = newId)
        is UnknownBlock -> copy(id = newId)
    }
}