// Tracks when each table setting last changed so sync can merge settings, and brings back columns edited after removal.
package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseSettingTime
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.columnKey
import com.emberr.domain.model.valueAsText

private const val TITLE_SETTING_KEY = "title"
private const val DEFAULT_TEMPLATE_SETTING_KEY = "default_template"
private const val ROW_COUNT_SETTING_KEY = "row_count"
private const val ACTIVE_VIEW_SETTING_KEY = "active_view"
private const val NOTES_POSITION_SETTING_KEY = "notes_position"
private const val LOCKED_SETTING_KEY = "locked"

private fun columnSettingKey(column: DatabaseColumnTarget) = "column:${column.columnKey}"
private fun widthSettingKey(columnKey: String) = "width:$columnKey"
private fun calculationSettingKey(columnKey: String) = "calculation:$columnKey"
private fun formulaSettingKey(columnKey: String) = "formula:$columnKey"
private fun numberFormatSettingKey(columnKey: String) = "number_format:$columnKey"
private fun colorRuleSettingKey(ruleId: String) = "color_rule:$ruleId"
private fun templateRepeatSettingKey(templateNoteId: String) = "template_repeat:$templateNoteId"
private fun viewSettingKey(viewId: String) = "view:$viewId"
private fun viewPartSettingKey(viewId: String, part: ViewPart) = "view:$viewId:${part.keySuffix}"
private fun propertySettingKey(propertyId: String) = "property:$propertyId"
private fun cellStyleSettingKey(styleKey: String) = "cell_style:$styleKey"
private fun rowStyleSettingKey(rowNoteId: String) = "row_style:$rowNoteId"
private fun columnStyleSettingKey(columnKey: String) = "column_style:$columnKey"

fun DatabaseBlock.withSettingTimesStamped(before: DatabaseBlock, now: Long): DatabaseBlock {
    val settingsBefore = before.settingsByKey()
    val settingsAfter = settingsByKey()
    val changedKeys = (settingsBefore.keys + settingsAfter.keys).filter { settingsBefore[it] != settingsAfter[it] }
    val stampedTimes = changedKeys.associateWith { key -> DatabaseSettingTime(updatedAt = now, isDeleted = key !in settingsAfter) }
    return copy(settingTimes = before.settingTimes + stampedTimes)
}

fun DatabaseBlock.removedColumnsEditedAfterRemoval(rows: List<DatabaseRow>): List<DatabaseColumnTarget> =
    rows.flatMap { row -> row.cellsByColumn.entries }
        .filter { (column, cell) -> columnWasRemovedBeforeEdit(column, cell) && cell.holdsValue() }
        .map { (column, _) -> column }
        .distinct()
        .filter { column -> withColumnAdded(column) != this }

private fun DatabaseBlock.columnWasRemovedBeforeEdit(column: DatabaseColumnTarget, cell: PropertyBlock): Boolean {
    val removal = settingTimes[columnSettingKey(column)] ?: return false
    return column != DatabaseColumnTarget.NotesTitle &&
        column !in columns &&
        removal.isDeleted &&
        cell.updatedAt > removal.updatedAt
}

/** True when the cell holds something: text, a date, tags, a tick or people. */
fun PropertyBlock.holdsValue(): Boolean = valueAsText().isNotEmpty() || personNoteIds.isNotEmpty()

fun DatabaseBlock.withColumnsRestored(columnsToRestore: List<DatabaseColumnTarget>, now: Long): DatabaseBlock {
    val restored = columnsToRestore.fold(this) { block, column -> block.withColumnAdded(column) }
    if (restored == this) return this
    return restored.copy(updatedAt = now).withSettingTimesStamped(before = this, now)
}

fun mergeDatabaseBlocks(first: DatabaseBlock, second: DatabaseBlock): DatabaseBlock {
    val newer = if (second.updatedAt > first.updatedAt) second else first
    val older = if (newer === second) first else second
    val merge = DatabaseSettingsMerge(newer, older)
    return newer.copy(
        title = merge.mergedValue(TITLE_SETTING_KEY, newer.title, older.title) ?: newer.title,
        columns = merge.mergedList(newer.columns, older.columns, ::columnSettingKey),
        notesColumnAfterKey = merge.mergedValue(NOTES_POSITION_SETTING_KEY, newer.notesColumnAfterKey, older.notesColumnAfterKey),
        customProperties = merge.mergedList(newer.customProperties, older.customProperties) { propertySettingKey(it.id) },
        columnWidths = merge.mergedList(newer.columnWidths.entries.toList(), older.columnWidths.entries.toList()) { widthSettingKey(it.key) }
            .associate { it.key to it.value },
        calculations = merge.mergedList(newer.calculations.entries.toList(), older.calculations.entries.toList()) { calculationSettingKey(it.key) }
            .associate { it.key to it.value },
        formulas = merge.mergedList(newer.formulas.entries.toList(), older.formulas.entries.toList()) { formulaSettingKey(it.key) }
            .associate { it.key to it.value },
        numberFormats = merge.mergedList(newer.numberFormats.entries.toList(), older.numberFormats.entries.toList()) {
            numberFormatSettingKey(it.key)
        }.associate { it.key to it.value },
        colorRules = merge.mergedList(newer.colorRules, older.colorRules) { colorRuleSettingKey(it.id) },
        repeatingTemplates = merge.mergedList(newer.repeatingTemplates.entries.toList(), older.repeatingTemplates.entries.toList()) {
            templateRepeatSettingKey(it.key)
        }.associate { it.key to it.value },
        isLocked = merge.mergedValue(LOCKED_SETTING_KEY, newer.isLocked.takeIf { it }, older.isLocked.takeIf { it }) ?: false,
        cellStyles = merge.mergedList(newer.cellStyles.entries.toList(), older.cellStyles.entries.toList()) { cellStyleSettingKey(it.key) }
            .associate { it.key to it.value },
        rowStyles = merge.mergedList(newer.rowStyles.entries.toList(), older.rowStyles.entries.toList()) { rowStyleSettingKey(it.key) }
            .associate { it.key to it.value },
        columnStyles = merge.mergedList(newer.columnStyles.entries.toList(), older.columnStyles.entries.toList()) { columnStyleSettingKey(it.key) }
            .associate { it.key to it.value },
        defaultTemplateId = merge.mergedValue(DEFAULT_TEMPLATE_SETTING_KEY, newer.defaultTemplateId, older.defaultTemplateId),
        showsRowCount = merge.mergedValue(ROW_COUNT_SETTING_KEY, newer.showsRowCount.takeIf { it }, older.showsRowCount.takeIf { it }) ?: false,
        views = merge.mergedViews(newer.views, older.views),
        activeViewId = merge.mergedValue(ACTIVE_VIEW_SETTING_KEY, newer.activeViewId, older.activeViewId),
        settingTimes = merge.mergedTimes()
    )
}

private class DatabaseSettingsMerge(private val newer: DatabaseBlock, private val older: DatabaseBlock) {

    fun <Item> mergedList(newerItems: List<Item>, olderItems: List<Item>, keyOf: (Item) -> String): List<Item> {
        val newerItemsByKey = newerItems.associateBy(keyOf)
        val olderItemsByKey = olderItems.associateBy(keyOf)
        val keysInOrder = (newerItems.map(keyOf) + olderItems.map(keyOf)).distinct()
        return keysInOrder.mapNotNull { key ->
            if (olderSideWins(key, key in newerItemsByKey, key in olderItemsByKey)) olderItemsByKey[key] else newerItemsByKey[key]
        }
    }

    fun mergedViews(newerViews: List<DatabaseView>, olderViews: List<DatabaseView>): List<DatabaseView> {
        val newerViewsById = newerViews.associateBy { it.id }
        val olderViewsById = olderViews.associateBy { it.id }
        val viewIdsInOrder = (newerViews.map { it.id } + olderViews.map { it.id }).distinct()
        return viewIdsInOrder.mapNotNull { viewId -> mergedView(viewId, newerViewsById[viewId], olderViewsById[viewId]) }
    }

    private fun mergedView(viewId: String, newerView: DatabaseView?, olderView: DatabaseView?): DatabaseView? {
        val olderViewWins = olderSideWins(viewSettingKey(viewId), newerView != null, olderView != null)
        val winningView = (if (olderViewWins) olderView else newerView) ?: return null
        val losingView = (if (olderViewWins) newerView else olderView) ?: return winningView
        val winningBlock = if (olderViewWins) older else newer
        val losingBlock = if (olderViewWins) newer else older
        return ViewPart.entries.fold(winningView) { view, part ->
            val partKey = viewPartSettingKey(viewId, part)
            if (losingBlock.timeOfSetting(partKey) > winningBlock.timeOfSetting(partKey)) view.withPartFrom(losingView, part) else view
        }
    }

    private fun DatabaseBlock.timeOfSetting(key: String): Long = settingTimes[key]?.updatedAt ?: 0L

    fun <Value : Any> mergedValue(key: String, newerValue: Value?, olderValue: Value?): Value? =
        if (olderSideWins(key, newerValue != null, olderValue != null)) olderValue else newerValue

    fun mergedTimes(): Map<String, DatabaseSettingTime> = buildMap {
        putAll(newer.settingTimes)
        older.settingTimes.forEach { (key, olderTime) ->
            val newerTime = get(key)
            if (newerTime == null || olderTime.updatedAt > newerTime.updatedAt) put(key, olderTime)
        }
    }

    private fun olderSideWins(key: String, newerHasIt: Boolean, olderHasIt: Boolean): Boolean {
        val newerTime = timeOf(newer, key, newerHasIt) ?: return true
        val olderTime = timeOf(older, key, olderHasIt) ?: return false
        return olderTime > newerTime
    }

    private fun timeOf(block: DatabaseBlock, key: String, blockHasIt: Boolean): Long? =
        block.settingTimes[key]?.updatedAt ?: if (blockHasIt) 0L else null
}

private fun DatabaseBlock.settingsByKey(): Map<String, Any> = buildMap {
    put(TITLE_SETTING_KEY, title)
    defaultTemplateId?.let { put(DEFAULT_TEMPLATE_SETTING_KEY, it) }
    if (showsRowCount) put(ROW_COUNT_SETTING_KEY, true)
    views.forEach { view ->
        put(viewSettingKey(view.id), view)
        ViewPart.entries.forEach { part -> put(viewPartSettingKey(view.id, part), view.partValue(part)) }
    }
    activeViewId?.let { put(ACTIVE_VIEW_SETTING_KEY, it) }
    columns.forEach { put(columnSettingKey(it), it) }
    notesColumnAfterKey?.let { put(NOTES_POSITION_SETTING_KEY, it) }
    columnWidths.forEach { (columnKey, width) -> put(widthSettingKey(columnKey), width) }
    calculations.forEach { (columnKey, calculation) -> put(calculationSettingKey(columnKey), calculation) }
    formulas.forEach { (columnKey, formula) -> put(formulaSettingKey(columnKey), formula) }
    numberFormats.forEach { (columnKey, format) -> put(numberFormatSettingKey(columnKey), format) }
    colorRules.forEach { put(colorRuleSettingKey(it.id), it) }
    repeatingTemplates.forEach { (templateNoteId, repeat) -> put(templateRepeatSettingKey(templateNoteId), repeat) }
    if (isLocked) put(LOCKED_SETTING_KEY, true)
    customProperties.forEach { put(propertySettingKey(it.id), it) }
    cellStyles.forEach { (styleKey, style) -> put(cellStyleSettingKey(styleKey), style) }
    rowStyles.forEach { (rowNoteId, style) -> put(rowStyleSettingKey(rowNoteId), style) }
    columnStyles.forEach { (columnKey, style) -> put(columnStyleSettingKey(columnKey), style) }
}

private enum class ViewPart(val keySuffix: String) {
    APPEARANCE("appearance"),
    HIDDEN_COLUMNS("hidden_columns"),
    GROUPING("grouping"),
    ROW_ORDER("row_order"),
    FILTERS("filters"),
    SORTS("sorts")
}

private val blankView = DatabaseView(id = "", name = "", type = DatabaseViewType.TABLE)

private fun DatabaseView.partValue(part: ViewPart): DatabaseView = blankView.withPartFrom(this, part)

private fun DatabaseView.withPartFrom(other: DatabaseView, part: ViewPart): DatabaseView = when (part) {
    ViewPart.APPEARANCE -> copy(
        name = other.name,
        type = other.type,
        showsIcon = other.showsIcon,
        showsCoverImage = other.showsCoverImage,
        cardPreview = other.cardPreview,
        cardSize = other.cardSize,
        freezesTitleColumn = other.freezesTitleColumn,
        wrapsCellText = other.wrapsCellText,
        wrapsTextByColumnKey = other.wrapsTextByColumnKey,
        loadLimit = other.loadLimit
    )
    ViewPart.HIDDEN_COLUMNS -> copy(hiddenColumnKeys = other.hiddenColumnKeys)
    ViewPart.GROUPING -> copy(
        groupByColumnKey = other.groupByColumnKey,
        dateGrouping = other.dateGrouping,
        hidesEmptyGroups = other.hidesEmptyGroups,
        hiddenGroupKeys = other.hiddenGroupKeys,
        collapsedGroupKeys = other.collapsedGroupKeys,
        groupCalculationColumnKey = other.groupCalculationColumnKey,
        groupCalculation = other.groupCalculation
    )
    ViewPart.ROW_ORDER -> copy(manualRowOrder = other.manualRowOrder)
    ViewPart.FILTERS -> copy(filters = other.filters)
    ViewPart.SORTS -> copy(sorts = other.sorts)
}
