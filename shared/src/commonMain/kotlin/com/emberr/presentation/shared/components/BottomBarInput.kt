package com.emberr.presentation.shared.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

class BottomBarInputRequest(
    val caption: @Composable () -> String,
    val placeholder: String,
    val confirmDescription: String,
    val initialText: String = "",
    val onConfirm: (String) -> Unit
)

@Stable
class BottomBarInputState {
    var request by mutableStateOf<BottomBarInputRequest?>(null)
        private set
    var text by mutableStateOf("")

    val canConfirm: Boolean
        get() = text.isNotBlank()

    fun open(newRequest: BottomBarInputRequest) {
        text = newRequest.initialText
        request = newRequest
    }

    fun cancel() {
        request = null
    }

    fun confirm() {
        val openRequest = request ?: return
        val typedText = text.trim()
        if (typedText.isEmpty()) return
        request = null
        openRequest.onConfirm(typedText)
    }
}

val LocalBottomBarInput = staticCompositionLocalOf<BottomBarInputState?> { null }
