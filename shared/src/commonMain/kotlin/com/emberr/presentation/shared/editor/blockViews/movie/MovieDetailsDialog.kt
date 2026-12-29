// A movie or show's details: its ticket, rating, trailer and tabs.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieBlock
import com.emberr.domain.model.MovieCastMember
import com.emberr.domain.model.MovieDetails
import com.emberr.domain.model.MovieKind
import com.emberr.domain.model.MovieNamedLogo
import com.emberr.domain.model.MovieTrailer
import com.emberr.domain.model.MovieTitleExtras
import com.emberr.domain.model.MovieWatchProviders
import com.emberr.domain.model.WatchStatus
import com.emberr.domain.model.allProviders
import com.emberr.domain.model.titleKey
import com.emberr.domain.model.youtubeLink
import com.emberr.domain.movie.MovieTitleSource
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.input.IconTooltip
import com.emberr.presentation.shared.editor.DefaultBlockShape
import com.emberr.presentation.shared.editor.blockViews.movie.ticket.MovieDetailsTicket
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.link
import emberr.shared.generated.resources.logo_youtube
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import emberr.shared.generated.resources.movie_add_to_watchlist
import emberr.shared.generated.resources.movie_adding
import emberr.shared.generated.resources.movie_data_from_justwatch
import emberr.shared.generated.resources.movie_dollars
import emberr.shared.generated.resources.movie_episode_count
import emberr.shared.generated.resources.movie_fact_box_office
import emberr.shared.generated.resources.movie_fact_budget
import emberr.shared.generated.resources.movie_fact_collection
import emberr.shared.generated.resources.movie_fact_companies
import emberr.shared.generated.resources.movie_fact_country
import emberr.shared.generated.resources.movie_fact_first_aired
import emberr.shared.generated.resources.movie_fact_genres
import emberr.shared.generated.resources.movie_fact_language
import emberr.shared.generated.resources.movie_fact_networks
import emberr.shared.generated.resources.movie_fact_released
import emberr.shared.generated.resources.movie_in_watchlist
import emberr.shared.generated.resources.movie_read_more
import emberr.shared.generated.resources.movie_runtime
import emberr.shared.generated.resources.movie_seasons
import emberr.shared.generated.resources.movie_section_details
import emberr.shared.generated.resources.movie_section_keywords
import emberr.shared.generated.resources.movie_section_where_to_watch
import emberr.shared.generated.resources.movie_show_less
import emberr.shared.generated.resources.movie_status
import emberr.shared.generated.resources.movie_tab_cast
import emberr.shared.generated.resources.movie_tab_more_like_this
import emberr.shared.generated.resources.movie_tab_overview
import emberr.shared.generated.resources.movie_tab_reviews
import emberr.shared.generated.resources.movie_trailer
import emberr.shared.generated.resources.movie_watch_buy
import emberr.shared.generated.resources.movie_watch_rent
import emberr.shared.generated.resources.movie_watch_stream
import emberr.shared.generated.resources.movie_website
import emberr.shared.generated.resources.logo_facebook
import emberr.shared.generated.resources.logo_imdb
import emberr.shared.generated.resources.logo_instagram
import emberr.shared.generated.resources.logo_x
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.StringResource
import com.emberr.domain.util.format.shortNumberText
import com.emberr.domain.util.time.formatDate
import com.emberr.domain.util.time.DateTextStyle
import com.emberr.presentation.shared.components.visuals.shimmerColorsOf
import com.emberr.presentation.shared.components.visuals.rememberShimmerProgress
import com.emberr.presentation.shared.components.visuals.shimmer
import com.emberr.presentation.shared.editor.blockViews.titleList.AddToListChip
import com.emberr.presentation.shared.editor.blockViews.titleList.DetailsColors
import com.emberr.presentation.shared.editor.blockViews.titleList.DetailsTabRow
import com.emberr.presentation.shared.editor.blockViews.titleList.StatusChoice
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleDetailsLayout
import com.emberr.presentation.shared.editor.blockViews.titleList.TitleDetailsWindow
import com.emberr.presentation.shared.editor.blockViews.titleList.YourRatingRow
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsColors
import com.emberr.presentation.shared.editor.blockViews.titleList.fadesWhereItScrolls

private val FactShape = RoundedCornerShape(8.dp)
private val CastPortraitMinWidthDesktop = 140.dp
private val CastPortraitMinWidthPhone = 88.dp
private val CastColumnGap = 24.dp
private val CastRowGap = 28.dp
private val SectionGap = 32.dp
private val TabContentGap = 20.dp
private val FactLabelWidthDesktop = 140.dp
private val FactLabelWidthPhone = 112.dp
private val ProviderLabelWidthDesktop = 80.dp
private val ProviderTileSize = 40.dp
private val LogoTileShape = RoundedCornerShape(8.dp)
private val CompanyLogoShape = RoundedCornerShape(4.dp)
private val CompanyLogoWidth = 48.dp
private val CompanyLogoHeight = 24.dp
private val CompanyChipHeight = 32.dp
private const val SKELETON_FACT_ROWS = 4

private enum class MovieDetailsTab(val labelResource: StringResource, val needsLiveExtras: Boolean = false) {
    OVERVIEW(Res.string.movie_tab_overview),
    CAST(Res.string.movie_tab_cast),
    SEASONS(Res.string.movie_seasons),
    MORE_LIKE_THIS(Res.string.movie_tab_more_like_this, needsLiveExtras = true),
    REVIEWS(Res.string.movie_tab_reviews, needsLiveExtras = true)
}

/** Shows everything known about a movie or show, with its rating and watch status. */
@Composable
internal fun MovieDetailsDialog(
    block: MovieBlock,
    details: MovieDetails,
    editor: MovieBlockEditor?,
    onDismiss: () -> Unit,
    isPreview: Boolean = false,
    liveLoad: LiveLoadState<*>? = null
) {
    var openCastMember by remember { mutableStateOf<MovieCastMember?>(null) }
    var titleToPreview by remember { mutableStateOf<MovieTitleToPreview?>(null) }
    TitleDetailsWindow(
        onDismiss = onDismiss,
        popups = {
            MovieDetailsPopups(
                openCastMember = openCastMember,
                titleToPreview = titleToPreview,
                onClosePerson = { openCastMember = null },
                onClosePreview = { titleToPreview = null }
            )
        }
    ) { onClose ->
        MovieDetailsContent(
            block = block,
            details = details,
            editor = editor,
            isPreview = isPreview,
            liveLoad = liveLoad,
            onClose = onClose,
            onOpenPerson = { member -> openCastMember = member },
            onOpenTitle = { title -> titleToPreview = title },
            modifier = if (isDesktopPlatform) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
        )
    }
}

/** Shows the ticket, rating, trailer and tabs of a movie or show. */
@Composable
private fun MovieDetailsContent(
    block: MovieBlock,
    details: MovieDetails,
    editor: MovieBlockEditor?,
    isPreview: Boolean,
    liveLoad: LiveLoadState<*>?,
    onClose: () -> Unit,
    onOpenPerson: (MovieCastMember) -> Unit,
    onOpenTitle: (MovieTitleToPreview) -> Unit,
    modifier: Modifier
) {
    val colors = detailsColors()
    val tabs = rememberMovieDetailsTabs(details, liveLoad)
    val watchlistAdder = if (isPreview) LocalWatchlistAdder.current else null
    val statusChoices = if (isPreview) {
        emptyList()
    } else {
        WatchStatus.entries.map { status ->
            StatusChoice(
                name = status.displayName(),
                dotColor = status.dotColor(),
                isSelected = status == block.watchStatus,
                onChoose = editor?.let { { it.setWatchStatus(block, status) } }
            )
        }
    }

    TitleDetailsLayout(statusChoices = statusChoices, modifier = modifier) {
        MovieDetailsTicket(
            details = details,
            facts = ticketFactsOf(details),
            background = colors.panel,
            onClose = onClose
        )
        if (!isPreview) {
            YourRatingRow(
                ratingHalfStars = block.ratingHalfStars,
                onRate = editor?.let { { halfStars: Int? -> it.setRating(block, halfStars) } }
            )
        }
        val trailer = details.trailer
        if (trailer != null || watchlistAdder != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                trailer?.let { MovieTrailerChip(trailer = it, colors = colors) }
                watchlistAdder?.let { adder -> MovieAddToWatchlistButton(details = details, adder = adder) }
            }
        }
        MovieDetailsBody(
            details = details,
            colors = colors,
            liveLoad = liveLoad,
            tabs = tabs,
            onOpenPerson = onOpenPerson,
            onOpenTitle = onOpenTitle
        )
    }
}

@Stable
private class MovieDetailsTabs(
    val shown: List<MovieDetailsTab>,
    val selected: MovieDetailsTab,
    val liveExtras: LiveLoadState<MovieTitleExtras>?,
    val onSelect: (MovieDetailsTab) -> Unit
)

@Composable
private fun rememberMovieDetailsTabs(details: MovieDetails, liveLoad: LiveLoadState<*>?): MovieDetailsTabs {
    var selectedTab by remember { mutableStateOf(MovieDetailsTab.OVERVIEW) }
    var hasOpenedLiveTab by remember { mutableStateOf(false) }
    val shownTabs = shownTabsOf(details)
    val shownTab = selectedTab.takeIf { it in shownTabs } ?: shownTabs.first()
    val titleSource = koinInject<MovieTitleSource>()
    val liveExtras = if (liveLoad == null && (hasOpenedLiveTab || shownTab.needsLiveExtras)) {
        rememberLiveLoad(details.titleKey()) { titleSource.loadTitleExtras(details.tmdbId, details.kind) }
    } else {
        null
    }
    return MovieDetailsTabs(
        shown = shownTabs,
        selected = shownTab,
        liveExtras = liveExtras,
        onSelect = { tab ->
            selectedTab = tab
            if (tab.needsLiveExtras) hasOpenedLiveTab = true
        }
    )
}

/** Shows the tabs and the chosen one, or a placeholder or message while the details are not there. */
@Composable
private fun MovieDetailsBody(
    details: MovieDetails,
    colors: DetailsColors,
    liveLoad: LiveLoadState<*>?,
    tabs: MovieDetailsTabs,
    onOpenPerson: (MovieCastMember) -> Unit,
    onOpenTitle: (MovieTitleToPreview) -> Unit
) {
    val shownTab = tabs.selected
    if (liveLoad?.load == LiveLoad.Loading) {
        MovieOverviewSkeleton(colors = colors)
    } else if (liveLoad != null) {
        LiveLoadMessage(state = liveLoad, textColor = colors.text, chipBackground = colors.chipBackground)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(TabContentGap)) {
            DetailsTabRow(
                tabs = tabs.shown,
                selectedTab = shownTab,
                labelOf = { tab -> stringResource(tab.labelResource) },
                onSelectTab = tabs.onSelect
            )
            when (shownTab) {
                MovieDetailsTab.OVERVIEW -> MovieOverviewTab(details = details, colors = colors)
                MovieDetailsTab.CAST -> MovieCastGrid(cast = details.cast, colors = colors, onOpenPerson = onOpenPerson)
                MovieDetailsTab.SEASONS -> MovieSeasonsTab(details = details, colors = colors)
                MovieDetailsTab.MORE_LIKE_THIS -> tabs.liveExtras?.let { extras ->
                    MovieMoreLikeThisTab(
                        liveExtras = extras,
                        colors = colors,
                        onOpenTitle = { result -> onOpenTitle(result.toTitleToPreview()) }
                    )
                }
                MovieDetailsTab.REVIEWS -> tabs.liveExtras?.let { extras ->
                    MovieReviewsTab(liveExtras = extras, colors = colors)
                }
            }
        }
    }
}

@Composable
private fun MovieDetailsPopups(
    openCastMember: MovieCastMember?,
    titleToPreview: MovieTitleToPreview?,
    onClosePerson: () -> Unit,
    onClosePreview: () -> Unit
) {
    openCastMember?.let { member ->
        member.personId?.let { personId ->
            MoviePersonSheet(member = member, personId = personId, onDismiss = onClosePerson)
        }
    }
    titleToPreview?.let { title -> MovieTitlePreviewDialog(title = title, onDismiss = onClosePreview) }
}

@Composable
private fun MovieTrailerChip(trailer: MovieTrailer, colors: DetailsColors) {
    val uriHandler = LocalUriHandler.current
    MovieChip(
        label = stringResource(Res.string.movie_trailer),
        onClick = { uriHandler.openUri(trailer.youtubeLink) },
        modifier = Modifier.height(movieChipHeight()),
        background = colors.chipBackground,
        contentColor = colors.text
    ) {
        Icon(
            painter = painterResource(Res.drawable.logo_youtube),
            contentDescription = null,
            tint = Color.Unspecified,
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun MovieFactChip(text: String, colors: DetailsColors) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = colors.text,
        maxLines = 1,
        modifier = Modifier
            .clip(FactShape)
            .background(colors.chipBackground)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** Adds a previewed movie or show to the watchlist it was opened from. */
@Composable
private fun MovieAddToWatchlistButton(
    details: MovieDetails,
    adder: WatchlistAdder,
    modifier: Modifier = Modifier
) {
    val isInWatchlist = details.titleKey() in adder.titleKeysInWatchlist
    val label = when {
        isInWatchlist -> stringResource(Res.string.movie_in_watchlist)
        adder.isAdding -> stringResource(Res.string.movie_adding)
        else -> stringResource(Res.string.movie_add_to_watchlist)
    }
    AddToListChip(
        label = label,
        isInList = isInWatchlist,
        onAdd = if (isInWatchlist || adder.isAdding) null else ({ adder.add(details.toSearchResult()) }),
        modifier = modifier
    )
}

/** Shows a small title above one part of the details. */
@Composable
internal fun MovieDetailsSection(title: String, colors: DetailsColors, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = colors.text
        )
        content()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieOverviewTab(details: MovieDetails, colors: DetailsColors) {
    val uriHandler = LocalUriHandler.current
    Column(verticalArrangement = Arrangement.spacedBy(SectionGap)) {
        val links = linksOf(details)
        if (links.isNotEmpty()) {
            MovieLinkChips(links = links, background = colors.chipBackground, contentColor = colors.text)
        }
        if (details.overview.isNotBlank()) {
            Text(text = details.overview, style = MaterialTheme.typography.bodyLarge, color = colors.text)
        }
        details.watchProviders?.takeIf { it.allProviders.isNotEmpty() }?.let { providers ->
            MovieWhereToWatch(
                providers = providers,
                colors = colors,
                onOpenWatchPage = providers.link.takeIf { it.isNotBlank() }?.let { link -> { uriHandler.openUri(link) } }
            )
        }
        val facts = factRowsOf(details)
        val logoRows = logoRowsOf(details)
        if (facts.isNotEmpty() || logoRows.isNotEmpty()) {
            MovieDetailsSection(title = stringResource(Res.string.movie_section_details), colors = colors) {
                facts.forEach { (label, value) -> MovieFactRow(label = label, value = value, colors = colors) }
                logoRows.forEach { (label, companies) ->
                    MovieLabeledRow(
                        label = label,
                        labelWidth = FactLabelWidthDesktop,
                        labelHeight = CompanyChipHeight,
                        colors = colors
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            companies.forEach { company -> MovieCompanyChip(company = company, colors = colors) }
                        }
                    }
                }
            }
        }
        if (details.keywords.isNotEmpty()) {
            MovieDetailsSection(title = stringResource(Res.string.movie_section_keywords), colors = colors) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    details.keywords.forEach { keyword -> MovieFactChip(text = keyword, colors = colors) }
                }
            }
        }
    }
}

@Composable
private fun MovieOverviewSkeleton(colors: DetailsColors) {
    val progress = rememberShimmerProgress()
    val shimmerColors = shimmerColorsOf(colors.chipBackground, colors.text)
    val chipHeight = movieChipHeight()
    Column(verticalArrangement = Arrangement.spacedBy(SectionGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(76.dp, 52.dp, 64.dp, 92.dp).forEachIndexed { index, tabWidth ->
                Box(
                    modifier = Modifier
                        .size(width = tabWidth, height = chipHeight)
                        .clip(FactShape)
                        .shimmer(progress, shimmerColors, itemIndex = index)
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(1f, 1f, 1f, 0.95f, 0.6f).forEachIndexed { index, widthFraction ->
                MovieSkeletonLine(widthFraction = widthFraction, height = 12.dp, progress = progress, colors = shimmerColors, itemIndex = index)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MovieSkeletonLine(widthFraction = 0.25f, height = 14.dp, progress = progress, colors = shimmerColors)
            repeat(SKELETON_FACT_ROWS) { index ->
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(modifier = Modifier.width(factLabelWidth()).padding(end = 24.dp)) {
                        MovieSkeletonLine(widthFraction = 1f, height = 12.dp, progress = progress, colors = shimmerColors, itemIndex = index)
                    }
                    MovieSkeletonLine(widthFraction = 0.6f, height = 12.dp, progress = progress, colors = shimmerColors, itemIndex = index)
                }
            }
        }
    }
}

@Composable
internal fun MovieReadMoreText(text: String, color: Color, shortLines: Int) {
    var isExpanded by remember { mutableStateOf(false) }
    var isCutShort by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = color,
            maxLines = if (isExpanded) Int.MAX_VALUE else shortLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout -> if (!isExpanded) isCutShort = layout.hasVisualOverflow }
        )
        if (isCutShort) {
            Text(
                text = if (isExpanded) stringResource(Res.string.movie_show_less) else stringResource(Res.string.movie_read_more),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = color,
                modifier = Modifier
                    .clip(DefaultBlockShape)
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 4.dp)
            )
        }
    }
}

@Composable
internal fun MovieLinkChips(
    links: List<MovieLink>,
    background: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    val uriHandler = LocalUriHandler.current
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .fadesWhereItScrolls(scrollState)
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        links.forEach { link ->
            MovieChip(
                label = link.label,
                onClick = { uriHandler.openUri(link.address) },
                modifier = Modifier.height(movieChipHeight()),
                background = background,
                contentColor = contentColor
            ) {
                Icon(
                    painter = painterResource(link.icon),
                    contentDescription = null,
                    tint = if (link.keepsIconColors) Color.Unspecified else contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

internal class MovieLink(
    val label: String,
    val address: String,
    val icon: DrawableResource,
    val keepsIconColors: Boolean = true
)

internal fun imdbLinkOf(imdbPath: String): MovieLink =
    MovieLink(label = "IMDb", address = "https://www.imdb.com/$imdbPath", icon = Res.drawable.logo_imdb)

internal fun socialLinksOf(instagramHandle: String, facebookHandle: String, xHandle: String): List<MovieLink> = listOfNotNull(
    instagramHandle.takeIf { it.isNotBlank() }?.let {
        MovieLink(label = "Instagram", address = "https://www.instagram.com/$it", icon = Res.drawable.logo_instagram)
    },
    facebookHandle.takeIf { it.isNotBlank() }?.let {
        MovieLink(label = "Facebook", address = "https://www.facebook.com/$it", icon = Res.drawable.logo_facebook)
    },
    xHandle.takeIf { it.isNotBlank() }?.let {
        MovieLink(label = "X", address = "https://x.com/$it", icon = Res.drawable.logo_x, keepsIconColors = false)
    }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieWhereToWatch(providers: MovieWatchProviders, colors: DetailsColors, onOpenWatchPage: (() -> Unit)?) {
    val groups = listOf(
        stringResource(Res.string.movie_watch_stream) to providers.stream,
        stringResource(Res.string.movie_watch_rent) to providers.rent,
        stringResource(Res.string.movie_watch_buy) to providers.buy
    )
        .filter { (_, logos) -> logos.isNotEmpty() }
    MovieDetailsSection(title = stringResource(Res.string.movie_section_where_to_watch), colors = colors) {
        groups.forEach { (label, logos) ->
            MovieLabeledRow(
                label = label,
                labelWidth = ProviderLabelWidthDesktop,
                labelHeight = ProviderTileSize,
                colors = colors
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    logos.forEach { provider -> MovieProviderTile(provider = provider, colors = colors, onClick = onOpenWatchPage) }
                }
            }
        }
        Text(text = stringResource(Res.string.movie_data_from_justwatch), style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
    }
}

@Composable
private fun MovieLabeledRow(
    label: String,
    labelWidth: Dp,
    labelHeight: Dp,
    colors: DetailsColors,
    content: @Composable () -> Unit
) {
    if (isDesktopPlatform) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.width(labelWidth).height(labelHeight), contentAlignment = Alignment.CenterStart) {
                Text(text = label, style = MaterialTheme.typography.bodyLarge, color = colors.secondaryText)
            }
            Box(modifier = Modifier.weight(1f)) { content() }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge, color = colors.secondaryText)
            content()
        }
    }
}

@Composable
private fun MovieProviderTile(provider: MovieNamedLogo, colors: DetailsColors, onClick: (() -> Unit)?) {
    IconTooltip(text = provider.name) {
        Box(
            modifier = Modifier
                .size(ProviderTileSize)
                .clip(LogoTileShape)
                .background(colors.chipBackground)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .semantics { contentDescription = provider.name },
            contentAlignment = Alignment.Center
        ) {
            Text(text = initialsOf(provider.name), style = MaterialTheme.typography.labelSmall, color = colors.text)
            if (provider.logoFilePath != null || provider.logoUrl != null) {
                MovieImage(filePath = provider.logoFilePath, url = provider.logoUrl, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@Composable
private fun MovieCompanyChip(company: MovieNamedLogo, colors: DetailsColors) {
    val hasLogo = company.logoFilePath != null || company.logoUrl != null
    Row(
        modifier = Modifier
            .height(CompanyChipHeight)
            .clip(FactShape)
            .background(colors.chipBackground)
            .padding(start = if (hasLogo) 4.dp else 10.dp, end = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasLogo) {
            Box(
                modifier = Modifier
                    .size(width = CompanyLogoWidth, height = CompanyLogoHeight)
                    .clip(CompanyLogoShape)
                    .background(Color.White)
                    .padding(3.dp)
            ) {
                MovieImage(
                    filePath = company.logoFilePath,
                    url = company.logoUrl,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Text(
            text = company.name,
            style = MaterialTheme.typography.labelSmall,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Shows a fact's label beside its value. */
@Composable
internal fun MovieFactRow(label: String, value: String, colors: DetailsColors) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.secondaryText,
            modifier = Modifier.width(factLabelWidth())
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.text,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun factLabelWidth(): Dp = if (isDesktopPlatform) FactLabelWidthDesktop else FactLabelWidthPhone

@Composable
private fun MovieCastGrid(cast: List<MovieCastMember>, colors: DetailsColors, onOpenPerson: (MovieCastMember) -> Unit) {
    MovieAdaptiveGrid(
        items = cast,
        minimumCellWidth = if (isDesktopPlatform) CastPortraitMinWidthDesktop else CastPortraitMinWidthPhone,
        columnGap = CastColumnGap,
        rowGap = CastRowGap
    ) { member, portraitWidth ->
        MovieCastPortrait(
            member = member,
            colors = colors,
            onClick = member.personId?.let { { onOpenPerson(member) } },
            modifier = Modifier.width(portraitWidth)
        )
    }
}

@Composable
private fun MovieCastPortrait(
    member: MovieCastMember,
    colors: DetailsColors,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(DefaultBlockShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MoviePersonPhoto(member = member, colors = colors, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.text,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (member.character.isNotBlank()) {
            Text(
                text = member.character,
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun MoviePersonPhoto(member: MovieCastMember, colors: DetailsColors, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(PosterAspectRatio)
            .clip(DefaultBlockShape)
            .background(colors.chipBackground),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initialsOf(member.name),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = colors.text
        )
        if (member.photoFilePath != null || member.photoUrl != null) {
            MovieImage(filePath = member.photoFilePath, url = member.photoUrl, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ticketFactsOf(details: MovieDetails): List<String> = listOfNotNull(
    details.ageRating,
    details.lengthText(),
    details.episodeCount?.takeIf { details.kind == MovieKind.SHOW }?.let { episodes -> episodeCountText(episodes) },
    details.language
).filter { it.isNotBlank() }

@Composable
private fun factRowsOf(details: MovieDetails): List<Pair<String, String>> {
    val isShow = details.kind == MovieKind.SHOW
    val lengthValue = if (isShow) {
        listOfNotNull(details.lengthText(), details.episodeCount?.let { episodeCountText(it) }).joinToString(", ")
    } else {
        details.lengthText().orEmpty()
    }
    return listOf(
        details.creditLabel to details.creditNames.joinToString(", "),
        (if (isShow) stringResource(Res.string.movie_fact_first_aired) else stringResource(Res.string.movie_fact_released)) to
            details.releaseDate?.let(::releaseDateText).orEmpty(),
        (if (isShow) stringResource(Res.string.movie_seasons) else stringResource(Res.string.movie_runtime)) to lengthValue,
        stringResource(Res.string.movie_status) to details.productionStatus,
        stringResource(Res.string.movie_fact_genres) to details.genres.joinToString(", "),
        stringResource(Res.string.movie_fact_language) to details.language,
        stringResource(Res.string.movie_fact_country) to details.countries.joinToString(", "),
        stringResource(Res.string.movie_fact_budget) to details.budgetDollars?.let { dollarsText(it) }.orEmpty(),
        stringResource(Res.string.movie_fact_box_office) to details.revenueDollars?.let { dollarsText(it) }.orEmpty(),
        stringResource(Res.string.movie_fact_collection) to details.collectionName
    ).filter { (label, value) -> label.isNotBlank() && value.isNotBlank() }
}

@Composable
private fun logoRowsOf(details: MovieDetails): List<Pair<String, List<MovieNamedLogo>>> =
    listOf(
        stringResource(Res.string.movie_fact_networks) to details.networks,
        stringResource(Res.string.movie_fact_companies) to details.productionCompanies
    )
        .filter { (_, companies) -> companies.isNotEmpty() }

@Composable
private fun linksOf(details: MovieDetails): List<MovieLink> = listOfNotNull(
    details.imdbId.takeIf { it.isNotBlank() }?.let { imdbLinkOf("title/$it") },
    details.homepage.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let {
        MovieLink(label = stringResource(Res.string.movie_website), address = it, icon = Res.drawable.link, keepsIconColors = false)
    }
) + socialLinksOf(details.instagramHandle, details.facebookHandle, details.xHandle)

@Composable
private fun shownTabsOf(details: MovieDetails): List<MovieDetailsTab> {
    val hasOverview = details.overview.isNotBlank() ||
        details.watchProviders?.allProviders.orEmpty().isNotEmpty() ||
        factRowsOf(details).isNotEmpty() ||
        logoRowsOf(details).isNotEmpty() ||
        details.keywords.isNotEmpty() ||
        linksOf(details).isNotEmpty()
    return listOfNotNull(
        MovieDetailsTab.OVERVIEW.takeIf { hasOverview },
        MovieDetailsTab.CAST.takeIf { details.cast.isNotEmpty() },
        MovieDetailsTab.SEASONS.takeIf { hasSeasonsToShow(details) },
        MovieDetailsTab.MORE_LIKE_THIS,
        MovieDetailsTab.REVIEWS
    )
}

@Composable
private fun dollarsText(dollars: Long): String = stringResource(Res.string.movie_dollars, shortNumberText(dollars))

@Composable
internal fun episodeCountText(episodes: Int): String = pluralStringResource(Res.plurals.movie_episode_count, episodes, episodes)

internal fun releaseDateText(date: LocalDate): String = formatDate(date, DateTextStyle.SHORT_MONTH_DAY_YEAR)

internal fun initialsOf(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
