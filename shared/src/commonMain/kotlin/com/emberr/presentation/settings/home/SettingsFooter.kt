// Shows the Support Us row of social and source code links at the bottom of Settings.
package com.emberr.presentation.settings.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.logo_github_outline
import emberr.shared.generated.resources.logo_reddit_outline
import emberr.shared.generated.resources.logo_x_outline
import emberr.shared.generated.resources.settings_footer_support_us
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private class EmberrSocialLink(val name: String, val icon: DrawableResource, val iconSize: Dp)

internal const val SOURCE_CODE_URL = "https://github.com/emberr-app/Emberr"
private const val X_PROFILE_URL = "https://x.com/emberr_app"
private const val REDDIT_COMMUNITY_URL = "https://www.reddit.com/r/Emberr/s/HLrywiUCkd"

private val XSocialLink = EmberrSocialLink(name = "X", icon = Res.drawable.logo_x_outline, iconSize = 22.dp)
private val SourceCodeSocialLink = EmberrSocialLink(name = "GitHub", icon = Res.drawable.logo_github_outline, iconSize = 24.dp)
private val RedditSocialLink = EmberrSocialLink(name = "Reddit", icon = Res.drawable.logo_reddit_outline, iconSize = 24.dp)

@Composable
internal fun SettingsFooter() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 48.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(Res.string.settings_footer_support_us),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        )
        Spacer(Modifier.height(10.dp))
        SocialLinkIcons(spacing = 12.dp)
    }
}

@Composable
internal fun SettingsSidebarFooter() {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.settings_footer_support_us),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            maxLines = 1,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall),
            modifier = Modifier.padding(start = 12.dp)
        )
        Spacer(Modifier.height(6.dp))
        SocialLinkIcons(spacing = 4.dp, modifier = Modifier.padding(start = 2.dp))
    }
}

/** Lays out the X, GitHub and Reddit icons in a row, each opening its page. */
@Composable
private fun SocialLinkIcons(spacing: Dp, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current

    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        SocialLinkIcon(link = XSocialLink, onClick = { uriHandler.openUri(X_PROFILE_URL) })
        SocialLinkIcon(link = SourceCodeSocialLink, onClick = { uriHandler.openUri(SOURCE_CODE_URL) })
        SocialLinkIcon(link = RedditSocialLink, onClick = { uriHandler.openUri(REDDIT_COMMUNITY_URL) })
    }
}

@Composable
private fun SocialLinkIcon(link: EmberrSocialLink, onClick: () -> Unit) {
    IconTooltip(text = link.name, position = IconTooltipPosition.Above) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = NoRippleIndicationNodeFactory,
                    onClick = onClick
                )
        ) {
            Icon(
                painter = painterResource(link.icon),
                contentDescription = link.name,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(link.iconSize)
            )
        }
    }
}
