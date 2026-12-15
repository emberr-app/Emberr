package com.emberr.domain.inbox

import com.emberr.data.local.room.dao.InboxItemStateDao
import com.emberr.data.local.room.entity.InboxItemStateEntity
import com.emberr.domain.selfhost.merge.mergeInboxItemStates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

private const val READ_MARKS_KEPT_FOR_DAYS = 60

class InboxItemStateStore(
    private val inboxItemStateDao: InboxItemStateDao,
    private val clock: Clock = Clock.System
) {

    fun observeAllStates(): Flow<List<InboxItemStateEntity>> = inboxItemStateDao.observeAllStates()

    suspend fun setRead(reminders: List<InboxReminder>, isRead: Boolean) {
        saveStates(reminders) { state -> state.copy(isRead = isRead) }
    }

    suspend fun setArchived(reminders: List<InboxReminder>, isArchived: Boolean) {
        saveStates(reminders) { state -> state.copy(isArchived = isArchived, isRead = state.isRead || isArchived) }
    }

    suspend fun deleteOldStates() {
        try {
            inboxItemStateDao.deleteStatesOlderThan(oldestDateKept())
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            cause.printStackTrace()
        }
    }

    suspend fun statesChangedSince(timestamp: Long): List<InboxItemStateEntity> =
        keptStates(inboxItemStateDao.getStatesModifiedSince(timestamp))

    suspend fun allKeptStates(): List<InboxItemStateEntity> = statesChangedSince(0L)

    fun keptStates(states: List<InboxItemStateEntity>): List<InboxItemStateEntity> {
        val oldestDateKept = oldestDateKept()
        return states.filter { state -> state.itemDate >= oldestDateKept }
    }

    suspend fun saveIncomingStates(incomingStates: List<InboxItemStateEntity>): Boolean {
        val keptIncomingStates = keptStates(incomingStates)
        if (keptIncomingStates.isEmpty()) return false
        val localStates = inboxItemStateDao.getStates(keptIncomingStates.map { state -> state.itemKey })
        val changedStates = mergeInboxItemStates(localStates, keptIncomingStates) - localStates.toSet()
        if (changedStates.isEmpty()) return false
        inboxItemStateDao.upsertAll(changedStates)
        return true
    }

    private suspend fun saveStates(reminders: List<InboxReminder>, change: (InboxItemStateEntity) -> InboxItemStateEntity) {
        if (reminders.isEmpty()) return
        val updatedAt = clock.now().toEpochMilliseconds()
        val savedStatesByKey = inboxItemStateDao.getStates(reminders.map { reminder -> reminder.key }).associateBy { state -> state.itemKey }
        val changedStates = reminders.mapNotNull { reminder ->
            val currentState = savedStatesByKey[reminder.key] ?: unreadStateOf(reminder)
            val changedState = change(currentState)
            if (changedState == currentState) null else changedState.copy(updatedAt = updatedAt)
        }
        if (changedStates.isNotEmpty()) inboxItemStateDao.upsertAll(changedStates)
    }

    private fun unreadStateOf(reminder: InboxReminder) = InboxItemStateEntity(
        itemKey = reminder.key,
        isRead = false,
        isArchived = false,
        itemDate = reminder.shownDate.toString(),
        updatedAt = 0L
    )

    private fun oldestDateKept(): String =
        clock.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.minus(READ_MARKS_KEPT_FOR_DAYS, DateTimeUnit.DAY).toString()
}
