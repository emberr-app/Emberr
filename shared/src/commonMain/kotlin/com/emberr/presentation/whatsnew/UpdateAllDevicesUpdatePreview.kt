package com.emberr.presentation.whatsnew

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.settings.components.SettingsActionRow
import com.emberr.presentation.settings.components.SettingsDivider
import com.emberr.presentation.settings.components.SettingsGroup
import com.emberr.presentation.settings.components.SettingsToggleRow
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_percent_value
import emberr.shared.generated.resources.common_version_label
import emberr.shared.generated.resources.download
import emberr.shared.generated.resources.refresh_cw
import emberr.shared.generated.resources.settings_group_updates
import emberr.shared.generated.resources.settings_update_check_now
import emberr.shared.generated.resources.settings_update_check_on_launch
import emberr.shared.generated.resources.settings_update_checking
import emberr.shared.generated.resources.settings_update_download_version
import emberr.shared.generated.resources.settings_update_downloading
import emberr.shared.generated.resources.settings_update_new
import emberr.shared.generated.resources.settings_update_restart_to_update
import emberr.shared.generated.resources.settings_update_up_to_date
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private const val OLD_VERSION_NAME = "1.3.0"
private const val NEW_VERSION_NAME = "1.3.1"
private const val DOWNLOAD_PERCENT_STEP = 4
private val DesktopSettingsMaxWidth = 560.dp

private enum class PreviewUpdateStep { CheckNow, Checking, Available, Downloading, ReadyToRestart, UpToDate }

@Composable
internal fun UpdateAllDevicesUpdatePreview() {
    var updateStep by remember { mutableStateOf(PreviewUpdateStep.CheckNow) }
    var downloadPercent by remember { mutableIntStateOf(0) }
    var isRowPressed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        suspend fun pressRow() {
            isRowPressed = true
            delay(260.milliseconds)
            isRowPressed = false
        }

        while (true) {
            updateStep = PreviewUpdateStep.CheckNow
            downloadPercent = 0
            delay(1400.milliseconds)
            pressRow()
            updateStep = PreviewUpdateStep.Checking
            delay(1200.milliseconds)
            updateStep = PreviewUpdateStep.Available
            delay(1500.milliseconds)
            pressRow()
            if (isDesktopPlatform) {
                updateStep = PreviewUpdateStep.Downloading
                while (downloadPercent < 100) {
                    delay(70.milliseconds)
                    downloadPercent = (downloadPercent + DOWNLOAD_PERCENT_STEP).coerceAtMost(100)
                }
                updateStep = PreviewUpdateStep.ReadyToRestart
                delay(1500.milliseconds)
                pressRow()
            } else {
                delay(900.milliseconds)
            }
            updateStep = PreviewUpdateStep.UpToDate
            delay(2600.milliseconds)
        }
    }

    UpdatePreviewFrame {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .then(if (isDesktopPlatform) Modifier.widthIn(max = DesktopSettingsMaxWidth) else Modifier)
                .fillMaxWidth()
        ) {
            SettingsGroup(title = stringResource(Res.string.settings_group_updates), topPadding = 0.dp) {
                PressableUpdateRow(updateStep = updateStep, downloadPercent = downloadPercent, isPressed = isRowPressed)
                SettingsDivider()
                SettingsToggleRow(
                    icon = painterResource(Res.drawable.refresh_cw),
                    title = stringResource(Res.string.settings_update_check_on_launch),
                    isChecked = true,
                    onCheckedChange = {}
                )
            }
        }
    }
}

@Composable
private fun PressableUpdateRow(updateStep: PreviewUpdateStep, downloadPercent: Int, isPressed: Boolean) {
    val pressedShade by animateColorAsState(
        targetValue = if (isPressed) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f) else Color.Transparent,
        animationSpec = tween(150),
        label = "update_row_pressed"
    )
    Box(modifier = Modifier.background(pressedShade)) {
        SettingsActionRow(
            icon = painterResource(Res.drawable.download),
            title = updateRowTitle(updateStep),
            trailingLabel = updateRowLabel(updateStep, downloadPercent),
            onClick = {}
        )
    }
}

@Composable
private fun updateRowTitle(updateStep: PreviewUpdateStep): String = when (updateStep) {
    PreviewUpdateStep.Checking -> stringResource(Res.string.settings_update_checking)
    PreviewUpdateStep.Available -> stringResource(Res.string.settings_update_download_version, NEW_VERSION_NAME)
    PreviewUpdateStep.Downloading -> stringResource(Res.string.settings_update_downloading)
    PreviewUpdateStep.ReadyToRestart -> stringResource(Res.string.settings_update_restart_to_update)
    PreviewUpdateStep.CheckNow, PreviewUpdateStep.UpToDate -> stringResource(Res.string.settings_update_check_now)
}

@Composable
private fun updateRowLabel(updateStep: PreviewUpdateStep, downloadPercent: Int): String = when (updateStep) {
    PreviewUpdateStep.Available -> stringResource(Res.string.settings_update_new)
    PreviewUpdateStep.Downloading -> stringResource(Res.string.common_percent_value, downloadPercent)
    PreviewUpdateStep.ReadyToRestart -> stringResource(Res.string.common_version_label, NEW_VERSION_NAME)
    PreviewUpdateStep.UpToDate -> stringResource(Res.string.settings_update_up_to_date)
    PreviewUpdateStep.CheckNow, PreviewUpdateStep.Checking -> stringResource(Res.string.common_version_label, OLD_VERSION_NAME)
}
