package com.emberr.domain.inbox

import com.emberr.domain.selfhost.sync.SelfHostConnectionState
import com.emberr.domain.selfhost.sync.SelfHostSyncEngine
import com.emberr.domain.selfhost.sync.SelfHostSyncResult
import com.emberr.domain.sync.LanSyncRunner
import com.emberr.domain.sync.LanSyncStatus
import com.emberr.domain.sync.SyncPairingState
import com.emberr.domain.util.system.isDesktopPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private val PHONE_COUNTS_AS_ONLINE_FOR = 2.minutes
private val RECHECK_PHONE_EVERY = 30.seconds
private const val STOP_SHARING_AFTER_MILLIS = 5_000L

enum class SyncConnection { UP_TO_DATE, CHANGES_WAITING, NOT_CONNECTED }

sealed interface InboxSyncStatus {
    val connection: SyncConnection
    val lastSyncedAtMillis: Long?
    val isSyncing: Boolean

    data class OfLanSync(
        override val connection: SyncConnection,
        override val lastSyncedAtMillis: Long?,
        override val isSyncing: Boolean,
        val problem: LanSyncStatus?
    ) : InboxSyncStatus

    data class OfSelfHost(
        override val connection: SyncConnection,
        override val lastSyncedAtMillis: Long?,
        override val isSyncing: Boolean,
        val problem: SelfHostSyncResult?
    ) : InboxSyncStatus
}

class InboxSyncStatuses(
    lanSyncRunner: LanSyncRunner,
    syncPairingState: SyncPairingState,
    selfHostSyncEngine: SelfHostSyncEngine,
    selfHostConnectionState: SelfHostConnectionState,
    appScope: CoroutineScope,
    private val clock: Clock = Clock.System
) {
    private val lanStatus: Flow<InboxSyncStatus.OfLanSync?> = combine(
        syncPairingState.isPaired,
        lanSyncRunner.lastSyncedAt,
        lanSyncRunner.lastProblem,
        lanSyncRunner.syncStatus,
        everyPhoneRecheck()
    ) { isPaired, lastSyncedAt, problem, syncStatus, nowMillis ->
        if (!isPaired) return@combine null
        val lastSyncedAtMillis = lastSyncedAt.takeIf { millis -> millis > 0L }
        val isSyncing = syncStatus == LanSyncStatus.Syncing || syncStatus == LanSyncStatus.FetchingFromDesktop
        InboxSyncStatus.OfLanSync(
            connection = if (isDesktopPlatform) {
                desktopLanConnection(lastSyncedAtMillis, nowMillis)
            } else {
                phoneLanConnection(lastSyncedAtMillis, problem, isSyncing)
            },
            lastSyncedAtMillis = lastSyncedAtMillis,
            isSyncing = isSyncing,
            problem = problem
        )
    }

    private val selfHostStatus: Flow<InboxSyncStatus.OfSelfHost?> = combine(
        selfHostConnectionState.isConnected,
        selfHostSyncEngine.lastSyncedAtMillis,
        selfHostSyncEngine.lastSyncProblem,
        selfHostSyncEngine.notesWaitingToSyncCount,
        combine(selfHostSyncEngine.noteSyncProgress, selfHostSyncEngine.imageSyncProgress) { noteProgress, imageProgress ->
            noteProgress != null || imageProgress != null
        }
    ) { isConnected, lastSyncedAt, problem, notesWaitingCount, isSyncing ->
        if (!isConnected) return@combine null
        val lastSyncedAtMillis = lastSyncedAt.takeIf { millis -> millis > 0L }
        InboxSyncStatus.OfSelfHost(
            connection = when {
                isSyncing -> SyncConnection.CHANGES_WAITING
                problem is SelfHostSyncResult.Failure -> SyncConnection.NOT_CONNECTED
                problem != null || notesWaitingCount > 0 -> SyncConnection.CHANGES_WAITING
                lastSyncedAtMillis == null -> SyncConnection.NOT_CONNECTED
                else -> SyncConnection.UP_TO_DATE
            },
            lastSyncedAtMillis = lastSyncedAtMillis,
            isSyncing = isSyncing,
            problem = problem
        )
    }

    val statuses: StateFlow<List<InboxSyncStatus>> = combine(lanStatus, selfHostStatus) { lan, selfHost -> listOfNotNull(lan, selfHost) }
        .stateIn(appScope, SharingStarted.WhileSubscribed(STOP_SHARING_AFTER_MILLIS), emptyList())

    private fun everyPhoneRecheck(): Flow<Long> = flow {
        while (true) {
            emit(clock.now().toEpochMilliseconds())
            delay(RECHECK_PHONE_EVERY)
        }
    }
}

private fun desktopLanConnection(lastSyncedAtMillis: Long?, nowMillis: Long): SyncConnection =
    if (lastSyncedAtMillis != null && nowMillis - lastSyncedAtMillis <= PHONE_COUNTS_AS_ONLINE_FOR.inWholeMilliseconds) {
        SyncConnection.UP_TO_DATE
    } else {
        SyncConnection.NOT_CONNECTED
    }

private fun phoneLanConnection(lastSyncedAtMillis: Long?, problem: LanSyncStatus?, isSyncing: Boolean): SyncConnection = when {
    isSyncing -> SyncConnection.CHANGES_WAITING
    problem == LanSyncStatus.DesktopNotReachable || problem == LanSyncStatus.PairAgain ||
        problem is LanSyncStatus.Failed || problem is LanSyncStatus.SyncError -> SyncConnection.NOT_CONNECTED
    problem != null -> SyncConnection.CHANGES_WAITING
    lastSyncedAtMillis == null -> SyncConnection.NOT_CONNECTED
    else -> SyncConnection.UP_TO_DATE
}
