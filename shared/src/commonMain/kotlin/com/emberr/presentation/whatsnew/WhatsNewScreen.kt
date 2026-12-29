// The What's New screen: full pages that are flipped through one at a time.
package com.emberr.presentation.whatsnew

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.KmpBackHandler
import kotlin.math.abs

private const val PAGE_FADE_MILLIS = 350
private const val BACK_TAP_WIDTH_SHARE = 1f / 3f
private val SwipeDistance = 48.dp
private val WideLayoutMinWidth = 720.dp

/** Remembers which page is open and moves between the pages. */
@Stable
internal class WhatsNewPager(val pageCount: Int, firstPageIndex: Int = 0) {
    var pageIndex by mutableIntStateOf(firstPageIndex)
        private set

    val isOnFirstPage: Boolean get() = pageIndex == 0
    val isOnLastPage: Boolean get() = pageIndex == pageCount - 1

    /** Opens the next page; stays on the last one. */
    fun goForward() {
        if (!isOnLastPage) pageIndex += 1
    }

    /** Opens the page before; stays on the first one. */
    fun goBack() {
        if (!isOnFirstPage) pageIndex -= 1
    }
}

/** Remembers the open page, also when the phone is turned. */
@Composable
private fun rememberWhatsNewPager(pageCount: Int): WhatsNewPager =
    rememberSaveable(
        pageCount,
        saver = Saver<WhatsNewPager, Int>(
            save = { pager -> pager.pageIndex },
            restore = { savedIndex -> WhatsNewPager(pageCount, firstPageIndex = savedIndex) }
        )
    ) { WhatsNewPager(pageCount) }

/** Shows one page at a time with the progress bar and close button on top; the pages fade into each other. */
@Composable
internal fun WhatsNewScreen(pages: List<WhatsNewPage>, onClose: () -> Unit) {
    val pager = rememberWhatsNewPager(pages.size)
    val focusRequester = remember { FocusRequester() }

    // Lets the arrow keys work as soon as the screen opens on desktop.
    LaunchedEffect(Unit) {
        if (isDesktopPlatform) focusRequester.requestFocus()
    }
    KmpBackHandler(enabled = !pager.isOnFirstPage) { pager.goBack() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .background(MaterialTheme.colorScheme.background)
            .onKeyEvent { event -> handleArrowKey(event, pager) }
            .focusRequester(focusRequester)
            .focusable()
            .then(if (isDesktopPlatform) Modifier else Modifier.turnsPagesByTouch(pager))
    ) {
        val isWide = maxWidth >= WideLayoutMinWidth
        AnimatedContent(
            targetState = pager.pageIndex,
            transitionSpec = { fadeOverOldPage() },
            label = "whatsNewPage"
        ) { shownPageIndex ->
            val page = pages[shownPageIndex]
            Box(modifier = Modifier.fillMaxSize()) {
                WhatsNewBackdropImage(page.backdrop)
                WhatsNewPageContent(page = page, isWide = isWide, pager = pager, onClose = onClose)
            }
        }
        WhatsNewHeader(pager = pager, isWide = isWide, onClose = onClose)
    }
}

/** Fades the new page in over the old one, which stays put underneath so the background never shows through. */
private fun fadeOverOldPage(): ContentTransform =
    ContentTransform(
        targetContentEnter = fadeIn(tween(PAGE_FADE_MILLIS)),
        initialContentExit = fadeOut(snap(delayMillis = PAGE_FADE_MILLIS)),
        sizeTransform = null
    )

/** Turns the page with the left and right arrow keys, and returns whether the key was used. */
private fun handleArrowKey(event: KeyEvent, pager: WhatsNewPager): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    when (event.key) {
        Key.DirectionRight -> pager.goForward()
        Key.DirectionLeft -> pager.goBack()
        else -> return false
    }
    return true
}

/** Turns the page with a tap on either side or with a swipe. */
@Composable
private fun Modifier.turnsPagesByTouch(pager: WhatsNewPager): Modifier {
    val currentPager by rememberUpdatedState(pager)
    return this
        .pointerInput(Unit) {
            detectTapGestures { tap ->
                if (tap.x < size.width * BACK_TAP_WIDTH_SHARE) currentPager.goBack() else currentPager.goForward()
            }
        }
        .pointerInput(Unit) {
            var draggedDistance = 0f
            detectHorizontalDragGestures(
                onDragStart = { draggedDistance = 0f },
                onDragEnd = {
                    val isSwipe = abs(draggedDistance) >= SwipeDistance.toPx()
                    if (isSwipe && draggedDistance < 0f) currentPager.goForward()
                    if (isSwipe && draggedDistance > 0f) currentPager.goBack()
                },
                onHorizontalDrag = { change, distance ->
                    change.consume()
                    draggedDistance += distance
                }
            )
        }
}
