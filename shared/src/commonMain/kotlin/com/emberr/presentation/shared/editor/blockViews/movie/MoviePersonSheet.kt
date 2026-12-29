// The sheet about one actor: photo, facts, links and roles.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.MovieCastMember
import com.emberr.domain.model.MoviePerson
import com.emberr.domain.model.MoviePersonRole
import com.emberr.domain.movie.MovieTitleSource
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.presentation.shared.components.sheets.EmberrBottomSheet
import com.emberr.presentation.shared.components.buttons.EmberrButtonPrimary
import com.emberr.presentation.shared.editor.DefaultBlockShape
import org.koin.compose.koinInject
import emberr.shared.generated.resources.common_close
import emberr.shared.generated.resources.movie_person_best_known_for
import emberr.shared.generated.resources.movie_person_biography
import emberr.shared.generated.resources.movie_person_birthplace
import emberr.shared.generated.resources.movie_person_born
import emberr.shared.generated.resources.movie_person_died
import emberr.shared.generated.resources.movie_person_known_for
import emberr.shared.generated.resources.Res
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.visuals.shimmerColorsOf
import com.emberr.presentation.shared.components.visuals.rememberShimmerProgress
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsColors

private val PersonSheetDesktopWidth = 560.dp
private val PersonSheetSidePadding = 20.dp
private val PersonSectionGap = 28.dp
private val PersonPhotoWidthDesktop = 112.dp
private val PersonPhotoWidthPhone = 104.dp
private val RolePosterMinWidthDesktop = 140.dp
private val RoleGap = 12.dp
private val RoleRowGap = 20.dp
private val RolePosterWidthPhone = 104.dp
private const val SHORT_BIOGRAPHY_LINES = 5
private const val SKELETON_PERSON_FACTS = 3
private const val SKELETON_PERSON_ROLES = 6

@Composable
internal fun MoviePersonSheet(member: MovieCastMember, personId: Long, onDismiss: () -> Unit) {
    val titleSource = koinInject<MovieTitleSource>()
    val livePerson = rememberLiveLoad(personId) { titleSource.loadPerson(personId) }
    var titleToPreview by remember { mutableStateOf<MovieTitleToPreview?>(null) }
    val person = livePerson.loadedValue
    val colors = detailsColors()

    EmberrBottomSheet(
        expanded = true,
        onDismiss = onDismiss,
        title = person?.name?.ifBlank { null } ?: member.name,
        contentHorizontalPadding = 0.dp,
        desktopMaxWidth = PersonSheetDesktopWidth
    ) { closeAnd ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(PersonSectionGap)
        ) {
            MoviePersonHeader(member = member, person = person, livePerson = livePerson)
            if (livePerson.load == LiveLoad.Loading) {
                MoviePersonBodySkeleton()
            }
            if (person != null) {
                if (person.biography.isNotBlank()) {
                    MoviePersonSection(title = stringResource(Res.string.movie_person_biography)) {
                        MovieReadMoreText(
                            text = person.biography,
                            color = colors.text,
                            shortLines = SHORT_BIOGRAPHY_LINES
                        )
                    }
                }
                if (person.roles.isNotEmpty()) {
                    MoviePersonSection(title = stringResource(Res.string.movie_person_best_known_for), padsContent = false) {
                        MoviePersonRoles(roles = person.roles, onOpenRole = { role -> titleToPreview = role.toTitleToPreview() })
                    }
                }
                val links = personLinksOf(person)
                if (links.isNotEmpty()) {
                    MovieLinkChips(
                        links = links,
                        background = colors.chipBackground,
                        contentColor = colors.text,
                        modifier = Modifier.padding(horizontal = PersonSheetSidePadding)
                    )
                }
            }
            if (!isDesktopPlatform) {
                EmberrButtonPrimary(
                    text = stringResource(Res.string.common_close),
                    onClick = { closeAnd { } },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = PersonSheetSidePadding)
                )
            }
        }
    }

    titleToPreview?.let { title -> MovieTitlePreviewDialog(title = title, onDismiss = { titleToPreview = null }) }
}

@Composable
private fun MoviePersonHeader(member: MovieCastMember, person: MoviePerson?, livePerson: LiveLoadState<MoviePerson>) {
    val photoWidth = if (isDesktopPlatform) PersonPhotoWidthDesktop else PersonPhotoWidthPhone
    val colors = detailsColors()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = PersonSheetSidePadding),
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        MoviePersonPhoto(member = member, colors = colors, modifier = Modifier.width(photoWidth))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (livePerson.load == LiveLoad.Loading) {
                MoviePersonFactsSkeleton()
            } else if (person == null) {
                LiveLoadMessage(
                    state = livePerson,
                    textColor = colors.text,
                    chipBackground = colors.chipBackground
                )
            } else {
                personFactsOf(person).forEach { (label, value) -> MoviePersonFact(label = label, value = value) }
            }
        }
    }
}

@Composable
private fun MoviePersonFact(label: String, value: String) {
    val colors = detailsColors()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
        Text(text = value, style = MaterialTheme.typography.bodyLarge, color = colors.text)
    }
}

@Composable
private fun MoviePersonSection(title: String, padsContent: Boolean = true, content: @Composable () -> Unit) {
    val colors = detailsColors()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            color = colors.text,
            modifier = Modifier.padding(horizontal = PersonSheetSidePadding)
        )
        Box(modifier = if (padsContent) Modifier.padding(horizontal = PersonSheetSidePadding) else Modifier) {
            content()
        }
    }
}

@Composable
private fun MoviePersonRoles(roles: List<MoviePersonRole>, onOpenRole: (MoviePersonRole) -> Unit) {
    MoviePersonRolesLayout(itemCount = roles.size) { index, posterWidth ->
        val role = roles[index]
        MovieRolePoster(role = role, width = posterWidth, onClick = { onOpenRole(role) })
    }
}

@Composable
private fun MoviePersonRolesLayout(itemCount: Int, item: @Composable (index: Int, posterWidth: Dp) -> Unit) {
    if (isDesktopPlatform) {
        MovieAdaptiveGrid(
            items = (0 until itemCount).toList(),
            minimumCellWidth = RolePosterMinWidthDesktop,
            columnGap = RoleGap,
            rowGap = RoleRowGap,
            modifier = Modifier.padding(horizontal = PersonSheetSidePadding),
            cell = item
        )
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = PersonSheetSidePadding),
            horizontalArrangement = Arrangement.spacedBy(RoleGap)
        ) {
            items(itemCount) { index -> item(index, RolePosterWidthPhone) }
        }
    }
}

@Composable
private fun MoviePersonFactsSkeleton() {
    val progress = rememberShimmerProgress()
    val colors = detailsColors()
    val shimmerColors = shimmerColorsOf(colors.chipBackground, colors.text)
    repeat(SKELETON_PERSON_FACTS) { index ->
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MovieSkeletonLine(widthFraction = 0.3f, height = 10.dp, progress = progress, colors = shimmerColors, itemIndex = index)
            MovieSkeletonLine(widthFraction = 0.7f, height = 14.dp, progress = progress, colors = shimmerColors, itemIndex = index)
        }
    }
}

@Composable
private fun MoviePersonBodySkeleton() {
    val progress = rememberShimmerProgress()
    val colors = detailsColors()
    val shimmerColors = shimmerColorsOf(colors.chipBackground, colors.text)
    MoviePersonSection(title = stringResource(Res.string.movie_person_biography)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(1f, 1f, 1f, 0.9f, 0.55f).forEachIndexed { index, widthFraction ->
                MovieSkeletonLine(widthFraction = widthFraction, height = 12.dp, progress = progress, colors = shimmerColors, itemIndex = index)
            }
        }
    }
    MoviePersonSection(title = stringResource(Res.string.movie_person_best_known_for), padsContent = false) {
        MoviePersonRolesLayout(itemCount = SKELETON_PERSON_ROLES) { index, posterWidth ->
            MoviePosterSkeleton(width = posterWidth, progress = progress, shimmerColors = shimmerColors, itemIndex = index)
        }
    }
}

@Composable
private fun MovieRolePoster(role: MoviePersonRole, width: Dp, onClick: () -> Unit) {
    val colors = detailsColors()
    Column(
        modifier = Modifier
            .width(width)
            .clip(DefaultBlockShape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        MoviePoster(filePath = null, url = role.posterUrl, width = width, cornerRadius = PosterCornerRadius)
        Text(
            text = role.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = colors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        val roleLine = listOf(role.roleName, role.yearText).filter { it.isNotBlank() }.joinToString(" · ")
        if (roleLine.isNotEmpty()) {
            Text(
                text = roleLine,
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun personFactsOf(person: MoviePerson): List<Pair<String, String>> = listOfNotNull(
    person.knownFor.ifBlank { null }?.let { stringResource(Res.string.movie_person_known_for) to it },
    person.birthday?.let { stringResource(Res.string.movie_person_born) to releaseDateText(it) },
    person.placeOfBirth.ifBlank { null }?.let { stringResource(Res.string.movie_person_birthplace) to it },
    person.deathday?.let { stringResource(Res.string.movie_person_died) to releaseDateText(it) }
)

private fun personLinksOf(person: MoviePerson): List<MovieLink> =
    listOfNotNull(person.imdbId.takeIf { it.isNotBlank() }?.let { imdbLinkOf("name/$it") }) +
        socialLinksOf(person.instagramHandle, person.facebookHandle, person.xHandle)
