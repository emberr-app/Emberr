// The scrolling areas that hold an open settings page: a list on phones, a centered pane on desktop.
package com.emberr.presentation.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.layout.EmberrVerticalScrollbar
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_back
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.home.SettingsSubPage

private val SettingsPaneMaxWidth = 760.dp
private val SettingsDesktopPageStartPadding = 56.dp
private val SettingsDesktopPageEndPadding = 64.dp
private const val SUB_PAGE_FADE_MILLIS = 150

/** The side space that keeps a settings page at its widest width on desktop. */
internal fun desktopSettingsSidePadding(availableWidth: Dp): Dp =
    if (isDesktopPlatform) ((availableWidth - SettingsPaneMaxWidth) / 2).coerceAtLeast(0.dp) else 0.dp

/** A scrolling list of settings cards below the top bar. */
@Composable
internal fun MobileSettingsList(
    listState: LazyListState,
    contentTopPadding: Dp,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(top = contentTopPadding, bottom = contentBottomPadding)
    ) {
        item { Column(modifier = Modifier.fillMaxWidth()) { content() } }
    }
}

/** The open settings page or sub-page on desktop, fading when it changes. */
@Composable
internal fun DesktopSettingsPagePane(
    subPage: SettingsSubPage?,
    onSubPageChange: (SettingsSubPage?) -> Unit,
    subPageContent: @Composable (SettingsSubPage) -> Unit,
    pageScrollState: ScrollState,
    contentTopPadding: Dp,
    modifier: Modifier = Modifier,
    isAlignedToStart: Boolean = false,
    pageContent: @Composable () -> Unit
) {
    val pageSidePadding = if (isAlignedToStart) {
        PaddingValues(start = SettingsDesktopPageStartPadding, end = SettingsDesktopPageEndPadding)
    } else {
        PaddingValues()
    }

    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            fadeIn(tween(SUB_PAGE_FADE_MILLIS)) togetherWith fadeOut(tween(SUB_PAGE_FADE_MILLIS))
        },
        modifier = modifier
    ) { shownSubPage ->
        if (shownSubPage == null) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(pageScrollState)
                        .padding(pageSidePadding),
                    horizontalAlignment = if (isAlignedToStart) Alignment.Start else Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = SettingsPaneMaxWidth)
                            .fillMaxWidth()
                            .padding(top = contentTopPadding, bottom = 48.dp)
                    ) {
                        pageContent()
                    }
                }

                EmberrVerticalScrollbar(
                    scrollState = pageScrollState,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(top = contentTopPadding + 8.dp, bottom = 8.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize().padding(top = contentTopPadding).padding(pageSidePadding),
                contentAlignment = if (isAlignedToStart) Alignment.TopStart else Alignment.TopCenter
            ) {
                Column(modifier = Modifier.widthIn(max = SettingsPaneMaxWidth).fillMaxSize()) {
                    val hasOwnBackButton = shownSubPage == SettingsSubPage.EMBERR_CLOUD
                    if (!hasOwnBackButton) {
                        SettingsSubPageBackButton(onClick = { onSubPageChange(shownSubPage.parentPage) })
                    }
                    Box(modifier = Modifier.weight(1f)) { subPageContent(shownSubPage) }
                }
            }
        }
    }
}

/** The back button above a desktop sub-page. */
@Composable
private fun SettingsSubPageBackButton(onClick: () -> Unit) {
    Box(modifier = Modifier.padding(start = 16.dp, top = 20.dp)) {
        TopBarIconButton(
            icon = painterResource(Res.drawable.chevron_left),
            contentDescription = stringResource(Res.string.common_back),
            bgColor = Color.Transparent,
            tint = MaterialTheme.colorScheme.primary,
            size = TopHeaderBarButtonSize,
            tooltip = stringResource(Res.string.common_back),
            onClick = onClick
        )
    }
}
