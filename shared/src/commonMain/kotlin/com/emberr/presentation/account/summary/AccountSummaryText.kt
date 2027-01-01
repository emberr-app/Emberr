// The texts of the account row in the menu: who is signed in and how the sync is doing.
package com.emberr.presentation.account.summary

import androidx.compose.runtime.Composable
import com.emberr.presentation.settings.sync.formatLastSynced
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_log_in_or_sign_up
import emberr.shared.generated.resources.cloud_syncing
import org.jetbrains.compose.resources.stringResource

/** The email of the account, or the invitation to log in. */
@Composable
internal fun AccountSummary.title(): String = email ?: stringResource(Res.string.cloud_log_in_or_sign_up)

/** How the sync is doing, or null while nobody is signed in or nothing has synced since the app started. */
@Composable
internal fun AccountSummary.syncText(): String? = when {
    email == null -> null
    isSyncing -> stringResource(Res.string.cloud_syncing)
    lastSyncedAtMillis == null -> null
    else -> formatLastSynced(lastSyncedAtMillis, LocalUsesTwentyFourHourClock.current)
}
