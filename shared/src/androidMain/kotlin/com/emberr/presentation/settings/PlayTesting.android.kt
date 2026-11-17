package com.emberr.presentation.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import com.emberr.domain.update.AndroidUpdateChecker
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.logo_google_play
import emberr.shared.generated.resources.settings_play_testing
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@Composable
actual fun PlayTestingSettingsRow() {
    val updateChecker = koinInject<AndroidUpdateChecker>()
    if (updateChecker.isInstalledFromPlayStore) return
    var isDialogOpen by rememberSaveable { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current

    SettingsDivider()
    SettingsActionRow(
        icon = painterResource(Res.drawable.logo_google_play),
        title = stringResource(Res.string.settings_play_testing),
        onClick = { isDialogOpen = true }
    )

    if (isDialogOpen) {
        PlayTestingDialog(
            onJoinClick = {
                isDialogOpen = false
                uriHandler.openUri(PLAY_TESTING_GROUP_URL)
            },
            onDismissRequest = { isDialogOpen = false }
        )
    }
}
