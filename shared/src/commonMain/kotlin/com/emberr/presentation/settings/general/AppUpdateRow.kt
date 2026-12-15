package com.emberr.presentation.settings.general

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.visuals.highContrastBorder
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.settings_update_check
import emberr.shared.generated.resources.settings_update_checking
import emberr.shared.generated.resources.settings_update_checking_short
import emberr.shared.generated.resources.settings_update_installed_version
import emberr.shared.generated.resources.settings_update_status_failed
import emberr.shared.generated.resources.settings_update_status_up_to_date
import emberr.shared.generated.resources.settings_update_try_again
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.settings.components.settingsRowSize

private const val PROGRESS_TRACK_ALPHA = 0.12f
private const val BUTTON_BACKGROUND_ALPHA = 0.08f
private const val BUTTON_CONTENT_ALPHA = 0.7f
private const val BUSY_BUTTON_CONTENT_ALPHA = 0.45f

internal class AppUpdateStatus(val text: String, val color: Color)

internal class AppUpdateAction(
    val text: String,
    val isPrimary: Boolean,
    val onClick: () -> Unit,
    val isBusy: Boolean = false
)

@Composable
internal fun AppUpdateRow(
    installedVersion: String?,
    status: AppUpdateStatus?,
    action: AppUpdateAction?,
    progressFraction: Float? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().settingsRowSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.settings_update_installed_version, installedVersion.orEmpty()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (status != null) {
                    Text(
                        text = status.text,
                        style = MaterialTheme.typography.labelSmall,
                        color = status.color,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            if (action != null) {
                Spacer(modifier = Modifier.width(12.dp))
                AppUpdateButton(action)
            }
        }

        if (progressFraction != null) {
            LinearProgressIndicator(
                progress = { progressFraction },
                color = MaterialTheme.colorScheme.onSurface,
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = PROGRESS_TRACK_ALPHA),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            )
        }
    }
}

@Composable
private fun AppUpdateButton(action: AppUpdateAction) {
    val containerColor = if (action.isPrimary) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = BUTTON_BACKGROUND_ALPHA)
    }
    val contentColor = when {
        action.isPrimary -> MaterialTheme.colorScheme.onPrimary
        action.isBusy -> MaterialTheme.colorScheme.onSurface.copy(alpha = BUSY_BUTTON_CONTENT_ALPHA)
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = BUTTON_CONTENT_ALPHA)
    }

    Row(
        modifier = Modifier
            .clip(SmallRoundedCornerShape)
            .highContrastBorder(SmallRoundedCornerShape)
            .background(containerColor)
            .clickable(enabled = !action.isBusy, onClick = action.onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (action.isBusy) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 1.5.dp,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = action.text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall)
        )
    }
}

@Composable
internal fun quietUpdateStatus(text: String) = AppUpdateStatus(text, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))

@Composable
internal fun strongUpdateStatus(text: String) = AppUpdateStatus(text, MaterialTheme.colorScheme.onSurface)

@Composable
internal fun checkingUpdateStatus() = quietUpdateStatus(stringResource(Res.string.settings_update_checking))

@Composable
internal fun upToDateUpdateStatus() = quietUpdateStatus(stringResource(Res.string.settings_update_status_up_to_date))

@Composable
internal fun failedUpdateStatus() =
    AppUpdateStatus(stringResource(Res.string.settings_update_status_failed), MaterialTheme.colorScheme.error)

@Composable
internal fun checkUpdateAction(onClick: () -> Unit) =
    AppUpdateAction(stringResource(Res.string.settings_update_check), isPrimary = false, onClick = onClick)

@Composable
internal fun checkingUpdateAction() =
    AppUpdateAction(stringResource(Res.string.settings_update_checking_short), isPrimary = false, onClick = {}, isBusy = true)

@Composable
internal fun tryAgainUpdateAction(onClick: () -> Unit) =
    AppUpdateAction(stringResource(Res.string.settings_update_try_again), isPrimary = false, onClick = onClick)
