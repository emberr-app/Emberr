// Holds a window's content that belongs to the open set of data, so it can be removed completely.
package com.emberr.presentation.desktop.dataside

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner

private const val SPINNER_OPACITY = 0.5f

/** Keeps the view models of one window's content. */
private class SideViewModels : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}

/** Shows the content while its side is open, and a loading screen during a move. */
@Composable
fun SideScreen(switcher: DesktopDataSideSwitcher, content: @Composable () -> Unit) {
    if (switcher.stage == DataSideStage.LOADING) {
        LoadingScreen()
    } else {
        OpenSideContent(switcher, content)
    }
}

/** Shows a quiet spinner in the middle of the window. */
@Composable
private fun LoadingScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurface.copy(alpha = SPINNER_OPACITY))
    }
}

/** Shows the content with view models of its own, which end when the content is removed. */
@Composable
private fun OpenSideContent(switcher: DesktopDataSideSwitcher, content: @Composable () -> Unit) {
    val viewModels = remember { SideViewModels() }
    // Ends the view models when the content goes, and tells the switcher, which waits for that.
    DisposableEffect(Unit) {
        switcher.screenOpened()
        onDispose {
            viewModels.viewModelStore.clear()
            switcher.screenClosed()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().ignoresPointerWhen(switcher.stage == DataSideStage.SAVING),
        propagateMinConstraints = true
    ) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides viewModels, content = content)
    }
}

/** Keeps clicks away from the content, so nothing changes while it is being saved. */
private fun Modifier.ignoresPointerWhen(isIgnoring: Boolean): Modifier {
    if (!isIgnoring) return this
    return pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { change -> change.consume() }
            }
        }
    }
}
