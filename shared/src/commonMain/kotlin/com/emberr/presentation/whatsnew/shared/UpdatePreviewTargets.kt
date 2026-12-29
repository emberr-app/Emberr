// Remembers where parts of a What's New preview sit, so its pointer or finger can move to them.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset

private const val CENTER_SHARE = 0.5f

/** Where named parts of a preview sit inside its scene, measured from the scene's top-left corner. */
internal class UpdatePreviewTargets {
    private var sceneCoordinates: LayoutCoordinates? = null
    private var sceneDensity: Density = Density(1f)
    private val targetCoordinates = mutableMapOf<String, LayoutCoordinates>()

    /** Marks the box the pointer moves in; it must be the box that also holds the pointer. */
    @Composable
    fun sceneModifier(): Modifier {
        val density = LocalDensity.current
        // Keeps the scene's drawing density for turning measured pixels into the preview's dp.
        SideEffect { sceneDensity = density }
        return Modifier.onGloballyPositioned { coordinates -> sceneCoordinates = coordinates }
    }

    /** Marks a part the pointer can move to by its name. */
    fun targetModifier(name: String): Modifier =
        Modifier.onGloballyPositioned { coordinates -> targetCoordinates[name] = coordinates }

    /** The point inside the named part, xShare of the way across and yShare down, or the scene's corner before it is laid out. */
    fun pointIn(name: String, xShare: Float = CENTER_SHARE, yShare: Float = CENTER_SHARE): DpOffset = pointAt(name, xShare, yShare)

    /** The named part's top-left corner, or the scene's corner before it is laid out. */
    fun topLeftOf(name: String): DpOffset = pointAt(name, xShare = 0f, yShare = 0f)

    /** The named part's bottom-left corner, or the scene's corner before it is laid out. */
    fun bottomLeftOf(name: String): DpOffset = pointAt(name, xShare = 0f, yShare = 1f)

    /** The point xShare across and yShare down the named part, or the scene's corner before it is laid out. */
    private fun pointAt(name: String, xShare: Float, yShare: Float): DpOffset {
        val scene = sceneCoordinates
        val target = targetCoordinates[name]
        if (scene == null || target == null || !scene.isAttached || !target.isAttached) return DpOffset.Zero
        val pointInPixels = scene.localPositionOf(target, Offset(target.size.width * xShare, target.size.height * yShare))
        return with(sceneDensity) { DpOffset(pointInPixels.x.toDp(), pointInPixels.y.toDp()) }
    }
}

/** Glides the pointer to a point found through UpdatePreviewTargets. */
internal suspend fun UpdatePreviewPointerPosition.moveTo(point: DpOffset, durationMillis: Int = UPDATE_PREVIEW_POINTER_MOVE_MILLIS) {
    moveTo(point.x, point.y, durationMillis)
}
