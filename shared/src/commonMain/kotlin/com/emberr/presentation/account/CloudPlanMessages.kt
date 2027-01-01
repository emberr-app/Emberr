// The phrases about the trial, the storage and the synced copy of an account.
package com.emberr.presentation.account

import androidx.compose.runtime.Composable
import com.emberr.domain.cloud.api.CloudAccountDetails
import com.emberr.domain.cloud.api.CloudSubscription
import com.emberr.domain.cloud.sync.CloudUploadsRefusedReason
import com.emberr.domain.util.format.formatByteSize
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_copy_removed
import emberr.shared.generated.resources.cloud_files_too_large
import emberr.shared.generated.resources.cloud_full
import emberr.shared.generated.resources.cloud_full_with_usage
import emberr.shared.generated.resources.cloud_storage_used
import emberr.shared.generated.resources.cloud_trial_days_left
import emberr.shared.generated.resources.cloud_trial_ended
import emberr.shared.generated.resources.cloud_trial_ended_read_only
import emberr.shared.generated.resources.cloud_trial_ends_today
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.domain.util.time.formatDate
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val READ_ONLY_TIME_AFTER_TRIAL_ENDS = 30.days

/** A phrase about the account that is turned into text on screen. */
sealed interface CloudText {
    /** A phrase with optional values to fill in. */
    data class Phrase(val resource: StringResource, val arguments: List<Any> = emptyList()) : CloudText
    /** A phrase whose wording depends on a count. */
    data class Counted(val resource: PluralStringResource, val count: Int) : CloudText
}

/** Turns the phrase into text in the current language. */
@Composable
internal fun CloudText.asText(): String = when (this) {
    is CloudText.Phrase -> stringResource(resource, *arguments.map { it.asShownArgument() }.toTypedArray())
    is CloudText.Counted -> pluralStringResource(resource, count, count)
}

/** Writes dates out in full and leaves other values as they are. */
private fun Any.asShownArgument(): Any = if (this is LocalDate) formatDate(this, DateTextStyle.FULL_MONTH_DAY_YEAR) else this

/** Says how many trial days are left or that the trial ended, or null when this is not a trial. */
internal fun cloudPlanText(subscription: CloudSubscription, now: Instant, timeZone: TimeZone): CloudText? {
    if (!subscription.isTrial) return null
    val expiresAt = instantFromMicroseconds(subscription.expiresAtMicroseconds)
    if (now >= expiresAt) {
        val endDate = cloudDateText(expiresAt, timeZone)
        val readOnlyEndDate = cloudDateText(expiresAt + READ_ONLY_TIME_AFTER_TRIAL_ENDS, timeZone)
        return CloudText.Phrase(Res.string.cloud_trial_ended, listOf(endDate, readOnlyEndDate))
    }
    val today = now.toLocalDateTime(timeZone).date
    val lastDay = expiresAt.toLocalDateTime(timeZone).date
    return when (val daysLeft = today.daysUntil(lastDay)) {
        0 -> CloudText.Phrase(Res.string.cloud_trial_ends_today)
        else -> CloudText.Counted(Res.plurals.cloud_trial_days_left, daysLeft)
    }
}

/** Says how much of the storage is used. */
internal fun cloudStorageUsedText(accountDetails: CloudAccountDetails): CloudText =
    CloudText.Phrase(Res.string.cloud_storage_used, storageUsedArguments(accountDetails))

/** The used part of the storage, from 0 to 1. */
internal fun cloudStorageUsedFraction(accountDetails: CloudAccountDetails): Float =
    (accountDetails.storageUsedBytes.toDouble() / accountDetails.subscription.storageLimitBytes).toFloat().coerceIn(0f, 1f)

/** Says why the server takes no more uploads. */
internal fun uploadsRefusedMessage(reason: CloudUploadsRefusedReason, accountDetails: CloudAccountDetails?): CloudText =
    when (reason) {
        CloudUploadsRefusedReason.STORAGE_FULL ->
            accountDetails?.let { CloudText.Phrase(Res.string.cloud_full_with_usage, storageUsedArguments(it)) }
                ?: CloudText.Phrase(Res.string.cloud_full)
        CloudUploadsRefusedReason.TRIAL_ENDED -> CloudText.Phrase(Res.string.cloud_trial_ended_read_only)
    }

/** Says how many files are too large to sync, or null when there are none. */
internal fun filesTooLargeMessage(fileCount: Int): CloudText? =
    if (fileCount == 0) null else CloudText.Counted(Res.plurals.cloud_files_too_large, fileCount)

/** Says on which day the copy on the server was removed. */
internal fun cloudCopyRemovedMessage(removedAtMicroseconds: Long, timeZone: TimeZone): CloudText =
    CloudText.Phrase(
        Res.string.cloud_copy_removed,
        listOf(cloudDateText(instantFromMicroseconds(removedAtMicroseconds), timeZone))
    )

/** The used and total storage as readable sizes. */
private fun storageUsedArguments(accountDetails: CloudAccountDetails): List<Any> =
    listOf(formatByteSize(accountDetails.storageUsedBytes), formatByteSize(accountDetails.subscription.storageLimitBytes))

/** The calendar day of a moment in the given time zone. */
private fun cloudDateText(instant: Instant, timeZone: TimeZone): LocalDate = instant.toLocalDateTime(timeZone).date

/** Turns a server time in microseconds into a moment. */
private fun instantFromMicroseconds(microseconds: Long): Instant = Instant.fromEpochMilliseconds(microseconds / 1_000)
