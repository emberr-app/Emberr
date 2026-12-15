package com.emberr.presentation.settings.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenuOption
import com.emberr.presentation.shared.components.menus.EmberrMenuIcon
import com.emberr.presentation.shared.components.menus.EmberrMobileMenu
import com.emberr.presentation.shared.components.menus.EmberrMobileMenuOption
import com.emberr.presentation.shared.components.menus.MobileMenuAnchor
import com.emberr.presentation.shared.components.menus.MobileMenuPlacement
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.logo_gitlab_outline
import emberr.shared.generated.resources.settings_source_code_github_flagged
import org.jetbrains.compose.resources.stringResource

private const val GITLAB_MIRROR_URL = "https://gitlab.com/emberr-app/Emberr"
private val DesktopMenuWidth = 280.dp
private val DesktopNoticeHorizontalPadding = 20.dp
private val MobileNoticeHorizontalPadding = 14.dp
private val NoticeVerticalPadding = 10.dp

@Composable
internal fun SourceCodeMenuBox(
    mobilePlacement: MobileMenuPlacement,
    modifier: Modifier = Modifier,
    content: @Composable (openMenu: () -> Unit) -> Unit
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    val menuAnchor = rememberMobileMenuAnchor()

    Box(modifier = modifier.mobileMenuArea(menuAnchor).mobileMenuTrigger(menuAnchor)) {
        content { isMenuOpen = true }
        SourceCodeMenu(anchor = menuAnchor, mobilePlacement = mobilePlacement, expanded = isMenuOpen, onDismiss = { isMenuOpen = false })
    }
}

@Composable
private fun SourceCodeMenu(anchor: MobileMenuAnchor, mobilePlacement: MobileMenuPlacement, expanded: Boolean, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val openGitLabMirror = {
        onDismiss()
        uriHandler.openUri(GITLAB_MIRROR_URL)
    }
    val gitLabIcon: @Composable () -> Unit = { EmberrMenuIcon(icon = Res.drawable.logo_gitlab_outline) }

    if (isDesktopPlatform) {
        EmberrDesktopMenu(expanded = expanded, onDismissRequest = onDismiss, modifier = Modifier.width(DesktopMenuWidth)) {
            GitHubFlaggedNotice(horizontalPadding = DesktopNoticeHorizontalPadding)
            EmberrDesktopMenuOption(label = "GitLab", icon = gitLabIcon, onClick = openGitLabMirror)
        }
    } else {
        EmberrMobileMenu(anchor = anchor, expanded = expanded, onDismissRequest = onDismiss, placement = mobilePlacement) {
            GitHubFlaggedNotice(horizontalPadding = MobileNoticeHorizontalPadding)
            EmberrMobileMenuOption(label = "GitLab", icon = gitLabIcon, onClick = openGitLabMirror)
        }
    }
}

@Composable
private fun GitHubFlaggedNotice(horizontalPadding: Dp) {
    Text(
        text = stringResource(Res.string.settings_source_code_github_flagged),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        modifier = Modifier.padding(horizontal = horizontalPadding, vertical = NoticeVerticalPadding)
    )
}
