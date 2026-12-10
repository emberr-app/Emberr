package com.emberr.presentation.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.EmberrBottomSheetOption
import com.emberr.presentation.shared.components.EmberrButtonPrimary
import com.emberr.presentation.shared.components.EmberrChoiceRow
import com.emberr.presentation.shared.components.orHighContrastLine
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.daily
import emberr.shared.generated.resources.download3
import emberr.shared.generated.resources.floppy
import emberr.shared.generated.resources.folder
import emberr.shared.generated.resources.share_save_shared_content
import emberr.shared.generated.resources.share_save_to_a_note
import emberr.shared.generated.resources.share_save_to_overview
import emberr.shared.generated.resources.share_save_to_todays_daily
import emberr.shared.generated.resources.share_saved_to_todays_daily
import emberr.shared.generated.resources.share_space
import emberr.shared.generated.resources.whatsnew_preview_space_personal
import emberr.shared.generated.resources.whatsnew_preview_space_work
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private const val SHARED_LINK = "https://emberr.app/download"
private val ShareSheetSidePadding = 20.dp
private val PageBarShape = RoundedCornerShape(10.dp)
private val PageLineShape = RoundedCornerShape(4.dp)
private val PageLineWidthFractions = listOf(1f, 0.92f, 0.97f, 0.6f)

@Composable
internal fun ShareSheetUpdatePreview() {
    var isSheetShown by remember { mutableStateOf(false) }
    var isWorkSpaceChosen by remember { mutableStateOf(false) }
    var isDailyRowPressed by remember { mutableStateOf(false) }
    var isToastShown by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            isSheetShown = false
            isWorkSpaceChosen = false
            isDailyRowPressed = false
            isToastShown = false
            delay(800.milliseconds)
            isSheetShown = true
            delay(1600.milliseconds)
            isWorkSpaceChosen = true
            delay(1400.milliseconds)
            isDailyRowPressed = true
            delay(450.milliseconds)
            isSheetShown = false
            delay(400.milliseconds)
            isDailyRowPressed = false
            isToastShown = true
            delay(2300.milliseconds)
            isToastShown = false
            delay(700.milliseconds)
        }
    }

    UpdatePreviewFrame {
        SharingAppPageReplica()
        UpdatePreviewBottomSheet(isShown = isSheetShown) {
            ShareSheetReplica(isWorkSpaceChosen = isWorkSpaceChosen, isDailyRowPressed = isDailyRowPressed)
        }
        UpdatePreviewToast(
            message = stringResource(Res.string.share_saved_to_todays_daily),
            isShown = isToastShown,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp)
        )
    }
}

@Composable
private fun SharingAppPageReplica() {
    val placeholderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(PageBarShape)
                .background(placeholderColor)
                .padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Text(
                text = SHARED_LINK,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(PageBarShape)
                .background(placeholderColor)
        )
        PageLineWidthFractions.forEach { widthFraction ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .height(10.dp)
                    .clip(PageLineShape)
                    .background(placeholderColor)
            )
        }
    }
}

@Composable
private fun ShareSheetReplica(isWorkSpaceChosen: Boolean, isDailyRowPressed: Boolean) {
    val dividerColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f).orHighContrastLine()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
    ) {
        UpdatePreviewSheetHeader(title = stringResource(Res.string.share_save_shared_content))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = ShareSheetSidePadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Link,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = SHARED_LINK,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = ShareSheetSidePadding),
            color = dividerColor
        )
        ShareTargetRowReplica(
            icon = painterResource(Res.drawable.daily),
            label = stringResource(Res.string.share_save_to_todays_daily),
            isPressed = isDailyRowPressed
        )
        EmberrChoiceRow(
            label = stringResource(Res.string.share_space),
            value = if (isWorkSpaceChosen) {
                stringResource(Res.string.whatsnew_preview_space_work)
            } else {
                stringResource(Res.string.whatsnew_preview_space_personal)
            },
            icon = Res.drawable.folder,
            outerHorizontalPadding = 0.dp,
            innerHorizontalPadding = ShareSheetSidePadding
        ) {}
        ShareTargetRowReplica(
            icon = painterResource(Res.drawable.download3),
            label = stringResource(Res.string.share_save_to_overview)
        )
        ShareTargetRowReplica(
            icon = painterResource(Res.drawable.floppy),
            label = stringResource(Res.string.share_save_to_a_note)
        )
        Spacer(Modifier.height(8.dp))
        EmberrButtonPrimary(
            text = stringResource(Res.string.common_close),
            onClick = {},
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = ShareSheetSidePadding)
        )
    }
}

@Composable
private fun ShareTargetRowReplica(icon: Painter, label: String, isPressed: Boolean = false) {
    EmberrBottomSheetOption(
        label = label,
        isSelected = isPressed,
        icon = {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        },
        outerHorizontalPadding = 0.dp,
        innerHorizontalPadding = ShareSheetSidePadding,
        onClick = {}
    )
}
