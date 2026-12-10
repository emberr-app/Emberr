package com.emberr.presentation.settings.general

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.emberr.domain.update.AppUpdateController
import com.emberr.domain.update.AppUpdateState
import com.emberr.domain.util.system.restartApplication
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_percent_value
import emberr.shared.generated.resources.desktop_update_restart
import emberr.shared.generated.resources.settings_group_updates
import emberr.shared.generated.resources.settings_update_check_on_launch
import emberr.shared.generated.resources.settings_update_download
import emberr.shared.generated.resources.settings_update_status_available
import emberr.shared.generated.resources.settings_update_status_downloading
import emberr.shared.generated.resources.settings_update_status_ready
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow

@Composable
actual fun AppUpdateSettingsSection() {
    val updateController = koinInject<AppUpdateController>()

    val updateState by updateController.state.collectAsState()
    val isAutomaticCheckEnabled by updateController.automaticCheckEnabledFlow
        .collectAsState(initial = updateController.isAutomaticCheckEnabled())

    SettingsGroup(title = stringResource(Res.string.settings_group_updates)) {
        AppUpdateRow(
            installedVersion = updateController.installedVersion,
            status = statusFor(updateState),
            action = actionFor(
                updateState = updateState,
                onCheckClick = updateController::checkNow,
                onDownloadClick = updateController::startDownload,
                onRestartClick = { if (updateController.startInstallerBeforeRestart()) restartApplication() }
            ),
            progressFraction = (updateState as? AppUpdateState.Downloading)?.let { downloading -> downloading.progressPercent / 100f }
        )
        SettingsDivider()
        SettingsToggleRow(
            title = stringResource(Res.string.settings_update_check_on_launch),
            isChecked = isAutomaticCheckEnabled,
            onCheckedChange = updateController::setAutomaticCheckEnabled
        )
    }
}

@Composable
actual fun showsAppUpdateSettings(): Boolean = true

@Composable
private fun statusFor(updateState: AppUpdateState): AppUpdateStatus? = when (updateState) {
    is AppUpdateState.Idle -> null
    is AppUpdateState.Checking -> checkingUpdateStatus()
    is AppUpdateState.UpToDate -> upToDateUpdateStatus()
    is AppUpdateState.Available -> strongUpdateStatus(
        stringResource(Res.string.settings_update_status_available, updateState.release.version)
    )
    is AppUpdateState.Downloading -> quietUpdateStatus(
        stringResource(
            Res.string.settings_update_status_downloading,
            updateState.release.version,
            stringResource(Res.string.common_percent_value, updateState.progressPercent)
        )
    )
    is AppUpdateState.ReadyToRestart -> strongUpdateStatus(
        stringResource(Res.string.settings_update_status_ready, updateState.version)
    )
    is AppUpdateState.Failed -> failedUpdateStatus()
}

@Composable
private fun actionFor(
    updateState: AppUpdateState,
    onCheckClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onRestartClick: () -> Unit
): AppUpdateAction? = when (updateState) {
    is AppUpdateState.Idle, is AppUpdateState.UpToDate -> checkUpdateAction(onCheckClick)
    is AppUpdateState.Checking -> checkingUpdateAction()
    is AppUpdateState.Available -> AppUpdateAction(
        stringResource(Res.string.settings_update_download),
        isPrimary = true,
        onClick = onDownloadClick
    )
    is AppUpdateState.Downloading -> null
    is AppUpdateState.ReadyToRestart -> AppUpdateAction(
        stringResource(Res.string.desktop_update_restart),
        isPrimary = true,
        onClick = onRestartClick
    )
    is AppUpdateState.Failed -> tryAgainUpdateAction(onCheckClick)
}
