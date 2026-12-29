// The reminder notification that slides into a What's New preview.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.components.visuals.emberrSoftBorderColor
import com.emberr.presentation.whatsnew.shared.UpdatePreviewStatusBarHeight
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.emberr_logo
import emberr.shared.generated.resources.notifications_done
import emberr.shared.generated.resources.notifications_snooze
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SLIDE_IN_MILLIS = 320
private const val SLIDE_OUT_MILLIS = 220
private const val TEXT_ALPHA = 0.7f
private val CardShape = RoundedCornerShape(24.dp)
private val CardEdgeGap = 8.dp
private val CardMaxWidth = 380.dp
private val CardPadding = 14.dp
private val AppIconSize = 36.dp
private val AppLogoSize = 20.dp
private val AppIconGap = 12.dp
private val ButtonsTopGap = 12.dp
private val ButtonGap = 24.dp

/** Slides the notification in from the top: the note's title, the to-do, and the Done and Snooze buttons where the system shows them. */
@Composable
internal fun BoxScope.ReminderNotification(
    isShown: Boolean,
    title: String,
    text: String,
    hasButtons: Boolean,
    doneButtonModifier: Modifier
) {
    AnimatedVisibility(
        visible = isShown,
        enter = slideInVertically(tween(SLIDE_IN_MILLIS)) { fullHeight -> -fullHeight } + fadeIn(tween(SLIDE_IN_MILLIS)),
        exit = slideOutVertically(tween(SLIDE_OUT_MILLIS)) { fullHeight -> -fullHeight } + fadeOut(tween(SLIDE_OUT_MILLIS)),
        modifier = Modifier.align(Alignment.TopCenter).padding(top = UpdatePreviewStatusBarHeight).padding(CardEdgeGap)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(AppIconGap),
            modifier = Modifier
                .widthIn(max = CardMaxWidth)
                .fillMaxWidth()
                .customEmberrShadow(CardShape)
                .clip(CardShape)
                .background(MaterialTheme.colorScheme.surface)
                .emberrBorder(CardShape, color = emberrSoftBorderColor)
                .padding(CardPadding)
        ) {
            AppIcon()
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = TEXT_ALPHA)
                )
                if (hasButtons) {
                    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGap), modifier = Modifier.padding(top = ButtonsTopGap)) {
                        NotificationButton(text = stringResource(Res.string.notifications_done), modifier = doneButtonModifier)
                        NotificationButton(text = stringResource(Res.string.notifications_snooze))
                    }
                }
            }
        }
    }
}

/** The app's logo in a circle. */
@Composable
private fun AppIcon() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(AppIconSize).background(MaterialTheme.colorScheme.background, CircleShape)
    ) {
        Icon(
            painter = painterResource(Res.drawable.emberr_logo),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(AppLogoSize)
        )
    }
}

/** One of the notification's buttons, which systems show as plain text. */
@Composable
private fun NotificationButton(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
    )
}
