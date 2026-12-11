package com.emberr.domain.pinnednotes

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import com.emberr.MainActivity
import com.emberr.R
import com.emberr.data.local.room.dao.NoteDao
import com.emberr.data.local.room.entity.NoteMetadataEntity
import com.emberr.presentation.widget.widgetNoteIdExtra
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val unpinNoteAction = "com.emberr.action.UNPIN_NOTE"
internal const val showPinnedNotesAgainAction = "com.emberr.action.SHOW_PINNED_NOTES_AGAIN"
private const val pinnedNoteUriScheme = "emberr-pinned-note"

class AndroidPinnedNoteNotifications(
    private val context: Context,
    private val noteDao: NoteDao
) : PinnedNoteNotifications {

    private val preferences = context.getSharedPreferences(PREFERENCES_FILE_NAME, Context.MODE_PRIVATE)
    private val notificationManager = context.getSystemService(NotificationManager::class.java)
    private val keeperScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _pinnedNoteIds = MutableStateFlow(
        preferences.getStringSet(PINNED_NOTE_IDS_KEY, null).orEmpty().toSet()
    )
    override val pinnedNoteIds: StateFlow<Set<String>> = _pinnedNoteIds.asStateFlow()

    init {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_pinned_notes),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    override fun pin(noteId: String, title: String) {
        savePinnedNoteIds(_pinnedNoteIds.updateAndGet { pinnedIds -> pinnedIds + noteId })
        showNotification(noteId, title)
    }

    override fun unpin(noteId: String) {
        savePinnedNoteIds(_pinnedNoteIds.updateAndGet { pinnedIds -> pinnedIds - noteId })
        notificationManager.cancel(noteId, NOTIFICATION_ID)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun startKeepingNotificationsUpToDate() {
        keeperScope.launch {
            try {
                _pinnedNoteIds
                    .flatMapLatest { pinnedIds ->
                        if (pinnedIds.isEmpty()) {
                            flowOf(emptyMap())
                        } else {
                            noteDao.observeNotesByIds(pinnedIds.toList()).map { notes -> titleOfEachPinnedNoteOrNullIfGone(pinnedIds, notes) }
                        }
                    }
                    .distinctUntilChanged()
                    .collect(::showPinnedNotesAndUnpinGoneOnes)
            } catch (cause: Exception) {
                Log.e(TAG, "Stopped keeping pinned note notifications up to date", cause)
            }
        }
    }

    suspend fun showAllPinnedNotes() {
        val pinnedIds = _pinnedNoteIds.value
        if (pinnedIds.isEmpty()) return
        val notes = try {
            withContext(Dispatchers.IO) { noteDao.getNotesByIds(pinnedIds.toList()) }
        } catch (cause: Exception) {
            Log.e(TAG, "Could not load pinned notes to show them", cause)
            return
        }
        showPinnedNotesAndUnpinGoneOnes(titleOfEachPinnedNoteOrNullIfGone(pinnedIds, notes))
    }

    private fun titleOfEachPinnedNoteOrNullIfGone(pinnedIds: Set<String>, notes: List<NoteMetadataEntity>): Map<String, String?> {
        val titlesOfNotesOutsideTrash = notes.filter { note -> note.trashedAt == null }.associate { note -> note.noteId to note.title }
        return pinnedIds.associateWith { noteId -> titlesOfNotesOutsideTrash[noteId] }
    }

    private fun showPinnedNotesAndUnpinGoneOnes(titlesByNoteId: Map<String, String?>) {
        titlesByNoteId
            .filterKeys { noteId -> noteId in _pinnedNoteIds.value }
            .forEach { (noteId, title) -> if (title == null) unpin(noteId) else showNotification(noteId, title) }
    }

    private fun savePinnedNoteIds(pinnedIds: Set<String>) {
        preferences.edit { putStringSet(PINNED_NOTE_IDS_KEY, pinnedIds) }
    }

    private fun showNotification(noteId: String, title: String) {
        val lockscreenVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_pinned_note))
            .setShowWhen(false)
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title.ifBlank { context.getString(R.string.notification_untitled_note) })
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(lockscreenVersion)
            .setContentIntent(openNoteIntent(noteId))
            .setDeleteIntent(receiverIntent(noteId, showPinnedNotesAgainAction))
            .addAction(0, context.getString(R.string.notification_unpin), receiverIntent(noteId, unpinNoteAction))
            .setOngoing(true)
            .setSilent(true)
            .setShowWhen(false)
            .build()

        notificationManager.notify(noteId, NOTIFICATION_ID, notification)
    }

    private fun openNoteIntent(noteId: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setData("emberr://note/$noteId".toUri())
            .putExtra(widgetNoteIdExtra, noteId)
            .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun receiverIntent(noteId: String, action: String): PendingIntent {
        val intent = Intent(context, PinnedNoteNotificationReceiver::class.java)
            .setAction(action)
            .setData("$pinnedNoteUriScheme:$noteId".toUri())
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    private companion object {
        const val TAG = "EmberrPinnedNotes"
        const val PREFERENCES_FILE_NAME = "pinned_note_notifications"
        const val PINNED_NOTE_IDS_KEY = "pinned_note_ids"
        const val CHANNEL_ID = "emberr_pinned_notes"
        const val NOTIFICATION_ID = 1
    }
}
