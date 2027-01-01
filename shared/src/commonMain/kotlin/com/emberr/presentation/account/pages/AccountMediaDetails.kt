// The part of the sync page about photos and files: what is being moved and how the last media sync ended.
package com.emberr.presentation.account.pages

import com.emberr.presentation.settings.sync.formatDateAndTime
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.cloud.sync.CloudMediaFileInTransfer
import com.emberr.domain.cloud.sync.CloudMediaPassDetails
import com.emberr.domain.cloud.sync.CloudMediaPassResult
import com.emberr.domain.cloud.sync.CloudSyncResult
import com.emberr.domain.util.format.formatByteSize
import com.emberr.domain.util.media.mimeTypeForExtension
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudText
import com.emberr.presentation.account.ErrorText
import com.emberr.presentation.account.HintText
import com.emberr.presentation.account.asText
import com.emberr.presentation.account.filesTooLargeMessage
import com.emberr.presentation.account.text
import com.emberr.presentation.account.uploadsRefusedMessage
import com.emberr.presentation.settings.sync.selfhost.SyncProgressDetails
import com.emberr.presentation.settings.sync.selfhost.describeImageBytes
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_audio_in_note
import emberr.shared.generated.resources.cloud_document_in_note
import emberr.shared.generated.resources.cloud_file_in_note
import emberr.shared.generated.resources.cloud_file_progress
import emberr.shared.generated.resources.cloud_files_not_received
import emberr.shared.generated.resources.cloud_files_not_sent
import emberr.shared.generated.resources.cloud_files_not_sent_and_not_received
import emberr.shared.generated.resources.cloud_files_received_count
import emberr.shared.generated.resources.cloud_files_sent_and_received_counts
import emberr.shared.generated.resources.cloud_files_sent_count
import emberr.shared.generated.resources.cloud_files_waiting_for_upload
import emberr.shared.generated.resources.cloud_media
import emberr.shared.generated.resources.cloud_media_last_checked
import emberr.shared.generated.resources.cloud_photo_in_note
import emberr.shared.generated.resources.cloud_receiving_file
import emberr.shared.generated.resources.cloud_sending_file
import emberr.shared.generated.resources.cloud_video_in_note
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Whether there is anything to say about photos and files. */
internal val CloudAccountScreenState.hasMediaDetails: Boolean
    get() = mediaSyncProgress != null || mediaPassDetails != null || syncStatus.lastMediaPass != null

/** Shows the running media sync, or how the last one ended. */
@Composable
internal fun MediaDetails(state: CloudAccountScreenState) {
    state.mediaSyncProgress?.let { progress ->
        SyncProgressDetails(
            title = stringResource(Res.string.cloud_media),
            progress = progress,
            describeAmount = { done, total -> describeImageBytes(done, total) }
        )
    }
    state.mediaPassDetails?.let { details -> MediaFileDetails(details = details) }
    val lastMediaPass = state.syncStatus.lastMediaPass
    if (state.mediaSyncProgress == null && lastMediaPass != null) LastMediaPass(state = state, lastMediaPass = lastMediaPass)
}

/** Says when media was last checked and which files could not be moved. */
@Composable
private fun LastMediaPass(state: CloudAccountScreenState, lastMediaPass: CloudMediaPassResult) {
    val finishedAt = formatDateAndTime(lastMediaPass.finishedAtMillis, LocalUsesTwentyFourHourClock.current)
    val refusedReason = lastMediaPass.uploadsRefusedReason
    val isReasonShownAbove = refusedReason != null && state.syncStatus.lastProblem == CloudSyncResult.UploadsRefused(refusedReason)

    HintText(text = stringResource(Res.string.cloud_media_last_checked, finishedAt))
    if (refusedReason != null && !isReasonShownAbove) {
        ErrorText(message = uploadsRefusedMessage(refusedReason, state.accountDetails).asText())
    }
    filesTooLargeMessage(lastMediaPass.filesTooLargeCount)?.let { message -> ErrorText(message = message.asText()) }
    describeFilesNotMoved(lastMediaPass)?.let { message -> ErrorText(message = message.asText()) }
    lastMediaPass.lastProblem?.let { problem -> ErrorText(message = problem.text()) }
}

/** Counts the moved files and shows the one being moved. */
@Composable
private fun MediaFileDetails(details: CloudMediaPassDetails) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        describeFileCounts(details)?.let { counts -> HintText(text = counts.asText()) }
        details.fileInTransfer?.let { file -> FileInTransfer(details = details, file = file) }
        if (details.filesWaitingForUpload > 0) {
            HintText(
                text = pluralStringResource(
                    Res.plurals.cloud_files_waiting_for_upload,
                    details.filesWaitingForUpload,
                    details.filesWaitingForUpload
                )
            )
        }
    }
}

/** Shows which file is being moved, its note and how far it is. */
@Composable
private fun FileInTransfer(details: CloudMediaPassDetails, file: CloudMediaFileInTransfer) {
    val fileNumber = if (file.isUpload) details.filesSent + 1 else details.filesReceived + 1
    val fileCount = if (file.isUpload) details.filesToSend else details.filesToReceive
    val doneFraction = if (file.sizeBytes > 0) (file.bytesDone.toFloat() / file.sizeBytes).coerceIn(0f, 1f) else 1f

    Text(
        text = stringResource(
            if (file.isUpload) Res.string.cloud_sending_file else Res.string.cloud_receiving_file,
            minOf(fileNumber, fileCount),
            fileCount
        ),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
    )
    Text(
        text = stringResource(mediaInNoteText(file.fileName), file.noteTitle),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
    HintText(
        text = stringResource(
            Res.string.cloud_file_progress,
            (doneFraction * 100).roundToInt(),
            formatByteSize(file.bytesDone),
            formatByteSize(file.sizeBytes)
        )
    )
    LinearProgressIndicator(
        progress = { doneFraction },
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth()
    )
}

/** Counts the files the last media sync could not send or receive, or null when there are none. */
private fun describeFilesNotMoved(passResult: CloudMediaPassResult): CloudText? {
    val notSent = passResult.filesNotSentCount
    val notReceived = passResult.filesNotReceivedCount
    return when {
        notSent > 0 && notReceived > 0 ->
            CloudText.Phrase(Res.string.cloud_files_not_sent_and_not_received, listOf(notSent, notReceived))
        notSent > 0 -> CloudText.Phrase(Res.string.cloud_files_not_sent, listOf(notSent))
        notReceived > 0 -> CloudText.Phrase(Res.string.cloud_files_not_received, listOf(notReceived))
        else -> null
    }
}

/** Counts the files sent and received so far, or null when none have to move. */
private fun describeFileCounts(details: CloudMediaPassDetails): CloudText? {
    val sentCounts = listOf(details.filesSent, details.filesToSend)
    val receivedCounts = listOf(details.filesReceived, details.filesToReceive)
    return when {
        details.filesToSend > 0 && details.filesToReceive > 0 ->
            CloudText.Phrase(Res.string.cloud_files_sent_and_received_counts, sentCounts + receivedCounts)
        details.filesToSend > 0 -> CloudText.Phrase(Res.string.cloud_files_sent_count, sentCounts)
        details.filesToReceive > 0 -> CloudText.Phrase(Res.string.cloud_files_received_count, receivedCounts)
        else -> null
    }
}

/** Picks the phrase that names the kind of file and its note. */
private fun mediaInNoteText(fileName: String): StringResource {
    val mimeType = mimeTypeForExtension(fileName.substringAfterLast('.', "")) ?: return Res.string.cloud_file_in_note
    return when {
        mimeType.startsWith("image/") -> Res.string.cloud_photo_in_note
        mimeType.startsWith("video/") -> Res.string.cloud_video_in_note
        mimeType.startsWith("audio/") -> Res.string.cloud_audio_in_note
        else -> Res.string.cloud_document_in_note
    }
}
