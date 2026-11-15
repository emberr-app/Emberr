package com.emberr.domain.database

import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseSettingTime
import com.emberr.domain.model.DatabaseView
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

fun DatabaseBlock.removedColumnsEditedAfterwards(rows: List<DatabaseRow>): List<DatabaseColumnTarget> =
    rows.flatMap { row -> row.cellsByColumn.entries }
        .filter { (column, cell) ->
            val removal = settingTimes[columnSettingKey(column)]
            column != DatabaseColumnTarget.NotesTitle &&
                column !in columns &&
                removal != null && removal.isDeleted && cell.updatedAt > removal.updatedAt &&
                (cell.valueAsText().isNotEmpty() || cell.personNoteIds.isNotEmpty())
        }
        .map { (column, _) -> column }
        .distinct()
        .filter { column -> withColumnAdded(column) != this }

fun DatabaseBlock.withColumnsRevived(columnsToRevive: List<DatabaseColumnTarget>, now: Long): DatabaseBlock {
    val revived = columnsToRevive.fold(this) { block, column -> block.withColumnAdded(column) }
    if (revived == this) return this
    return revived.copy(updatedAt = now).withSettingTimesStamped(before = this, now)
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
        return viewIdsInOrder.mapNotNull { viewId ->
            val newerView = newerViewsById[viewId]
            val olderView = olderViewsById[viewId]
            val olderViewWins = olderSideWins(viewSettingKey(viewId), newerView != null, olderView != null)
            val winningView = (if (olderViewWins) olderView else newerView) ?: return@mapNotNull null
            if (newerView == null || olderView == null) return@mapNotNull winningView
            val losingView = if (olderViewWins) newerView else olderView
            val losingBlock = if (olderViewWins) newer else older
            val winningBlock = if (olderViewWins) older else newer
            ViewPart.entries.fold(winningView) { view, part ->
                val partKey = viewPartSettingKey(viewId, part)
                val losingPartTime = losingBlock.settingTimes[partKey]?.updatedAt ?: 0L
                val winningPartTime = winningBlock.settingTimes[partKey]?.updatedAt ?: 0L
                if (losingPartTime > winningPartTime) view.withPartFrom(losingView, part) else view
            }
        }
    }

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

private fun DatabaseView.partValue(part: ViewPart): Any = when (part) {
    ViewPart.APPEARANCE -> listOf(name, type, showsIcon, showsCoverImage, cardSize, freezesTitleColumn, wrapsCellText, loadLimit)
    ViewPart.HIDDEN_COLUMNS -> hiddenColumnKeys
    ViewPart.GROUPING -> listOf(
        groupByColumnKey, dateGrouping, hidesEmptyGroups, hiddenGroupKeys, collapsedGroupKeys,
        groupCalculationColumnKey, groupCalculation
    )
    ViewPart.ROW_ORDER -> manualRowOrder
    ViewPart.FILTERS -> filters
    ViewPart.SORTS -> sorts
}

private fun DatabaseView.withPartFrom(other: DatabaseView, part: ViewPart): DatabaseView = when (part) {
    ViewPart.APPEARANCE -> copy(
        name = other.name,
        type = other.type,
        showsIcon = other.showsIcon,
        showsCoverImage = other.showsCoverImage,
        cardSize = other.cardSize,
        freezesTitleColumn = other.freezesTitleColumn,
        wrapsCellText = other.wrapsCellText,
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
