package com.emberr.presentation.shared.components.buttons

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.emberr.domain.pinnednotes.PinnedNoteNotifications
import com.emberr.domain.util.system.AppPermission
import com.emberr.domain.util.system.rememberAppPermissionCoordinator
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_pin_notification
import emberr.shared.generated.resources.note_unpin_notification
import emberr.shared.generated.resources.pin_tack
import emberr.shared.generated.resources.pin_tack_filled
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

class NotificationPin(val isPinned: Boolean, val toggle: () -> Unit)

@Composable
fun notificationPinFor(noteId: String, noteTitle: String): NotificationPin {
    val pinnedNoteNotifications = koinInject<PinnedNoteNotifications>()
    val pinnedNoteIds by pinnedNoteNotifications.pinnedNoteIds.collectAsState()
    val permissionCoordinator = rememberAppPermissionCoordinator()
    val isPinned = noteId in pinnedNoteIds
    return NotificationPin(isPinned) {
        when {
            isPinned -> pinnedNoteNotifications.unpin(noteId)
            !permissionCoordinator.isGranted(AppPermission.Notifications) ->
                permissionCoordinator.request(AppPermission.Notifications)
            else -> pinnedNoteNotifications.pin(noteId, noteTitle)
        }
    }
}

@Composable
fun NotificationPinMenuOption(notificationPin: NotificationPin, onClick: () -> Unit) {
    EmberrMobileMenuOption(
        label = stringResource(if (notificationPin.isPinned) Res.string.note_unpin_notification else Res.string.note_pin_notification),
        icon = { EmberrMenuIcon(if (notificationPin.isPinned) Res.drawable.pin_tack_filled else Res.drawable.pin_tack) },
        onClick = onClick
    )
}
