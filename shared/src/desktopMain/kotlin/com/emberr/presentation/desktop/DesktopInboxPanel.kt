// Inbox panel that slides in from the left over the right panes on desktop.
package com.emberr.presentation.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.emberr.domain.inbox.InboxSyncStatus
import com.emberr.presentation.inbox.InboxScreen
import com.emberr.presentation.shared.components.dialogs.OverlayDimAlpha
import com.emberr.presentation.settings.home.SettingsSubPage
import com.emberr.presentation.shared.components.visuals.drawEdgesInside
import com.emberr.presentation.shared.components.visuals.emberrBorderColor
import com.emberr.presentation.shared.components.visuals.emberrBorderWidth
import com.emberr.presentation.shared.components.visuals.wholePixelLineWidth

private val INBOX_PANEL_WIDTH = 420.dp
private const val INBOX_PANEL_SLIDE_MILLIS = 220

@Composable
internal fun BoxScope.DesktopInboxPanel(
    isOpen: Boolean,
    onClose: () -> Unit,
    navigation: DesktopNavigationState
) {
    val dimAlpha by animateFloatAsState(
        targetValue = if (isOpen) OverlayDimAlpha else 0f,
        animationSpec = tween(INBOX_PANEL_SLIDE_MILLIS)
    )
    Box(Modifier.matchParentSize().clipToBounds()) {
        if (dimAlpha > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = dimAlpha))
                    .pointerInput(isOpen) { if (isOpen) detectTapGestures { onClose() } }
            )
        }
        AnimatedVisibility(
            visible = isOpen,
            enter = slideInHorizontally(tween(INBOX_PANEL_SLIDE_MILLIS, easing = FastOutSlowInEasing)) { panelWidth -> -panelWidth },
            exit = slideOutHorizontally(tween(INBOX_PANEL_SLIDE_MILLIS, easing = FastOutSlowInEasing)) { panelWidth -> -panelWidth },
            modifier = Modifier.align(Alignment.CenterStart).fillMaxHeight()
        ) {
            val focusRequester = remember { FocusRequester() }
            val borderColor = emberrBorderColor
            val borderWidth = emberrBorderWidth
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            Box(
                Modifier
                    .width(INBOX_PANEL_WIDTH)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.background)
                    .drawWithContent {
                        drawContent()
                        drawEdgesInside(borderColor, wholePixelLineWidth(borderWidth), right = true)
                    }
                    .focusRequester(focusRequester)
                    .focusable()
                    .onPreviewKeyEvent { event ->
                        val isEscapePressed = event.type == KeyEventType.KeyDown && event.key == Key.Escape
                        if (isEscapePressed) onClose()
                        isEscapePressed
                    }
            ) {
                InboxScreen(
                    onNavigateBack = onClose,
                    onOpenSyncSettings = { status ->
                        onClose()
                        navigation.openSettings(syncSettingsPageFor(status))
                    },
                    isSidePanel = true
                )
            }
        }
    }
}

/** Settings page that holds the sync shown in the inbox; null is the Settings home page, where LAN sync lives. */
private fun syncSettingsPageFor(status: InboxSyncStatus): SettingsSubPage? = when (status) {
    is InboxSyncStatus.OfLanSync -> null
    is InboxSyncStatus.OfSelfHost -> SettingsSubPage.SELF_HOST
}
