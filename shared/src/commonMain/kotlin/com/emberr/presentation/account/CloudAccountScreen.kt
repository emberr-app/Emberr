// The Emberr account screen: the sign-up and login steps while signed out, and the account pages while signed in.
package com.emberr.presentation.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.emberr.presentation.account.pages.CloudAccountPages
import com.emberr.presentation.account.signedout.CloudSignedOutFlow
import com.emberr.presentation.shared.components.input.KmpBackHandler
import org.koin.compose.viewmodel.koinViewModel

/** Shows the part of the account screen that matches the current step. */
@Composable
fun CloudAccountScreen(
    onNavigateBack: () -> Unit,
    showTopBar: Boolean = true,
    viewModel: CloudAccountViewModel = koinViewModel()
) {
    val state by viewModel.screenState.collectAsState()

    // Refreshes the account whenever this screen opens.
    LaunchedEffect(viewModel) { viewModel.onScreenShown() }
    // Stops the refreshes when this screen closes.
    DisposableEffect(viewModel) { onDispose { viewModel.onScreenHidden() } }

    KmpBackHandler(enabled = state.canGoBack, onBack = viewModel::goBack)

    when {
        state.step == CloudAccountStep.LOADING -> LoadingIndicator()
        state.isInSignedOutFlow -> CloudSignedOutFlow(state = state, viewModel = viewModel, onLeave = onNavigateBack)
        else -> CloudAccountPages(
            state = state,
            viewModel = viewModel,
            showTopBar = showTopBar,
            onNavigateBack = onNavigateBack
        )
    }
}

/** A centered spinner for the moment before the sign-in state is known. */
@Composable
private fun LoadingIndicator() {
    Box(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f))
    }
}
