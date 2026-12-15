package com.emberr.presentation.shared.components.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.emberr.presentation.BOTTOM_BAR_BOTTOM_PADDING
import com.emberr.presentation.shared.components.buttons.SmallRoundedCornerShape
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.components_clear
import emberr.shared.generated.resources.x
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val DefaultCornerShape = RoundedCornerShape(12.dp)

class SelectionPillAction(
    val icon: DrawableResource,
    val label: String,
    val onClick: () -> Unit
)

@Composable
fun EmberrSelectionPill(
    isVisible: Boolean,
    selectedCount: Int,
    onClearSelection: () -> Unit,
    actions: List<SelectionPillAction>,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val tint = MaterialTheme.colorScheme.primary

    AnimatedVisibility(
        visible = isVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier.padding(horizontal = 24.dp)
    ) {
        Surface(
            shape = DefaultCornerShape,
            color = Color.Transparent,
            modifier = Modifier
                .navigationBarsPadding()
                .padding(bottom = BOTTOM_BAR_BOTTOM_PADDING)
                .emberrBorder(DefaultCornerShape)
                .customEmberrShadow(DefaultCornerShape)
                .clip(DefaultCornerShape)
                .emberrBlur(hazeState, EmberrBlur.Regular)
        ) {
            val pillScroll = rememberScrollState()
            Row(
                modifier = Modifier.horizontalScroll(pillScroll)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val clearLabel = stringResource(Res.string.components_clear)
                IconTooltip(text = clearLabel, position = IconTooltipPosition.Above) {
                    Icon(
                        painterResource(Res.drawable.x),
                        clearLabel,
                        modifier = Modifier.clip(SmallRoundedCornerShape).clickable { onClearSelection() }.padding(8.dp).size(18.dp),
                        tint = tint
                    )
                }
                Text(
                    "$selectedCount",
                    modifier = Modifier.padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = tint
                )
                Box(Modifier.padding(horizontal = 8.dp).width(1.dp).height(18.dp).background(tint.copy(alpha = 0.2f)))
                actions.forEach { action ->
                    IconTooltip(text = action.label, position = IconTooltipPosition.Above) {
                        Icon(
                            painterResource(action.icon),
                            action.label,
                            modifier = Modifier.clip(SmallRoundedCornerShape).clickable { action.onClick() }.padding(8.dp).size(18.dp),
                            tint = tint
                        )
                    }
                }
            }
        }
    }
}
