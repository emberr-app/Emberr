package com.emberr.domain.database

import com.emberr.domain.model.DEFAULT_VIEW_ID
import com.emberr.domain.model.DatabaseBlock
import com.emberr.domain.model.DatabaseCalculation
import com.emberr.domain.model.DatabaseCardPreview
import com.emberr.domain.model.DatabaseCardSize
import com.emberr.domain.model.DatabaseColumnTarget
import com.emberr.domain.model.DatabaseDateGrouping
import com.emberr.domain.model.DatabaseCustomProperty
import com.emberr.domain.model.DatabaseFilter
import com.emberr.domain.model.DatabaseFilterCondition
import com.emberr.domain.model.DatabaseSettingTime
import com.emberr.domain.model.DatabaseSort
import com.emberr.domain.model.DatabaseView
import com.emberr.domain.model.DatabaseViewType
import com.emberr.domain.model.PropertyBlock
import com.emberr.domain.model.PropertyType
import com.emberr.domain.model.PropertyValueType
import com.emberr.domain.model.withPropertyTagReplaced
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DatabaseSettingTimesTest {

    private val statusColumn = DatabaseColumnTarget.Property(PropertyType.STATUS)
    private val tagsColumn = DatabaseColumnTarget.Property(PropertyType.TAGS)
    private val priorityProperty = DatabaseCustomProperty(id = "priority", name = "Priority", valueType = PropertyValueType.TAGS)
    private val doneFilter = DatabaseFilter(id = "done", target = statusColumn, condition = DatabaseFilterCondition.IS, tagName = "Done")

    private val syncedTable = DatabaseBlock(
        id = "table",
        databaseId = "days",
        title = "Days",
        columns = listOf(statusColumn),
        columnWidths = mapOf(PropertyType.STATUS.name to 120),
        updatedAt = 100L
    )

    private val tableWithView = syncedTable.copy(views = syncedTable.allViews())

    private fun DatabaseBlock.editedAt(time: Long, change: (DatabaseBlock) -> DatabaseBlock): DatabaseBlock =
        change(this).copy(updatedAt = time).withSettingTimesStamped(before = this, now = time)

    private fun DatabaseBlock.withPropertyColumn(property: DatabaseCustomProperty): DatabaseBlock =
        withDatabasePropertyCreated(property)

    private fun DatabaseBlock.withDefaultViewChanged(change: (DatabaseView) -> DatabaseView): DatabaseBlock =
        withViewChanged(DEFAULT_VIEW_ID, change)

    @Test
    fun removingAColumnLeavesADeletedMarkerForItAndItsWidth() {
        val edited = syncedTable.editedAt(200L) { it.withColumnRemoved(statusColumn) }

        assertEquals(
            mapOf(
                "column:STATUS" to DatabaseSettingTime(200L, isDeleted = true),
                "width:STATUS" to DatabaseSettingTime(200L, isDeleted = true)
            ),
            edited.settingTimes
        )
    }

    @Test
    fun anEditThatChangesNothingKeepsTheOldTimes() {
        val stamped = syncedTable.copy(settingTimes = mapOf("title" to DatabaseSettingTime(90L)))

        val edited = stamped.editedAt(200L) { it.copy(title = "Days") }

        assertEquals(stamped.settingTimes, edited.settingTimes)
    }

    @Test
    fun restoringAnOlderCopyKeepsTheCurrentTimesOfSettingsItDidNotChange() {
        val oldCopy = syncedTable.withDefaultViewChanged { it.copy(sorts = listOf(DatabaseSort(statusColumn))) }
        val current = syncedTable.copy(title = "Week", settingTimes = mapOf("title" to DatabaseSettingTime(300L)))

        val restored = oldCopy.copy(title = "Week").withSettingTimesStamped(before = current, now = 400L)

        assertEquals(
            mapOf(
                "title" to DatabaseSettingTime(300L),
                "view:$DEFAULT_VIEW_ID" to DatabaseSettingTime(400L),
                "view:$DEFAULT_VIEW_ID:appearance" to DatabaseSettingTime(400L),
                "view:$DEFAULT_VIEW_ID:hidden_columns" to DatabaseSettingTime(400L),
                "view:$DEFAULT_VIEW_ID:grouping" to DatabaseSettingTime(400L),
                "view:$DEFAULT_VIEW_ID:row_order" to DatabaseSettingTime(400L),
                "view:$DEFAULT_VIEW_ID:filters" to DatabaseSettingTime(400L),
                "view:$DEFAULT_VIEW_ID:sorts" to DatabaseSettingTime(400L)
            ),
            restored.settingTimes
        )
    }

    @Test
    fun renamingAFilterTagStampsTheViewThatHoldsTheFilter() {
        val withFilter = syncedTable.withDefaultViewChanged { it.copy(filters = listOf(doneFilter)) }

        val renamed = withFilter.withPropertyTagReplaced(PropertyType.STATUS.name, "Done", "Finished", now = 200L) as DatabaseBlock

        assertEquals("Finished", renamed.activeView().filters.single().tagName)
        assertEquals(
            mapOf(
                "view:$DEFAULT_VIEW_ID" to DatabaseSettingTime(200L),
                "view:$DEFAULT_VIEW_ID:filters" to DatabaseSettingTime(200L)
            ),
            renamed.settingTimes
        )
    }

    @Test
    fun aColumnAddedOnOneDeviceAndAFilterAddedOnTheOtherAreBothKept() {
        val phone = syncedTable.editedAt(200L) { it.withColumnAdded(tagsColumn) }
        val laptop = syncedTable.editedAt(300L) { table -> table.withDefaultViewChanged { it.copy(filters = it.filters + doneFilter) } }

        val merged = mergeDatabaseBlocks(phone, laptop)

        assertEquals(listOf(statusColumn, tagsColumn), merged.columns)
        assertEquals(listOf(doneFilter), merged.activeView().filters)
    }

    @Test
    fun aColumnRemovedOnOneDeviceStaysRemovedWhenTheOtherDeviceEditedSomethingElseLater() {
        val phone = syncedTable.editedAt(200L) { it.withColumnRemoved(statusColumn) }
        val laptop = syncedTable.editedAt(300L) { it.copy(title = "Week plan") }

        val merged = mergeDatabaseBlocks(phone, laptop)

        assertEquals(emptyList(), merged.columns)
        assertEquals(emptyMap(), merged.columnWidths)
        assertEquals("Week plan", merged.title)
    }

    @Test
    fun whenBothDevicesChangeTheSameSettingTheLaterChangeWins() {
        val phone = syncedTable.editedAt(300L) { it.copy(title = "Phone title") }
        val laptop = syncedTable.editedAt(200L) { it.copy(title = "Laptop title") }.editedAt(250L) { it.withColumnAdded(tagsColumn) }

        val merged = mergeDatabaseBlocks(phone, laptop)

        assertEquals("Phone title", merged.title)
        assertEquals(listOf(statusColumn, tagsColumn), merged.columns)
    }

    @Test
    fun aClearedSortStaysClearedWhenTheOtherDeviceStillHasTheOldOne() {
        val sortedTable = syncedTable.withDefaultViewChanged { it.copy(sorts = listOf(DatabaseSort(statusColumn))) }
        val phone = sortedTable.editedAt(300L) { table -> table.withDefaultViewChanged { it.copy(sorts = emptyList()) } }
        val laptop = sortedTable.editedAt(200L) { it.withColumnAdded(tagsColumn) }

        val merged = mergeDatabaseBlocks(laptop, phone)

        assertEquals(emptyList(), merged.activeView().sorts)
        assertEquals(listOf(statusColumn, tagsColumn), merged.columns)
    }

    @Test
    fun aClearedDefaultTemplateStaysClearedWhenTheOtherDeviceStillHasTheOldOne() {
        val tableWithDefault = syncedTable.copy(defaultTemplateId = "task-template")
        val phone = tableWithDefault.editedAt(300L) { it.copy(defaultTemplateId = null) }
        val laptop = tableWithDefault.editedAt(400L) { it.withColumnAdded(tagsColumn) }

        val merged = mergeDatabaseBlocks(laptop, phone)

        assertNull(merged.defaultTemplateId)
        assertEquals(listOf(statusColumn, tagsColumn), merged.columns)
    }

    @Test
    fun calculationsChosenOnTwoDevicesForDifferentColumnsAreBothKept() {
        val phone = syncedTable.editedAt(300L) { it.copy(calculations = mapOf("STATUS" to DatabaseCalculation.COUNT_EMPTY)) }
        val laptop = syncedTable.editedAt(400L) { it.copy(calculations = mapOf("notes" to DatabaseCalculation.COUNT_ALL)) }

        val merged = mergeDatabaseBlocks(laptop, phone)

        assertEquals(mapOf("notes" to DatabaseCalculation.COUNT_ALL, "STATUS" to DatabaseCalculation.COUNT_EMPTY), merged.calculations)
    }

    @Test
    fun turningTheRowCountOffWinsOverTheOlderDeviceThatStillHasItOn() {
        val countedTable = syncedTable.copy(showsRowCount = true)
        val phone = countedTable.editedAt(300L) { it.copy(showsRowCount = false) }
        val laptop = countedTable.editedAt(200L) { it.copy(title = "Week") }

        assertEquals(false, mergeDatabaseBlocks(laptop, phone).showsRowCount)
        assertEquals(true, mergeDatabaseBlocks(laptop, countedTable.editedAt(100L) { it }).showsRowCount)
    }

    @Test
    fun viewsAddedOnTwoDevicesAreBothKept() {
        val phoneGallery = DatabaseView(id = "phone-gallery", name = "Gallery", type = DatabaseViewType.GALLERY)
        val laptopTable = DatabaseView(id = "laptop-table", name = "Table 2", type = DatabaseViewType.TABLE)
        val phone = syncedTable.editedAt(300L) { it.withViewAdded(phoneGallery) }
        val laptop = syncedTable.editedAt(400L) { it.withViewAdded(laptopTable) }

        val merged = mergeDatabaseBlocks(laptop, phone)

        assertEquals(setOf(DEFAULT_VIEW_ID, "laptop-table", "phone-gallery"), merged.allViews().map { it.id }.toSet())
        assertEquals("laptop-table", merged.activeViewId)
    }

    @Test
    fun aViewDeletedOnOneDeviceStaysDeleted() {
        val gallery = DatabaseView(id = "gallery", name = "Gallery", type = DatabaseViewType.GALLERY)
        val withGallery = syncedTable.withViewAdded(gallery)
        val phone = withGallery.editedAt(300L) { it.withViewDeleted("gallery") }
        val laptop = withGallery.editedAt(200L) { it.copy(title = "Week") }

        val merged = mergeDatabaseBlocks(laptop, phone)

        assertEquals(listOf(DEFAULT_VIEW_ID), merged.allViews().map { it.id })
        assertEquals("Week", merged.title)
    }

    @Test
    fun theResultIsTheSameWhicheverDeviceMergesFirst() {
        val phone = syncedTable.editedAt(200L) { it.withPropertyColumn(priorityProperty) }.editedAt(210L) { it.copy(title = "Week") }
        val laptop = syncedTable.editedAt(300L) { it.withColumnRemoved(statusColumn) }
            .editedAt(310L) { table -> table.withDefaultViewChanged { it.copy(filters = listOf(doneFilter)) } }

        assertEquals(mergeDatabaseBlocks(phone, laptop), mergeDatabaseBlocks(laptop, phone))
    }

    @Test
    fun tablesSavedWithoutAnyTimesFallBackToTheNewerTable() {
        val older = syncedTable.copy(title = "Old title", updatedAt = 100L)
        val newer = syncedTable.copy(title = "New title", columns = emptyList(), updatedAt = 200L)

        val merged = mergeDatabaseBlocks(older, newer)

        assertEquals("New title", merged.title)
        assertEquals(listOf(statusColumn), merged.columns)
    }

    @Test
    fun anUnknownActiveViewFallsBackToTheFirstView() {
        val gallery = DatabaseView(id = "gallery-id", name = "Gallery", type = DatabaseViewType.GALLERY)
        val result = DatabaseBlock(id = "block", databaseId = "books")
            .withViewAdded(gallery)
            .copy(activeViewId = "deleted-elsewhere")

        assertEquals(DEFAULT_VIEW_ID, result.activeView().id)
    }

    @Test
    fun aViewSavedByAnOlderVersionOpensWithMediumCardsAndTwentyLoadedRows() {
        val view = Json.decodeFromString<DatabaseView>("""{"id":"gallery-id","name":"Gallery","type":"GALLERY"}""")

        assertEquals(DatabaseCardSize.MEDIUM, view.cardSize)
        assertEquals(20, view.loadLimit)
    }

    @Test
    fun aViewSavedBeforeCardPreviewExistedKeepsShowingWhatItsCoverSwitchSaid() {
        val coverShown = Json.decodeFromString<DatabaseView>("""{"id":"gallery-id","name":"Gallery","type":"GALLERY"}""")
        val coverHidden = Json.decodeFromString<DatabaseView>("""{"id":"board-id","name":"Board","type":"BOARD","showsCoverImage":false}""")

        assertEquals(DatabaseCardPreview.COVER_IMAGE, coverShown.shownCardPreview())
        assertEquals(DatabaseCardPreview.NONE, coverHidden.shownCardPreview())
    }

    @Test
    fun aViewSavedBeforeWrapPerColumnExistedWrapsEveryColumnTheWayItsSwitchSays() {
        val view = Json.decodeFromString<DatabaseView>("""{"id":"table-id","name":"Table","type":"TABLE","wrapsCellText":false}""")

        assertFalse(view.wrapsTextIn(statusColumn))
        assertFalse(view.wrapsTextIn(DatabaseColumnTarget.NotesTitle))
    }

    @Test
    fun aFilterAddedOnOneDeviceAndARowOrderChangedOnTheOtherInTheSameViewAreBothKept() {
        val phone = tableWithView.editedAt(300L) { table -> table.withDefaultViewChanged { it.copy(filters = it.filters + doneFilter) } }
        val laptop = tableWithView.editedAt(200L) { table -> table.withDefaultViewChanged { it.copy(manualRowOrder = listOf("b", "a")) } }

        val merged = mergeDatabaseBlocks(phone, laptop)

        assertEquals(listOf(doneFilter), merged.activeView().filters)
        assertEquals(listOf("b", "a"), merged.activeView().manualRowOrder)
        assertEquals(merged, mergeDatabaseBlocks(laptop, phone))
    }

    @Test
    fun whenBothDevicesChangeTheSamePartOfAViewTheLaterChangeWinsAndTheOtherPartsStay() {
        val phone = tableWithView.editedAt(300L) { table -> table.withDefaultViewChanged { it.copy(sorts = listOf(DatabaseSort(statusColumn))) } }
        val laptop = tableWithView.editedAt(200L) { table ->
            table.withDefaultViewChanged { it.copy(sorts = listOf(DatabaseSort(tagsColumn)), hiddenColumnKeys = listOf("TAGS")) }
        }

        val merged = mergeDatabaseBlocks(phone, laptop)

        assertEquals(listOf(DatabaseSort(statusColumn)), merged.activeView().sorts)
        assertEquals(listOf("TAGS"), merged.activeView().hiddenColumnKeys)
    }

    @Test
    fun aViewChangedBeforePartTimesExistedStillLetsTheNewerCopyWinWhole() {
        val phoneView = syncedTable.activeView().copy(filters = listOf(doneFilter))
        val laptopView = syncedTable.activeView().copy(sorts = listOf(DatabaseSort(statusColumn)))
        val phone = syncedTable.copy(
            views = listOf(phoneView),
            settingTimes = mapOf("view:$DEFAULT_VIEW_ID" to DatabaseSettingTime(300L)),
            updatedAt = 300L
        )
        val laptop = syncedTable.copy(
            views = listOf(laptopView),
            settingTimes = mapOf("view:$DEFAULT_VIEW_ID" to DatabaseSettingTime(200L)),
            updatedAt = 200L
        )

        val merged = mergeDatabaseBlocks(phone, laptop)

        assertEquals(phoneView, merged.activeView())
    }

    @Test
    fun everyFieldOfAViewTravelsWithItsPartWhenTheOtherDeviceChangedADifferentPart() {
        val everythingChanged = syncedTable.activeView().copy(
            name = "Renamed",
            type = DatabaseViewType.GALLERY,
            showsIcon = false,
            showsCoverImage = false,
            cardPreview = DatabaseCardPreview.NONE,
            cardSize = DatabaseCardSize.LARGE,
            freezesTitleColumn = true,
            wrapsCellText = false,
            wrapsTextByColumnKey = mapOf("STATUS" to true),
            loadLimit = 100,
            hiddenColumnKeys = listOf("TAGS"),
            groupByColumnKey = "STATUS",
            dateGrouping = DatabaseDateGrouping.YEAR,
            hidesEmptyGroups = true,
            hiddenGroupKeys = listOf("hidden"),
            collapsedGroupKeys = listOf("collapsed"),
            groupCalculationColumnKey = "STATUS",
            groupCalculation = DatabaseCalculation.COUNT_ALL,
            manualRowOrder = listOf("b", "a"),
            filters = listOf(doneFilter)
        )
        val laptop = tableWithView.editedAt(200L) { table -> table.copy(views = listOf(everythingChanged)) }
        val phone = tableWithView.editedAt(300L) { table ->
            table.withDefaultViewChanged { it.copy(sorts = listOf(DatabaseSort(statusColumn))) }
        }

        val merged = mergeDatabaseBlocks(phone, laptop)

        assertEquals(everythingChanged.copy(sorts = listOf(DatabaseSort(statusColumn))), merged.activeView())
    }

    private fun rowWithStatus(tags: List<String>, updatedAt: Long) = DatabaseRow(
        noteId = "row",
        title = "Row",
        createdAt = 0L,
        cellsByColumn = mapOf(statusColumn to PropertyBlock(id = "status", propertyType = PropertyType.STATUS, tags = tags, updatedAt = updatedAt))
    )

    @Test
    fun aRemovedColumnComesBackWhenACellInItWasEditedAfterTheRemoval() {
        val removed = syncedTable.editedAt(200L) { it.withColumnRemoved(statusColumn) }

        assertEquals(listOf(statusColumn), removed.removedColumnsEditedAfterRemoval(listOf(rowWithStatus(listOf("Done"), 300L))))
        assertEquals(emptyList(), removed.removedColumnsEditedAfterRemoval(listOf(rowWithStatus(listOf("Done"), 150L))))
        assertEquals(emptyList(), removed.removedColumnsEditedAfterRemoval(listOf(rowWithStatus(emptyList(), 300L))))

        val restored = removed.withColumnsRestored(listOf(statusColumn), now = 400L)

        assertEquals(listOf(statusColumn), restored.columns)
        assertEquals(DatabaseSettingTime(400L), restored.settingTimes["column:STATUS"])
    }
}
