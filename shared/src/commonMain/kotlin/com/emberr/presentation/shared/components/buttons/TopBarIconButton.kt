// The icon buttons of the headers, with and without a background, and groups of them.
package com.emberr.presentation.shared.components.buttons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.input.IconTooltipPosition
import com.emberr.presentation.shared.components.layout.LocalTopHeaderButtonTint
import com.emberr.presentation.shared.components.layout.TopHeaderBarButtonSize
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.EmberrShadowAmbientColor
import com.emberr.presentation.shared.components.visuals.EmberrShadowElevation
import com.emberr.presentation.shared.components.visuals.EmberrShadowSpotColor
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import com.emberr.ui.theme.stillPaperGrain
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_right
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

private const val SCROLL_CHEVRON_PAGE_SHARE = 0.75f
private val PLAIN_ICON_SIZE = 22.dp
private val DOT_SIZE = 10.dp
private val DOT_RING_WIDTH = 2.dp
private val DOT_OFFSET_FROM_CENTER = 7.dp

object NoRippleIndicationNodeFactory : IndicationNodeFactory {
    private class NoRippleIndicationNode : Modifier.Node(), DrawModifierNode {
        override fun ContentDrawScope.draw() {
            drawContent()
        }
    }

    override fun create(interactionSource: InteractionSource): DelegatableNode = NoRippleIndicationNode()

    override fun equals(other: Any?): Boolean = other === this
    override fun hashCode(): Int = -1
}

@Composable
fun TopBarPillButton(
    text: String,
    bgColor: Color,
    tint: Color,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    hazeStyle: HazeStyle? = null,
    shape: Shape = RoundedCornerShape(12.dp),
    height: Dp = 52.dp,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val headerTint = LocalTopHeaderButtonTint.current
    val resolvedStyle = if (headerTint.fadeProgress > 0f) {
        EmberrBlur.headerFadeTint(headerTint.fadeProgress, headerTint.fullTintAlpha)
    } else {
        hazeStyle ?: EmberrBlur.Regular
    }
    Surface(
        shape = shape,
        color = bgColor,
        contentColor = tint,
        modifier = modifier
            .height(height)
            .emberrBorder(shape)
            .customEmberrShadow(shape)
            .clip(shape)
            .emberrBlur(hazeState, resolvedStyle)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = NoRippleIndicationNodeFactory,
                onClick = onClick
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall)
            )
        }
    }
}

@Composable
fun TopBarIconButton(
    icon: Painter,
    contentDescription: String,
    bgColor: Color,
    tint: Color,
    hazeState: HazeState? = null,
    hazeStyle: HazeStyle? = null,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    shadowElevation: Dp = EmberrShadowElevation.Standard,
    tooltip: String? = null,
    tooltipPosition: IconTooltipPosition = IconTooltipPosition.Below,
    onClick: () -> Unit
) {
    val headerTint = LocalTopHeaderButtonTint.current
    val resolvedStyle = if (headerTint.fadeProgress > 0f) {
        EmberrBlur.headerFadeTint(headerTint.fadeProgress, headerTint.fullTintAlpha)
    } else {
        hazeStyle ?: EmberrBlur.Regular
    }
    IconTooltip(text = tooltip, position = tooltipPosition) {
        Surface(
            shape = CircleShape,
            color = bgColor,
            contentColor = tint,
            modifier = Modifier
                .size(size)
                .stillPaperGrain(CircleShape)
                .emberrBorder(CircleShape)
                .customEmberrShadow(CircleShape, shadowElevation)
                .clip(CircleShape)
                .emberrBlur(hazeState, resolvedStyle)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = NoRippleIndicationNodeFactory,
                    onClick = onClick
                )
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(
                    painter = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@Composable
fun TopBarIconButton(
    icon: ImageVector,
    contentDescription: String,
    bgColor: Color,
    tint: Color,
    hazeState: HazeState? = null,
    hazeStyle: HazeStyle? = null,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    shadowElevation: Dp = EmberrShadowElevation.Standard,
    tooltip: String? = null,
    tooltipPosition: IconTooltipPosition = IconTooltipPosition.Below,
    onClick: () -> Unit
) {
    TopBarIconButton(
        icon = rememberVectorPainter(icon),
        contentDescription = contentDescription,
        bgColor = bgColor,
        tint = tint,
        hazeState = hazeState,
        hazeStyle = hazeStyle,
        size = size,
        iconSize = iconSize,
        shadowElevation = shadowElevation,
        tooltip = tooltip,
        tooltipPosition = tooltipPosition,
        onClick = onClick
    )
}

/** A header button that is only an icon, without a background or a ripple. */
@Composable
fun PlainIconButton(
    icon: Painter,
    contentDescription: String,
    tint: Color,
    iconSize: Dp = PLAIN_ICON_SIZE,
    tooltip: String? = null,
    onClick: () -> Unit
) {
    IconTooltip(text = tooltip) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(TopHeaderBarButtonSize)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = NoRippleIndicationNodeFactory,
                    onClick = onClick
                )
        ) {
            Icon(
                painter = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/** One button of a header button group; a button with custom content needs no icon. */
data class TopBarIconButtonItem(
    val icon: Painter?,
    val contentDescription: String,
    val onClick: () -> Unit,
    val isSelected: Boolean = false,
    val iconSize: Dp? = null,
    val tooltip: String? = null,
    val showsDot: Boolean = false,
    val dotColor: Color? = null,
    val modifier: Modifier = Modifier,
    val customContent: (@Composable () -> Unit)? = null
)

// Wraps multiple icons in a single pill Surface - shares one bg/shadow/border/haze instead of
// each icon getting its own circle, while each icon keeps its own independent click target.
@Composable
fun TopBarIconButtonGroup(
    items: List<TopBarIconButtonItem>,
    bgColor: Color,
    tint: Color,
    hazeState: HazeState? = null,
    hazeStyle: HazeStyle? = null,
    horizontalPadding: Dp = 6.dp,
    iconSize: Dp = 20.dp,
    shadowElevation: Dp = EmberrShadowElevation.Standard,
    shadowSpotColor: Color = EmberrShadowSpotColor,
    shadowAmbientColor: Color = EmberrShadowAmbientColor,
    isVertical: Boolean = false,
    horizontalItemSpacing: Dp = 0.dp,
    scrollChevronLabel: String? = null,
    tooltipPosition: IconTooltipPosition = IconTooltipPosition.Below
) {
    val headerTint = LocalTopHeaderButtonTint.current
    val resolvedStyle = if (headerTint.fadeProgress > 0f) {
        EmberrBlur.headerFadeTint(headerTint.fadeProgress, headerTint.fullTintAlpha)
    } else {
        hazeStyle ?: EmberrBlur.Regular
    }
    Surface(
        shape = CircleShape,
        color = bgColor,
        contentColor = tint,
        modifier = Modifier
            .then(if (isVertical) Modifier.width(44.dp) else Modifier.height(44.dp))
            .stillPaperGrain(CircleShape)
            .emberrBorder(CircleShape)
            .customEmberrShadow(CircleShape, shadowElevation, shadowSpotColor, shadowAmbientColor)
            .clip(CircleShape)
            .emberrBlur(hazeState, resolvedStyle)
    ) {
        if (isVertical) {
            Column(
                modifier = Modifier.padding(vertical = horizontalPadding),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items.forEach { item ->
                    TopBarIconButtonGroupItem(item, tint, iconSize, selectedBackgroundWidth = 36.dp, tooltipPosition = tooltipPosition)
                }
            }
        } else if (scrollChevronLabel != null) {
            val scrollState = rememberScrollState()
            Row(verticalAlignment = Alignment.CenterVertically) {
                TopBarIconButtonGroupRow(
                    items = items,
                    tint = tint,
                    iconSize = iconSize,
                    horizontalPadding = horizontalPadding,
                    horizontalItemSpacing = horizontalItemSpacing,
                    tooltipPosition = tooltipPosition,
                    modifier = Modifier.weight(1f, fill = false).horizontalScroll(scrollState)
                )
                if (scrollState.maxValue > 0) ScrollChevron(scrollState, scrollChevronLabel, tint, tooltipPosition)
            }
        } else {
            TopBarIconButtonGroupRow(
                items = items,
                tint = tint,
                iconSize = iconSize,
                horizontalPadding = horizontalPadding,
                horizontalItemSpacing = horizontalItemSpacing,
                tooltipPosition = tooltipPosition,
                modifier = Modifier
            )
        }
    }
}

@Composable
private fun TopBarIconButtonGroupRow(
    items: List<TopBarIconButtonItem>,
    tint: Color,
    iconSize: Dp,
    horizontalPadding: Dp,
    horizontalItemSpacing: Dp,
    tooltipPosition: IconTooltipPosition,
    modifier: Modifier
) {
    Row(
        modifier = modifier.padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(horizontalItemSpacing),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { item ->
            TopBarIconButtonGroupItem(item, tint, iconSize, selectedBackgroundWidth = 36.dp + horizontalPadding * 2, tooltipPosition = tooltipPosition)
        }
    }
}

@Composable
private fun ScrollChevron(scrollState: ScrollState, label: String, tint: Color, tooltipPosition: IconTooltipPosition) {
    val scrollScope = rememberCoroutineScope()
    val chevronTurn by animateFloatAsState(if (scrollState.canScrollForward) 0f else 180f)
    IconTooltip(text = label, position = tooltipPosition) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = NoRippleIndicationNodeFactory,
                    onClick = {
                        scrollScope.launch {
                            if (scrollState.canScrollForward) {
                                scrollState.animateScrollBy(scrollState.viewportSize * SCROLL_CHEVRON_PAGE_SHARE)
                            } else {
                                scrollState.animateScrollTo(0)
                            }
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.surface, CircleShape))
            Icon(
                painter = painterResource(Res.drawable.chevron_right),
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(18.dp).rotate(chevronTurn)
            )
        }
    }
}

/** Draws one button of a group with its selected background and its dot. */
@Composable
private fun TopBarIconButtonGroupItem(
    item: TopBarIconButtonItem,
    tint: Color,
    iconSize: Dp,
    selectedBackgroundWidth: Dp,
    tooltipPosition: IconTooltipPosition
) {
    IconTooltip(text = item.tooltip, position = tooltipPosition) {
        Box(
            modifier = item.modifier
                .size(44.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = NoRippleIndicationNodeFactory,
                    onClick = item.onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (item.isSelected) {
                Box(Modifier.requiredSize(width = selectedBackgroundWidth, height = 36.dp).background(MaterialTheme.colorScheme.surface, CircleShape))
            }
            if (item.customContent != null) {
                Box(Modifier.clearAndSetSemantics { contentDescription = item.contentDescription }) { item.customContent() }
            } else if (item.icon != null) {
                Icon(
                    painter = item.icon,
                    contentDescription = item.contentDescription,
                    tint = tint,
                    modifier = Modifier.size(item.iconSize ?: iconSize)
                )
            }
            if (item.showsDot) {
                Box(
                    Modifier
                        .offset(x = DOT_OFFSET_FROM_CENTER, y = -DOT_OFFSET_FROM_CENTER)
                        .size(DOT_SIZE)
                        .background(MaterialTheme.colorScheme.background, CircleShape)
                        .padding(DOT_RING_WIDTH)
                        .background(item.dotColor ?: tint, CircleShape)
                )
            }
        }
    }
}