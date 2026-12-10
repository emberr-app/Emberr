package com.emberr.presentation.settings.general

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.emberr.domain.update.AndroidUpdateCheckState
import com.emberr.domain.update.AndroidUpdateChecker
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_group_updates
import emberr.shared.generated.resources.settings_update_check_on_launch
import emberr.shared.generated.resources.settings_update_download
import emberr.shared.generated.resources.settings_update_status_available
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow

@Composable
actual fun AppUpdateSettingsSection() {
    val updateChecker = koinInject<AndroidUpdateChecker>()
    if (!showsAppUpdateSettings()) return

    val checkState by updateChecker.state.collectAsState()
    val isAutomaticCheckEnabled by updateChecker.automaticCheckEnabledFlow
        .collectAsState(initial = updateChecker.isAutomaticCheckEnabled())

    SettingsGroup(title = stringResource(Res.string.settings_group_updates)) {
        AppUpdateRow(
            installedVersion = updateChecker.installedVersion,
            status = statusFor(checkState),
            action = actionFor(
                checkState = checkState,
                onCheckClick = updateChecker::checkNow,
                onDownloadClick = updateChecker::openReleasePage
            )
        )
        SettingsDivider()
        SettingsToggleRow(
            title = stringResource(Res.string.settings_update_check_on_launch),
            isChecked = isAutomaticCheckEnabled,
            onCheckedChange = updateChecker::setAutomaticCheckEnabled
        )
    }
}

@Composable
actual fun showsAppUpdateSettings(): Boolean {
    val updateChecker = koinInject<AndroidUpdateChecker>()
    return updateChecker.installedVersion != null && !updateChecker.isDeliveredByPlay
}

@Composable
private fun statusFor(checkState: AndroidUpdateCheckState): AppUpdateStatus? = when (checkState) {
    is AndroidUpdateCheckState.Idle -> null
    is AndroidUpdateCheckState.Checking -> checkingUpdateStatus()
    is AndroidUpdateCheckState.UpToDate -> upToDateUpdateStatus()
    is AndroidUpdateCheckState.Available -> strongUpdateStatus(
        stringResource(Res.string.settings_update_status_available, checkState.version)
    )
    is AndroidUpdateCheckState.Failed -> failedUpdateStatus()
}

@Composable
private fun actionFor(
    checkState: AndroidUpdateCheckState,
    onCheckClick: () -> Unit,
    onDownloadClick: () -> Unit
): AppUpdateAction = when (checkState) {
    is AndroidUpdateCheckState.Idle, is AndroidUpdateCheckState.UpToDate -> checkUpdateAction(onCheckClick)
    is AndroidUpdateCheckState.Checking -> checkingUpdateAction()
    is AndroidUpdateCheckState.Available -> AppUpdateAction(
        stringResource(Res.string.settings_update_download),
        isPrimary = true,
        onClick = onDownloadClick
    )
    is AndroidUpdateCheckState.Failed -> tryAgainUpdateAction(onCheckClick)
}
