// The photo backdrops behind the What's New pages, toned so text on them stays readable in every theme.
package com.emberr.presentation.whatsnew

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import com.emberr.ui.theme.LocalAppIsDark
import emberr.shared.generated.resources.Res
import emberr.shared.generated.resources.whatsnew_backdrop_brown
import emberr.shared.generated.resources.whatsnew_backdrop_rose
import emberr.shared.generated.resources.whatsnew_backdrop_sage
import emberr.shared.generated.resources.whatsnew_backdrop_sand
import emberr.shared.generated.resources.whatsnew_backdrop_sky
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

private const val DARK_THEME_SHADE_ALPHA = 0.55f
private const val LIGHT_THEME_WASH_ALPHA = 0.45f

/** One of the website's backdrops; the darker ones get a white wash in light themes. */
internal enum class WhatsNewBackdrop(val image: DrawableResource, val needsWashInLightTheme: Boolean) {
    SKY(Res.drawable.whatsnew_backdrop_sky, needsWashInLightTheme = false),
    SAND(Res.drawable.whatsnew_backdrop_sand, needsWashInLightTheme = false),
    ROSE(Res.drawable.whatsnew_backdrop_rose, needsWashInLightTheme = false),
    SAGE(Res.drawable.whatsnew_backdrop_sage, needsWashInLightTheme = true),
    BROWN(Res.drawable.whatsnew_backdrop_brown, needsWashInLightTheme = true)
}

/** The color of text and icons on a backdrop. */
internal val whatsNewInkColor: Color
    @Composable get() = if (LocalAppIsDark.current) Color.White else Color(0xFF1A1A1A)

/** Fills the page with the backdrop, darkened in dark themes. */
@Composable
internal fun WhatsNewBackdropImage(backdrop: WhatsNewBackdrop) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(backdrop.image),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(modifier = Modifier.fillMaxSize().background(toneOver(backdrop)))
    }
}

/** The see-through color laid over the backdrop in the current theme. */
@Composable
private fun toneOver(backdrop: WhatsNewBackdrop): Color = when {
    LocalAppIsDark.current -> Color.Black.copy(alpha = DARK_THEME_SHADE_ALPHA)
    backdrop.needsWashInLightTheme -> Color.White.copy(alpha = LIGHT_THEME_WASH_ALPHA)
    else -> Color.Transparent
}
