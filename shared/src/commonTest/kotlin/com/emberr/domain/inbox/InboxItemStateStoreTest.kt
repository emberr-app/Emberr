package com.emberr.domain.inbox

import com.emberr.data.local.room.dao.InboxItemStateDao
import com.emberr.data.local.room.entity.InboxItemStateEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Clock
import kotlin.time.Instant

class InboxItemStateStoreTest {

    private class InMemoryInboxItemStateDao : InboxItemStateDao {
        val statesByKey = MutableStateFlow<Map<String, InboxItemStateEntity>>(emptyMap())

        override suspend fun upsertAll(states: List<InboxItemStateEntity>) {
            statesByKey.value = statesByKey.value + states.associateBy { state -> state.itemKey }
        }

        override fun observeAllStates(): Flow<List<InboxItemStateEntity>> = statesByKey.map { states -> states.values.toList() }

        override suspend fun getStates(itemKeys: List<String>) = itemKeys.mapNotNull { key -> statesByKey.value[key] }

        override suspend fun getStatesModifiedSince(timestamp: Long) = statesByKey.value.values.filter { state -> state.updatedAt > timestamp }

        override suspend fun deleteStatesOlderThan(oldestDateKept: String) {
            statesByKey.value = statesByKey.value.filterValues { state -> state.itemDate >= oldestDateKept }
        }
    }

    private val midDecember = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-14T12:00:00Z")
    }

    private fun state(itemKey: String, isRead: Boolean, itemDate: String, updatedAt: Long) =
        InboxItemStateEntity(itemKey = itemKey, isRead = isRead, isArchived = false, itemDate = itemDate, updatedAt = updatedAt)

    @Test
    fun aStateReadLaterOnThisDeviceIsNotUndoneByAnOlderOneFromAnotherDevice() = runTest {
        val dao = InMemoryInboxItemStateDao()
        val store = InboxItemStateStore(dao, midDecember)
        dao.upsertAll(listOf(state("task|call-bank|2026-12-10", isRead = true, itemDate = "2026-12-10", updatedAt = 2000)))

        val changed = store.saveIncomingStates(
            listOf(
                state("task|call-bank|2026-12-10", isRead = false, itemDate = "2026-12-10", updatedAt = 1000),
                state("event|dentist|2026-12-11", isRead = true, itemDate = "2026-12-11", updatedAt = 1500)
            )
        )

        assertEquals(true, changed)
        assertEquals(true, dao.statesByKey.value.getValue("task|call-bank|2026-12-10").isRead)
        assertEquals(true, dao.statesByKey.value.getValue("event|dentist|2026-12-11").isRead)
    }

    @Test
    fun statesOfItemsOlderThanTwoMonthsAreNeitherSavedNorSent() = runTest {
        val dao = InMemoryInboxItemStateDao()
        val store = InboxItemStateStore(dao, midDecember)

        val changed = store.saveIncomingStates(listOf(state("task|old|2026-09-01", isRead = true, itemDate = "2026-09-01", updatedAt = 1000)))
        dao.upsertAll(listOf(state("task|old-local|2026-09-02", isRead = true, itemDate = "2026-09-02", updatedAt = 1000)))

        assertFalse(changed)
        assertEquals(emptyList(), store.allKeptStates())
    }
}
