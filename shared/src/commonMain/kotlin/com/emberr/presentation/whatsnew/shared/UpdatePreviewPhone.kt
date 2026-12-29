// The phone around a What's New preview, in the style of the phones on emberr.app.
package com.emberr.presentation.whatsnew.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.emberr.domain.util.system.isDesktopPlatform
import com.emberr.domain.util.time.formatTimeOfDay
import com.emberr.ui.theme.LocalUsesTwentyFourHourClock

private const val CLOCK_HOUR = 9
private const val CLOCK_MINUTE = 0
private const val WIFI_OUTLINE = "M12 21 .6 8.2a16.5 16.5 0 0 1 22.8 0Z"
private const val WIFI_OUTLINE_SIZE = 24f
private val CaseColor = Color(0xFF0B0B0B)
private val CaseEdgeColor = Color(0xFF4A4A4A)
private val SideButtonColor = Color(0xFF3A3A3A)
private val CaseShape = RoundedCornerShape(54.dp)
private val CaseThickness = 10.dp
private val CaseEdgeWidth = 2.dp
private val ScreenShape = RoundedCornerShape(44.dp)
private val SideButtonShape = RoundedCornerShape(2.dp)
private val SideButtonWidth = 3.dp
private val PowerButtonTop = 140.dp
private val PowerButtonHeight = 56.dp
private val VolumeButtonTop = 220.dp
private val VolumeButtonHeight = 110.dp
private val StatusBarTopPadding = 8.dp
private val StatusBarStartPadding = 32.dp
private val StatusBarEndPadding = 30.dp
private val CameraSize = 12.dp
private val StatusIconGap = 6.dp
private val WifiIconSize = 14.dp
private val BatteryWidth = 20.dp
private val BatteryHeight = 10.dp
private val BatteryShape = RoundedCornerShape(3.dp)
private val HomeBarWidth = 108.dp
private val HomeBarHeight = 4.dp
private val HomeBarBottomGap = 10.dp

/** The room content leaves for the status bar; windows on desktop have none. */
internal val UpdatePreviewStatusBarHeight = if (isDesktopPlatform) 0.dp else 36.dp

/** Shows the content on a phone's screen, with the status bar over its top. */
@Composable
internal fun UpdatePreviewPhone(content: @Composable BoxScope.() -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        SideButton(top = PowerButtonTop, height = PowerButtonHeight)
        SideButton(top = VolumeButtonTop, height = VolumeButtonHeight)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CaseColor, CaseShape)
                .border(CaseEdgeWidth, CaseEdgeColor, CaseShape)
                .padding(CaseThickness)
                .clip(ScreenShape)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Box(modifier = Modifier.fillMaxSize(), content = content)
            StatusBar()
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = HomeBarBottomGap)
                    .size(width = HomeBarWidth, height = HomeBarHeight)
                    .background(MaterialTheme.colorScheme.onSurface, CircleShape)
            )
        }
    }
}

/** A button on the right side of the phone. */
@Composable
private fun BoxScope.SideButton(top: Dp, height: Dp) {
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .offset(x = SideButtonWidth, y = top)
            .width(SideButtonWidth)
            .height(height)
            .background(SideButtonColor, SideButtonShape)
    )
}

/** The time, the camera, and the signal and battery icons along the top of the screen. */
@Composable
private fun StatusBar() {
    val iconColor = MaterialTheme.colorScheme.onSurface
    Box(modifier = Modifier.fillMaxWidth().height(UpdatePreviewStatusBarHeight).padding(top = StatusBarTopPadding)) {
        Text(
            text = formatTimeOfDay(CLOCK_HOUR, CLOCK_MINUTE, LocalUsesTwentyFourHourClock.current),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = iconColor,
            modifier = Modifier.align(Alignment.CenterStart).padding(start = StatusBarStartPadding)
        )
        Box(modifier = Modifier.align(Alignment.Center).size(CameraSize).background(Color.Black, CircleShape))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StatusIconGap),
            modifier = Modifier.align(Alignment.CenterEnd).padding(end = StatusBarEndPadding)
        ) {
            WifiIcon(iconColor)
            Box(modifier = Modifier.size(width = BatteryWidth, height = BatteryHeight).background(iconColor, BatteryShape))
        }
    }
}

/** A filled wedge that opens upwards, as phones draw a full signal. */
@Composable
private fun WifiIcon(color: Color) {
    val outline = remember { PathParser().parsePathString(WIFI_OUTLINE).toPath() }
    Canvas(modifier = Modifier.size(WifiIconSize)) {
        scale(scale = size.width / WIFI_OUTLINE_SIZE, pivot = Offset.Zero) {
            drawPath(outline, color)
        }
    }
}
