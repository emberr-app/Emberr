// The title search shared by movies and books: a field with a results popup on desktop, a sheet on phones.
package com.emberr.presentation.shared.editor.blockViews.titleList

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.controls.EmberrSearchTextField
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.components.sheets.LocalEmberrSheetHeaderSpace
import com.emberr.presentation.shared.components.sheets.ReportSheetContentScrolled
import com.emberr.presentation.shared.components.visuals.SelectedOptionBackground
import com.emberr.presentation.shared.components.visuals.customEmberrShadow
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.fullKeyboardHeightPx
import com.emberr.presentation.shared.heightWhileKeyboardMoves
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.search
import emberr.shared.generated.resources.x
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.movie_close_search
import emberr.shared.generated.resources.movie_results
import emberr.shared.generated.resources.movie_suggestions
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.getString
import com.emberr.presentation.shared.components.visuals.shimmerColorsOf
import com.emberr.presentation.shared.components.visuals.rememberShimmerProgress
import com.emberr.presentation.shared.components.visuals.shimmer
import com.emberr.presentation.shared.editor.blockViews.movie.MoviePoster
import com.emberr.presentation.shared.editor.blockViews.movie.MovieSkeletonLine
import com.emberr.presentation.shared.editor.blockViews.movie.PosterAspectRatio
import com.emberr.presentation.shared.editor.blockViews.movie.TmdbRating

private const val RESULTS_HIDE_DELAY_MILLIS = 150L
private const val KEYBOARD_CLOSE_WAIT_MILLIS = 400L
private const val SKELETON_RESULT_ROWS = 5

private val ResultPosterWidth = 30.dp
private val PhoneResultPosterWidth = 44.dp
private val PhoneSearchFieldSpace = 78.dp
private val RowShape = RoundedCornerShape(8.dp)
private val SearchFieldShape = RoundedCornerShape(12.dp)
private val ResultsPanelGap = 6.dp
private val ResultsPanelInnerPadding = 6.dp
private val ResultsPanelMaxHeight = 320.dp
private val PhoneResultsMinHeight = 280.dp
private val PhoneResultsMaxHeight = 460.dp

/** Shows a title search: a field with a results popup on desktop, a row that opens a search sheet on phones. */
@Composable
internal fun <T> TitleSearchBox(
    titleSearch: TitleSearch<T>,
    onChoose: (T) -> Unit,
    focusRequestNonce: String?,
    excludedTitleKeys: Set<String> = emptySet(),
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (isDesktopPlatform) {
        DesktopTitleSearchBox(titleSearch, onChoose, focusRequestNonce, excludedTitleKeys, onClose, modifier)
    } else {
        PhoneTitleSearchBox(titleSearch, onChoose, focusRequestNonce, excludedTitleKeys, onClose, modifier)
    }
}

/** What the search has found so far, or why it failed. */
@Stable
private class TitleSearchState<T> {
    var results by mutableStateOf<List<T>?>(null)
    var failureMessage by mutableStateOf<String?>(null)
    var isLoading by mutableStateOf(false)
}

/** Searches again a moment after the query stops changing, and drops the search for the older query. */
@Composable
private fun <T> rememberTitleSearchState(query: String, isActive: Boolean, titleSearch: TitleSearch<T>): TitleSearchState<T> {
    val state = remember { TitleSearchState<T>() }
    // Waits for a pause in typing, then searches; a new query cancels this and starts over.
    LaunchedEffect(query, isActive) {
        if (!isActive) return@LaunchedEffect
        state.isLoading = true
        if (query.isNotBlank()) delay(titleSearch.typingPauseMillis)
        try {
            state.results = titleSearch.find(query)
            state.failureMessage = null
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            state.failureMessage = getString(titleSearch.failureMessageOf(failure))
        }
        state.isLoading = false
    }
    return state
}

/** Returns the results to list: none while loading or after a failure, and never the excluded titles. */
private fun <T> TitleSearchState<T>.visibleResults(titleSearch: TitleSearch<T>, excludedTitleKeys: Set<String>): List<T> {
    if (failureMessage != null || isLoading) return emptyList()
    return results.orEmpty().filter { titleSearch.keyOf(it) !in excludedTitleKeys }
}

/** Shows the desktop search field with its results in a popup below, picked by mouse or by arrow keys and Enter. */
@Composable
private fun <T> DesktopTitleSearchBox(
    titleSearch: TitleSearch<T>,
    onChoose: (T) -> Unit,
    focusRequestNonce: String?,
    excludedTitleKeys: Set<String>,
    onClose: (() -> Unit)?,
    modifier: Modifier
) {
    var query by remember { mutableStateOf("") }
    var isFocused by remember { mutableStateOf(false) }
    var showsResults by remember { mutableStateOf(false) }
    var highlightedIndex by remember { mutableIntStateOf(0) }
    var fieldWidthPx by remember { mutableIntStateOf(0) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val resultsGapPx = with(density) { ResultsPanelGap.roundToPx() }
    val searchState = rememberTitleSearchState(query = query, isActive = isFocused, titleSearch = titleSearch)
    val visibleResults = searchState.visibleResults(titleSearch, excludedTitleKeys)
    val foundNothing = searchState.results != null && query.isNotBlank()
    val hasSomethingToShow = searchState.isLoading || searchState.failureMessage != null || visibleResults.isNotEmpty() || foundNothing

    // Puts the cursor in the field each time a new focus request arrives.
    LaunchedEffect(focusRequestNonce) {
        if (focusRequestNonce != null) runCatching { focusRequester.requestFocus() }
    }

    // Shows the results while the field has focus and hides them a moment after, so a click on a result still lands.
    LaunchedEffect(isFocused) {
        if (isFocused) {
            showsResults = true
        } else {
            delay(RESULTS_HIDE_DELAY_MILLIS)
            showsResults = false
        }
    }

    // Highlights the first result whenever new results arrive.
    LaunchedEffect(searchState.results) { highlightedIndex = 0 }

    /** Picks a result, hiding the results and leaving the field. */
    fun choose(result: T) {
        showsResults = false
        focusManager.clearFocus()
        onChoose(result)
    }

    /** Leaves the field and closes the search box. */
    fun close() {
        showsResults = false
        focusManager.clearFocus()
        onClose?.invoke()
    }

    /** Picks the highlighted result, if there is one. */
    fun chooseHighlightedResult() {
        val highlightedResult = visibleResults.getOrNull(highlightedIndex) ?: return
        choose(highlightedResult)
    }

    /** Moves the highlight with the arrow keys, picks with Enter and closes with Esc; returns whether the key was used. */
    fun handleSearchKey(event: KeyEvent): Boolean {
        if (event.type != KeyEventType.KeyDown) return false
        when (event.key) {
            Key.DirectionDown -> {
                if (visibleResults.isNotEmpty()) highlightedIndex = (highlightedIndex + 1) % visibleResults.size
            }
            Key.DirectionUp -> {
                if (visibleResults.isNotEmpty()) highlightedIndex = (highlightedIndex - 1 + visibleResults.size) % visibleResults.size
            }
            Key.Enter, Key.NumPadEnter -> chooseHighlightedResult()
            Key.Escape -> close()
            else -> return false
        }
        return true
    }

    Box(modifier = modifier.fillMaxWidth()) {
        TitleSearchField(
            query = query,
            onQueryChange = { query = it },
            onClose = if (onClose != null) ({ close() }) else null,
            modifier = Modifier
                .onSizeChanged { fieldWidthPx = it.width },
            fieldModifier = Modifier
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused }
                .onPreviewKeyEvent { event -> handleSearchKey(event) },
            onSearchAction = { chooseHighlightedResult() },
            placeholder = stringResource(titleSearch.fieldPlaceholder)
        )

        if (showsResults && hasSomethingToShow) {
            val positionProvider = remember(resultsGapPx) { ResultsBelowField(gapPx = resultsGapPx) }
            Popup(popupPositionProvider = positionProvider, properties = PopupProperties(focusable = false)) {
                Column(
                    modifier = Modifier
                        .width(with(density) { fieldWidthPx.toDp() })
                        .customEmberrShadow(SearchFieldShape)
                        .clip(SearchFieldShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .heightIn(max = ResultsPanelMaxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(ResultsPanelInnerPadding)
                ) {
                    TitleSearchResultsList(
                        titleSearch = titleSearch,
                        query = query,
                        results = visibleResults,
                        failureMessage = searchState.failureMessage,
                        isLoading = searchState.isLoading,
                        highlightedIndex = highlightedIndex,
                        onHighlight = { highlightedIndex = it },
                        onChoose = { result -> choose(result) }
                    )
                }
            }
        }
    }
}

/** Shows a search row on phones that opens the title search sheet. */
@Composable
private fun <T> PhoneTitleSearchBox(
    titleSearch: TitleSearch<T>,
    onChoose: (T) -> Unit,
    focusRequestNonce: String?,
    excludedTitleKeys: Set<String>,
    onClose: (() -> Unit)?,
    modifier: Modifier
) {
    var isSheetOpen by remember { mutableStateOf(false) }

    // Opens the search sheet each time a new focus request arrives.
    LaunchedEffect(focusRequestNonce) {
        if (focusRequestNonce != null) isSheetOpen = true
    }

    TitleSearchRow(onClose = onClose, modifier = modifier, onClick = { isSheetOpen = true }) {
        Text(
            text = stringResource(titleSearch.fieldPlaceholder),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
    }

    TitleSearchSheet(
        expanded = isSheetOpen,
        titleSearch = titleSearch,
        excludedTitleKeys = excludedTitleKeys,
        onChoose = onChoose,
        onDismiss = { isSheetOpen = false }
    )
}

/** Shows the phone sheet with a title search field at the bottom and its results above. */
@Composable
internal fun <T> TitleSearchSheet(
    expanded: Boolean,
    titleSearch: TitleSearch<T>,
    excludedTitleKeys: Set<String>,
    onChoose: (T) -> Unit,
    onDismiss: () -> Unit
) {
    EmberrBottomSheet(
        expanded = expanded,
        onDismiss = onDismiss,
        title = stringResource(titleSearch.sheetTitle),
        contentHorizontalPadding = 0.dp,
        scrollsContent = false
    ) { closeAnd ->
        var query by remember { mutableStateOf("") }
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current
        val coroutineScope = rememberCoroutineScope()
        val currentKeyboardHeight by rememberUpdatedState(WindowInsets.ime.getBottom(LocalDensity.current))
        val searchState = rememberTitleSearchState(query = query, isActive = true, titleSearch = titleSearch)

        var hasChosen by remember { mutableStateOf(false) }

        /** Closes the keyboard and the sheet, then picks the result; later taps are ignored. */
        fun chooseAfterKeyboardCloses(result: T) {
            if (hasChosen) return
            hasChosen = true
            // Waits for the keyboard to slide away before closing the sheet, so both don't move at once.
            coroutineScope.launch {
                focusManager.clearFocus()
                keyboardController?.hide()
                withTimeoutOrNull(KEYBOARD_CLOSE_WAIT_MILLIS) {
                    snapshotFlow { currentKeyboardHeight }.first { it == 0 }
                }
                closeAnd { onChoose(result) }
            }
        }
        val visibleResults = searchState.visibleResults(titleSearch, excludedTitleKeys)
        val showsMessage = !searchState.isLoading && (searchState.failureMessage != null || (searchState.results != null && visibleResults.isEmpty()))

        val resultsHazeState = remember { HazeState() }
        val density = LocalDensity.current
        val fullKeyboardHeight = fullKeyboardHeightPx()
        val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
        val resultsScrollState = rememberScrollState()
        ReportSheetContentScrolled(resultsScrollState)

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val resultsMaxHeight = with(density) {
                heightWhileKeyboardMoves(PhoneResultsMaxHeight + sheetHeaderHeight, maxHeight, currentKeyboardHeight.toDp(), fullKeyboardHeight.toDp())
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = (PhoneResultsMinHeight + sheetHeaderHeight).coerceAtMost(resultsMaxHeight), max = resultsMaxHeight)
                    .hazeSource(resultsHazeState)
                    .verticalScroll(resultsScrollState)
                    .padding(start = 12.dp, end = 12.dp, top = sheetHeaderHeight + 8.dp, bottom = PhoneSearchFieldSpace)
                    .navigationBarsPadding(),
                verticalArrangement = if (showsMessage) Arrangement.Center else Arrangement.spacedBy(4.dp)
            ) {
                if (searchState.isLoading || searchState.results != null || searchState.failureMessage != null) {
                    TitleSearchResultsList(
                        titleSearch = titleSearch,
                        query = query,
                        results = visibleResults,
                        failureMessage = searchState.failureMessage,
                        isLoading = searchState.isLoading,
                        highlightedIndex = -1,
                        onHighlight = {},
                        onChoose = ::chooseAfterKeyboardCloses,
                        rowVerticalPadding = 12.dp,
                        posterWidth = PhoneResultPosterWidth
                    )
                }
            }
            EmberrSearchTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(titleSearch.fieldPlaceholder),
                hazeState = resultsHazeState,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onSubmit = { focusManager.clearFocus() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp)
                    .hidesEditorToolbarWhileFocused()
            )
        }
    }
}

/** Shows a one-line search field with a magnifier and, when it can be closed, a cross. */
@Composable
internal fun TitleSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: (() -> Unit)?,
    onSearchAction: () -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier
) {
    val textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface)
    TitleSearchRow(onClose = onClose, modifier = modifier) {
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            textStyle = textStyle,
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
            modifier = Modifier.weight(1f).then(fieldModifier),
            decorationBox = { innerTextField ->
                Box {
                    if (query.isEmpty()) {
                        Text(text = placeholder, style = textStyle.copy(color = MaterialTheme.colorScheme.outline))
                    }
                    innerTextField()
                }
            }
        )
    }
}

/** Shows the rounded row that holds the magnifier, the search text and the cross. */
@Composable
private fun TitleSearchRow(
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(SearchFieldShape)
            .background(MaterialTheme.colorScheme.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(Res.drawable.search),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        content()
        if (onClose != null) TitleSearchCloseIcon(onClick = onClose)
    }
}

/** Shows the small cross that closes the search. */
@Composable
private fun TitleSearchCloseIcon(onClick: () -> Unit) {
    val closeSearchLabel = stringResource(Res.string.movie_close_search)
    IconTooltip(text = closeSearchLabel) {
        Icon(
            painter = painterResource(Res.drawable.x),
            contentDescription = closeSearchLabel,
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            modifier = Modifier
                .clip(CircleShape)
                .clickable(interactionSource = null, indication = null, onClick = onClick)
                .padding(4.dp)
                .size(14.dp)
        )
    }
}

/** Places the results popup under the search field, lined up with its left edge. */
private class ResultsBelowField(private val gapPx: Int) : PopupPositionProvider {
    /** Returns the popup's top left corner. */
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset = IntOffset(anchorBounds.left, anchorBounds.bottom + gapPx)
}

/** Lists the results under a small heading, or shows a loading placeholder or a message instead. */
@Composable
private fun <T> TitleSearchResultsList(
    titleSearch: TitleSearch<T>,
    query: String,
    results: List<T>,
    failureMessage: String?,
    isLoading: Boolean,
    highlightedIndex: Int,
    onHighlight: (Int) -> Unit,
    onChoose: (T) -> Unit,
    rowVerticalPadding: Dp = 6.dp,
    posterWidth: Dp = ResultPosterWidth
) {
    val trimmedQuery = query.trim()
    when {
        isLoading -> {
            TitleSearchResultsHeader(trimmedQuery)
            TitleSearchResultsSkeleton(rowVerticalPadding = rowVerticalPadding, posterWidth = posterWidth)
        }
        failureMessage != null -> TitleSearchResultsMessage(failureMessage)
        results.isEmpty() -> TitleSearchResultsMessage(
            if (trimmedQuery.isEmpty()) {
                stringResource(titleSearch.messageBeforeTyping)
            } else {
                stringResource(titleSearch.messageWithoutMatches, trimmedQuery)
            }
        )
        else -> {
            TitleSearchResultsHeader(trimmedQuery)
            results.forEachIndexed { index, result ->
                TitleSearchResultRow(
                    info = titleSearch.infoOf(result),
                    placeholderIcon = titleSearch.placeholderIcon,
                    query = trimmedQuery,
                    isHighlighted = index == highlightedIndex,
                    onHover = { onHighlight(index) },
                    onClick = { onChoose(result) },
                    verticalPadding = rowVerticalPadding,
                    posterWidth = posterWidth
                )
            }
        }
    }
}

/** Names the list: suggestions before typing, results after. */
@Composable
private fun TitleSearchResultsHeader(trimmedQuery: String) {
    Text(
        text = if (trimmedQuery.isEmpty()) stringResource(Res.string.movie_suggestions) else stringResource(Res.string.movie_results),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)
    )
}

/** Shows shimmering rows while the search is loading. */
@Composable
private fun TitleSearchResultsSkeleton(rowVerticalPadding: Dp, posterWidth: Dp) {
    val progress = rememberShimmerProgress()
    val textColor = MaterialTheme.colorScheme.onSurface
    val shimmerColors = shimmerColorsOf(textColor.copy(alpha = 0.06f), textColor)
    repeat(SKELETON_RESULT_ROWS) { index ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = rowVerticalPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(posterWidth)
                    .aspectRatio(PosterAspectRatio)
                    .clip(RoundedCornerShape(4.dp))
                    .shimmer(progress, shimmerColors, itemIndex = index)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MovieSkeletonLine(widthFraction = 0.65f, height = 14.dp, progress = progress, colors = shimmerColors, itemIndex = index)
                MovieSkeletonLine(widthFraction = 0.35f, height = 10.dp, progress = progress, colors = shimmerColors, itemIndex = index)
            }
        }
    }
}

/** Shows one search result with its picture, title, second line and rating. */
@Composable
private fun TitleSearchResultRow(
    info: TitleSearchResultInfo,
    placeholderIcon: DrawableResource,
    query: String,
    isHighlighted: Boolean,
    onHover: () -> Unit,
    onClick: () -> Unit,
    verticalPadding: Dp,
    posterWidth: Dp
) {
    val hoverSource = remember { MutableInteractionSource() }
    val isHovered by hoverSource.collectIsHoveredAsState()
    val currentOnClick by rememberUpdatedState(onClick)
    // Highlights this row while the mouse is over it.
    LaunchedEffect(isHovered) { if (isHovered) onHover() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RowShape)
            .background(if (isHighlighted) SelectedOptionBackground else Color.Transparent)
            .hoverable(hoverSource)
            .pointerInput(Unit) { detectTapGestures(onTap = { currentOnClick() }) }
            .padding(horizontal = 8.dp, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MoviePoster(filePath = null, url = info.imageUrl, width = posterWidth, cornerRadius = 4.dp, placeholderIcon = placeholderIcon)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titleWithMatchInBold(info.title, query),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = info.secondLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        info.rating?.let { rating ->
            Spacer(modifier = Modifier.width(8.dp))
            TmdbRating(rating = rating)
        }
    }
}

/** Shows a short message in place of the results. */
@Composable
private fun TitleSearchResultsMessage(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp)
    )
}

/** Returns the title with the part that matches the search in bold. */
private fun titleWithMatchInBold(title: String, query: String): AnnotatedString = buildAnnotatedString {
    val matchStart = if (query.isEmpty()) -1 else title.indexOf(query, ignoreCase = true)
    if (matchStart < 0) {
        append(title)
        return@buildAnnotatedString
    }
    val matchEnd = matchStart + query.length
    append(title.substring(0, matchStart))
    withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append(title.substring(matchStart, matchEnd)) }
    append(title.substring(matchEnd))
}
