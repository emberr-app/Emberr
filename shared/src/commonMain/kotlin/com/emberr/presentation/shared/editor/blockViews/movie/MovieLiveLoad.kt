// Loads details that are only shown live, with their loading and failed states.
package com.emberr.presentation.shared.editor.blockViews.movie

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.book.OpenLibraryTooManyRequestsException
import com.emberr.domain.movie.TmdbTooManyRequestsException
import com.emberr.presentation.shared.components.visuals.WavingDots
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.movie_couldnt_find_on_tmdb
import emberr.shared.generated.resources.movie_loading
import emberr.shared.generated.resources.movie_needs_internet_to_load
import emberr.shared.generated.resources.movie_too_many_requests
import emberr.shared.generated.resources.movie_try_again
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import com.emberr.presentation.shared.components.visuals.ShimmerColors
import com.emberr.presentation.shared.components.visuals.shimmer

private val SkeletonLineShape = RoundedCornerShape(4.dp)

/** Shows one shimmering line in place of text that is still loading. */
@Composable
internal fun MovieSkeletonLine(
    widthFraction: Float,
    height: Dp,
    progress: State<Float>,
    colors: ShimmerColors,
    itemIndex: Int = 0
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(widthFraction)
            .height(height)
            .clip(SkeletonLineShape)
            .shimmer(progress, colors, itemIndex)
    )
}

/** How far a download has come: running, finished or failed. */
internal sealed interface LiveLoad<out T> {
    /** The download is running. */
    data object Loading : LiveLoad<Nothing>
    /** The download finished with a value. */
    data class Loaded<T>(val value: T) : LiveLoad<T>
    /** The download failed, with the message to show. */
    data class Failed(val message: StringResource) : LiveLoad<Nothing>
}

/** A download and the way to start it again. */
internal class LiveLoadState<T>(val load: LiveLoad<T>, val retry: () -> Unit)

internal val <T> LiveLoadState<T>.loadedValue: T? get() = (load as? LiveLoad.Loaded)?.value

/** Loads something from TMDB or Open Library while it is shown, with a way to try again. */
@Composable
internal fun <T> rememberLiveLoad(key: Any, load: suspend () -> T?): LiveLoadState<T> {
    var attempt by remember(key) { mutableIntStateOf(0) }
    val latestLoad by rememberUpdatedState(load)
    // Loads again for a new key or another try, and stops when it leaves the screen.
    val result by produceState<LiveLoad<T>>(LiveLoad.Loading, key, attempt) {
        value = LiveLoad.Loading
        value = try {
            latestLoad()?.let { LiveLoad.Loaded(it) } ?: LiveLoad.Failed(Res.string.movie_couldnt_find_on_tmdb)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: TmdbTooManyRequestsException) {
            LiveLoad.Failed(Res.string.movie_too_many_requests)
        } catch (_: OpenLibraryTooManyRequestsException) {
            LiveLoad.Failed(Res.string.movie_too_many_requests)
        } catch (_: Exception) {
            LiveLoad.Failed(Res.string.movie_needs_internet_to_load)
        }
    }
    return LiveLoadState(result, retry = { attempt++ })
}

/** Says that something is loading, or why it failed with a button to try again. */
@Composable
internal fun LiveLoadMessage(
    state: LiveLoadState<*>,
    textColor: Color,
    chipBackground: Color,
    modifier: Modifier = Modifier
) {
    when (val load = state.load) {
        LiveLoad.Loading -> Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(text = stringResource(Res.string.movie_loading), style = MaterialTheme.typography.bodyLarge, color = textColor)
            WavingDots(style = MaterialTheme.typography.bodyLarge.copy(color = textColor))
        }
        is LiveLoad.Failed -> Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = stringResource(load.message), style = MaterialTheme.typography.bodyLarge, color = textColor)
            MovieChip(
                label = stringResource(Res.string.movie_try_again),
                onClick = state.retry,
                modifier = Modifier.height(movieChipHeight()),
                background = chipBackground,
                contentColor = textColor
            )
        }
        is LiveLoad.Loaded -> Unit
    }
}
