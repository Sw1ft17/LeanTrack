package com.leantrack.ui.theme

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp

/** -1 (leaning left) to 1 (leaning right). The light on glass edges slides with it. */
val LocalGlassTilt = compositionLocalOf { 0f }

private fun rim(strength: Float, tilt: Float = 0f): Brush {
    val h = (0.2f + 0.25f * tilt).coerceIn(0.05f, 0.5f)
    val s = strength.coerceAtMost(1.5f)
    return Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.20f * s),
        h to Color.White.copy(alpha = 0.60f * s),
        (h + 0.25f) to Color.White.copy(alpha = 0.06f * s),
        1f to Color.White.copy(alpha = 0.24f * s)
    )
}

/** Frosted-glass surface: smoked base, soft top-lit tint and a specular rim whose light follows [LocalGlassTilt]. */
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp), strength: Float = 1f): Modifier = composed {
    val tilt = LocalGlassTilt.current
    Modifier
        .clip(shape)
        .background(Color.Black.copy(alpha = (0.28f * strength).coerceAtMost(0.85f)))
        .background(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = (0.16f * strength).coerceAtMost(0.30f)), Color.White.copy(alpha = 0.03f))
            )
        )
        .border(1.dp, rim(strength, tilt), shape)
}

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

@RequiresApi(Build.VERSION_CODES.S)
private fun frostedEffect(): RenderEffect {
    val vivid = ColorMatrix().apply { setSaturation(1.5f) }
    return android.graphics.RenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(vivid),
        android.graphics.RenderEffect.createBlurEffect(42f, 42f, Shader.TileMode.CLAMP)
    ).asComposeRenderEffect()
}

/**
 * Glass panel that really blurs what is behind it. [backdrop] redraws the full-screen background (sized [backdropSize])
 * shifted to this panel's place, then blurs and boosts it. Before Android 12 there is no blur, only the tinted glass.
 */
@Composable
fun GlassPanel(
    modifier: Modifier,
    shape: Shape,
    backdrop: (DrawScope.(Size) -> Unit)?,
    backdropSize: Size,
    strength: Float = 1.6f,
    content: @Composable BoxScope.() -> Unit
) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    val effect = remember { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) frostedEffect() else null }
    Box(modifier.clip(shape).onGloballyPositioned { origin = it.positionInRoot() }) {
        if (backdrop != null && effect != null) {
            Canvas(Modifier.matchParentSize().graphicsLayer { renderEffect = effect }) {
                translate(-origin.x, -origin.y) { backdrop(this, backdropSize) }
            }
        }
        Box(Modifier.matchParentSize().glass(shape, strength))
        content()
    }
}
