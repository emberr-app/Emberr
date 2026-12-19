// The paste-a-link field for a note cover: the compact field in the desktop cover menu and the floating bar on the phone.
package com.emberr.presentation.home.note

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.media.webImageAddressOrNull
import com.emberr.presentation.shared.components.visuals.EmberrBlur
import com.emberr.presentation.shared.components.controls.EmberrSearchTextField
import com.emberr.presentation.shared.components.controls.compactFieldBox
import com.emberr.presentation.shared.components.visuals.emberrBlur
import com.emberr.presentation.shared.editor.ImageLinkFetch
import dev.chrisbanes.haze.HazeState
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.link
import org.jetbrains.compose.resources.painterResource
import emberr.shared.generated.resources.editor_could_not_load_image_from_link
import emberr.shared.generated.resources.note_paste_image_link
import org.jetbrains.compose.resources.stringResource

private class CoverLinkInput(startingText: String) {
    var linkText by mutableStateOf(startingText)
    var hasEditedLinkSinceLastTry by mutableStateOf(false)

    fun fetchCover(address: String, onCoverLinkSubmitted: (address: String) -> Unit) {
        hasEditedLinkSinceLastTry = false
        onCoverLinkSubmitted(address)
    }

    fun fetchTypedLink(onCoverLinkSubmitted: (address: String) -> Unit) {
        webImageAddressOrNull(linkText)?.let { address -> fetchCover(address, onCoverLinkSubmitted) }
    }

    fun changeText(newText: String, onCoverLinkSubmitted: (address: String) -> Unit) {
        val wasPasted = newText.length - linkText.length > 1
        linkText = newText
        hasEditedLinkSinceLastTry = true
        val address = webImageAddressOrNull(newText)
        if (wasPasted && address != null) fetchCover(address, onCoverLinkSubmitted)
    }
}

@Composable
private fun rememberCoverLinkInput(coverLinkFetch: ImageLinkFetch?, onCoverLinkApplied: () -> Unit): CoverLinkInput {
    val input = remember { CoverLinkInput(coverLinkFetch?.address.orEmpty()) }
    var hasSeenFetchRunning by remember { mutableStateOf(false) }

    LaunchedEffect(coverLinkFetch) {
        if (coverLinkFetch?.hasFailed == false) hasSeenFetchRunning = true
        else if (coverLinkFetch == null && hasSeenFetchRunning) onCoverLinkApplied()
    }
    return input
}

/** Shows the compact paste-link field of the desktop cover menu, fetching the cover on paste or Enter. */
@Composable
internal fun CoverLinkField(
    coverLinkFetch: ImageLinkFetch?,
    onCoverLinkSubmitted: (address: String) -> Unit,
    onCoverLinkApplied: () -> Unit,
    modifier: Modifier = Modifier
) {
    val input = rememberCoverLinkInput(coverLinkFetch, onCoverLinkApplied)
    val isFetching = coverLinkFetch?.hasFailed == false
    val hasFetchFailed = coverLinkFetch?.hasFailed == true && !input.hasEditedLinkSinceLastTry
    val hintColor = MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .compactFieldBox()
        ) {
            Icon(painterResource(Res.drawable.link), contentDescription = null, tint = hintColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (input.linkText.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.note_paste_image_link),
                        style = MaterialTheme.typography.bodyLarge,
                        color = hintColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = input.linkText,
                    onValueChange = { newText -> input.changeText(newText, onCoverLinkSubmitted) },
                    enabled = !isFetching,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { input.fetchTypedLink(onCoverLinkSubmitted) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onPreviewKeyEvent { event ->
                            val isEnterPress = event.type == KeyEventType.KeyDown &&
                                (event.key == Key.Enter || event.key == Key.NumPadEnter)
                            if (isEnterPress) input.fetchTypedLink(onCoverLinkSubmitted)
                            isEnterPress
                        }
                )
            }
            if (isFetching) {
                Spacer(Modifier.width(8.dp))
                CoverLinkFetchSpinner()
            }
        }

        if (hasFetchFailed) {
            Text(
                text = stringResource(Res.string.editor_could_not_load_image_from_link),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 12.dp, top = 6.dp)
            )
        }
    }
}

@Composable
internal fun FloatingCoverLinkBar(
    coverLinkFetch: ImageLinkFetch?,
    onCoverLinkSubmitted: (address: String) -> Unit,
    onCoverLinkApplied: () -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier
) {
    val input = rememberCoverLinkInput(coverLinkFetch, onCoverLinkApplied)
    val isFetching = coverLinkFetch?.hasFailed == false
    val hasFetchFailed = coverLinkFetch?.hasFailed == true && !input.hasEditedLinkSinceLastTry

    Column(modifier = modifier) {
        if (hasFetchFailed) {
            Text(
                text = stringResource(Res.string.editor_could_not_load_image_from_link),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .padding(start = 8.dp, bottom = 8.dp)
                    .clip(CircleShape)
                    .emberrBlur(hazeState, EmberrBlur.Regular)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        EmberrSearchTextField(
            value = input.linkText,
            onValueChange = { newText -> input.changeText(newText, onCoverLinkSubmitted) },
            placeholder = stringResource(Res.string.note_paste_image_link),
            hazeState = hazeState,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            onSubmit = { input.fetchTypedLink(onCoverLinkSubmitted) },
            leadingIcon = painterResource(Res.drawable.link),
            actions = {
                if (isFetching) {
                    CoverLinkFetchSpinner()
                    Spacer(Modifier.width(8.dp))
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CoverLinkFetchSpinner() {
    CircularProgressIndicator(
        color = MaterialTheme.colorScheme.onSurface,
        strokeWidth = 2.dp,
        modifier = Modifier.size(16.dp)
    )
}
