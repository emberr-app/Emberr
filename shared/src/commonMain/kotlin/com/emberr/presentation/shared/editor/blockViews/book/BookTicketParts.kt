// The pieces shared by every book ticket: the cover picture and the tail that looks like a back cover with its pages.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookDetails
import com.emberr.presentation.shared.editor.blockViews.movie.MoviePoster
import com.emberr.presentation.shared.editor.blockViews.movie.posterColorKeyOf
import com.emberr.presentation.shared.editor.blockViews.movie.savedPosterColor
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.animatedStubColor
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book

internal val BookTicketShape = RoundedCornerShape(12.dp)
internal val SidePagesThickness = 14.dp
private val BottomPagesThickness = 9.dp
private val PageThickness = 2.5.dp
private val PageGap = 1.dp
private val FoldShadowLength = 10.dp
private val LightPageColor = Color(0xFFFFFDF8)
private val LightPageGapColor = Color(0xFFCFC9BD)
private val DarkPageColor = Color(0xFFCFCAC0)
private val DarkPageGapColor = Color(0xFF8D877B)
private const val LIGHT_FOLD_SHADOW_ALPHA = 0.1f
private const val DARK_FOLD_SHADOW_ALPHA = 0.28f

/** The colors of the tail: the cover, the page edges, the gaps between pages, and the shadow in the fold. */
private data class BookTailColors(val cover: Color, val page: Color, val pageGap: Color, val foldShadow: Color)

/** Returns the tail colors, with the cover color taken from the book's own cover. */
@Composable
private fun bookTailColors(details: BookDetails): BookTailColors {
    val posterColor = savedPosterColor(posterColorKeyOf(details.coverFilePath, details.coverUrl)) ?: savedPosterColor(details.coverUrl)
    val cover = animatedStubColor(posterColor)
    return if (LocalAppIsDark.current) {
        BookTailColors(
            cover = cover,
            page = DarkPageColor,
            pageGap = DarkPageGapColor,
            foldShadow = Color.Black.copy(alpha = DARK_FOLD_SHADOW_ALPHA)
        )
    } else {
        BookTailColors(
            cover = cover,
            page = LightPageColor,
            pageGap = LightPageGapColor,
            foldShadow = Color.Black.copy(alpha = LIGHT_FOLD_SHADOW_ALPHA)
        )
    }
}

/** Lays out a book ticket with its main part on the left, then a tail of page edges and the colored back cover. */
@Composable
internal fun BoxScope.SideTailBookLayout(
    details: BookDetails,
    tailWidth: Dp,
    mainPart: @Composable (Modifier) -> Unit,
    tail: @Composable BoxScope.() -> Unit
) {
    val tailColors = bookTailColors(details)
    mainPart(Modifier.fillMaxWidth().padding(end = tailWidth))
    Box(modifier = Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier = Modifier
                .width(tailWidth)
                .fillMaxHeight()
                .drawBehind { drawSideTail(tailColors) }
                .padding(start = SidePagesThickness),
            content = tail
        )
    }
}

/** Lays out a book ticket with its main part on top, then the page edges and the colored back cover. */
@Composable
internal fun BottomTailBookLayout(
    details: BookDetails,
    tailHeight: Dp,
    tailHorizontalPadding: Dp,
    modifier: Modifier,
    mainPart: @Composable () -> Unit,
    tail: @Composable BoxScope.() -> Unit
) {
    val tailColors = bookTailColors(details)
    Column(modifier = modifier) {
        mainPart()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(tailHeight)
                .drawBehind { drawBottomTail(tailColors) }
                .padding(top = BottomPagesThickness)
                .padding(horizontal = tailHorizontalPadding),
            contentAlignment = Alignment.CenterStart,
            content = tail
        )
    }
}

/** Draws the cover, the shadow in its fold, and upright page edges along its left side. */
private fun DrawScope.drawSideTail(colors: BookTailColors) {
    val pagesWidth = SidePagesThickness.toPx()
    val shadowEnd = pagesWidth + FoldShadowLength.toPx()
    drawRect(colors.cover)
    drawRect(
        brush = Brush.horizontalGradient(listOf(colors.foldShadow, Color.Transparent), startX = pagesWidth, endX = shadowEnd),
        topLeft = Offset(pagesWidth, 0f),
        size = Size(FoldShadowLength.toPx(), size.height)
    )
    drawRect(color = colors.pageGap, size = Size(pagesWidth, size.height))
    pageStartsWithin(pagesWidth).forEach { pageStart ->
        val pageWidth = minOf(PageThickness.toPx(), pagesWidth - pageStart)
        drawRect(color = colors.page, topLeft = Offset(pageStart, 0f), size = Size(pageWidth, size.height))
    }
}

/** Draws the cover, the shadow in its fold, and flat page edges along its top. */
private fun DrawScope.drawBottomTail(colors: BookTailColors) {
    val pagesHeight = BottomPagesThickness.toPx()
    val shadowEnd = pagesHeight + FoldShadowLength.toPx()
    drawRect(colors.cover)
    drawRect(
        brush = Brush.verticalGradient(listOf(colors.foldShadow, Color.Transparent), startY = pagesHeight, endY = shadowEnd),
        topLeft = Offset(0f, pagesHeight),
        size = Size(size.width, FoldShadowLength.toPx())
    )
    drawRect(color = colors.pageGap, size = Size(size.width, pagesHeight))
    pageStartsWithin(pagesHeight).forEach { pageStart ->
        val pageHeight = minOf(PageThickness.toPx(), pagesHeight - pageStart)
        drawRect(color = colors.page, topLeft = Offset(0f, pageStart), size = Size(size.width, pageHeight))
    }
}

/** Lists where each page edge starts within the given thickness. */
private fun DrawScope.pageStartsWithin(thickness: Float): List<Float> {
    val pageStep = (PageThickness + PageGap).toPx()
    return generateSequence(0f) { start -> start + pageStep }.takeWhile { start -> start < thickness }.toList()
}

/** Shows the book's cover, stretched to the size its parent gives it. */
@Composable
internal fun BookTicketCover(details: BookDetails, width: Dp, cornerRadius: Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier, propagateMinConstraints = true) {
        MoviePoster(
            filePath = details.coverFilePath,
            url = details.coverUrl,
            width = width,
            cornerRadius = cornerRadius,
            savesPosterColor = true,
            placeholderIcon = Res.drawable.book
        )
    }
}
