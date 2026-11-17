package com.emberr.presentation.shared.editor.text

import android.os.Bundle
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputContentInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest

private val imageTypesTheKeyboardMaySend = arrayOf("image/*")

@Composable
actual fun AcceptImagesFromKeyboard(
    onImageFromKeyboard: ((uriString: String, onImageSaved: () -> Unit) -> Boolean)?,
    content: @Composable () -> Unit
) {
    val latestOnImageFromKeyboard by rememberUpdatedState(onImageFromKeyboard)
    val interceptor = remember {
        PlatformTextInputInterceptor { request, nextHandler ->
            val requestAcceptingImages = PlatformTextInputMethodRequest { outAttributes ->
                val inputConnection = request.createInputConnection(outAttributes)
                if (latestOnImageFromKeyboard == null) return@PlatformTextInputMethodRequest inputConnection
                outAttributes.contentMimeTypes = imageTypesTheKeyboardMaySend
                ImageAcceptingInputConnection(inputConnection) { uriString, onImageSaved ->
                    latestOnImageFromKeyboard?.invoke(uriString, onImageSaved) ?: false
                }
            }
            nextHandler.startInputMethod(requestAcceptingImages)
        }
    }
    InterceptPlatformTextInput(interceptor = interceptor, content = content)
}

private class ImageAcceptingInputConnection(
    inputConnection: InputConnection,
    private val onImageFromKeyboard: (uriString: String, onImageSaved: () -> Unit) -> Boolean
) : InputConnectionWrapper(inputConnection, false) {
    override fun commitContent(inputContentInfo: InputContentInfo, flags: Int, opts: Bundle?): Boolean {
        val description = inputContentInfo.description
        val isImage = (0 until description.mimeTypeCount).any { index -> description.getMimeType(index).startsWith("image/") }
        if (!isImage) return super.commitContent(inputContentInfo, flags, opts)
        if ((flags and InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION) != 0) {
            try {
                inputContentInfo.requestPermission()
            } catch (_: Exception) {
                return false
            }
        }
        val tookImage = onImageFromKeyboard(inputContentInfo.contentUri.toString()) { inputContentInfo.releasePermission() }
        if (!tookImage) inputContentInfo.releasePermission()
        return tookImage
    }
}
