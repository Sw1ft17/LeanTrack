package com.leantrack.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leantrack.GpsLevel
import com.leantrack.GpsStatus
import com.leantrack.ui.theme.LeanTrackColors

private fun gpsColor(level: GpsLevel): Color = when (level) {
    GpsLevel.LOCKED -> LeanTrackColors.HeatGreen
    GpsLevel.WEAK -> LeanTrackColors.SignalAmber
    GpsLevel.SEARCHING -> LeanTrackColors.UnitLabel
}

private fun gpsLine(level: GpsLevel): String = when (level) {
    GpsLevel.LOCKED -> "GPS: Locked ${GpsStatus.accuracyText()}".trim()
    GpsLevel.WEAK -> "GPS: Weak signal ${GpsStatus.accuracyText()}".trim()
    GpsLevel.SEARCHING -> "GPS: Searching for satellites (step outdoors, allow Precise location)"
}

/** Dot for the real GPS state: green when locked, amber when weak, pulsing grey while searching. Colour changes ease. */
@Composable
internal fun GpsDot(modifier: Modifier = Modifier, size: Dp = 7.dp) {
    val level = GpsStatus.level
    val color by animateColorAsState(gpsColor(level), tween(350), label = "gpsDot")
    val pulse by rememberInfiniteTransition(label = "gpsPulse").animateFloat(
        0.35f, 1f,
        infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "gpsPulseAlpha"
    )
    Box(modifier.size(size).background(color.copy(alpha = if (level == GpsLevel.SEARCHING) pulse else 1f), CircleShape))
}

/** The dot plus a sentence about the GPS, fading between states. */
@Composable
internal fun GpsStatusLine(modifier: Modifier = Modifier, fontSize: TextUnit = 11.sp) {
    val level = GpsStatus.level
    val color by animateColorAsState(gpsColor(level), tween(350), label = "gpsLineColor")
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        GpsDot()
        AnimatedContent(
            targetState = level,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
            label = "gpsLineText"
        ) { lv -> Text(gpsLine(lv), color = color, fontSize = fontSize) }
    }
}
