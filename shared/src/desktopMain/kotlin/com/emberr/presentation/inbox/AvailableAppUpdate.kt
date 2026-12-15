package com.emberr.presentation.inbox

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.emberr.domain.update.AppUpdateController
import com.emberr.domain.update.AppUpdateState
import org.koin.compose.koinInject

@Composable
actual fun rememberAvailableAppUpdate(): AvailableAppUpdate? {
    val updateController = koinInject<AppUpdateController>()
    val updateState by updateController.state.collectAsState()
    val availableUpdate = updateState as? AppUpdateState.Available ?: return null
    return AvailableAppUpdate(version = availableUpdate.release.version, open = updateController::startDownload)
}
