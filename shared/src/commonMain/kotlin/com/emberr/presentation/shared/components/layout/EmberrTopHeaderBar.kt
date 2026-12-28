// The shared top bar of the screens: back button, title, buttons on the right and the fade behind them.
package com.emberr.presentation.shared.components.layout

import androidx.compose.animation.core.Easing
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.data.local.prefs.SettingsManager
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.TopBarFadeStyle
import com.emberr.presentation.shared.components.buttons.NoRippleIndicationNodeFactory
import com.emberr.presentation.shared.components.buttons.TopBarIconButton
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.stableStatusBarsPadding
import com.emberr.ui.theme.LocalHoldsPaperGrainStill
import com.emberr.ui.theme.stillPaperGrain
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.hazeEffect
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.chevron_left
import emberr.shared.generated.resources.common_back
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

val TopHeaderBarButtonSize = 44.dp

private val DefaultTitleSideInset = 56.dp

val TopEdgeGradientHeight = 200.dp

private const val TopEdgeGradientStopCount = 24

private val MobileFlatFadeExtraGap = 6.dp

val TopEdgeBlurHeight = if (isDesktopPlatform) 100.dp else 140.dp

/** How far the header background has faded in, and how strong the fill of its buttons is once it has. */
data class TopHeaderButtonTint(val fadeProgress: Float, val fullTintAlpha: Float)

val LocalTopHeaderButtonTint = compositionLocalOf { TopHeaderButtonTint(fadeProgress = 0f, fullTintAlpha = 0f) }

private val TopEdgeFadeEasing = Easing { position -> smoothStep(position) }

private val TopEdgeBlurFade = HazeProgressive.verticalGradient(
    easing = TopEdgeFadeEasing,
    startIntensity = 1f,
    endIntensity = 0f
)

/** Where a header puts its title. */
enum class TopHeaderTitlePlacement { Center, Start }

val TopHeaderBarTopPadding: Dp
    get() = if (isDesktopPlatform) 20.dp else 10.dp

/** Space above the header of a desktop page, which starts under the top row or at the top of the window. */
val PageHeaderTopPadding: Dp
    get() = if (isDesktopPlatform) 12.dp else TopHeaderBarTopPadding

val MobileStartTitleExtraPadding = 4.dp

/** The usual padding around a header, with the same space on both sides. */
fun topHeaderBarPadding(
    top: Dp = TopHeaderBarTopPadding,
    horizontal: Dp = 16.dp,
    bottom: Dp = 0.dp
): PaddingValues = PaddingValues(start = horizontal, end = horizontal, top = top, bottom = bottom)

/** Shows a screen's top bar over its content; the fade chosen in the settings is drawn behind it, on desktop only where a screen asks for it or tabs are off. */
@Composable
fun EmberrTopHeaderBar(
    modifier: Modifier = Modifier,
    title: String = "",
    titlePlacement: TopHeaderTitlePlacement = TopHeaderTitlePlacement.Center,
    titleVisibility: Float = 1f,
    titleStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    titleFontWeight: FontWeight = FontWeight.Bold,
    titleSideInset: Dp = DefaultTitleSideInset,
    titlePadding: PaddingValues = PaddingValues(0.dp),
    titleLeadingIcon: (@Composable () -> Unit)? = null,
    titleTrailingIcon: (@Composable () -> Unit)? = null,
    onTitleClick: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    showBackButton: Boolean = true,
    reserveBackButtonSpace: Boolean = true,
    backIcon: Painter = painterResource(Res.drawable.chevron_left),
    backContentDescription: String = stringResource(Res.string.common_back),
    backTooltip: String? = null,
    backButtonTint: Color = MaterialTheme.colorScheme.primary,
    backButtonBackground: Color = Color.Transparent,
    onBackClick: () -> Unit = {},
    background: Color = Color.Transparent,
    showsBackgroundOnDesktop: Boolean = LocalIsPageWithoutTabs.current,
    topEdgeFadeAlpha: Float = 1f,
    topEdgeColor: Color = MaterialTheme.colorScheme.background,
    topEdgeGradientHeight: Dp = TopEdgeGradientHeight,
    topEdgeBlurHeight: Dp = TopEdgeBlurHeight,
    flatFadeHeight: Dp? = null,
    flatFadeExtendsBelowBy: Dp? = null,
    hazeState: HazeState? = null,
    hazeStyle: HazeStyle = EmberrBlur.Regular,
    applyStatusBarPadding: Boolean = !isDesktopPlatform,
    contentPadding: PaddingValues = topHeaderBarPadding(),
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    onPositioned: (LayoutCoordinates) -> Unit = {},
    leadingContent: @Composable RowScope.() -> Unit = {},
    centerContent: (@Composable RowScope.() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    overlayContent: @Composable BoxScope.() -> Unit = {}
) {
    val fadeStyle = rememberTopBarFadeStyle(showsBackgroundOnDesktop)
    val isFadeProgressive = rememberTopBarFadeProgressive(fadeStyle)
    val topEdgeGradient = rememberTopEdgeGradient(topEdgeColor)

    val showColorFade = fadeStyle == TopBarFadeStyle.COLOR &&
        topEdgeFadeAlpha > 0f &&
        topEdgeGradientHeight > 0.dp
    val showBlurFade = fadeStyle == TopBarFadeStyle.BLUR &&
        topEdgeFadeAlpha > 0f &&
        topEdgeBlurHeight > 0.dp
    val blurBandSource = if (showBlurFade) hazeState else null

    CompositionLocalProvider(LocalHoldsPaperGrainStill provides true) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(background)
        ) {
            if (!isFadeProgressive) {
                val defaultFlatFadeExtraHeight = contentPadding.calculateTopPadding() - contentPadding.calculateBottomPadding() +
                    if (isDesktopPlatform) 0.dp else MobileFlatFadeExtraGap
                val flatFadeExtraHeight = flatFadeExtendsBelowBy ?: defaultFlatFadeExtraHeight

                if (showColorFade) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .flatFadeBox(flatFadeHeight, flatFadeExtraHeight)
                            .stillPaperGrain(RectangleShape)
                            .drawBehind { drawRect(color = topEdgeColor, alpha = topEdgeFadeAlpha.coerceIn(0f, 1f)) }
                    )
                }

                if (blurBandSource != null) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .flatFadeBox(flatFadeHeight, flatFadeExtraHeight)
                            .stillPaperGrain(RectangleShape)
                            .hazeEffect(blurBandSource, hazeStyle) { alpha = topEdgeFadeAlpha.coerceIn(0f, 1f) }
                    )
                }
            } else {
                if (showColorFade) {
                    TopEdgeColorFadeBand(
                        gradient = topEdgeGradient,
                        fadeHeight = topEdgeGradientHeight,
                        fadeAlpha = topEdgeFadeAlpha
                    )
                }

                if (blurBandSource != null) {
                    TopEdgeBlurBand(
                        hazeState = blurBandSource,
                        hazeStyle = hazeStyle,
                        blurHeight = topEdgeBlurHeight,
                        blurAlpha = topEdgeFadeAlpha
                    )
                }
            }

            CompositionLocalProvider(
                LocalTopHeaderButtonTint provides when (fadeStyle) {
                    TopBarFadeStyle.COLOR -> TopHeaderButtonTint(topEdgeFadeAlpha.coerceIn(0f, 1f), fullTintAlpha = 0.8f)
                    TopBarFadeStyle.BLUR -> TopHeaderButtonTint(topEdgeFadeAlpha.coerceIn(0f, 1f), fullTintAlpha = 0.65f)
                    else -> TopHeaderButtonTint(fadeProgress = 0f, fullTintAlpha = 0f)
                }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (applyStatusBarPadding) Modifier.stableStatusBarsPadding() else Modifier)
                        .padding(contentPadding)
                        .onGloballyPositioned(onPositioned)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = verticalAlignment
                    ) {
                        when {
                            showBackButton -> TopBarIconButton(
                                icon = backIcon,
                                contentDescription = backContentDescription,
                                bgColor = backButtonBackground,
                                tint = backButtonTint,
                                hazeState = hazeState,
                                hazeStyle = hazeStyle,
                                size = TopHeaderBarButtonSize,
                                tooltip = backTooltip,
                                onClick = onBackClick
                            )

                            reserveBackButtonSpace -> Spacer(Modifier.size(TopHeaderBarButtonSize))
                        }

                        leadingContent()

                        if (titlePlacement == TopHeaderTitlePlacement.Start) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 16.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                TopHeaderBarTitle(
                                    text = title,
                                    style = titleStyle,
                                    color = titleColor,
                                    fontWeight = titleFontWeight,
                                    visibility = titleVisibility,
                                    padding = titlePadding,
                                    leadingIcon = titleLeadingIcon,
                                    trailingIcon = titleTrailingIcon,
                                    onClick = onTitleClick,
                                    modifier = titleModifier
                                )
                            }
                        }

                        if (centerContent != null) {
                            centerContent()
                        } else if (titlePlacement != TopHeaderTitlePlacement.Start) {
                            Spacer(Modifier.weight(1f))
                        }

                        actions()
                    }

                    if (titlePlacement == TopHeaderTitlePlacement.Center) {
                        TopHeaderBarTitle(
                            text = title,
                            style = titleStyle,
                            color = titleColor,
                            fontWeight = titleFontWeight,
                            visibility = titleVisibility,
                            padding = titlePadding,
                            leadingIcon = titleLeadingIcon,
                            trailingIcon = titleTrailingIcon,
                            onClick = onTitleClick,
                            modifier = titleModifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .padding(horizontal = titleSideInset)
                        )
                    }

                    overlayContent()
                }
            }
        }
    }
}

/** Follows the header background chosen in the settings; on desktop only where a screen asks for one. */
@Composable
fun rememberTopBarFadeStyle(showsBackgroundOnDesktop: Boolean = false): TopBarFadeStyle {
    if (isDesktopPlatform && !showsBackgroundOnDesktop) return TopBarFadeStyle.NONE
    val settingsManager = koinInject<SettingsManager>()
    val styleName by settingsManager.topBarFadeStyleFlow.collectAsState(
        initial = settingsManager.getTopBarFadeStyle()
    )
    return remember(styleName) {
        val savedStyle = runCatching { TopBarFadeStyle.valueOf(styleName) }.getOrDefault(TopBarFadeStyle.BLUR)
        when {
            savedStyle == TopBarFadeStyle.FALLBACK -> TopBarFadeStyle.COLOR
            savedStyle == TopBarFadeStyle.BLUR && !HazeDefaults.blurEnabled() -> TopBarFadeStyle.COLOR
            else -> savedStyle
        }
    }
}

/** True when the header background fades out towards the bottom; a blur on Windows is always flat. */
@Composable
private fun rememberTopBarFadeProgressive(fadeStyle: TopBarFadeStyle): Boolean {
    val settingsManager = koinInject<SettingsManager>()
    val isProgressive by settingsManager.topBarFadeProgressiveFlow.collectAsState(
        initial = settingsManager.isTopBarFadeProgressive()
    )
    return isProgressive && !fadeStyle.isAlwaysFlatOnThisPlatform
}

/** Makes the smooth fade from the edge color to nothing. */
@Composable
private fun rememberTopEdgeGradient(edgeColor: Color): Brush {
    return remember(edgeColor) {
        val colorStops = Array(TopEdgeGradientStopCount) { stopIndex ->
            val position = stopIndex / (TopEdgeGradientStopCount - 1f)
            position to edgeColor.copy(alpha = 1f - smoothStep(position))
        }
        Brush.verticalGradient(colorStops = colorStops)
    }
}

/** Draws the color fade behind a header without taking up space in the layout. */
@Composable
private fun TopEdgeColorFadeBand(
    gradient: Brush,
    fadeHeight: Dp,
    fadeAlpha: Float
) {
    val fadeHeightInPixels = with(LocalDensity.current) { fadeHeight.roundToPx() }

    Layout(
        content = {
            Box(
                modifier = Modifier.drawBehind {
                    drawRect(brush = gradient, alpha = fadeAlpha.coerceIn(0f, 1f))
                }
            )
        },
        measurePolicy = { measurables, constraints ->
            val bandWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
            val band = measurables.first().measure(
                Constraints.fixed(bandWidth, fadeHeightInPixels)
            )
            layout(width = 0, height = 0) {
                band.place(0, 0)
            }
        }
    )
}

/** Draws the blur that fades out behind a header without taking up space in the layout. */
@Composable
private fun TopEdgeBlurBand(
    hazeState: HazeState,
    hazeStyle: HazeStyle,
    blurHeight: Dp,
    blurAlpha: Float
) {
    val blurHeightInPixels = with(LocalDensity.current) { blurHeight.roundToPx() }

    Layout(
        content = {
            Box(
                modifier = Modifier.hazeEffect(hazeState, hazeStyle) {
                    alpha = blurAlpha.coerceIn(0f, 1f)
                    progressive = TopEdgeBlurFade
                }
            )
        },
        measurePolicy = { measurables, constraints ->
            val bandWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
            val band = measurables.first().measure(
                Constraints.fixed(bandWidth, blurHeightInPixels)
            )
            layout(width = 0, height = 0) {
                band.place(0, 0)
            }
        }
    )
}

/** Turns an even 0 to 1 movement into one that starts and ends softly. */
private fun smoothStep(position: Float): Float = position * position * (3f - 2f * position)

/** Lets a flat header background be taller than the header while the header keeps its own size. */
private fun Modifier.flatFadeBox(fixedHeight: Dp?, extraHeight: Dp): Modifier = layout { measurable, constraints ->
    val height = (fixedHeight?.roundToPx() ?: (constraints.maxHeight + extraHeight.roundToPx())).coerceAtLeast(0)
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, height))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
}

/** The title of a header with its icons. */
@Composable
private fun TopHeaderBarTitle(
    text: String,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight,
    visibility: Float,
    padding: PaddingValues,
    leadingIcon: (@Composable () -> Unit)?,
    trailingIcon: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    if (text.isEmpty() && leadingIcon == null && trailingIcon == null) return

    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = modifier
            .graphicsLayer { alpha = visibility }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        enabled = visibility > 0f,
                        interactionSource = interactionSource,
                        indication = NoRippleIndicationNodeFactory,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(padding),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(8.dp))
        }

        Text(
            text = text,
            style = style,
            fontWeight = fontWeight,
            color = color,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )

        if (trailingIcon != null) {
            Spacer(Modifier.width(4.dp))
            trailingIcon()
        }
    }
}
