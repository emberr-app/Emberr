// The movie or show block's ticket card and the shimmering placeholder shown while it loads.
package com.emberr.presentation.shared.editor.blockViews.movie.ticket

import androidx.compose.foundation.LocalIndication
import com.emberr.presentation.shared.components.menus.opensMobileMenuOnHold
import com.emberr.presentation.shared.components.menus.mobileMenuArea
import com.emberr.presentation.shared.components.menus.mobileMenuTrigger
import com.emberr.presentation.shared.components.menus.rememberMobileMenuAnchor
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.model.MovieKind
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.visuals.emberrBorderColor
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.ellipsis
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.movie_delete_block
import emberr.shared.generated.resources.movie_genre
import emberr.shared.generated.resources.movie_options
import emberr.shared.generated.resources.movie_remove_from_watchlist
import emberr.shared.generated.resources.movie_runtime
import emberr.shared.generated.resources.movie_seasons
import emberr.shared.generated.resources.movie_show_details
import emberr.shared.generated.resources.movie_tmdb_rating
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.visuals.ShimmerColors
import com.emberr.presentation.shared.components.visuals.rememberShimmerProgress
import com.emberr.presentation.shared.components.visuals.shimmer
import com.emberr.presentation.shared.editor.blockViews.callout.outlinedInsideCallout
import com.emberr.presentation.shared.editor.move.marksBlockGutterLine
import com.emberr.presentation.shared.editor.blockViews.movie.MovieBlockEditor
import com.emberr.presentation.shared.editor.blockViews.movie.MovieDetailsDialog
import com.emberr.presentation.shared.editor.blockViews.movie.TitleCardSelection
import com.emberr.presentation.shared.editor.blockViews.movie.titleSelectionMouseClicks
import com.emberr.presentation.shared.editor.blockViews.movie.TitleSelectionCheckbox
import com.emberr.presentation.shared.editor.blockViews.movie.MovieOptionsMenu
import com.emberr.presentation.shared.editor.blockViews.movie.BlockOptionsMenuAnchorInset
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio
import com.emberr.presentation.shared.editor.blockViews.movie.chipContainerColor
import com.emberr.presentation.shared.editor.blockViews.movie.minutesText
import com.emberr.presentation.shared.editor.blockViews.movie.MovieSkeletonLine
import com.emberr.presentation.shared.editor.blockViews.movie.isWatched

private val TicketPosterWidth = 88.dp
private val TicketPosterGap = 20.dp
private val PhonePosterWidth = 64.dp
private val PhoneNotchRadius = 9.dp
private val SkeletonLineGap = 9.dp
private val OptionsButtonInset = 8.dp
private val DesktopOptionsIconPadding = 6.dp
private val DesktopOptionsIconSize = 16.dp
private val PhoneOptionsIconSize = 18.dp
private val PhoneTitleEndSpace = 24.dp
private val DesktopTitleEndSpace = 28.dp
private val FactsDividerTopPadding = 12.dp
private val FactsDividerBottomPadding = 10.dp
private val FactsDividerThickness = 0.5.dp
private val TicketFactGap = 24.dp
private val FactsToDetailsLinkGap = 16.dp
private val DetailsLinkCornerRadius = 4.dp
private val DetailsLinkPadding = 2.dp
private val RatingToStatusGap = 14.dp
private val FactLabelGap = 4.dp
private val DesktopSkeletonLinesTopPadding = 4.dp
private val DesktopSkeletonLines = listOf(0.25f to 10.dp, 0.5f to 20.dp, 0.4f to 12.dp)
private val PhoneSkeletonLines = listOf(0.35f to 10.dp, 0.7f to 20.dp, 0.5f to 12.dp)
private const val NEWLY_ADDED_HIGHLIGHT_ALPHA = 0.5f
private const val DETAILS_LINK_ALPHA = 0.8f
private const val SKELETON_BASE_ALPHA = 0.06f
private const val SKELETON_HIGHLIGHT_ALPHA = 0.14f

/** Shows a movie or show as a ticket card with its options menu; clicking the poster or Show details opens its details. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MovieTicketCard(
    block: MovieBlock,
    details: MovieDetails,
    editor: MovieBlockEditor?,
    inBlockSelectionMode: Boolean,
    onToggleBlockSelection: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    isInWatchlist: Boolean = false,
    isNewlyAdded: Boolean = false,
    watchlistSelection: TitleCardSelection? = null,
    runAfterKeyboardCloses: (() -> Unit) -> Unit = { it() }
) {
    val hoverSource = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    var isMenuOpen by remember { mutableStateOf(false) }
    var isDetailsOpen by remember { mutableStateOf(false) }
    val openDetails = if (inBlockSelectionMode) onToggleBlockSelection else ({ runAfterKeyboardCloses { isDetailsOpen = true } })
    val onStatusClick = when {
        editor == null -> null
        inBlockSelectionMode -> onToggleBlockSelection
        else -> ({ editor.moveToNextWatchStatus(block) })
    }
    val phoneStubHeight = phoneStubHeight()
    val shape = if (isDesktopPlatform) MovieTicketShape else rememberBottomStubShape(phoneStubHeight, PhoneNotchRadius)

    if (isDetailsOpen) {
        MovieDetailsDialog(
            block = block,
            details = details,
            editor = editor,
            onDismiss = { isDetailsOpen = false }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                when {
                    watchlistSelection?.isSelected == true -> Modifier.border(CardHighlightBorderWidth, MaterialTheme.colorScheme.primary, shape)
                    isNewlyAdded -> Modifier.border(CardHighlightBorderWidth, MaterialTheme.colorScheme.primary.copy(alpha = NEWLY_ADDED_HIGHLIGHT_ALPHA), shape)
                    else -> Modifier
                }
            )
            .clip(shape)
            .outlinedInsideCallout(shape)
            .hoverable(hoverSource)
            .titleSelectionMouseClicks(watchlistSelection)
            .then(
                if (watchlistSelection != null) {
                    Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (watchlistSelection.isSelecting) watchlistSelection.onToggle() },
                        onLongClick = {
                            if (watchlistSelection.isSelecting) watchlistSelection.onToggle() else watchlistSelection.onStartSelecting()
                        }
                    )
                } else {
                    Modifier
                }
            )
    ) {
        if (isDesktopPlatform) {
            SideStubTicketLayout(
                details = details,
                stubWidth = TicketStubWidth,
                notchRadius = TicketNotchRadius,
                mainPart = { mainPartModifier ->
                    TicketMainPart(block = block, details = details, onOpenDetails = openDetails, modifier = mainPartModifier)
                }
            ) {
                TicketStub(block = block, details = details, onStatusClick = onStatusClick)
            }
        } else {
            PhoneTicketContent(
                block = block,
                details = details,
                stubHeight = phoneStubHeight,
                onOpenDetails = openDetails,
                onLongPress = when {
                    watchlistSelection == null -> onToggleBlockSelection
                    watchlistSelection.isSelecting -> watchlistSelection.onToggle
                    else -> watchlistSelection.onStartSelecting
                },
                onStatusClick = onStatusClick
            )
        }

        val cornerModifier = Modifier
            .align(Alignment.TopEnd)
            .padding(top = OptionsButtonInset, end = if (isDesktopPlatform) TicketStubWidth + OptionsButtonInset else OptionsButtonInset)
        if (watchlistSelection?.isSelecting == true) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = watchlistSelection.onToggle
                    )
            )
            TitleSelectionCheckbox(isSelected = watchlistSelection.isSelected, modifier = cornerModifier)
        } else if (editor != null) {
            val optionsMenuAnchor = rememberMobileMenuAnchor()
            Box(
                modifier = cornerModifier.then(
                    if (isDesktopPlatform) {
                        Modifier
                    } else {
                        Modifier
                            .mobileMenuArea(optionsMenuAnchor)
                            .mobileMenuTrigger(optionsMenuAnchor)
                            .opensMobileMenuOnHold(optionsMenuAnchor) { runAfterKeyboardCloses { isMenuOpen = true } }
                    }
                )
            ) {
                if (!isDesktopPlatform || isHovered || isMenuOpen) {
                    val optionsLabel = stringResource(Res.string.movie_options)
                    IconTooltip(text = optionsLabel) {
                        Icon(
                            painter = painterResource(Res.drawable.ellipsis),
                            contentDescription = optionsLabel,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = null,
                                    indication = if (isDesktopPlatform) LocalIndication.current else null
                                ) { runAfterKeyboardCloses { isMenuOpen = true } }
                                .padding(if (isDesktopPlatform) DesktopOptionsIconPadding else BlockOptionsMenuAnchorInset)
                                .size(if (isDesktopPlatform) DesktopOptionsIconSize else PhoneOptionsIconSize)
                        )
                    }
                }
                MovieOptionsMenu(
                    anchor = optionsMenuAnchor,
                    expanded = isMenuOpen,
                    title = details.title,
                    onDismiss = { isMenuOpen = false },
                    onChangeTitle = if (isInWatchlist) null else ({ editor.changeTitle(block.id) }),
                    onRefreshDetails = { editor.refreshDetails(block.id, details) },
                    deleteLabel = if (isInWatchlist) stringResource(Res.string.movie_remove_from_watchlist) else stringResource(Res.string.movie_delete_block),
                    onDelete = onDelete
                )
            }
        }
    }
}

/** Shows the phone ticket: poster and title lines on top, rating and watch status on the bottom stub. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhoneTicketContent(
    block: MovieBlock,
    details: MovieDetails,
    stubHeight: Dp,
    onOpenDetails: () -> Unit,
    onLongPress: () -> Unit,
    onStatusClick: (() -> Unit)?
) {
    BottomStubTicketLayout(
        details = details,
        stubHeight = stubHeight,
        notchRadius = PhoneNotchRadius,
        stubHorizontalPadding = TicketPadding,
        modifier = Modifier.fillMaxWidth(),
        mainPart = {
            PosterBesideText(
                gap = PhonePosterGap,
                minPosterHeight = PhonePosterWidth / PosterAspectRatio,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .combinedClickable(onClick = onOpenDetails, onLongClick = onLongPress)
                    .padding(TicketPadding),
                poster = { TicketPoster(details = details, width = PhonePosterWidth, cornerRadius = TicketPosterCornerRadius) }
            ) {
                TicketTitleLines(
                    details = details,
                    credit = details.creditLine(),
                    showsAsWatched = block.isWatched,
                    verticalArrangement = Arrangement.spacedBy(PhoneTextLineGap, Alignment.CenterVertically),
                    modifier = Modifier.padding(end = PhoneTitleEndSpace)
                )
            }
        }
    ) {
        RatingBesideStatus(
            modifier = Modifier.fillMaxSize(),
            rating = { RatingBesideLabel(details = details, label = stringResource(Res.string.movie_tmdb_rating)) },
            fullStatus = { TicketStatusChip(block = block, onClick = onStatusClick) },
            shortStatus = { TicketStatusChip(block = block, onClick = onStatusClick, showsLabel = false) }
        )
    }
}

/** Shows the desktop ticket's poster beside its title lines, facts and Show details link. */
@Composable
private fun TicketMainPart(
    block: MovieBlock,
    details: MovieDetails,
    onOpenDetails: () -> Unit,
    modifier: Modifier
) {
    PosterBesideText(
        gap = TicketPosterGap,
        minPosterHeight = TicketPosterWidth / PosterAspectRatio,
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(TicketPadding),
        poster = {
            TicketPoster(
                details = details,
                width = TicketPosterWidth,
                cornerRadius = TicketPosterCornerRadius,
                modifier = Modifier
                    .clip(RoundedCornerShape(TicketPosterCornerRadius))
                    .clickable(onClick = onOpenDetails)
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.SpaceBetween) {
            TicketTitleLines(
                details = details,
                credit = details.creditLine(),
                showsAsWatched = block.isWatched,
                verticalArrangement = Arrangement.spacedBy(DesktopTextLineGap),
                modifier = Modifier.padding(end = DesktopTitleEndSpace),
                creditStyle = MaterialTheme.typography.bodyLarge,
                kindAndYearModifier = Modifier.marksBlockGutterLine()
            )
            Column {
                HorizontalDivider(
                    modifier = Modifier.padding(top = FactsDividerTopPadding, bottom = FactsDividerBottomPadding),
                    thickness = FactsDividerThickness,
                    color = emberrBorderColor
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(TicketFactGap)
                    ) {
                        details.lengthFact()?.let { (label, value) -> TicketFact(label = label, value = value) }
                        if (details.genres.isNotEmpty()) {
                            TicketFact(label = stringResource(Res.string.movie_genre), value = details.genres.joinToString(" / "))
                        }
                    }
                    Spacer(modifier = Modifier.width(FactsToDetailsLinkGap))
                    Text(
                        text = stringResource(Res.string.movie_show_details),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = DETAILS_LINK_ALPHA),
                        textDecoration = TextDecoration.Underline,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(DetailsLinkCornerRadius))
                            .clickable(onClick = onOpenDetails)
                            .padding(DetailsLinkPadding)
                    )
                }
            }
        }
    }
}

/** Shows the desktop ticket stub: the big rating, its label and the watch status. */
@Composable
private fun TicketStub(
    block: MovieBlock,
    details: MovieDetails,
    onStatusClick: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = TicketStubContentHorizontalPadding, vertical = TicketPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RatingNumber(details = details, style = bigRatingStyle())
        SpacedLabel(text = stringResource(Res.string.movie_tmdb_rating))
        Spacer(modifier = Modifier.height(RatingToStatusGap))
        TicketStatusChip(block = block, onClick = onStatusClick)
    }
}

/** Shows a small label above a value, such as the runtime or genre. */
@Composable
private fun TicketFact(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(FactLabelGap)) {
        SpacedLabel(text = label)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Returns the runtime of a movie or the season count of a show, as a label and value, when known. */
@Composable
private fun MovieDetails.lengthFact(): Pair<String, String>? = when (kind) {
    MovieKind.MOVIE -> runtimeMinutes?.let { stringResource(Res.string.movie_runtime) to minutesText(it) }
    MovieKind.SHOW -> seasonCount?.let { stringResource(Res.string.movie_seasons) to it.toString() }
}

/** Shows a shimmering placeholder ticket while a title's details load. */
@Composable
internal fun MovieTicketLoading() {
    if (isDesktopPlatform) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(MovieTicketShape)
        ) {
            TicketSkeletonMainPart(
                posterWidth = TicketPosterWidth,
                posterGap = TicketPosterGap,
                lineSizes = DesktopSkeletonLines,
                linesTopPadding = DesktopSkeletonLinesTopPadding,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(TicketStubWidth)
                    .fillMaxHeight()
                    .background(chipContainerColor())
            )
        }
    } else {
        val stubHeight = phoneStubHeight()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(rememberBottomStubShape(stubHeight, PhoneNotchRadius))
        ) {
            TicketSkeletonMainPart(
                posterWidth = PhonePosterWidth,
                posterGap = PhonePosterGap,
                lineSizes = PhoneSkeletonLines,
                linesTopPadding = 0.dp,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stubHeight)
                    .background(chipContainerColor())
            )
        }
    }
}

/** Shows the shimmering poster and text lines of the loading ticket. */
@Composable
private fun TicketSkeletonMainPart(
    posterWidth: Dp,
    posterGap: Dp,
    lineSizes: List<Pair<Float, Dp>>,
    linesTopPadding: Dp,
    verticalAlignment: Alignment.Vertical,
    modifier: Modifier
) {
    val progress = rememberShimmerProgress()
    val shimmerColors = ShimmerColors(
        base = MaterialTheme.colorScheme.onSurface.copy(alpha = SKELETON_BASE_ALPHA),
        highlight = MaterialTheme.colorScheme.onSurface.copy(alpha = SKELETON_HIGHLIGHT_ALPHA)
    )
    Row(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surface)
            .padding(TicketPadding),
        horizontalArrangement = Arrangement.spacedBy(posterGap),
        verticalAlignment = verticalAlignment
    ) {
        Box(
            modifier = Modifier
                .width(posterWidth)
                .aspectRatio(PosterAspectRatio)
                .clip(RoundedCornerShape(TicketPosterCornerRadius))
                .shimmer(progress, shimmerColors)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = linesTopPadding),
            verticalArrangement = Arrangement.spacedBy(SkeletonLineGap)
        ) {
            lineSizes.forEach { (widthFraction, height) ->
                MovieSkeletonLine(widthFraction = widthFraction, height = height, progress = progress, colors = shimmerColors)
            }
        }
    }
}
