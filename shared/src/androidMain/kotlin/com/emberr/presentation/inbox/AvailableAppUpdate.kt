package com.emberr.presentation.inbox

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.emberr.domain.update.AndroidUpdateCheckState
import com.emberr.domain.update.AndroidUpdateChecker
import org.koin.compose.koinInject

@Composable
actual fun rememberAvailableAppUpdate(): AvailableAppUpdate? {
    val updateChecker = koinInject<AndroidUpdateChecker>()
    val checkState by updateChecker.state.collectAsState()
    val availableUpdate = checkState as? AndroidUpdateCheckState.Available ?: return null
    return AvailableAppUpdate(version = availableUpdate.version, open = updateChecker::openReleasePage)
}
