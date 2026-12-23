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
    return if (enabled) this
        .graphicsLayer { shadowElevation = 16.dp.toPx(); clip = false }
        .clip(shape)
        .background(Brush.verticalGradient(listOf(
            Color(0xEAF4FAFF).copy(alpha = 0.12f * strength.coerceIn(0.65f, 1.25f)),
            Color(0xD936414F).copy(alpha = 0.72f),
            Color(0xC8171B22).copy(alpha = 0.90f)
        )))
        .drawBehind {
            // Quiet top-edge reflection and a lower inner shade create a layered glass lens.
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.12f))))
            drawLine(Color.White.copy(alpha = 0.28f), Offset(12.dp.toPx(), 1.dp.toPx()),
                Offset(size.width - 12.dp.toPx(), 1.dp.toPx()), 1.dp.toPx())
        }
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f))), shape)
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
        modifier.graphicsLayer { shadowElevation = if (enabled) 20.dp.toPx() else 0f; clip = false }
            .clip(shape)
            .background(if (enabled) Brush.verticalGradient(listOf(
                Color(0xEAF4FAFF).copy(alpha = 0.13f),
                Color(0xD936414F).copy(alpha = 0.78f),
                Color(0xD9171B22).copy(alpha = 0.92f)
            )) else Brush.verticalGradient(listOf(LeanTrackColors.GaugeTrack, LeanTrackColors.ScreenBackground)))
            .drawBehind {
                if (enabled) {
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.09f), Color.Transparent, Color.Black.copy(alpha = 0.12f))))
                    drawLine(Color.White.copy(alpha = 0.30f), Offset(14.dp.toPx(), 1.dp.toPx()),
                        Offset(size.width - 14.dp.toPx(), 1.dp.toPx()), 1.dp.toPx())
                }
            }
            .border(1.dp, if (enabled) Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.09f))) else Brush.verticalGradient(listOf(LeanTrackColors.MutedSteel.copy(alpha = 0.35f), LeanTrackColors.MutedSteel.copy(alpha = 0.2f))), shape),
        content = content
    )
}
