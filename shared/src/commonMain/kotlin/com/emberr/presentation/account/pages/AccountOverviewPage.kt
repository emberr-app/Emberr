// The first account page: who is signed in, the plan, the used storage, and the way to the other pages.
package com.emberr.presentation.account.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.dataside.DataSide
import com.emberr.domain.dataside.DataSideSwitcher
import com.emberr.domain.util.system.isDebugBuild
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsWarningNotice
import com.emberr.presentation.account.CloudAccountScreenState
import com.emberr.presentation.account.CloudAccountViewModel
import com.emberr.presentation.account.ErrorText
import com.emberr.presentation.account.HintText
import com.emberr.presentation.account.PageMessages
import com.emberr.presentation.account.SignOutOfThisDeviceDialog
import com.emberr.presentation.account.asText
import com.emberr.presentation.account.cloudStorageUsedFraction
import com.emberr.presentation.account.cloudStorageUsedText
import com.emberr.presentation.account.summary.AccountAvatar
import com.emberr.presentation.shared.components.buttons.EmberrButtonSecondary
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.cloud_devices
import emberr.shared.generated.resources.cloud_loading_storage_used
import emberr.shared.generated.resources.cloud_sign_out
import emberr.shared.generated.resources.cloud_sign_out_of_this_device
import emberr.shared.generated.resources.cloud_storage
import emberr.shared.generated.resources.cloud_sync
import emberr.shared.generated.resources.cloud_syncing
import emberr.shared.generated.resources.cloud_up_to_date
import emberr.shared.generated.resources.lock
import emberr.shared.generated.resources.settings_group_security
import emberr.shared.generated.resources.tablet
import emberr.shared.generated.resources.transfer_h
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.mp.KoinPlatform

private val PhoneAvatarSize = 88.dp
private val DesktopAvatarSize = 80.dp

/** Shows the profile, the storage and the rows that open the other pages. */
@Composable
internal fun AccountOverviewPage(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    var isConfirmingSignOut by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isDesktopPlatform) {
            DesktopProfile(state = state, onSignOut = { isConfirmingSignOut = true })
        } else {
            PhoneProfile(state = state)
        }
        PageMessages(state = state)
        state.syncProblemMessage?.let { problem -> SettingsWarningNotice(message = problem.asText()) }
        StorageCard(state = state)
        PageRows(state = state, viewModel = viewModel)
        if (!isDesktopPlatform) {
            SettingsGroup(title = null) {
                SettingsActionRow(
                    title = stringResource(Res.string.cloud_sign_out_of_this_device),
                    isEnabled = !state.isWorking,
                    onClick = { isConfirmingSignOut = true }
                )
            }
        }
        if (isDebugBuild) SwitchDataSideButton()
    }

    if (isConfirmingSignOut) {
        SignOutOfThisDeviceDialog(
            onDismiss = { isConfirmingSignOut = false },
            onConfirm = {
                isConfirmingSignOut = false
                viewModel.signOutThisDevice()
            }
        )
    }
}

/** A plain test button for debug builds that opens the other set of data; missing where the app has only one. */
@Composable
private fun SwitchDataSideButton() {
    val switcher = remember { KoinPlatform.getKoin().getOrNull<DataSideSwitcher>() } ?: return
    val title = when (switcher.openSide) {
        DataSide.ON_THIS_DEVICE -> "Debug: open the account's data"
        DataSide.CLOUD_ACCOUNT -> "Debug: open the data on this device"
    }
    SettingsGroup(title = null) {
        SettingsActionRow(title = title, onClick = switcher::requestSwitchToOtherSide)
    }
}

/** The centered profile picture with the email and the plan below it. */
@Composable
private fun PhoneProfile(state: CloudAccountScreenState) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AccountAvatar(email = state.signedInEmail, size = PhoneAvatarSize)
        Spacer(modifier = Modifier.height(16.dp))
        EmailText(email = state.signedInEmail, textAlign = TextAlign.Center)
        PlanPill(planText = state.planText?.asText())
    }
}

/** The profile picture with the email and the plan beside it, and the sign-out button at the end. */
@Composable
private fun DesktopProfile(state: CloudAccountScreenState, onSignOut: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AccountAvatar(email = state.signedInEmail, size = DesktopAvatarSize)
        Spacer(modifier = Modifier.width(20.dp))
        Column(modifier = Modifier.weight(1f)) {
            EmailText(email = state.signedInEmail, textAlign = TextAlign.Start)
            PlanPill(planText = state.planText?.asText())
        }
        Spacer(modifier = Modifier.width(16.dp))
        EmberrButtonSecondary(
            text = stringResource(Res.string.cloud_sign_out),
            onClick = onSignOut,
            enabled = !state.isWorking
        )
    }
}

/** The email of the account, on up to two lines. */
@Composable
private fun EmailText(email: String, textAlign: TextAlign) {
    Text(
        text = email,
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = textAlign,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

/** The plan in a small pill, when there is something to say about it. */
@Composable
private fun PlanPill(planText: String?) {
    if (planText == null) return

    Text(
        text = planText,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
        modifier = Modifier
            .padding(top = 10.dp)
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f), CircleShape)
            .padding(horizontal = 12.dp, vertical = 5.dp)
    )
}

/** The used storage as text and as a bar. */
@Composable
private fun StorageCard(state: CloudAccountScreenState) {
    SettingsGroup(title = stringResource(Res.string.cloud_storage)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val accountDetails = state.accountDetails
            when {
                accountDetails != null -> {
                    HintText(text = cloudStorageUsedText(accountDetails).asText())
                    LinearProgressIndicator(
                        progress = { cloudStorageUsedFraction(accountDetails) },
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                state.accountDetailsError != null -> ErrorText(message = state.accountDetailsError)
                else -> HintText(text = stringResource(Res.string.cloud_loading_storage_used))
            }
        }
    }
}

/** The rows that open the sync, devices and security pages. */
@Composable
private fun PageRows(state: CloudAccountScreenState, viewModel: CloudAccountViewModel) {
    SettingsGroup(title = null) {
        SettingsActionRow(
            icon = painterResource(Res.drawable.transfer_h),
            title = stringResource(Res.string.cloud_sync),
            trailingLabel = shortSyncText(state),
            onClick = viewModel::openSyncPage
        )
        SettingsDivider()
        SettingsActionRow(
            icon = painterResource(Res.drawable.tablet),
            title = stringResource(Res.string.cloud_devices),
            trailingLabel = state.sessions?.size?.toString(),
            onClick = viewModel::openDevicesPage
        )
        SettingsDivider()
        SettingsActionRow(
            icon = painterResource(Res.drawable.lock),
            title = stringResource(Res.string.settings_group_security),
            onClick = viewModel::openSecurityPage
        )
    }
}

/** Says in a word or two how the sync is doing, or nothing before the first sync and after a problem. */
@Composable
private fun shortSyncText(state: CloudAccountScreenState): String? = when {
    state.syncStatus.isSyncing -> stringResource(Res.string.cloud_syncing)
    state.isSyncUpToDate -> stringResource(Res.string.cloud_up_to_date)
    else -> null
}
