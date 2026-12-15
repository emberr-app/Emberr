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

internal sealed interface LiveTmdbLoad<out T> {
    data object Loading : LiveTmdbLoad<Nothing>
    data class Loaded<T>(val value: T) : LiveTmdbLoad<T>
    data class Failed(val message: StringResource) : LiveTmdbLoad<Nothing>
}

internal class LiveTmdbLoadState<T>(val load: LiveTmdbLoad<T>, val retry: () -> Unit)

internal val <T> LiveTmdbLoadState<T>.loadedValue: T? get() = (load as? LiveTmdbLoad.Loaded)?.value

@Composable
internal fun <T> rememberLiveTmdbLoad(key: Any, load: suspend () -> T?): LiveTmdbLoadState<T> {
    var attempt by remember(key) { mutableIntStateOf(0) }
    val latestLoad by rememberUpdatedState(load)
    val result by produceState<LiveTmdbLoad<T>>(LiveTmdbLoad.Loading, key, attempt) {
        value = LiveTmdbLoad.Loading
        value = try {
            latestLoad()?.let { LiveTmdbLoad.Loaded(it) } ?: LiveTmdbLoad.Failed(Res.string.movie_couldnt_find_on_tmdb)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: TmdbTooManyRequestsException) {
            LiveTmdbLoad.Failed(Res.string.movie_too_many_requests)
        } catch (_: Exception) {
            LiveTmdbLoad.Failed(Res.string.movie_needs_internet_to_load)
        }
    }
    return LiveTmdbLoadState(result, retry = { attempt++ })
}

@Composable
internal fun LiveTmdbLoadMessage(
    state: LiveTmdbLoadState<*>,
    textColor: Color,
    chipBackground: Color,
    modifier: Modifier = Modifier
) {
    when (val load = state.load) {
        LiveTmdbLoad.Loading -> Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(text = stringResource(Res.string.movie_loading), style = MaterialTheme.typography.bodyLarge, color = textColor)
            WavingDots(style = MaterialTheme.typography.bodyLarge.copy(color = textColor))
        }
        is LiveTmdbLoad.Failed -> Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text = stringResource(load.message), style = MaterialTheme.typography.bodyLarge, color = textColor)
            MovieChip(
                label = stringResource(Res.string.movie_try_again),
                onClick = state.retry,
                modifier = Modifier.height(movieChipHeight()),
                background = chipBackground,
                contentColor = textColor
            )
        }
        is LiveTmdbLoad.Loaded -> Unit
    }
}
