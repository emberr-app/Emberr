// The part of a book's details about its first author.
package com.emberr.presentation.shared.editor.blockViews.book

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.emberr.domain.model.BookAuthor
import com.emberr.presentation.shared.editor.blockViews.movie.MovieImage
import com.emberr.presentation.shared.editor.blockViews.movie.MovieReadMoreText
import com.emberr.presentation.shared.editor.blockViews.titleList.detailsColors
import com.emberr.presentation.shared.editor.blockViews.movie.initialsOf
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.book_author_born
import org.jetbrains.compose.resources.stringResource

private val AuthorPhotoSize = 56.dp
private val AuthorPartGap = 14.dp
private val AuthorLineGap = 2.dp
private const val SHORT_BIOGRAPHY_LINES = 5

/** Tells whether anything besides the author's name is known. */
internal fun BookAuthor.hasMoreThanName(): Boolean =
    biography.isNotBlank() || photoUrl != null || birthYear != null

/** Shows the author's photo, name, life years and biography. */
@Composable
internal fun BookAuthorSection(author: BookAuthor) {
    val lifeYears = lifeYearsOf(author)
    val colors = detailsColors()
    Column(verticalArrangement = Arrangement.spacedBy(AuthorPartGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(AuthorPartGap), verticalAlignment = Alignment.CenterVertically) {
            BookAuthorPhoto(author)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AuthorLineGap)) {
                Text(text = author.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.text)
                if (lifeYears != null) {
                    Text(text = lifeYears, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText)
                }
            }
        }
        if (author.biography.isNotBlank()) {
            MovieReadMoreText(text = author.biography, color = colors.text, shortLines = SHORT_BIOGRAPHY_LINES)
        }
    }
}

/** Shows the author's photo in a circle, over the initials that stay when there is no photo. */
@Composable
private fun BookAuthorPhoto(author: BookAuthor) {
    val colors = detailsColors()
    Box(
        modifier = Modifier.size(AuthorPhotoSize).clip(CircleShape).background(colors.chipBackground),
        contentAlignment = Alignment.Center
    ) {
        Text(text = initialsOf(author.name), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.text)
        if (author.photoUrl != null || author.photoFilePath != null) {
            MovieImage(filePath = author.photoFilePath, url = author.photoUrl, modifier = Modifier.fillMaxSize(), alignment = Alignment.TopCenter)
        }
    }
}

/** Returns "1920–1986", or "Born 1972" without a year of death, or null when the year of birth is unknown. */
@Composable
private fun lifeYearsOf(author: BookAuthor): String? = when {
    author.birthYear == null -> null
    author.deathYear == null -> stringResource(Res.string.book_author_born, author.birthYear.toString())
    else -> "${author.birthYear}–${author.deathYear}"
}
