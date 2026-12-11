package com.emberr.domain.pinnednotes

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject

private const val quickBootPoweredOnAction = "android.intent.action.QUICKBOOT_POWERON"

class PinnedNoteNotificationReceiver : BroadcastReceiver(), KoinComponent {

    private val pinnedNoteNotifications: AndroidPinnedNoteNotifications by inject()

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            unpinNoteAction -> unpinNoteFrom(intent)
            showPinnedNotesAgainAction,
            Intent.ACTION_BOOT_COMPLETED,
            quickBootPoweredOnAction,
            Intent.ACTION_MY_PACKAGE_REPLACED -> showAllPinnedNotesInBackground()
        }
    }

    private fun unpinNoteFrom(intent: Intent) {
        val noteId = intent.data?.schemeSpecificPart?.takeIf { it.isNotBlank() } ?: return
        pinnedNoteNotifications.unpin(noteId)
    }

    private fun showAllPinnedNotesInBackground() {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                pinnedNoteNotifications.showAllPinnedNotes()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
