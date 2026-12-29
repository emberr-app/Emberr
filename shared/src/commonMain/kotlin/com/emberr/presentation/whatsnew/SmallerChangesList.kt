// The last What's New page: the smaller changes, with the one about updating every device on top.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.emberr.domain.update.LATEST_RELEASE_PAGE_URL
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.calendar_default_reminders
import emberr.shared.generated.resources.check_square
import emberr.shared.generated.resources.clock_circle
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.upload2
import emberr.shared.generated.resources.whatsnew_others_default_reminders
import emberr.shared.generated.resources.whatsnew_others_heading
import emberr.shared.generated.resources.whatsnew_others_small_fixes
import emberr.shared.generated.resources.whatsnew_others_upload
import emberr.shared.generated.resources.whatsnew_others_upload_heading
import emberr.shared.generated.resources.whatsnew_update_devices_description
import emberr.shared.generated.resources.whatsnew_update_devices_heading
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val GLASS_CARD_ALPHA = 0.6f
private const val CARD_DESCRIPTION_ALPHA = 0.7f
private val ListMaxWidth = 440.dp
private val HeadingToCardsGap = 12.dp
private val CardGap = 8.dp
private val CardShape = RoundedCornerShape(16.dp)
private val CardPadding = 14.dp
private val CardIconSize = 20.dp
private val CardIconGap = 12.dp
private val CardLinesGap = 2.dp
private val LinkVerticalPadding = 4.dp

/** One smaller change: its icon, its name, and what it does unless the name says it all. */
private class SmallerChange(val icon: DrawableResource, val heading: StringResource, val description: StringResource? = null)

private val SmallerChanges = listOf(
    SmallerChange(Res.drawable.upload2, Res.string.whatsnew_others_upload_heading, Res.string.whatsnew_others_upload),
    SmallerChange(Res.drawable.clock_circle, Res.string.calendar_default_reminders, Res.string.whatsnew_others_default_reminders),
    SmallerChange(Res.drawable.check_square, Res.string.whatsnew_others_small_fixes)
)

/** Lists the smaller changes under their heading. */
@Composable
internal fun SmallerChangesList(isWide: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CardGap),
        modifier = Modifier.widthIn(max = ListMaxWidth).fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(bottom = HeadingToCardsGap)) {
            HeadingText(
                text = stringResource(Res.string.whatsnew_others_heading),
                fontSize = if (isWide) WideHeadingSize else NarrowHeadingSize,
                textAlign = TextAlign.Center
            )
        }
        UpdateDevicesCard()
        SmallerChanges.forEach { change -> SmallerChangeCard(change) }
    }
}

/** The solid card that asks to update every device, with where to get the update. */
@Composable
private fun UpdateDevicesCard() {
    val uriHandler = LocalUriHandler.current
    ChangeCard(
        icon = Res.drawable.refresh_cw,
        heading = stringResource(Res.string.whatsnew_update_devices_heading),
        description = stringResource(Res.string.whatsnew_update_devices_description),
        isSolid = true
    ) {
        Text(
            text = LATEST_RELEASE_PAGE_URL.removePrefix("https://"),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier
                .clickable { uriHandler.openUri(LATEST_RELEASE_PAGE_URL) }
                .padding(vertical = LinkVerticalPadding)
        )
    }
}

/** A see-through card with one smaller change. */
@Composable
private fun SmallerChangeCard(change: SmallerChange) {
    ChangeCard(
        icon = change.icon,
        heading = stringResource(change.heading),
        description = change.description?.let { description -> stringResource(description) },
        isSolid = false
    )
}

/** A rounded card with an icon beside its text. */
@Composable
private fun ChangeCard(
    icon: DrawableResource,
    heading: String,
    description: String?,
    isSolid: Boolean,
    extraLine: @Composable () -> Unit = {}
) {
    val cardColor = MaterialTheme.colorScheme.background.copy(alpha = if (isSolid) 1f else GLASS_CARD_ALPHA)
    Row(
        verticalAlignment = if (description == null) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(CardIconGap),
        modifier = Modifier.fillMaxWidth().background(cardColor, CardShape).padding(CardPadding)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(CardIconSize)
        )
        Column(verticalArrangement = Arrangement.spacedBy(CardLinesGap)) {
            Text(
                text = heading,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = CARD_DESCRIPTION_ALPHA)
                )
            }
            extraLine()
        }
    }
}
