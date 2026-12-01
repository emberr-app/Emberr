package com.emberr.presentation.shared.components

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat

@Composable
actual fun IgnoreKeyboardWhileUnfocused() {
    val composeView = LocalView.current
    val isWindowFocused by rememberUpdatedState(LocalWindowInfo.current.isWindowFocused)

    DisposableEffect(composeView) {
        val sheetWindowLayout = composeView.parent as? View ?: return@DisposableEffect onDispose { }
        fun insetsToShow(insets: WindowInsetsCompat) = if (isWindowFocused) insets else insets.withoutKeyboard()

        ViewCompat.setOnApplyWindowInsetsListener(sheetWindowLayout) { _, insets -> insetsToShow(insets) }
        ViewCompat.setWindowInsetsAnimationCallback(
            sheetWindowLayout,
            object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                override fun onProgress(
                    insets: WindowInsetsCompat,
                    runningAnimations: List<WindowInsetsAnimationCompat>
                ): WindowInsetsCompat = insetsToShow(insets)
            }
        )
        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(sheetWindowLayout, null)
            ViewCompat.setWindowInsetsAnimationCallback(sheetWindowLayout, null)
        }
    }

    LaunchedEffect(composeView, isWindowFocused) {
        composeView.requestApplyInsets()
    }
}

private fun WindowInsetsCompat.withoutKeyboard(): WindowInsetsCompat =
    WindowInsetsCompat.Builder(this)
        .setInsets(WindowInsetsCompat.Type.ime(), Insets.NONE)
        .setVisible(WindowInsetsCompat.Type.ime(), false)
        .build()
