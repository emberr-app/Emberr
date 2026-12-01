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
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat

@Composable
actual fun IgnoreKeyboardWhileWindowUnfocused() {
    val composeView = LocalView.current
    val isWindowFocused by rememberUpdatedState(LocalWindowInfo.current.isWindowFocused)

    DisposableEffect(composeView) {
        val sheetWindowLayout = composeView.parent as? View
        if (sheetWindowLayout == null) {
            return@DisposableEffect onDispose { }
        }

        val keyboardFilter = KeyboardHidingInsetsFilter(isWindowFocused = { isWindowFocused })
        ViewCompat.setOnApplyWindowInsetsListener(sheetWindowLayout, keyboardFilter)
        ViewCompat.setWindowInsetsAnimationCallback(sheetWindowLayout, keyboardFilter)

        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(sheetWindowLayout, null)
            ViewCompat.setWindowInsetsAnimationCallback(sheetWindowLayout, null)
        }
    }

    LaunchedEffect(composeView, isWindowFocused) {
        composeView.requestApplyInsets()
    }
}

private class KeyboardHidingInsetsFilter(
    private val isWindowFocused: () -> Boolean
) : WindowInsetsAnimationCompat.Callback(WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE),
    OnApplyWindowInsetsListener {

    override fun onApplyWindowInsets(view: View, insets: WindowInsetsCompat): WindowInsetsCompat =
        insetsForThisWindow(insets)

    override fun onProgress(
        insets: WindowInsetsCompat,
        runningAnimations: List<WindowInsetsAnimationCompat>
    ): WindowInsetsCompat = insetsForThisWindow(insets)

    private fun insetsForThisWindow(insets: WindowInsetsCompat): WindowInsetsCompat =
        if (isWindowFocused()) insets else insets.withoutKeyboard()
}

private fun WindowInsetsCompat.withoutKeyboard(): WindowInsetsCompat =
    WindowInsetsCompat.Builder(this)
        .setInsets(WindowInsetsCompat.Type.ime(), Insets.NONE)
        .setVisible(WindowInsetsCompat.Type.ime(), false)
        .build()
