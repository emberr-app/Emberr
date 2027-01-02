// Puts failed Emberr Cloud account actions and sync outcomes into words.
package com.emberr.presentation.account

import com.emberr.domain.cloud.api.CloudAccountDetails
import com.emberr.domain.cloud.api.CloudApiErrorCode
import com.emberr.domain.cloud.api.CloudApiException
import com.emberr.domain.cloud.api.CloudServerUnreachableException
import com.emberr.domain.cloud.keys.IncorrectCloudPasswordException
import com.emberr.domain.cloud.keys.IncorrectRecoveryKeyException
import com.emberr.domain.cloud.keys.InvalidRecoveryWordsException
import com.emberr.domain.cloud.sync.CloudSyncResult
import com.emberr.domain.selfhost.sync.SelfHostSyncNetwork
import com.emberr.presentation.sync.waitingForNetworkPhrase
import com.emberr.domain.util.system.isDebugBuild
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_error_address_unreachable
import emberr.shared.generated.resources.cloud_error_cloud_unreachable
import emberr.shared.generated.resources.cloud_error_device_already_signed_out
import emberr.shared.generated.resources.cloud_error_email_already_used
import emberr.shared.generated.resources.cloud_error_expired_code
import emberr.shared.generated.resources.cloud_error_incorrect_code
import emberr.shared.generated.resources.cloud_error_incorrect_password
import emberr.shared.generated.resources.cloud_error_invalid_email
import emberr.shared.generated.resources.cloud_error_invalid_recovery_words
import emberr.shared.generated.resources.cloud_error_invite_only
import emberr.shared.generated.resources.cloud_error_recovery_words_other_account
import emberr.shared.generated.resources.cloud_error_signed_out
import emberr.shared.generated.resources.cloud_error_something_went_wrong
import emberr.shared.generated.resources.cloud_error_too_many_tries
import emberr.shared.generated.resources.cloud_error_update_required
import emberr.shared.generated.resources.cloud_error_wrong_email_or_password
import emberr.shared.generated.resources.cloud_sync_busy
import emberr.shared.generated.resources.cloud_sync_not_for_this_device
import emberr.shared.generated.resources.cloud_sync_other_method_on
import emberr.shared.generated.resources.cloud_sync_update_required
import emberr.shared.generated.resources.cloud_synced
import emberr.shared.generated.resources.cloud_synced_with_not_sent
import kotlinx.datetime.TimeZone
import org.jetbrains.compose.resources.getString

/** Puts a failed account action into words; the server address shows only in debug builds. */
internal suspend fun cloudAccountErrorMessage(
    error: Exception,
    serverAddress: String,
    isSignedIn: Boolean,
    isPasswordChange: Boolean = false
): String = when (error) {
    is CloudApiException -> when (error.code) {
        CloudApiErrorCode.BAD_REQUEST ->
            getString(if (isPasswordChange) Res.string.cloud_error_something_went_wrong else Res.string.cloud_error_invalid_email)
        CloudApiErrorCode.INVALID_PASSWORD ->
            getString(if (isSignedIn) Res.string.cloud_error_incorrect_password else Res.string.cloud_error_wrong_email_or_password)
        CloudApiErrorCode.INCORRECT_CODE -> getString(Res.string.cloud_error_incorrect_code)
        CloudApiErrorCode.EXPIRED_CODE -> getString(Res.string.cloud_error_expired_code)
        CloudApiErrorCode.TOO_MANY_REQUESTS -> getString(Res.string.cloud_error_too_many_tries)
        CloudApiErrorCode.UPGRADE_REQUIRED -> getString(Res.string.cloud_error_update_required)
        CloudApiErrorCode.INVALID_TOKEN -> getString(Res.string.cloud_error_signed_out)
        CloudApiErrorCode.NOT_FOUND -> getString(Res.string.cloud_error_device_already_signed_out)
        CloudApiErrorCode.EMAIL_ALREADY_USED -> getString(Res.string.cloud_error_email_already_used)
        CloudApiErrorCode.INVITE_ONLY -> getString(Res.string.cloud_error_invite_only)
        else -> getString(Res.string.cloud_error_something_went_wrong)
    }
    is CloudServerUnreachableException -> if (isDebugBuild) {
        getString(Res.string.cloud_error_address_unreachable, serverAddress)
    } else {
        getString(Res.string.cloud_error_cloud_unreachable)
    }
    is InvalidRecoveryWordsException -> getString(Res.string.cloud_error_invalid_recovery_words)
    is IncorrectRecoveryKeyException -> getString(Res.string.cloud_error_recovery_words_other_account)
    is IncorrectCloudPasswordException -> getString(Res.string.cloud_error_incorrect_password)
    else -> getString(Res.string.cloud_error_something_went_wrong)
}

/** Puts the outcome of a sync pass into words. */
internal fun cloudSyncResultMessage(
    result: CloudSyncResult,
    syncNetwork: SelfHostSyncNetwork,
    accountDetails: CloudAccountDetails?
): CloudText = when (result) {
    is CloudSyncResult.Done -> when (result.notSentCount) {
        0 -> CloudText.Phrase(Res.string.cloud_synced, listOf(result.receivedCount, result.sentCount))
        else -> CloudText.Phrase(
            Res.string.cloud_synced_with_not_sent,
            listOf(result.receivedCount, result.sentCount, result.notSentCount)
        )
    }
    is CloudSyncResult.UploadsRefused -> uploadsRefusedMessage(result.reason, accountDetails)
    is CloudSyncResult.CloudCopyRemoved -> cloudCopyRemovedMessage(result.removedAtMicroseconds, TimeZone.currentSystemDefault())
    CloudSyncResult.NotSignedIn -> CloudText.Phrase(Res.string.cloud_error_signed_out)
    CloudSyncResult.Busy -> CloudText.Phrase(Res.string.cloud_sync_busy)
    CloudSyncResult.UpdateRequired -> CloudText.Phrase(Res.string.cloud_sync_update_required)
    CloudSyncResult.AnotherSyncMethodIsOn -> CloudText.Phrase(Res.string.cloud_sync_other_method_on)
    CloudSyncResult.NotForDataOnThisDevice -> CloudText.Phrase(Res.string.cloud_sync_not_for_this_device)
    CloudSyncResult.WaitingForAllowedNetwork -> CloudText.Phrase(waitingForNetworkPhrase(syncNetwork))
    is CloudSyncResult.Failed -> result.problem.asCloudText()
}
