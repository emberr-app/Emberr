// The checkbox, bullet or number drawn before a block's text.
package com.emberr.presentation.shared.editor.text

import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import com.emberr.domain.util.system.isDesktopPlatform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.emberr.presentation.shared.components.input.noRippleClickable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.model.BulletedListBlock
import com.emberr.domain.model.CalloutBlock
import com.emberr.domain.model.CheckboxBlock
import com.emberr.domain.model.CodeBlock
import com.emberr.domain.model.HeadingBlock
import com.emberr.domain.model.NoteBlock
import com.emberr.domain.model.NumberedListBlock
import com.emberr.domain.model.ToggleBlock
import com.emberr.presentation.shared.editor.blockViews.callout.CalloutOptionsMenu
import com.emberr.presentation.shared.editor.blockViews.callout.accentColor
import com.emberr.presentation.shared.editor.blockViews.callout.icon
import com.emberr.presentation.shared.editor.blockViews.checkbox.TaskCheckbox
import org.jetbrains.compose.resources.painterResource
import com.emberr.presentation.shared.editor.EditorActions
import emberr.shared.generated.resources.editor_callout_options
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import org.jetbrains.compose.resources.stringResource

private val ToggleChevronInset = 2.dp

/** Draws the checkbox, bullet, number, toggle arrow or callout icon that starts a block, or nothing for other blocks. */
@Composable
internal fun BlockLeadingMarker(
    block: NoteBlock,
    textStyle: TextStyle,
    actions: EditorActions
) {
    var showCalloutOptions by remember { mutableStateOf(false) }
    val iconOffset = when (block) {
        is HeadingBlock -> if (block.level == 1) 4.dp else 2.dp
        is CodeBlock -> 12.dp
        else -> (-2).dp
    }

    if (block is CheckboxBlock || block is BulletedListBlock || block is NumberedListBlock || block is ToggleBlock || block is CalloutBlock) {
        Box(
            modifier = Modifier
                .padding(end = 4.dp)
                .offset(y = iconOffset)
                .size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when (block) {
                is CheckboxBlock -> TaskCheckbox(block, actions)
                is BulletedListBlock -> Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(textStyle.color))
                is NumberedListBlock -> Text("${block.number}.", style = textStyle.copy(fontSize = 17.sp))
                is ToggleBlock -> {
                    val rotation by animateFloatAsState(if (block.isExpanded) 90f else 0f, label = "toggleRotation")
                    Icon(
                        painterResource(Res.drawable.chevron_right), null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(rotation)
                            .noRippleClickable { actions.onToggleExpand(block.id) }
                            .padding(ToggleChevronInset)
                    )
                }
                is CalloutBlock -> {
                    val calloutOptionsAnchor = rememberMobileMenuAnchor()
                    Box(modifier = Modifier.mobileMenuArea(calloutOptionsAnchor)) {
                        Icon(
                            painterResource(block.calloutType.icon()), stringResource(Res.string.editor_callout_options),
                            tint = block.calloutType.accentColor(),
                            modifier = Modifier
                                .size(24.dp)
                                .then(
                                    if (isDesktopPlatform) {
                                        Modifier
                                    } else {
                                        Modifier
                                            .mobileMenuTrigger(calloutOptionsAnchor)
                                            .opensMobileMenuOnHold(calloutOptionsAnchor) { showCalloutOptions = true }
                                    }
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { showCalloutOptions = true }
                                .padding(2.dp)
                        )
                        CalloutOptionsMenu(
                            anchor = calloutOptionsAnchor,
                            expanded = showCalloutOptions,
                            block = block,
                            onDismiss = { showCalloutOptions = false },
                            onUpdateStyle = { calloutType, isFoldable -> actions.onUpdateCalloutStyle(block.id, calloutType, isFoldable) }
                        )
                    }
                }
            }
        }
    }
}
