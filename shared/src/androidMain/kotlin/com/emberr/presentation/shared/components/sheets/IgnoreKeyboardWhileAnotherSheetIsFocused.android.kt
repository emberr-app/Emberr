package com.emberr.presentation.shared.components.sheets

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.core.graphics.Insets
import androidx.core.view.OnApplyWindowInsetsListener
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat

private object FocusedSheetWindows {
    var focusedSheetCount by mutableIntStateOf(0)
}

@Composable
actual fun IgnoreKeyboardWhileAnotherSheetIsFocused() {
    val composeView = LocalView.current
    val isWindowFocused = LocalWindowInfo.current.isWindowFocused

    DisposableEffect(isWindowFocused) {
        if (isWindowFocused) FocusedSheetWindows.focusedSheetCount++
        onDispose { if (isWindowFocused) FocusedSheetWindows.focusedSheetCount-- }
    }

    val isAnotherSheetFocused = !isWindowFocused && FocusedSheetWindows.focusedSheetCount > 0
    val latestIsAnotherSheetFocused by rememberUpdatedState(isAnotherSheetFocused)

    DisposableEffect(composeView) {
        val sheetWindowLayout = composeView.parent as? View
        if (sheetWindowLayout == null) {
            return@DisposableEffect onDispose { }
        }

        val keyboardFilter = KeyboardHidingInsetsFilter(ignoresKeyboard = { latestIsAnotherSheetFocused })
        ViewCompat.setOnApplyWindowInsetsListener(sheetWindowLayout, keyboardFilter)
        ViewCompat.setWindowInsetsAnimationCallback(sheetWindowLayout, keyboardFilter)

        onDispose {
            ViewCompat.setOnApplyWindowInsetsListener(sheetWindowLayout, null)
            ViewCompat.setWindowInsetsAnimationCallback(sheetWindowLayout, null)
        }
    }

    LaunchedEffect(composeView, isAnotherSheetFocused) {
        composeView.requestApplyInsets()
    }
}

private class KeyboardHidingInsetsFilter(
    private val ignoresKeyboard: () -> Boolean
) : WindowInsetsAnimationCompat.Callback(WindowInsetsAnimationCompat.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE),
    OnApplyWindowInsetsListener {

    override fun onApplyWindowInsets(view: View, insets: WindowInsetsCompat): WindowInsetsCompat =
        insetsForThisWindow(insets)

    override fun onProgress(
        insets: WindowInsetsCompat,
        runningAnimations: List<WindowInsetsAnimationCompat>
    ): WindowInsetsCompat = insetsForThisWindow(insets)

    private fun insetsForThisWindow(insets: WindowInsetsCompat): WindowInsetsCompat =
        if (ignoresKeyboard()) insets.withoutKeyboard() else insets
}

private fun WindowInsetsCompat.withoutKeyboard(): WindowInsetsCompat =
    WindowInsetsCompat.Builder(this)
        .setInsets(WindowInsetsCompat.Type.ime(), Insets.NONE)
        .setVisible(WindowInsetsCompat.Type.ime(), false)
        .build()
