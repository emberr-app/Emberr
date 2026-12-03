package com.emberr.domain.sync

sealed interface LanSyncStatus {
    data object Idle : LanSyncStatus
    data object NotPaired : LanSyncStatus
    data object AlreadyInProgress : LanSyncStatus
    data object Syncing : LanSyncStatus
    data object FetchingFromDesktop : LanSyncStatus
    data object Success : LanSyncStatus
    data class SyncedWithUnsavedItems(val unsavedItemCount: Int) : LanSyncStatus
    data object PartialSync : LanSyncStatus
    data object UpdateBothDevices : LanSyncStatus
    data object DesktopNotReachable : LanSyncStatus
    data object PairAgain : LanSyncStatus
    data object ClocksDiffer : LanSyncStatus
    data class Failed(val errorMessage: String?) : LanSyncStatus
    data class SyncError(val errorName: String) : LanSyncStatus

    val shouldShowAsMessage: Boolean
        get() = this != Idle && this != Syncing && this != FetchingFromDesktop

    val finishedSyncing: Boolean
        get() = this == Success || this is SyncedWithUnsavedItems

    val isProblem: Boolean
        get() = this is SyncedWithUnsavedItems || this == PartialSync || this == UpdateBothDevices ||
                this == DesktopNotReachable || this == PairAgain || this == ClocksDiffer ||
                this is Failed || this is SyncError
}
