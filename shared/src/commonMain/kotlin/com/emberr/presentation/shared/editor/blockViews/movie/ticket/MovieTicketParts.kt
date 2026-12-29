// The pieces shared by every movie ticket: the notched shape, stub layouts, poster, title lines, rating and status chip.
package com.emberr.presentation.shared.editor.blockViews.movie.ticket

import com.emberr.presentation.shared.editor.blockViews.movie.PosterColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.toUpperCase
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.model.MovieKind
import com.emberr.domain.util.system.isDesktopPlatform
import emberr.shared.generated.resources.Res
import kotlin.math.roundToInt
import emberr.shared.generated.resources.movie_created_by
import emberr.shared.generated.resources.movie_directed_by
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.text.shrinkToFitOneLine
import com.emberr.presentation.shared.editor.blockViews.movie.MoviePoster
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio
import com.emberr.presentation.shared.editor.blockViews.movie.displayName
import com.emberr.presentation.shared.editor.blockViews.movie.ratingNumberText
import com.emberr.presentation.shared.editor.blockViews.movie.savedPosterColor
import com.emberr.presentation.shared.editor.blockViews.movie.stubColor
import com.emberr.presentation.shared.editor.blockViews.movie.chipContainerColor
import com.emberr.presentation.shared.editor.blockViews.movie.dotColor
import com.emberr.presentation.shared.editor.blockViews.movie.posterColorKey

internal val TicketStubWidth = 164.dp
internal val TicketNotchRadius = 10.dp
private val TicketCornerRadius = 12.dp
internal val TicketPosterCornerRadius = 6.dp
internal val TicketPadding = 16.dp
private val PerforationDashLength = 4.dp
private val StatusChipVerticalPadding = 4.dp
internal val PhonePosterGap = 16.dp
private val PhoneStubVerticalPadding = 10.dp
private val SpacedLabelLetterSpacing = 1.5.sp
internal val DesktopTextLineGap = 6.dp
internal val PhoneTextLineGap = 2.dp
internal val CardHighlightBorderWidth = 2.dp
private val RatingStatusGap = 10.dp
private val RatingLabelGap = 8.dp
private const val RATING_SIZE_SCALE = 2f
private const val RATING_LINE_HEIGHT_SCALE = 1.15f
private const val TICKET_LINE_ALPHA = 0.35f
internal val TicketStubContentHorizontalPadding = 12.dp
private val TicketLineWidth = 1.dp
private val StatusChipHorizontalPadding = 10.dp
private val StatusDotSize = 8.dp
private val StatusDotToLabelGap = 6.dp
private val StatusLabelLetterSpacing = 1.sp
private const val MISSING_RATING_TEXT = "–"
internal const val TMDB_LABEL = "TMDB"

internal val MovieTicketShape: Shape = TicketShape(stubSize = TicketStubWidth, notchRadius = TicketNotchRadius)

/** A rounded ticket outline with two half-circle notches cut where the stub meets the main part. */
internal class TicketShape(
    private val stubSize: Dp,
    private val notchRadius: Dp,
    private val stubIsAtBottom: Boolean = false
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val stubSizePx = with(density) { stubSize.toPx() }
        val notchRadiusPx = with(density) { notchRadius.toPx() }
        val cornerRadius = with(density) { TicketCornerRadius.toPx() }
        val notchCenters = if (stubIsAtBottom) {
            listOf(Offset(0f, size.height - stubSizePx), Offset(size.width, size.height - stubSizePx))
        } else {
            listOf(Offset(size.width - stubSizePx, 0f), Offset(size.width - stubSizePx, size.height))
        }
        val ticket = Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(cornerRadius))) }
        val notches = Path().apply {
            notchCenters.forEach { center -> addOval(Rect(center = center, radius = notchRadiusPx)) }
        }
        return Outline.Generic(Path.combine(PathOperation.Difference, ticket, notches))
    }
}

/** Lays out a ticket with its main part on the left and a coloured, perforated stub on the right. */
@Composable
internal fun BoxScope.SideStubTicketLayout(
    details: MovieDetails,
    stubWidth: Dp,
    notchRadius: Dp,
    mainPart: @Composable (Modifier) -> Unit,
    stub: @Composable BoxScope.() -> Unit
) {
    mainPart(Modifier.fillMaxWidth().padding(end = stubWidth))
    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier = Modifier
                .width(stubWidth)
                .fillMaxHeight()
                .ticketStub(stubColor = animatedStubColor(savedPosterColor(details.posterColorKey)), perforationColor = ticketLineColor(), notchRadius = notchRadius),
            content = stub
        )
    }
}

/** Lays out a ticket with its main part on top and a coloured, perforated stub along the bottom. */
@Composable
internal fun BottomStubTicketLayout(
    details: MovieDetails,
    stubHeight: Dp,
    notchRadius: Dp,
    stubHorizontalPadding: Dp,
    modifier: Modifier,
    mainPart: @Composable () -> Unit,
    stub: @Composable BoxScope.() -> Unit
) {
    Column(modifier = modifier) {
        mainPart()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(stubHeight)
                .ticketStub(
                    stubColor = animatedStubColor(savedPosterColor(details.posterColorKey)),
                    perforationColor = ticketLineColor(),
                    notchRadius = notchRadius,
                    stubIsAtBottom = true
                )
                .padding(horizontal = stubHorizontalPadding),
            contentAlignment = Alignment.CenterStart,
            content = stub
        )
    }
}

/** Returns the height of a phone ticket's bottom stub, sized to fit the status chip. */
@Composable
internal fun phoneStubHeight(): Dp =
    with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() } +
        StatusChipVerticalPadding * 2 + PhoneStubVerticalPadding * 2

/** Remembers the ticket outline for a ticket whose stub runs along the bottom. */
@Composable
internal fun rememberBottomStubShape(stubHeight: Dp, notchRadius: Dp): Shape =
    remember(stubHeight, notchRadius) { TicketShape(stubSize = stubHeight, notchRadius = notchRadius, stubIsAtBottom = true) }

/** Shows a title's poster, stretched to the size its parent gives it. */
@Composable
internal fun TicketPoster(details: MovieDetails, width: Dp, cornerRadius: Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier, propagateMinConstraints = true) {
        MoviePoster(
            filePath = details.posterFilePath,
            url = details.posterUrl,
            width = width,
            cornerRadius = cornerRadius,
            savesPosterColor = true
        )
    }
}

/** Shows the kind and year, the title, and the director or cast line of a movie or show. */
@Composable
internal fun TicketTitleLines(
    details: MovieDetails,
    credit: String?,
    showsAsWatched: Boolean,
    verticalArrangement: Arrangement.Vertical,
    modifier: Modifier = Modifier,
    creditStyle: TextStyle = MaterialTheme.typography.labelSmall,
    scrollsLongText: Boolean = false,
    kindAndYearModifier: Modifier = Modifier
) {
    CardTitleLines(
        kindAndYear = kindAndYearText(details.kind.displayName(), details.yearText),
        title = details.title,
        credit = credit,
        isCrossedOut = showsAsWatched,
        verticalArrangement = verticalArrangement,
        modifier = modifier,
        creditStyle = creditStyle,
        scrollsLongText = scrollsLongText,
        kindAndYearModifier = kindAndYearModifier
    )
}

/** Joins a kind and a year, such as "Movie · 2021", leaving out an unknown year. */
internal fun kindAndYearText(kind: String, year: String): String = listOf(kind, year).filter { it.isNotBlank() }.joinToString(" · ")

/** Shows a title's kind and year, its name, and who made it, the same way for movies, shows and books. */
@Composable
internal fun CardTitleLines(
    kindAndYear: String,
    title: String,
    credit: String?,
    isCrossedOut: Boolean,
    verticalArrangement: Arrangement.Vertical,
    modifier: Modifier = Modifier,
    creditStyle: TextStyle = MaterialTheme.typography.labelSmall,
    scrollsLongText: Boolean = false,
    kindAndYearModifier: Modifier = Modifier
) {
    val textModifier = if (scrollsLongText) Modifier.loopingMarquee() else Modifier
    val textOverflow = if (scrollsLongText) TextOverflow.Clip else TextOverflow.Ellipsis
    Column(modifier = modifier, verticalArrangement = verticalArrangement) {
        SpacedLabel(
            text = kindAndYear,
            modifier = textModifier.then(kindAndYearModifier)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = if (isCrossedOut) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
            textDecoration = if (isCrossedOut) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = textOverflow,
            modifier = textModifier
        )
        credit?.let {
            Text(
                text = it,
                style = creditStyle,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = textOverflow,
                modifier = textModifier
            )
        }
    }
}

/** Places the poster and text side by side, as tall as the text needs and at least the poster's minimum height. */
@Composable
internal fun PosterBesideText(
    gap: Dp,
    minPosterHeight: Dp,
    modifier: Modifier,
    poster: @Composable () -> Unit,
    text: @Composable () -> Unit
) {
    Layout(contents = listOf(poster, text), modifier = modifier) { (posterParts, textParts), constraints ->
        val textPart = textParts.first()
        val gapPx = gap.roundToPx()
        val height = maxOf(textPart.minIntrinsicHeight(constraints.maxWidth), minPosterHeight.roundToPx())
        val posterWidth = (height * PosterAspectRatio).roundToInt()
        val posterPlaceable = posterParts.first().measure(Constraints.fixed(posterWidth, height))
        val textWidth = (constraints.maxWidth - posterWidth - gapPx).coerceAtLeast(0)
        val textPlaceable = textPart.measure(Constraints.fixed(textWidth, height))
        layout(constraints.maxWidth, height) {
            posterPlaceable.place(0, 0)
            textPlaceable.place(posterWidth + gapPx, 0)
        }
    }
}

/** Shows a title's rating, or a dash when it has none. */
@Composable
internal fun RatingNumber(rating: Double?, style: TextStyle, modifier: Modifier = Modifier) {
    val ratingText = if (rating != null) ratingNumberText(rating) else MISSING_RATING_TEXT
    Text(
        text = ratingText,
        style = style,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        modifier = modifier
    )
}

/** Shows the rating number with a spaced-out label beside it on the same baseline. */
@Composable
internal fun RatingBesideLabel(
    rating: Double?,
    label: String,
    modifier: Modifier = Modifier,
    labelGap: Dp = RatingLabelGap,
    numberStyle: TextStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
) {
    Row(modifier = modifier) {
        RatingNumber(rating = rating, style = numberStyle, modifier = Modifier.alignByBaseline())
        Spacer(modifier = Modifier.width(labelGap))
        SpacedLabel(text = label, modifier = Modifier.alignByBaseline())
    }
}

/** Returns the gap between a card's text lines on this platform. */
internal fun cardTextLineGap(): Dp = if (isDesktopPlatform) DesktopTextLineGap else PhoneTextLineGap

/** Returns the large rating text style used on the ticket stub. */
@Composable
internal fun bigRatingStyle(): TextStyle = MaterialTheme.typography.titleLarge.let { style ->
    style.copy(
        fontSize = style.fontSize * RATING_SIZE_SCALE,
        lineHeight = style.fontSize * RATING_SIZE_SCALE * RATING_LINE_HEIGHT_SCALE,
        fontWeight = FontWeight.Normal
    )
}

/** Returns the title-sized rating text style used on board, gallery and details tickets. */
@Composable
internal fun titleRatingStyle(): TextStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)

/** Returns the faint color of ticket perforations and the status chip outline. */
@Composable
private fun ticketLineColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = TICKET_LINE_ALPHA)

/** Returns the stub color taken from the poster, fading when it changes. */
@Composable
internal fun animatedStubColor(posterColor: PosterColor?): Color =
    animateColorAsState(posterColor?.stubColor() ?: chipContainerColor()).value

/** Fills the stub with its color and draws the dashed perforation along the edge it shares with the main part. */
private fun Modifier.ticketStub(
    stubColor: Color,
    perforationColor: Color,
    notchRadius: Dp,
    stubIsAtBottom: Boolean = false
): Modifier = background(stubColor).drawBehind {
    val dashLength = PerforationDashLength.toPx()
    val edgeGap = notchRadius.toPx() + dashLength
    drawLine(
        color = perforationColor,
        start = if (stubIsAtBottom) Offset(edgeGap, 0f) else Offset(0f, edgeGap),
        end = if (stubIsAtBottom) Offset(size.width - edgeGap, 0f) else Offset(0f, size.height - edgeGap),
        strokeWidth = TicketLineWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength, dashLength))
    )
}

/** Shows the watch status in a pill; a click moves to the next status. */
@Composable
internal fun TicketStatusChip(block: MovieBlock, onClick: (() -> Unit)?, showsLabel: Boolean = true) {
    StatusPill(
        name = block.watchStatus.displayName(),
        dotColor = block.watchStatus.dotColor(),
        onClick = onClick,
        showsLabel = showsLabel
    )
}

/** Shows a status as a colored dot and its name in an outlined pill. */
@Composable
internal fun StatusPill(name: String, dotColor: Color, onClick: (() -> Unit)?, showsLabel: Boolean = true) {
    val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .border(TicketLineWidth, ticketLineColor(), CircleShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = StatusChipHorizontalPadding, vertical = StatusChipVerticalPadding)
            .height(labelHeight),
        horizontalArrangement = Arrangement.spacedBy(StatusDotToLabelGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(StatusDotSize)
                .background(dotColor, CircleShape)
        )
        if (showsLabel) {
            Text(
                text = name.toUpperCase(Locale.current),
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = StatusLabelLetterSpacing,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                autoSize = shrinkToFitOneLine(MaterialTheme.typography.labelSmall)
            )
        }
    }
}

/** Shows small uppercase text with wide letter spacing, made smaller when it must fit a narrow space. */
@Composable
internal fun SpacedLabel(text: String, modifier: Modifier = Modifier, shrinksToFit: Boolean = false) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        letterSpacing = SpacedLabelLetterSpacing,
        color = MaterialTheme.colorScheme.outline,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = if (shrinksToFit) shrinkToFitOneLine(MaterialTheme.typography.labelSmall) else null,
        modifier = modifier
    )
}

/** Scrolls text that is too long for its space, over and over. */
internal fun Modifier.loopingMarquee(): Modifier = basicMarquee(iterations = Int.MAX_VALUE)

/** Places the rating at the start and the watch status at the end, using the short status when the full one doesn't fit. */
@Composable
internal fun RatingBesideStatus(
    modifier: Modifier,
    rating: @Composable () -> Unit,
    fullStatus: @Composable () -> Unit,
    shortStatus: @Composable () -> Unit
) {
    Layout(contents = listOf(rating, fullStatus, shortStatus), modifier = modifier) { (ratingParts, fullParts, shortParts), constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val ratingPlaceable = ratingParts.first().measure(looseConstraints)
        val gap = RatingStatusGap.roundToPx()
        val fullStatusPlaceable = fullParts.first().measure(looseConstraints)
        val statusPlaceable = if (ratingPlaceable.width + gap + fullStatusPlaceable.width <= constraints.maxWidth) {
            fullStatusPlaceable
        } else {
            shortParts.first().measure(looseConstraints)
        }
        layout(constraints.maxWidth, constraints.maxHeight) {
            ratingPlaceable.place(0, (constraints.maxHeight - ratingPlaceable.height) / 2)
            statusPlaceable.place(
                constraints.maxWidth - statusPlaceable.width,
                (constraints.maxHeight - statusPlaceable.height) / 2
            )
        }
    }
}

/** Returns the "Directed by" or "Created by" line for the title, or null when it has no credits. */
@Composable
internal fun MovieDetails.creditLine(): String? {
    if (creditNames.isEmpty()) return null
    val names = creditNames.joinToString(", ")
    return if (kind == MovieKind.MOVIE) {
        stringResource(Res.string.movie_directed_by, names)
    } else {
        stringResource(Res.string.movie_created_by, names)
    }
}
