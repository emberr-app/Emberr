package com.emberr.presentation.shared.components.layout

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.emberr.presentation.BOTTOM_BAR_BOTTOM_PADDING
import com.emberr.presentation.BottomBarSearchField
import com.emberr.presentation.COMPACT_BOTTOM_BAR_BOTTOM_PADDING
import com.emberr.presentation.COMPACT_BOTTOM_BAR_PILL_HEIGHT
import com.emberr.presentation.EXPANDED_BOTTOM_BAR_PILL_HEIGHT
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBorder
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.search
import org.jetbrains.compose.resources.painterResource

@Composable
fun EmberrFloatingSearchBar(
    isOpen: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    placeholder: String,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    isCompactWhenClosed: Boolean = false,
    isShrunk: Boolean = false
) {
    val isClosedAndShrunk = isShrunk && !isOpen
    val shrinkProgress by animateFloatAsState(
        targetValue = if (isClosedAndShrunk) 1f else 0f,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing)
    )
    val pillHeight = lerp(EXPANDED_BOTTOM_BAR_PILL_HEIGHT, COMPACT_BOTTOM_BAR_PILL_HEIGHT, shrinkProgress)
    val bottomGap = lerp(BOTTOM_BAR_BOTTOM_PADDING, COMPACT_BOTTOM_BAR_BOTTOM_PADDING, shrinkProgress)
    val closedContentScale = pillHeight / EXPANDED_BOTTOM_BAR_PILL_HEIGHT
    val keyboardInsets = WindowInsets.ime
    val navigationBarInsets = WindowInsets.navigationBars
    val fillsWidthWhenClosed = if (isCompactWhenClosed) Modifier else Modifier.fillMaxWidth()

    Box(
        modifier = modifier
            .offset {
                val keyboardLift = keyboardInsets.getBottom(this) - navigationBarInsets.getBottom(this)
                IntOffset(0, -keyboardLift.coerceAtLeast(0))
            }
            .navigationBarsPadding()
            .padding(bottom = bottomGap),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            modifier = Modifier
                .then(fillsWidthWhenClosed)
                .height(pillHeight)
                .emberrBorder(CircleShape)
                .customEmberrShadow(CircleShape)
                .clip(CircleShape)
                .emberrBlur(hazeState, EmberrBlur.Regular)
        ) {
            AnimatedContent(
                targetState = isOpen,
                transitionSpec = {
                    (fadeIn(tween(200)) togetherWith fadeOut(tween(150)))
                        .using(SizeTransform { _, _ -> tween(durationMillis = 350, easing = FastOutSlowInEasing) })
                },
                modifier = Modifier.fillMaxHeight().padding(6.dp)
            ) { showsSearchField ->
                if (showsSearchField) {
                    BottomBarSearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        onCloseClick = { if (query.isEmpty()) onClose() else onQueryChange("") },
                        placeholder = placeholder
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .then(fillsWidthWhenClosed)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = NoRippleIndicationNodeFactory,
                                onClick = onOpen
                            )
                            .padding(horizontal = 14.dp * closedContentScale),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(Res.drawable.search),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                            modifier = Modifier.size(18.dp * closedContentScale)
                        )
                        Spacer(modifier = Modifier.width(10.dp * closedContentScale))
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            fontSize = MaterialTheme.typography.bodyLarge.fontSize * closedContentScale,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
