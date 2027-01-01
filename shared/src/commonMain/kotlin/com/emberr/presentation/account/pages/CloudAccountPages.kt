// The signed-in account pages: the header with the page title, and the open page below it.
package com.emberr.presentation.account.pages

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.components.SettingsGroupSidePadding
import com.emberr.presentation.settings.components.SettingsGroupTitleStartPadding
import com.emberr.presentation.settings.desktopSettingsSidePadding
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudAccountStep
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.layout.EmberrTopHeaderBar
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.layout.topHeaderBarPadding
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.cloud_account
import emberr.shared.generated.resources.cloud_change_email
import emberr.shared.generated.resources.cloud_change_password
import emberr.shared.generated.resources.cloud_delete_account
import emberr.shared.generated.resources.cloud_devices
import emberr.shared.generated.resources.cloud_recovery_words
import emberr.shared.generated.resources.cloud_sync
import emberr.shared.generated.resources.common_back
import emberr.shared.generated.resources.settings_group_security
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val PAGE_SLIDE_MILLIS = 300
private const val PAGE_FADE_MILLIS = 150
private val PageHeadingStartPadding = SettingsGroupSidePadding + SettingsGroupTitleStartPadding

/** Shows the page of the current step below its title. */
@Composable
internal fun CloudAccountPages(
    state: CloudAccountScreenState,
    viewModel: CloudAccountViewModel,
    showTopBar: Boolean,
    onNavigateBack: () -> Unit
) {
    val hazeState = remember { HazeState() }
    var topBarHeightPx by remember { mutableFloatStateOf(0f) }
    val topBarHeight = with(LocalDensity.current) { topBarHeightPx.toDp() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        val sidePadding = desktopSettingsSidePadding(maxWidth)

        AnimatedContent(
            targetState = state.step,
            transitionSpec = { pageTransition(isGoingDeeper = targetState.depth() > initialState.depth()) },
            label = "account-page"
        ) { shownStep ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(
                    start = sidePadding,
                    top = topBarHeight + 8.dp,
                    end = sidePadding,
                    bottom = 48.dp
                )
            ) {
                if (!showTopBar) {
                    item { PageHeading(step = shownStep, onBack = viewModel::goBack) }
                }
                item { AccountPage(step = shownStep, state = state, viewModel = viewModel) }
            }
        }

        if (showTopBar) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .zIndex(1f)
                    .onGloballyPositioned { topBar -> topBarHeightPx = topBar.size.height.toFloat() }
            ) {
                EmberrTopHeaderBar(
                    title = stringResource(pageTitleOf(state.step)),
                    hazeState = hazeState,
                    contentPadding = topHeaderBarPadding(bottom = 16.dp),
                    backTooltip = stringResource(Res.string.common_back),
                    onBackClick = { if (state.canGoBack) viewModel.goBack() else onNavigateBack() }
                )
            }
        }
    }
}

/** Picks the content of a page. */
@Composable
private fun AccountPage(step: CloudAccountStep, state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    when (step) {
        CloudAccountStep.SIGNED_IN -> AccountOverviewPage(state, viewModel)
        CloudAccountStep.SYNC -> AccountSyncPage(state, viewModel)
        CloudAccountStep.DEVICES -> AccountDevicesPage(state, viewModel)
        CloudAccountStep.SECURITY -> AccountSecurityPage(state, viewModel)
        CloudAccountStep.CHANGE_PASSWORD -> ChangePasswordPage(state, viewModel)
        CloudAccountStep.CHANGE_PASSWORD_CODE -> ChangePasswordCodePage(state, viewModel)
        CloudAccountStep.CHANGE_EMAIL -> ChangeEmailPage(state, viewModel)
        CloudAccountStep.CHANGE_EMAIL_CODE -> ChangeEmailCodePage(state, viewModel)
        CloudAccountStep.RECOVERY_WORDS_PASSWORD -> RecoveryWordsPasswordPage(state, viewModel)
        CloudAccountStep.SHOW_RECOVERY_WORDS -> ShowRecoveryWordsPage(state, viewModel)
        CloudAccountStep.DELETE_ACCOUNT -> DeleteAccountPage(state, viewModel)
        CloudAccountStep.LOADING,
        CloudAccountStep.WELCOME,
        CloudAccountStep.SIGN_UP_EMAIL,
        CloudAccountStep.SIGN_UP_DETAILS,
        CloudAccountStep.SIGN_UP_RECOVERY_WORDS,
        CloudAccountStep.LOG_IN,
        CloudAccountStep.RECOVERY_EMAIL,
        CloudAccountStep.RECOVERY_WORDS,
        CloudAccountStep.RECOVERY_NEW_PASSWORD -> Unit
    }
}

/** The title inside the page, with a back button on the pages below the overview. */
@Composable
private fun PageHeading(step: CloudAccountStep, onBack: () -> Unit) {
    val isOverview = step == CloudAccountStep.SIGNED_IN

    Row(
        modifier = Modifier.padding(start = if (isOverview) PageHeadingStartPadding else SettingsGroupSidePadding, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isOverview) {
            TopBarIconButton(
                icon = painterResource(Res.drawable.chevron_left),
                contentDescription = stringResource(Res.string.common_back),
                bgColor = Color.Transparent,
                tint = MaterialTheme.colorScheme.primary,
                size = TopHeaderBarButtonSize,
                tooltip = stringResource(Res.string.common_back),
                onClick = onBack
            )
        }
        Text(
            text = stringResource(pageTitleOf(step)),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(start = if (isOverview) 0.dp else 12.dp)
        )
    }
}

/** The title of each page. */
private fun pageTitleOf(step: CloudAccountStep): StringResource = when (step) {
    CloudAccountStep.SYNC -> Res.string.cloud_sync
    CloudAccountStep.DEVICES -> Res.string.cloud_devices
    CloudAccountStep.SECURITY -> Res.string.settings_group_security
    CloudAccountStep.CHANGE_PASSWORD, CloudAccountStep.CHANGE_PASSWORD_CODE -> Res.string.cloud_change_password
    CloudAccountStep.CHANGE_EMAIL, CloudAccountStep.CHANGE_EMAIL_CODE -> Res.string.cloud_change_email
    CloudAccountStep.RECOVERY_WORDS_PASSWORD, CloudAccountStep.SHOW_RECOVERY_WORDS -> Res.string.cloud_recovery_words
    CloudAccountStep.DELETE_ACCOUNT -> Res.string.cloud_delete_account
    CloudAccountStep.SIGNED_IN,
    CloudAccountStep.LOADING,
    CloudAccountStep.WELCOME,
    CloudAccountStep.SIGN_UP_EMAIL,
    CloudAccountStep.SIGN_UP_DETAILS,
    CloudAccountStep.SIGN_UP_RECOVERY_WORDS,
    CloudAccountStep.LOG_IN,
    CloudAccountStep.RECOVERY_EMAIL,
    CloudAccountStep.RECOVERY_WORDS,
    CloudAccountStep.RECOVERY_NEW_PASSWORD -> Res.string.cloud_account
}

/** How many pages a page is away from the overview. */
private fun CloudAccountStep.depth(): Int = when (this) {
    CloudAccountStep.SIGNED_IN,
    CloudAccountStep.LOADING,
    CloudAccountStep.WELCOME,
    CloudAccountStep.SIGN_UP_EMAIL,
    CloudAccountStep.SIGN_UP_DETAILS,
    CloudAccountStep.SIGN_UP_RECOVERY_WORDS,
    CloudAccountStep.LOG_IN,
    CloudAccountStep.RECOVERY_EMAIL,
    CloudAccountStep.RECOVERY_WORDS,
    CloudAccountStep.RECOVERY_NEW_PASSWORD -> 0
    CloudAccountStep.SYNC, CloudAccountStep.DEVICES, CloudAccountStep.SECURITY -> 1
    CloudAccountStep.CHANGE_PASSWORD_CODE, CloudAccountStep.CHANGE_EMAIL_CODE, CloudAccountStep.SHOW_RECOVERY_WORDS -> 3
    CloudAccountStep.CHANGE_PASSWORD,
    CloudAccountStep.CHANGE_EMAIL,
    CloudAccountStep.RECOVERY_WORDS_PASSWORD,
    CloudAccountStep.DELETE_ACCOUNT -> 2
}

/** Slides the pages sideways on phones, like other screens there, and fades them on desktop. */
private fun pageTransition(isGoingDeeper: Boolean): ContentTransform {
    if (isDesktopPlatform) return fadeIn(tween(PAGE_FADE_MILLIS)) togetherWith fadeOut(tween(PAGE_FADE_MILLIS))
    val direction = if (isGoingDeeper) 1 else -1
    return slideInHorizontally(tween(PAGE_SLIDE_MILLIS)) { pageWidth -> direction * pageWidth } togetherWith
        slideOutHorizontally(tween(PAGE_SLIDE_MILLIS)) { pageWidth -> -direction * pageWidth }
}
