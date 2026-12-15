package com.emberr.presentation.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.emberr.domain.inbox.Inbox
import com.emberr.domain.inbox.InboxEntry
import com.emberr.domain.inbox.InboxItemStateStore
import com.emberr.domain.inbox.InboxReminder
import com.emberr.domain.inbox.InboxRepository
import com.emberr.domain.inbox.InboxSyncStatus
import com.emberr.domain.inbox.InboxSyncStatuses
import com.emberr.domain.inbox.SyncConnection
import com.emberr.domain.selfhost.sync.SelfHostSyncScheduler
import com.emberr.domain.sync.LanSyncRunner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_SHARING_AFTER_MILLIS = 5_000L

enum class InboxDot { NONE, NEW_ITEMS, SYNC_CHANGES_WAITING, SYNC_NOT_CONNECTED }

class InboxViewModel(
    inboxRepository: InboxRepository,
    inboxSyncStatuses: InboxSyncStatuses,
    private val inboxItemStateStore: InboxItemStateStore,
    private val lanSyncRunner: LanSyncRunner,
    private val selfHostSyncScheduler: SelfHostSyncScheduler
) : ViewModel() {

    val inbox: StateFlow<Inbox?> = inboxRepository.inbox

    val syncStatuses: StateFlow<List<InboxSyncStatus>> = inboxSyncStatuses.statuses

    val inboxDot: StateFlow<InboxDot> = combine(inbox, syncStatuses) { currentInbox, statuses ->
        val connections = statuses.map(InboxSyncStatus::connection)
        when {
            SyncConnection.NOT_CONNECTED in connections -> InboxDot.SYNC_NOT_CONNECTED
            SyncConnection.CHANGES_WAITING in connections -> InboxDot.SYNC_CHANGES_WAITING
            currentInbox?.hasUnreadEntry() == true -> InboxDot.NEW_ITEMS
            else -> InboxDot.NONE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MILLIS), InboxDot.NONE)

    fun syncNow(status: InboxSyncStatus) {
        when (status) {
            is InboxSyncStatus.OfLanSync -> lanSyncRunner.triggerManualSync()
            is InboxSyncStatus.OfSelfHost -> selfHostSyncScheduler.syncNow()
        }
    }

    fun setRead(reminder: InboxReminder, isRead: Boolean) {
        launchLogged { inboxItemStateStore.setRead(listOf(reminder), isRead) }
    }

    fun setArchived(reminder: InboxReminder, isArchived: Boolean) {
        launchLogged { inboxItemStateStore.setArchived(listOf(reminder), isArchived) }
    }

    fun setAllRead(entries: List<InboxEntry>, isRead: Boolean) {
        launchLogged { inboxItemStateStore.setRead(entries.map(InboxEntry::reminder), isRead) }
    }

    fun archiveAll(entries: List<InboxEntry>) {
        launchLogged { inboxItemStateStore.setArchived(entries.map(InboxEntry::reminder), isArchived = true) }
    }

    private fun launchLogged(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}

private fun Inbox.hasUnreadEntry(): Boolean =
    comingUpToday.any { comingUp -> comingUp.entry.isUnread } || reminders.any(InboxEntry::isUnread)
