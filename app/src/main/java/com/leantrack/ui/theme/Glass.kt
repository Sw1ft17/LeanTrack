package com.leantrack.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val LocalGlassTilt = compositionLocalOf { 0f }
val LocalGlassEnabled = compositionLocalOf { true }

/** Frosted, translucent telemetry surface: lets the map softly show through while keeping text legible. */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp), strength: Float = 1f): Modifier {
    val enabled = LocalGlassEnabled.current
    return if (enabled) this.graphicsLayer { shadowElevation = 12.dp.toPx(); clip = false }
        .clip(shape)
        .background(Brush.verticalGradient(listOf(
            Color(0xD92A303A).copy(alpha = (0.88f * strength.coerceIn(0.65f, 1.25f)).coerceAtMost(1f)),
            LeanTrackColors.ObsidianSurface.copy(alpha = 0.94f)
        )))
        .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
    else this.clip(shape).background(LeanTrackColors.GaugeTrack).border(1.dp, LeanTrackColors.MutedSteel.copy(alpha = 0.35f), shape)
}

fun Modifier.glassSheen(shape: Shape): Modifier =
    this.clip(shape).border(1.dp, Color.White.copy(alpha = 0.10f), shape)

fun Modifier.glassRim(shape: Shape): Modifier =
    this.border(1.dp, Color.White.copy(alpha = 0.08f), shape)

/** Accent is intentionally restrained; avoid distracting glow behind telemetry. */
fun Modifier.ambientGlow(): Modifier = this

@Composable
fun GlassPanel(
    modifier: Modifier,
    shape: Shape,
    backdrop: (androidx.compose.ui.graphics.drawscope.DrawScope.(Size) -> Unit)?,
    backdropSize: Size,
    strength: Float = 1.6f,
    content: @Composable BoxScope.() -> Unit
) {
    val enabled = LocalGlassEnabled.current
    Box(
        modifier.graphicsLayer { shadowElevation = if (enabled) 18.dp.toPx() else 0f; clip = false }
            .clip(shape)
            .background(if (enabled) Brush.verticalGradient(listOf(Color(0xE02C333D), Color(0xC8171B22), Color(0xD9171B22))) else Brush.verticalGradient(listOf(LeanTrackColors.GaugeTrack, LeanTrackColors.ScreenBackground)))
            .border(1.dp, if (enabled) Color.White.copy(alpha = 0.24f) else LeanTrackColors.MutedSteel.copy(alpha = 0.35f), shape),
        content = content
    )
}
