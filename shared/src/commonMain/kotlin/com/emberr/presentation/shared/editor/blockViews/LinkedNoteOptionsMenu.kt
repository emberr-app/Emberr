package com.emberr.presentation.shared.editor.blockViews
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import com.emberr.presentation.shared.components.controls.EmberrSwitch
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.presentation.shared.editor.toolbar.DefaultCornerShape
import dev.chrisbanes.haze.HazeState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.emberr.domain.model.LinkedNoteBlock
import com.emberr.presentation.shared.components.menus.EmberrDesktopMenu
import emberr.shared.generated.resources.editor_show_cover_image_sentence_case
import emberr.shared.generated.resources.editor_show_icon
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource
@Composable
fun LinkedNoteOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    block: LinkedNoteBlock,
    onUpdateOptions: (showIcon: Boolean, showCoverImage: Boolean) -> Unit
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.editor_show_icon),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = block.showIcon,
                onCheckedChange = { showIcon -> onUpdateOptions(showIcon, block.showCoverImage) }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.editor_show_cover_image_sentence_case),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = block.showCoverImage,
                onCheckedChange = { showCover -> onUpdateOptions(block.showIcon, showCover) }
            )
        }
    }
    EmberrDesktopMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
        modifier = Modifier.width(260.dp)
    ) {
        content()
    }
}

@Composable
fun FloatingLinkedNotePreviewOptions(
    block: LinkedNoteBlock,
    hazeState: HazeState,
    onUpdateOptions: (showIcon: Boolean, showCoverImage: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = DefaultCornerShape,
        color = Color.Transparent,
        modifier = modifier
            .padding(bottom = 8.dp)
            .emberrBorder(DefaultCornerShape)
            .customEmberrShadow(DefaultCornerShape)
            .clip(DefaultCornerShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            LinkedNotePreviewSwitchRow(
                label = stringResource(Res.string.editor_show_icon),
                isOn = block.showIcon,
                onClick = { onUpdateOptions(!block.showIcon, block.showCoverImage) }
            )
            LinkedNotePreviewSwitchRow(
                label = stringResource(Res.string.editor_show_cover_image_sentence_case),
                isOn = block.showCoverImage,
                onClick = { onUpdateOptions(block.showIcon, !block.showCoverImage) }
            )
        }
    }
}

@Composable
private fun LinkedNotePreviewSwitchRow(label: String, isOn: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(24.dp))
        EmberrSwitch(isOn = isOn)
    }
}
