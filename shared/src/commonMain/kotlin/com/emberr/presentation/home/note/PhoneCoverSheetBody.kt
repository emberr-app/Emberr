package com.emberr.presentation.home.note

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.sheets.LocalEmberrSheetHeaderSpace
import com.emberr.presentation.shared.components.sheets.ReportSheetContentScrolled
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.ImageLinkFetch
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.fullKeyboardHeightPx
import com.emberr.presentation.shared.heightWhileKeyboardMoves
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_upload_cover
import emberr.shared.generated.resources.upload2
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val CoverSheetListMaxHeight = 460.dp
private val CoverSheetBarSpace = 78.dp
private val CoverSheetSidePadding = 20.dp
private val FloatingUploadButtonSize = 50.dp

@Composable
internal fun PhoneCoverSheetBody(
    coverLinkFetch: ImageLinkFetch?,
    onCoverLinkSubmitted: (address: String) -> Unit,
    onCoverLinkApplied: () -> Unit,
    onPrebuiltCoverPicked: (resourcePath: String) -> Unit,
    onUploadCover: () -> Unit
) {
    val gridHazeState = remember { HazeState() }
    val density = LocalDensity.current
    val keyboardHeightNow = WindowInsets.ime.getBottom(density)
    val fullKeyboardHeight = fullKeyboardHeightPx()
    val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
    val gridScrollState = rememberScrollState()
    ReportSheetContentScrolled(gridScrollState)

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gridMaxHeight = with(density) {
            heightWhileKeyboardMoves(CoverSheetListMaxHeight + sheetHeaderHeight, maxHeight, keyboardHeightNow.toDp(), fullKeyboardHeight.toDp())
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = gridMaxHeight)
                .hazeSource(gridHazeState)
                .verticalScroll(gridScrollState)
                .padding(top = sheetHeaderHeight + 8.dp, bottom = CoverSheetBarSpace)
                .navigationBarsPadding()
        ) {
            PrebuiltCoverGrid(
                coversPerRow = 2,
                onCoverPicked = onPrebuiltCoverPicked,
                modifier = Modifier.padding(horizontal = CoverSheetSidePadding, vertical = 8.dp)
            )
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = CoverSheetSidePadding, vertical = 14.dp)
                .hidesEditorToolbarWhileFocused()
        ) {
            FloatingCoverLinkBar(
                coverLinkFetch = coverLinkFetch,
                onCoverLinkSubmitted = onCoverLinkSubmitted,
                onCoverLinkApplied = onCoverLinkApplied,
                hazeState = gridHazeState,
                modifier = Modifier.weight(1f)
            )
            FloatingUploadButton(hazeState = gridHazeState, onClick = onUploadCover)
        }
    }
}

@Composable
internal fun FloatingUploadButton(hazeState: HazeState, onClick: () -> Unit) {
    val uploadLabel = stringResource(Res.string.note_upload_cover)
    IconTooltip(text = uploadLabel, position = IconTooltipPosition.Above) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(FloatingUploadButtonSize)
                .emberrBorder(CircleShape)
                .customEmberrShadow(CircleShape)
                .clip(CircleShape)
                .emberrBlur(hazeState, EmberrBlur.Regular)
                .clickable(interactionSource = null, indication = null, onClick = onClick)
        ) {
            Icon(
                painter = painterResource(Res.drawable.upload2),
                contentDescription = uploadLabel,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
