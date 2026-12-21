package com.leantrack.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

private fun rim(strength: Float) = Brush.linearGradient(
    listOf(
        Color.White.copy(alpha = 0.50f * strength),
        Color.White.copy(alpha = 0.06f * strength),
        Color.White.copy(alpha = 0.26f * strength)
    )
)

/** Frosted-glass surface: smoked base, soft top-lit tint and a specular rim. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp), strength: Float = 1f): Modifier = this
    .clip(shape)
    .background(Color.Black.copy(alpha = (0.28f * strength).coerceAtMost(0.85f)))
    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f * strength), Color.White.copy(alpha = 0.04f * strength))))
    .border(1.dp, rim(strength), shape)

/** Glossy sheen over a solid-colour control (the primary button), plus the glass rim. */
fun Modifier.glassSheen(shape: Shape): Modifier = this
    .clip(shape)
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.04f), Color.Black.copy(alpha = 0.10f))
            )
        )
    }
    .border(1.dp, rim(1f), shape)

/** Just the glass rim, for surfaces that must stay opaque (the map). */
fun Modifier.glassRim(shape: Shape): Modifier = this.border(1.dp, rim(1f), shape)

/** Soft cyan and orange light behind a screen, so glass surfaces have something to catch. */
fun Modifier.ambientGlow(): Modifier = drawBehind {
    val r = size.maxDimension * 0.65f
    drawRect(
        Brush.radialGradient(
            listOf(LeanTrackColors.TelemetryCyan.copy(alpha = 0.18f), Color.Transparent),
            center = Offset(size.width * 0.1f, size.height * 0.1f), radius = r
        )
    )
    drawRect(
        Brush.radialGradient(
            listOf(LeanTrackColors.ApexOrangeRed.copy(alpha = 0.16f), Color.Transparent),
            center = Offset(size.width * 0.95f, size.height * 0.9f), radius = r
        )
    )
}
