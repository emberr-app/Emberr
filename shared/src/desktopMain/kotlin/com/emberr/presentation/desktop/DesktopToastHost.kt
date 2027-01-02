// Shows short messages at the bottom of a desktop window.
package com.emberr.presentation.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

private val SHORT_MESSAGE_TIME = 2.seconds
private val LONG_MESSAGE_TIME = 4.seconds

/** Fades the current message in, and out again once its time is over. */
@Composable
fun DesktopToastHost() {
    val toast by DesktopToastBus.currentToast.collectAsState()
    var isShowing by remember { mutableStateOf(false) }
    var shownMessage by remember { mutableStateOf("") }

    // Shows each message for its time, then removes it everywhere.
    LaunchedEffect(toast) {
        val currentToast = toast
        if (currentToast == null) {
            isShowing = false
            return@LaunchedEffect
        }
        shownMessage = currentToast.message
        isShowing = true
        delay(if (currentToast.staysLonger) LONG_MESSAGE_TIME else SHORT_MESSAGE_TIME)
        DesktopToastBus.forget(currentToast)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = isShowing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.padding(bottom = 32.dp)
        ) {
            Text(
                text = shownMessage,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.inverseSurface, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}
