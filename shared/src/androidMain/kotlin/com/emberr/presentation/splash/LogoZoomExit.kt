package com.emberr.presentation.splash

import android.view.View
import android.view.animation.PathInterpolator
import android.window.SplashScreenView
import androidx.core.splashscreen.SplashScreenViewProvider

private const val LOGO_SHRINK_SCALE = 0.9f
private const val LOGO_SHRINK_MILLIS = 140L
private const val LOGO_ZOOM_SCALE = 14f
private const val LOGO_ZOOM_MILLIS = 360L
private const val SPLASH_FADE_DELAY_MILLIS = 100L
private const val SPLASH_FADE_MILLIS = 260L

private val gentleShrinkCurve = PathInterpolator(0.4f, 0f, 0.2f, 1f)
private val speedingUpZoomCurve = PathInterpolator(0.55f, 0f, 1f, 0.45f)

fun playLogoZoomExit(splashScreenViewProvider: SplashScreenViewProvider, onFinished: () -> Unit) {
    val logoView = (splashScreenViewProvider.view as SplashScreenView).iconView
    val fadeOut = { fadeOutSplashAndRemove(splashScreenViewProvider, onFinished) }

    if (logoView == null) {
        fadeOut()
        return
    }

    shrinkLogo(logoView, onShrunk = {
        zoomLogo(logoView)
        fadeOut()
    })
}

private fun shrinkLogo(logoView: View, onShrunk: () -> Unit) {
    logoView.animate()
        .scaleX(LOGO_SHRINK_SCALE)
        .scaleY(LOGO_SHRINK_SCALE)
        .setDuration(LOGO_SHRINK_MILLIS)
        .setInterpolator(gentleShrinkCurve)
        .withEndAction { onShrunk() }
        .start()
}

private fun zoomLogo(logoView: View) {
    logoView.animate()
        .scaleX(LOGO_ZOOM_SCALE)
        .scaleY(LOGO_ZOOM_SCALE)
        .setDuration(LOGO_ZOOM_MILLIS)
        .setInterpolator(speedingUpZoomCurve)
        .withLayer()
        .start()
}

private fun fadeOutSplashAndRemove(splashScreenViewProvider: SplashScreenViewProvider, onFinished: () -> Unit) {
    splashScreenViewProvider.view.animate()
        .alpha(0f)
        .setStartDelay(SPLASH_FADE_DELAY_MILLIS)
        .setDuration(SPLASH_FADE_MILLIS)
        .withEndAction {
            splashScreenViewProvider.remove()
            onFinished()
        }
        .start()
}
