// Watches the sign-in and the sync, and sums them up for the account button and menu.
package com.emberr.presentation.account.summary

import com.emberr.domain.cloud.CloudAvailability
import com.emberr.domain.cloud.account.CloudAccountRepository
import com.emberr.domain.cloud.sync.CloudSyncEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

private const val KEEP_LISTENING_MILLIS = 5_000L

/** Keeps one account summary for the whole app, and touches the cloud classes only where the account is available. */
@OptIn(ExperimentalCoroutinesApi::class)
class AccountSummarySource(
    cloudAvailability: CloudAvailability,
    private val cloudAccountRepository: Lazy<CloudAccountRepository>,
    private val cloudSyncEngine: Lazy<CloudSyncEngine>,
    emailShownAtLastRun: String?,
    appScope: CoroutineScope
) {
    val summary: StateFlow<AccountSummary> = cloudAvailability.isAvailable
        .flatMapLatest { isAvailable -> if (isAvailable) availableAccount() else flowOf(AccountSummary()) }
        .stateIn(
            scope = appScope,
            started = SharingStarted.WhileSubscribed(KEEP_LISTENING_MILLIS),
            initialValue = AccountSummary(
                isAccountAvailable = cloudAvailability.isAvailable.value,
                email = emailShownAtLastRun
            )
        )

    /** Combines the sign-in and the sync status into one summary. */
    private fun availableAccount(): Flow<AccountSummary> = combine(
        cloudAccountRepository.value.shownEmail,
        cloudSyncEngine.value.status
    ) { email, syncStatus ->
        AccountSummary(
            isAccountAvailable = true,
            email = email,
            isSyncing = syncStatus.isSyncing,
            lastSyncedAtMillis = syncStatus.lastSyncedAtMillis
        )
    }
}
