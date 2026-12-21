// The Donate settings page, centered: a short thank-you and one card each for GitHub Sponsors and Ko-fi.
package com.emberr.presentation.settings.donate

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.emberr.presentation.settings.components.SettingsCardCornerRadius
import com.emberr.presentation.settings.components.SettingsGroupSidePadding
import com.emberr.presentation.settings.components.SettingsGroupTopPadding
import com.emberr.presentation.settings.components.settingsCardColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_donate_github_description
import emberr.shared.generated.resources.settings_donate_github_link
import emberr.shared.generated.resources.settings_donate_github_name
import emberr.shared.generated.resources.settings_donate_intro
import emberr.shared.generated.resources.settings_donate_kofi_description
import emberr.shared.generated.resources.settings_donate_kofi_link
import emberr.shared.generated.resources.settings_donate_kofi_name
import emberr.shared.generated.resources.settings_donate_unavailable
import emberr.shared.generated.resources.square_arrow_out_up_right
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val GITHUB_SPONSORS_URL = "https://github.com/sponsors/emberr-app"
private const val KOFI_URL = "https://ko-fi.com/emberrapp"
private const val SECONDARY_TEXT_ALPHA = 0.6f
private const val UNAVAILABLE_CARD_ALPHA = 0.38f

private val DonateCardsSideBySideMinWidth = 560.dp
private val DonateCardGap = 12.dp
private val DonateCardPadding = 16.dp
private val DonateCardNameGap = 4.dp
private val DonateCardLinkTopGap = 16.dp
private val DonateLinkIconGap = 8.dp
private val DonateLinkIconSize = 16.dp

/** One way to donate: its name, a line about it, the page its card opens, and whether it takes donations yet. */
private class DonateOption(
    val nameResource: StringResource,
    val descriptionResource: StringResource,
    val linkLabelResource: StringResource,
    val url: String,
    val isAvailable: Boolean
)

private val DonateOptions = listOf(
    DonateOption(
        nameResource = Res.string.settings_donate_github_name,
        descriptionResource = Res.string.settings_donate_github_description,
        linkLabelResource = Res.string.settings_donate_github_link,
        url = GITHUB_SPONSORS_URL,
        isAvailable = false
    ),
    DonateOption(
        nameResource = Res.string.settings_donate_kofi_name,
        descriptionResource = Res.string.settings_donate_kofi_description,
        linkLabelResource = Res.string.settings_donate_kofi_link,
        url = KOFI_URL,
        isAvailable = true
    )
)

/** The centered Donate page: the thank-you text, then the donate cards side by side when there is room, else stacked. */
@Composable
internal fun DonateSettingsSection() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = SettingsGroupSidePadding, top = SettingsGroupTopPadding, end = SettingsGroupSidePadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.settings_donate_intro),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(SettingsGroupTopPadding))
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= DonateCardsSideBySideMinWidth) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(DonateCardGap),
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)
                ) {
                    DonateOptions.forEach { option ->
                        DonateCard(option = option, modifier = Modifier.weight(1f).fillMaxHeight())
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(DonateCardGap)) {
                    DonateOptions.forEach { option ->
                        DonateCard(option = option, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

/** One donate card with its text centered and its link label at the bottom; an unavailable card is grayed out, can't be tapped and says so instead. */
@Composable
private fun DonateCard(option: DonateOption, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current

    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .alpha(if (option.isAvailable) 1f else UNAVAILABLE_CARD_ALPHA)
            .clip(RoundedCornerShape(SettingsCardCornerRadius))
            .background(settingsCardColor())
            .clickable(enabled = option.isAvailable) { uriHandler.openUri(option.url) }
            .padding(DonateCardPadding)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(option.nameResource),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(DonateCardNameGap))
            Text(
                text = stringResource(option.descriptionResource),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = SECONDARY_TEXT_ALPHA),
                textAlign = TextAlign.Center
            )
        }
        if (option.isAvailable) {
            DonateCardLink(option)
        } else {
            Text(
                text = stringResource(Res.string.settings_donate_unavailable),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = DonateCardLinkTopGap)
            )
        }
    }
}

/** The link label at the bottom of a donate card, with the opens-in-browser icon after it. */
@Composable
private fun DonateCardLink(option: DonateOption) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = DonateCardLinkTopGap)
    ) {
        Text(
            text = stringResource(option.linkLabelResource),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(DonateLinkIconGap))
        Icon(
            painter = painterResource(Res.drawable.square_arrow_out_up_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(DonateLinkIconSize)
        )
    }
}
