// The emoji picker used by the icon picker and people icons: a search field and emojis paged by category.
package com.emberr.presentation.shared.icons

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.emberr.domain.repository.EmojiRepository
import com.emberr.domain.util.search.searchFormOf
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.controls.EmberrSearchTextField
import com.emberr.presentation.shared.components.controls.EmberrTextField
import com.emberr.presentation.shared.components.layout.horizontalScrollFromBackAndForwardButtons
import com.emberr.presentation.shared.components.sheets.LocalEmberrSheetHeaderSpace
import com.emberr.presentation.shared.components.sheets.ReportSheetContentScrolled
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.editor.hidesEditorToolbarWhileFocused
import com.emberr.presentation.shared.fullKeyboardHeightPx
import com.emberr.presentation.shared.heightWhileKeyboardMoves
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.note_emoji_group_activities
import emberr.shared.generated.resources.note_emoji_group_animals_nature
import emberr.shared.generated.resources.note_emoji_group_flags
import emberr.shared.generated.resources.note_emoji_group_food_drink
import emberr.shared.generated.resources.note_emoji_group_objects
import emberr.shared.generated.resources.note_emoji_group_people_body
import emberr.shared.generated.resources.note_emoji_group_smileys_emotion
import emberr.shared.generated.resources.note_emoji_group_symbols
import emberr.shared.generated.resources.note_emoji_group_travel_places
import emberr.shared.generated.resources.note_no_emojis_found
import emberr.shared.generated.resources.note_search_emojis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

private val PhoneEmojiSearchBarSpace = 78.dp
private val EmojiPickerSheetHeight = 450.dp
private val PhoneEmojiPickerSidePadding = 20.dp

/** The phone emoji sheet's content: the emoji picker at a fixed height that shrinks while the keyboard is open. */
@Composable
fun EmojiPickerSheetContent(onEmojiSelected: (String) -> Unit) {
    val density = LocalDensity.current
    val keyboardHeightNow = WindowInsets.ime.getBottom(density)
    val fullKeyboardHeight = fullKeyboardHeightPx()
    val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val pickerHeight = with(density) {
            heightWhileKeyboardMoves(EmojiPickerSheetHeight + sheetHeaderHeight, maxHeight, keyboardHeightNow.toDp(), fullKeyboardHeight.toDp())
        }
        Box(modifier = Modifier.fillMaxWidth().height(pickerHeight)) {
            CategorizedEmojiPicker(onEmojiSelected = onEmojiSelected, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The emoji picker: emojis paged by category with category pills, and a search field that searches every emoji. */
@Composable
fun CategorizedEmojiPicker(
    onEmojiSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val emojiNamesFile = remember { EmojiRepository.emojiNamesFileFor(Locale.current.language, Locale.current.region) }
    // Loads the emoji list and its names in the current language, once.
    LaunchedEffect(emojiNamesFile) {
        EmojiRepository.loadIfNeeded(emojiNamesFile)
    }

    if (!EmojiRepository.isLoaded) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        return
    }

    val categoryNames = EmojiRepository.categories
    val flatEmojiList = EmojiRepository.flatList
    val categoryEmojiLists = EmojiRepository.categoryEmojiLists
    val translatedEmojiNames = EmojiRepository.translatedNames

    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<String>>(emptyList()) }

    // Searches every emoji a moment after typing stops, off the main thread.
    LaunchedEffect(searchQuery, translatedEmojiNames) {
        if (searchQuery.isBlank()) {
            searchResults = emptyList()
            return@LaunchedEffect
        }
        delay(200.milliseconds)
        val searchForm = searchFormOf(searchQuery)
        searchResults = withContext(Dispatchers.Default) {
            flatEmojiList.mapNotNullTo(ArrayList(32)) { (emoji, keywords) ->
                emoji.takeIf { keywords.contains(searchForm) || translatedEmojiNames[emoji]?.contains(searchForm) == true }
            }
        }
    }

    val pagerState = rememberPagerState(pageCount = { categoryNames.size })
    val coroutineScope = rememberCoroutineScope()
    val navBarPadding = WindowInsets.navigationBars.exclude(WindowInsets.ime).asPaddingValues().calculateBottomPadding()

    val onTabClick: (Int) -> Unit = remember(pagerState, coroutineScope) {
        // Slides the pager to the tapped category.
        { index -> coroutineScope.launch { pagerState.animateScrollToPage(index) } }
    }

    val focusManager = LocalFocusManager.current
    val emojiGridHazeState = remember { HazeState() }
    val tabRowState = rememberLazyListState()
    val density = LocalDensity.current
    var pillRowHeightPx by remember { mutableIntStateOf(0) }
    val gridBottomPadding = navBarPadding + if (isDesktopPlatform) 16.dp else PhoneEmojiSearchBarSpace
    val pillRowHeight = with(density) { pillRowHeightPx.toDp() }
    val sidePadding = if (isDesktopPlatform) 0.dp else PhoneEmojiPickerSidePadding
    val sheetHeaderHeight = LocalEmberrSheetHeaderSpace.current?.height ?: 0.dp
    val categoryGridPadding = if (isDesktopPlatform) {
        PaddingValues(top = pillRowHeight + 12.dp, bottom = gridBottomPadding)
    } else {
        PaddingValues(start = sidePadding, top = sheetHeaderHeight + 12.dp, end = sidePadding, bottom = gridBottomPadding + pillRowHeight + 8.dp)
    }
    val searchGridState = rememberLazyGridState()
    val categoryGridStates = categoryNames.map { rememberLazyGridState() }
    ReportSheetContentScrolled(if (searchQuery.isNotEmpty()) searchGridState else categoryGridStates[pagerState.currentPage])

    // Scrolls the category pills so the current category stays in view.
    LaunchedEffect(pagerState.currentPage) {
        tabRowState.animateScrollToItem((pagerState.currentPage - 1).coerceAtLeast(0))
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isDesktopPlatform) {
                EmberrTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = stringResource(Res.string.note_search_emojis),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
            }

            if (searchQuery.isNotEmpty()) {
                if (searchResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(top = sheetHeaderHeight), contentAlignment = Alignment.Center) {
                        Text(
                            text = stringResource(Res.string.note_no_emojis_found),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 44.dp),
                        state = searchGridState,
                        modifier = Modifier.fillMaxSize().hazeSource(emojiGridHazeState),
                        contentPadding = PaddingValues(
                            start = sidePadding,
                            top = sheetHeaderHeight + 8.dp,
                            end = sidePadding,
                            bottom = gridBottomPadding
                        ),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(
                            items = searchResults,
                            key = { it },
                            contentType = { "emoji_item" }
                        ) { emoji ->
                            EmojiGridItem(emoji = emoji, onClick = { onEmojiSelected(emoji) })
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier.fillMaxSize().hazeSource(emojiGridHazeState)
                    ) { page ->
                        val activeEmojis = categoryEmojiLists[page]

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 44.dp),
                            state = categoryGridStates[page],
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = categoryGridPadding,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                items = activeEmojis,
                                key = { it },
                                contentType = { "emoji_item" }
                            ) { emoji ->
                                EmojiGridItem(emoji = emoji, onClick = { onEmojiSelected(emoji) })
                            }
                        }
                    }

                    LazyRow(
                        state = tabRowState,
                        contentPadding = PaddingValues(horizontal = sidePadding),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .align(if (isDesktopPlatform) Alignment.TopCenter else Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = if (isDesktopPlatform) 0.dp else PhoneEmojiSearchBarSpace)
                            .fillMaxWidth()
                            .horizontalScrollFromBackAndForwardButtons(tabRowState)
                            .onSizeChanged { size -> pillRowHeightPx = size.height }
                    ) {
                        itemsIndexed(categoryNames) { index, title ->
                            EmojiCategoryPill(
                                label = emojiGroupLabel(title),
                                isSelected = pagerState.currentPage == index,
                                hazeState = emojiGridHazeState,
                                onClick = { onTabClick(index) }
                            )
                        }
                    }
                }
            }
        }

        if (!isDesktopPlatform) {
            EmberrSearchTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = stringResource(Res.string.note_search_emojis),
                hazeState = emojiGridHazeState,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onSubmit = { focusManager.clearFocus() },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = sidePadding, vertical = 14.dp)
                    .hidesEditorToolbarWhileFocused()
            )
        }
    }
}

/** The translated name of an emoji category, from its English name in the emoji data. */
@Composable
private fun emojiGroupLabel(groupName: String): String = when (groupName) {
    "Smileys & Emotion" -> stringResource(Res.string.note_emoji_group_smileys_emotion)
    "People & Body" -> stringResource(Res.string.note_emoji_group_people_body)
    "Animals & Nature" -> stringResource(Res.string.note_emoji_group_animals_nature)
    "Food & Drink" -> stringResource(Res.string.note_emoji_group_food_drink)
    "Travel & Places" -> stringResource(Res.string.note_emoji_group_travel_places)
    "Activities" -> stringResource(Res.string.note_emoji_group_activities)
    "Objects" -> stringResource(Res.string.note_emoji_group_objects)
    "Symbols" -> stringResource(Res.string.note_emoji_group_symbols)
    "Flags" -> stringResource(Res.string.note_emoji_group_flags)
    else -> groupName
}

/** One category pill, filled with the primary color while its category is shown. */
@Composable
private fun EmojiCategoryPill(label: String, isSelected: Boolean, hazeState: HazeState, onClick: () -> Unit) {
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "EmojiCategoryPillBackground"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        label = "EmojiCategoryPillContent"
    )
    val borderColor = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        maxLines = 1,
        modifier = Modifier
            .clip(CircleShape)
            .emberrBlur(hazeState, EmberrBlur.Regular)
            .background(backgroundColor)
            .border(width = 0.5.dp, color = borderColor, shape = CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}

/** One emoji in the grid. */
@Composable
private fun EmojiGridItem(emoji: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji,
            fontSize = 28.sp,
            textAlign = TextAlign.Center
        )
    }
}
