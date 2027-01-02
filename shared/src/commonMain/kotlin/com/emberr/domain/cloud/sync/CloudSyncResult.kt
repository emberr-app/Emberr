// What a cloud sync can end with.
package com.emberr.domain.cloud.sync

/** Why the server takes no more uploads. */
enum class CloudUploadsRefusedReason {
    STORAGE_FULL,
    TRIAL_ENDED
}

/** The outcome of one sync, which the account page puts into words. */
sealed interface CloudSyncResult {
    data class Done(val receivedCount: Int, val sentCount: Int, val notSentCount: Int) : CloudSyncResult
    data class UploadsRefused(val reason: CloudUploadsRefusedReason) : CloudSyncResult
    data class CloudCopyRemoved(val removedAtMicroseconds: Long) : CloudSyncResult
    data object NotSignedIn : CloudSyncResult
    data object Busy : CloudSyncResult
    data object UpdateRequired : CloudSyncResult
    data object AnotherSyncMethodIsOn : CloudSyncResult
    data object NotForDataOnThisDevice : CloudSyncResult
    data object WaitingForAllowedNetwork : CloudSyncResult
    data class Failed(val problem: CloudSyncProblem) : CloudSyncResult
}
