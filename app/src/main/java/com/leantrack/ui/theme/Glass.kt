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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

val LocalGlassTilt = compositionLocalOf { 0f }

/** Clean opaque telemetry card: no fake blur, sheen or bright glass rims. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp), strength: Float = 1f): Modifier =
    this.clip(shape)
        .background(LeanTrackColors.AsphaltSlate)
        .border(1.dp, Color.White.copy(alpha = 0.055f), shape)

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
    Box(modifier.clip(shape).background(LeanTrackColors.AsphaltSlate)
        .border(1.dp, Color.White.copy(alpha = 0.08f), shape), content = content)
}
