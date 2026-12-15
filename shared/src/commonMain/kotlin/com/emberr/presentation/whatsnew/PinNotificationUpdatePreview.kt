package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.editor_unpin
import emberr.shared.generated.resources.emberr_logo
import emberr.shared.generated.resources.pin_tack_filled
import emberr.shared.generated.resources.whatsnew_preview_pin_app_name
import emberr.shared.generated.resources.whatsnew_preview_pin_note_line_1
import emberr.shared.generated.resources.whatsnew_preview_pin_note_line_2
import emberr.shared.generated.resources.whatsnew_preview_pin_note_line_3
import emberr.shared.generated.resources.whatsnew_preview_pin_note_title
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private const val NOTIFICATION_SHADE_SCRIM_ALPHA = 0.32f
private val NotificationCardShape = RoundedCornerShape(20.dp)

private class NotificationCardPosition {
    var coordinates: LayoutCoordinates? = null
}

@Composable
internal fun PinNotificationUpdatePreview() {
    val noteOptions = remember { NoteOptionsPreviewState() }
    val notificationCardPosition = remember { NotificationCardPosition() }
    var isNotificationShown by remember { mutableStateOf(false) }
    var isNotificationPressed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            noteOptions.reset()
            isNotificationShown = false
            isNotificationPressed = false
            delay(1000.milliseconds)
            noteOptions.placeFingerOn(noteOptions.optionsButtonCoordinates)
            delay(250.milliseconds)
            noteOptions.isFingerPressed = true
            delay(160.milliseconds)
            noteOptions.isFingerPressed = false
            noteOptions.isMenuShown = true
            delay(500.milliseconds)
            noteOptions.moveFingerTo(NoteOptionsPreviewOption.PinNotification, durationMillis = 650)
            delay(200.milliseconds)
            noteOptions.isFingerPressed = true
            delay(260.milliseconds)
            noteOptions.isFingerPressed = false
            noteOptions.isMenuShown = false
            noteOptions.isFingerShown = false
            delay(700.milliseconds)
            isNotificationShown = true
            delay(1500.milliseconds)
            noteOptions.placeFingerOn(notificationCardPosition.coordinates)
            delay(250.milliseconds)
            noteOptions.isFingerPressed = true
            isNotificationPressed = true
            delay(220.milliseconds)
            noteOptions.isFingerPressed = false
            isNotificationPressed = false
            isNotificationShown = false
            noteOptions.isFingerShown = false
            delay(2200.milliseconds)
        }
    }

    val noteTitle = stringResource(Res.string.whatsnew_preview_pin_note_title)
    val noteLines = listOf(
        stringResource(Res.string.whatsnew_preview_pin_note_line_1),
        stringResource(Res.string.whatsnew_preview_pin_note_line_2),
        stringResource(Res.string.whatsnew_preview_pin_note_line_3)
    )

    UpdatePreviewFrame {
        NoteOptionsPreviewScene(
            state = noteOptions,
            noteTitle = noteTitle,
            noteLines = noteLines
        ) {
            AnimatedVisibility(
                visible = isNotificationShown,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(220))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = NOTIFICATION_SHADE_SCRIM_ALPHA))
                )
            }
            AnimatedVisibility(
                visible = isNotificationShown,
                enter = slideInVertically(tween(320)) { fullHeight -> -fullHeight } + fadeIn(tween(320)),
                exit = slideOutVertically(tween(260)) { fullHeight -> -fullHeight } + fadeOut(tween(260)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                PinnedNoteNotificationCard(
                    noteTitle = noteTitle,
                    isPressed = isNotificationPressed,
                    modifier = Modifier.onGloballyPositioned { notificationCardPosition.coordinates = it }
                )
            }
        }
    }
}

@Composable
private fun PinnedNoteNotificationCard(
    noteTitle: String,
    isPressed: Boolean,
    modifier: Modifier = Modifier
) {
    val pressedShade by animateColorAsState(
        targetValue = if (isPressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(150),
        label = "notification_card_pressed"
    )

    Column(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .fillMaxWidth()
            .customEmberrShadow(NotificationCardShape)
            .clip(NotificationCardShape)
            .background(MaterialTheme.colorScheme.surface)
            .emberrBorder(NotificationCardShape)
            .background(pressedShade)
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(Res.drawable.emberr_logo),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(Res.string.whatsnew_preview_pin_app_name),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(Res.drawable.pin_tack_filled),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.size(12.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = noteTitle,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(Res.string.editor_unpin),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall)
        )
    }
}
