// The sections and items of the slash menu, and the labels they use.
package com.emberr.presentation.shared.editor.slash

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Subject
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.emberr.data.local.room.entity.CustomPropertyEntity
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.TextAlignment
import com.emberr.domain.repository.PropertyRepository
import com.emberr.presentation.shared.editor.blockViews.property.iconResource
import com.emberr.presentation.shared.editor.blockViews.property.labelResource
import com.emberr.presentation.shared.editor.formatting.BackgroundFormatName
import com.emberr.presentation.shared.editor.formatting.ColorPickerFormatName
import com.emberr.presentation.shared.editor.formatting.TextColorFormatName
import com.emberr.presentation.shared.editor.formatting.formatWithColor
import emberr.shared.generated.resources.Res
import com.emberr.ui.theme.HighlightColor
import emberr.shared.generated.resources.background_color
import emberr.shared.generated.resources.editor_color
import emberr.shared.generated.resources.common_color_yellow
import emberr.shared.generated.resources.common_color_lime
import emberr.shared.generated.resources.common_color_grey
import emberr.shared.generated.resources.common_color_red
import emberr.shared.generated.resources.common_color_blue
import emberr.shared.generated.resources.common_color_green
import emberr.shared.generated.resources.common_color_orange
import emberr.shared.generated.resources.common_color_pink
import emberr.shared.generated.resources.common_color_purple
import emberr.shared.generated.resources.editor_slash_yellow_text
import emberr.shared.generated.resources.editor_slash_lime_text
import emberr.shared.generated.resources.editor_slash_grey_text
import emberr.shared.generated.resources.editor_slash_red_text
import emberr.shared.generated.resources.editor_slash_blue_text
import emberr.shared.generated.resources.editor_slash_green_text
import emberr.shared.generated.resources.editor_slash_orange_text
import emberr.shared.generated.resources.editor_slash_pink_text
import emberr.shared.generated.resources.editor_slash_purple_text
import emberr.shared.generated.resources.editor_slash_yellow_background
import emberr.shared.generated.resources.editor_slash_lime_background
import emberr.shared.generated.resources.editor_slash_grey_background
import emberr.shared.generated.resources.editor_slash_red_background
import emberr.shared.generated.resources.editor_slash_blue_background
import emberr.shared.generated.resources.editor_slash_green_background
import emberr.shared.generated.resources.editor_slash_orange_background
import emberr.shared.generated.resources.editor_slash_pink_background
import emberr.shared.generated.resources.editor_slash_purple_background
import emberr.shared.generated.resources.arrow_right2
import emberr.shared.generated.resources.book
import emberr.shared.generated.resources.bookmark
import emberr.shared.generated.resources.library
import emberr.shared.generated.resources.calendar_date
import emberr.shared.generated.resources.calendar_weekday
import emberr.shared.generated.resources.card_edit2
import emberr.shared.generated.resources.check_square
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.code
import emberr.shared.generated.resources.copy
import emberr.shared.generated.resources.database
import emberr.shared.generated.resources.document_text_12
import emberr.shared.generated.resources.ellipsis
import emberr.shared.generated.resources.film
import emberr.shared.generated.resources.sidebar
import emberr.shared.generated.resources.tv
import emberr.shared.generated.resources.format_bold
import emberr.shared.generated.resources.group
import emberr.shared.generated.resources.image
import emberr.shared.generated.resources.indent_left
import emberr.shared.generated.resources.indent_right
import emberr.shared.generated.resources.italic
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.lock_password
import emberr.shared.generated.resources.microphone
import emberr.shared.generated.resources.minus
import emberr.shared.generated.resources.ordered_list
import emberr.shared.generated.resources.quote_down2
import emberr.shared.generated.resources.table
import emberr.shared.generated.resources.text_highlight
import emberr.shared.generated.resources.text_x
import emberr.shared.generated.resources.textalign_center2
import emberr.shared.generated.resources.textalign_justifycenter2
import emberr.shared.generated.resources.textalign_left2
import emberr.shared.generated.resources.textalign_right2
import emberr.shared.generated.resources.underline
import emberr.shared.generated.resources.unordered_list
import org.koin.compose.koinInject
import com.emberr.presentation.shared.editor.text.dateTextToInsert
import com.emberr.presentation.shared.editor.text.timeTextToInsert
import com.emberr.presentation.shared.editor.text.weekdayTextToInsert
import emberr.shared.generated.resources.editor_align_center
import emberr.shared.generated.resources.editor_align_justify
import emberr.shared.generated.resources.editor_align_left
import emberr.shared.generated.resources.editor_align_right
import emberr.shared.generated.resources.editor_block_book
import emberr.shared.generated.resources.editor_block_reading_list
import emberr.shared.generated.resources.editor_block_bulleted_list
import emberr.shared.generated.resources.editor_block_callout
import emberr.shared.generated.resources.editor_block_callout_2
import emberr.shared.generated.resources.editor_block_canvas
import emberr.shared.generated.resources.editor_block_code_block
import emberr.shared.generated.resources.editor_block_credentials
import emberr.shared.generated.resources.editor_block_database
import emberr.shared.generated.resources.editor_block_document_file
import emberr.shared.generated.resources.editor_block_heading_1
import emberr.shared.generated.resources.editor_block_heading_2
import emberr.shared.generated.resources.editor_block_heading_3
import emberr.shared.generated.resources.editor_block_heading_4
import emberr.shared.generated.resources.editor_block_image
import emberr.shared.generated.resources.editor_block_link_to_canvas
import emberr.shared.generated.resources.editor_block_link_to_database
import emberr.shared.generated.resources.editor_block_link_to_note
import emberr.shared.generated.resources.editor_block_movie_or_show
import emberr.shared.generated.resources.editor_block_numbered_list
import emberr.shared.generated.resources.editor_block_quote
import emberr.shared.generated.resources.editor_block_simple_table
import emberr.shared.generated.resources.editor_block_text
import emberr.shared.generated.resources.editor_block_todo_list
import emberr.shared.generated.resources.editor_block_toggle_list
import emberr.shared.generated.resources.editor_block_voice_note
import emberr.shared.generated.resources.editor_block_watchlist
import emberr.shared.generated.resources.editor_block_web_bookmark
import emberr.shared.generated.resources.editor_current_date
import emberr.shared.generated.resources.editor_current_time
import emberr.shared.generated.resources.editor_current_weekday
import emberr.shared.generated.resources.editor_divider_solid_line
import emberr.shared.generated.resources.editor_divider_three_dots
import emberr.shared.generated.resources.editor_four_columns
import emberr.shared.generated.resources.editor_format_bold_text
import emberr.shared.generated.resources.editor_format_highlight_text
import emberr.shared.generated.resources.editor_format_italic_text
import emberr.shared.generated.resources.editor_format_strikethrough_text
import emberr.shared.generated.resources.editor_format_underline_text
import emberr.shared.generated.resources.editor_indent_decrease
import emberr.shared.generated.resources.editor_indent_increase
import emberr.shared.generated.resources.editor_slash_section_advanced_blocks
import emberr.shared.generated.resources.editor_slash_section_alignment
import emberr.shared.generated.resources.editor_slash_section_basic_blocks
import emberr.shared.generated.resources.editor_slash_section_date_time
import emberr.shared.generated.resources.editor_slash_section_dividers
import emberr.shared.generated.resources.editor_slash_section_indentation
import emberr.shared.generated.resources.editor_slash_section_inline_formatting
import emberr.shared.generated.resources.editor_slash_section_media_links
import emberr.shared.generated.resources.editor_slash_section_properties
import emberr.shared.generated.resources.editor_three_columns
import emberr.shared.generated.resources.editor_two_columns
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.StringResource

fun propertyInsertKey(propertyType: PropertyType): String = "property_${propertyType.name.lowercase()}"

fun customPropertyInsertKey(propertyId: String): String = "custom_property_$propertyId"

class SlashMenuLabels(private val textByResource: Map<StringResource, String>) {
    operator fun get(resource: StringResource): String = textByResource.getValue(resource)
}

private val slashMenuLabelResources = listOf(
    Res.string.editor_block_text,
    Res.string.editor_block_heading_1,
    Res.string.editor_block_heading_2,
    Res.string.editor_block_heading_3,
    Res.string.editor_block_heading_4,
    Res.string.editor_block_todo_list,
    Res.string.editor_block_bulleted_list,
    Res.string.editor_block_numbered_list,
    Res.string.editor_block_toggle_list,
    Res.string.editor_block_quote,
    Res.string.editor_block_callout,
    Res.string.editor_block_callout_2,
    Res.string.editor_block_code_block,
    Res.string.editor_block_voice_note,
    Res.string.editor_block_image,
    Res.string.editor_block_document_file,
    Res.string.editor_block_web_bookmark,
    Res.string.editor_block_movie_or_show,
    Res.string.editor_block_watchlist,
    Res.string.editor_block_book,
    Res.string.editor_block_reading_list,
    Res.string.editor_block_link_to_note,
    Res.string.editor_block_link_to_canvas,
    Res.string.editor_block_link_to_database,
    Res.string.editor_block_simple_table,
    Res.string.editor_block_database,
    Res.string.editor_block_canvas,
    Res.string.editor_block_credentials,
    Res.string.editor_two_columns,
    Res.string.editor_three_columns,
    Res.string.editor_four_columns,
    Res.string.editor_format_bold_text,
    Res.string.editor_format_italic_text,
    Res.string.editor_format_underline_text,
    Res.string.editor_format_strikethrough_text,
    Res.string.editor_format_highlight_text,
    Res.string.editor_align_left,
    Res.string.editor_align_right,
    Res.string.editor_align_center,
    Res.string.editor_align_justify,
    Res.string.editor_indent_decrease,
    Res.string.editor_indent_increase,
    Res.string.editor_divider_solid_line,
    Res.string.editor_divider_three_dots,
    Res.string.editor_current_time,
    Res.string.editor_current_date,
    Res.string.editor_current_weekday,
    Res.string.editor_slash_section_basic_blocks,
    Res.string.editor_slash_section_media_links,
    Res.string.editor_slash_section_advanced_blocks,
    Res.string.editor_slash_section_properties,
    Res.string.editor_slash_section_inline_formatting,
    Res.string.editor_slash_section_alignment,
    Res.string.editor_slash_section_indentation,
    Res.string.editor_slash_section_dividers,
    Res.string.editor_slash_section_date_time,
    Res.string.editor_color
) + PropertyType.entries.map { it.labelResource } + HighlightColor.entries.flatMap { color ->
    color.slashMenuColorLabels().let { labels -> listOf(labels.colorName, labels.textColor, labels.background) }
}

private class SlashMenuColorLabels(val colorName: StringResource, val textColor: StringResource, val background: StringResource)

private fun HighlightColor.slashMenuColorLabels(): SlashMenuColorLabels = when (this) {
    HighlightColor.YELLOW -> SlashMenuColorLabels(Res.string.common_color_yellow, Res.string.editor_slash_yellow_text, Res.string.editor_slash_yellow_background)
    HighlightColor.LIME -> SlashMenuColorLabels(Res.string.common_color_lime, Res.string.editor_slash_lime_text, Res.string.editor_slash_lime_background)
    HighlightColor.GREY -> SlashMenuColorLabels(Res.string.common_color_grey, Res.string.editor_slash_grey_text, Res.string.editor_slash_grey_background)
    HighlightColor.RED -> SlashMenuColorLabels(Res.string.common_color_red, Res.string.editor_slash_red_text, Res.string.editor_slash_red_background)
    HighlightColor.BLUE -> SlashMenuColorLabels(Res.string.common_color_blue, Res.string.editor_slash_blue_text, Res.string.editor_slash_blue_background)
    HighlightColor.GREEN -> SlashMenuColorLabels(Res.string.common_color_green, Res.string.editor_slash_green_text, Res.string.editor_slash_green_background)
    HighlightColor.ORANGE -> SlashMenuColorLabels(Res.string.common_color_orange, Res.string.editor_slash_orange_text, Res.string.editor_slash_orange_background)
    HighlightColor.PINK -> SlashMenuColorLabels(Res.string.common_color_pink, Res.string.editor_slash_pink_text, Res.string.editor_slash_pink_background)
    HighlightColor.PURPLE -> SlashMenuColorLabels(Res.string.common_color_purple, Res.string.editor_slash_purple_text, Res.string.editor_slash_purple_background)
}

private fun slashMenuColorItems(labels: SlashMenuLabels, onToggleFormat: (String) -> Unit): List<SlashMenuItemData> =
    HighlightColor.entries.flatMap { color ->
        val colorLabels = color.slashMenuColorLabels()
        val searchWords = listOf(labels[colorLabels.colorName])
        listOf(
            SlashMenuItemData(labels[colorLabels.textColor], SlashMenuIcon.NoteColorDot(color.storageName, isTextColor = true)) {
                onToggleFormat(formatWithColor(TextColorFormatName, color.storageName))
            }.copy(searchWords = searchWords, showsOnlyWhenSearching = true),
            SlashMenuItemData(labels[colorLabels.background], SlashMenuIcon.NoteColorDot(color.storageName, isTextColor = false)) {
                onToggleFormat(formatWithColor(BackgroundFormatName, color.storageName))
            }.copy(searchWords = searchWords, showsOnlyWhenSearching = true)
        )
    }

@Composable
fun rememberSlashMenuLabels(): SlashMenuLabels {
    val texts = slashMenuLabelResources.map { stringResource(it) }
    return remember(texts) { SlashMenuLabels(slashMenuLabelResources.zip(texts).toMap()) }
}

@Composable
fun rememberCustomProperties(): List<CustomPropertyEntity> {
    val propertyRepository = koinInject<PropertyRepository>()
    val customProperties by remember(propertyRepository) { propertyRepository.getCustomProperties() }
        .collectAsState(initial = emptyList())
    return customProperties
}

/** Lists the slash menu's sections, from basic blocks to media, colors and properties. */
fun buildSlashMenuSections(
    labels: SlashMenuLabels,
    onChangeBlockType: (String) -> Unit,
    onToggleFormat: (String) -> Unit,
    onAdjustIndentation: (Boolean) -> Unit,
    onSetAlignment: (TextAlignment) -> Unit,
    onInsertMediaBlock: (String) -> Unit,
    onInsertText: (String) -> Unit,
    usesTwentyFourHourClock: Boolean,
    customProperties: List<CustomPropertyEntity> = emptyList(),
    insertsTemplatePlaceholders: Boolean = false,
    mostColumnsToInsert: Int = 0,
    onInsertColumns: (Int) -> Unit = {}
): List<SlashMenuSectionData> = listOf(
    SlashMenuSectionData(labels[Res.string.editor_slash_section_basic_blocks], listOf(
        SlashMenuItemData(labels[Res.string.editor_block_text], Icons.AutoMirrored.Filled.Subject) { onChangeBlockType("text") },
        SlashMenuItemData(labels[Res.string.editor_block_heading_1], SlashMenuIcon.Label("H1")) { onChangeBlockType("h1") },
        SlashMenuItemData(labels[Res.string.editor_block_heading_2], SlashMenuIcon.Label("H2")) { onChangeBlockType("h2") },
        SlashMenuItemData(labels[Res.string.editor_block_heading_3], SlashMenuIcon.Label("H3")) { onChangeBlockType("h3") },
        SlashMenuItemData(labels[Res.string.editor_block_heading_4], SlashMenuIcon.Label("H4")) { onChangeBlockType("h4") },
        SlashMenuItemData(labels[Res.string.editor_block_todo_list], Res.drawable.check_square) { onChangeBlockType("checkbox") },
        SlashMenuItemData(labels[Res.string.editor_block_bulleted_list], Res.drawable.unordered_list, 15.dp) { onChangeBlockType("bullet") },
        SlashMenuItemData(labels[Res.string.editor_block_numbered_list], Res.drawable.ordered_list, 14.dp) { onChangeBlockType("number") },
        SlashMenuItemData(labels[Res.string.editor_block_toggle_list], Res.drawable.arrow_right2) { onChangeBlockType("toggle") },
        SlashMenuItemData(labels[Res.string.editor_block_quote], Res.drawable.quote_down2, 14.dp) { onChangeBlockType("quote") },
        SlashMenuItemData(labels[Res.string.editor_block_callout], Res.drawable.card_edit2) { onChangeBlockType("callout") },
        SlashMenuItemData(labels[Res.string.editor_block_callout_2], Res.drawable.card_edit2) { onChangeBlockType("callout_box") },
        SlashMenuItemData(labels[Res.string.editor_block_code_block], Res.drawable.code) { onChangeBlockType("code") }
    )),
    SlashMenuSectionData(labels[Res.string.editor_slash_section_media_links], listOf(
        SlashMenuItemData(labels[Res.string.editor_block_voice_note], Res.drawable.microphone) { onChangeBlockType("voice") },
        SlashMenuItemData(labels[Res.string.editor_block_image], Res.drawable.image) { onInsertMediaBlock("image") },
        SlashMenuItemData(labels[Res.string.editor_block_document_file], Res.drawable.document_text_12) { onInsertMediaBlock("document") },
        SlashMenuItemData(labels[Res.string.editor_block_web_bookmark], Res.drawable.bookmark) { onInsertMediaBlock("bookmark") },
        SlashMenuItemData(labels[Res.string.editor_block_movie_or_show], Res.drawable.film) { onInsertMediaBlock("movie") },
        SlashMenuItemData(labels[Res.string.editor_block_watchlist], Res.drawable.tv) { onInsertMediaBlock("watchlist") },
        SlashMenuItemData(labels[Res.string.editor_block_book], Res.drawable.book) { onInsertMediaBlock("book") },
        SlashMenuItemData(labels[Res.string.editor_block_reading_list], Res.drawable.library) { onInsertMediaBlock("reading_list") },
        SlashMenuItemData(labels[Res.string.editor_block_link_to_note], Res.drawable.link) { onInsertMediaBlock("linked_note") },
        SlashMenuItemData(labels[Res.string.editor_block_link_to_canvas], Res.drawable.group) { onInsertMediaBlock("linked_canvas") },
        SlashMenuItemData(labels[Res.string.editor_block_link_to_database], Res.drawable.database) { onInsertMediaBlock("linked_database") }
    )),
    SlashMenuSectionData(labels[Res.string.editor_slash_section_advanced_blocks], listOf(
        SlashMenuItemData(labels[Res.string.editor_block_simple_table], Res.drawable.table) { onInsertMediaBlock("table") },
        SlashMenuItemData(labels[Res.string.editor_block_database], Res.drawable.database) { onInsertMediaBlock("database") },
        SlashMenuItemData(labels[Res.string.editor_block_canvas], Res.drawable.group) { onInsertMediaBlock("canvas") },
        SlashMenuItemData(labels[Res.string.editor_block_credentials], Res.drawable.lock_password) { onInsertMediaBlock("credentials") }
            .copy(searchWords = listOf("login", "password", "credentials", "account"))
    ) + columnSlashMenuItems(labels, mostColumnsToInsert, onInsertColumns)),
    dateAndTimeSlashMenuSection(labels, onInsertText, usesTwentyFourHourClock, insertsTemplatePlaceholders),
    SlashMenuSectionData(
        labels[Res.string.editor_slash_section_properties],
        PropertyType.entries.filterNot { it.isOnlyForDatabases }.map { propertyType ->
            SlashMenuItemData(labels[propertyType.labelResource], propertyType.iconResource()) { onInsertMediaBlock(propertyInsertKey(propertyType)) }
        } + customProperties.map { property ->
            SlashMenuItemData(property.name, property.valueType.iconResource()) {
                onInsertMediaBlock(customPropertyInsertKey(property.propertyId))
            }
        }
    ),
    SlashMenuSectionData(labels[Res.string.editor_slash_section_inline_formatting], listOf(
        SlashMenuItemData(labels[Res.string.editor_format_bold_text], Res.drawable.format_bold, 13.dp) { onToggleFormat("bold") },
        SlashMenuItemData(labels[Res.string.editor_format_italic_text], Res.drawable.italic, 13.dp) { onToggleFormat("italic") },
        SlashMenuItemData(labels[Res.string.editor_format_underline_text], Res.drawable.underline, 15.dp) { onToggleFormat("underline") },
        SlashMenuItemData(labels[Res.string.editor_format_strikethrough_text], Res.drawable.text_x, 15.dp) { onToggleFormat("strike") },
        SlashMenuItemData(labels[Res.string.editor_format_highlight_text], Res.drawable.text_highlight, 19.dp) { onToggleFormat("highlight") },
        SlashMenuItemData(labels[Res.string.editor_color], Res.drawable.background_color, 19.dp) { onToggleFormat(ColorPickerFormatName) }
    ) + slashMenuColorItems(labels, onToggleFormat)),
    SlashMenuSectionData(labels[Res.string.editor_slash_section_alignment], listOf(
        SlashMenuItemData(labels[Res.string.editor_align_left], Res.drawable.textalign_left2) { onSetAlignment(TextAlignment.LEFT) },
        SlashMenuItemData(labels[Res.string.editor_align_right], Res.drawable.textalign_right2) { onSetAlignment(TextAlignment.RIGHT) },
        SlashMenuItemData(labels[Res.string.editor_align_center], Res.drawable.textalign_center2) { onSetAlignment(TextAlignment.CENTER) },
        SlashMenuItemData(labels[Res.string.editor_align_justify], Res.drawable.textalign_justifycenter2) { onSetAlignment(TextAlignment.JUSTIFY) }
    )),
    SlashMenuSectionData(labels[Res.string.editor_slash_section_indentation], listOf(
        SlashMenuItemData(labels[Res.string.editor_indent_decrease], Res.drawable.indent_right) { onAdjustIndentation(false) },
        SlashMenuItemData(labels[Res.string.editor_indent_increase], Res.drawable.indent_left) { onAdjustIndentation(true) }
    )),
    SlashMenuSectionData(labels[Res.string.editor_slash_section_dividers], listOf(
        SlashMenuItemData(labels[Res.string.editor_divider_solid_line], Res.drawable.minus) { onChangeBlockType("divider_solid") },
        SlashMenuItemData(labels[Res.string.editor_divider_three_dots], Res.drawable.ellipsis) { onChangeBlockType("divider_dots") }
    )),
)

/** The items for 2, 3 and 4 columns, leaving out any with more columns than may go here. */
private fun columnSlashMenuItems(
    labels: SlashMenuLabels,
    mostColumnsToInsert: Int,
    onInsertColumns: (Int) -> Unit
): List<SlashMenuItemData> {
    val columnCountsWithLabels = listOf(
        2 to Res.string.editor_two_columns,
        3 to Res.string.editor_three_columns,
        4 to Res.string.editor_four_columns
    )
    return columnCountsWithLabels
        .filter { (columnCount, _) -> columnCount <= mostColumnsToInsert }
        .map { (columnCount, label) -> SlashMenuItemData(labels[label], Res.drawable.sidebar) { onInsertColumns(columnCount) } }
}

fun dateAndTimeSlashMenuSection(
    labels: SlashMenuLabels,
    onInsertText: (String) -> Unit,
    usesTwentyFourHourClock: Boolean,
    insertsTemplatePlaceholders: Boolean = false
) =
    SlashMenuSectionData(labels[Res.string.editor_slash_section_date_time], listOf(
        SlashMenuItemData(labels[Res.string.editor_current_time], Res.drawable.clock_circle) {
            onInsertText(timeTextToInsert(insertsTemplatePlaceholders, usesTwentyFourHourClock))
        },
        SlashMenuItemData(labels[Res.string.editor_current_date], Res.drawable.calendar_date) {
            onInsertText(dateTextToInsert(insertsTemplatePlaceholders))
        },
        SlashMenuItemData(labels[Res.string.editor_current_weekday], Res.drawable.calendar_weekday) {
            onInsertText(weekdayTextToInsert(insertsTemplatePlaceholders))
        }
    ))

/** Lists every label and search word of the slash menu, so typing can stop the menu once nothing could still match. */
fun buildSlashMenuSearchTexts(
    labels: SlashMenuLabels,
    customProperties: List<CustomPropertyEntity> = emptyList(),
    mostColumnsShown: Int
): List<String> {
    return buildSlashMenuSections(
        labels = labels,
        onChangeBlockType = {},
        onToggleFormat = {},
        onAdjustIndentation = {},
        onSetAlignment = {},
        onInsertMediaBlock = {},
        onInsertText = {},
        usesTwentyFourHourClock = false,
        customProperties = customProperties,
        mostColumnsToInsert = mostColumnsShown
    ).flatMap { section -> section.items.flatMap { item -> listOf(item.label) + item.searchWords } }
}

fun slashQueryCanStillMatch(query: String, slashMenuSearchTexts: List<String>): Boolean =
    !query.contains(" ") && (query.length <= 2 || slashMenuSearchTexts.any { it.contains(query, ignoreCase = true) })

fun SlashMenuItemData.matchesSlashQuery(query: String): Boolean =
    if (showsOnlyWhenSearching) {
        query.isNotBlank() && searchWords.any { it.startsWith(query, ignoreCase = true) }
    } else {
        query.isBlank() || label.contains(query, ignoreCase = true) || searchWords.any { it.contains(query, ignoreCase = true) }
    }

/** Lists the slash menu's sections with only the items that match what was typed after the slash. */
fun filteredSlashMenuSections(
    labels: SlashMenuLabels,
    query: String,
    onChangeBlockType: (String) -> Unit,
    onToggleFormat: (String) -> Unit,
    onAdjustIndentation: (Boolean) -> Unit,
    onSetAlignment: (TextAlignment) -> Unit,
    onInsertMediaBlock: (String) -> Unit,
    onInsertText: (String) -> Unit,
    usesTwentyFourHourClock: Boolean,
    customProperties: List<CustomPropertyEntity> = emptyList(),
    insertsTemplatePlaceholders: Boolean = false,
    mostColumnsToInsert: Int = 0,
    onInsertColumns: (Int) -> Unit = {}
): List<SlashMenuSectionData> = buildSlashMenuSections(
    labels,
    onChangeBlockType,
    onToggleFormat,
    onAdjustIndentation,
    onSetAlignment,
    onInsertMediaBlock,
    onInsertText,
    usesTwentyFourHourClock,
    customProperties,
    insertsTemplatePlaceholders,
    mostColumnsToInsert,
    onInsertColumns
).map { section ->
    section.copy(items = section.items.filter { it.matchesSlashQuery(query) })
}.filter { it.items.isNotEmpty() }
