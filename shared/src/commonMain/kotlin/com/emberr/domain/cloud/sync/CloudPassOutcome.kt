// The ways one try at an Emberr Cloud sync pass can end.
package com.emberr.domain.cloud.sync

/** How one try at a sync pass ended. */
internal sealed interface CloudPassOutcome {
    /** The pass ran to its end, with the result to show the user. */
    class Finished(val result: CloudSyncResult) : CloudPassOutcome

    /** An error ended the pass early. */
    class Stopped(val error: Exception) : CloudPassOutcome

    /** Nothing was synced, because another pass held the pass lock. */
    data object AnotherPassIsRunning : CloudPassOutcome
}
