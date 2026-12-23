package com.leantrack.ui.theme

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

val LocalGlassTilt = compositionLocalOf { 0f }
val LocalGlassEnabled = compositionLocalOf { true }
val LocalGlassBackdropOrigin = compositionLocalOf { Offset.Zero }

private val GlassTintDark = Color(0xFF0A0D12)
private val GlassCardTop = Color(0xFF141923)
private val GlassCardBottom = Color(0xFF0D1118)

private fun glassRimBrush(topAlpha: Float = 0.22f, bottomAlpha: Float = 0.05f): Brush =
    Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = topAlpha),
            Color.White.copy(alpha = bottomAlpha)
        )
    )

/**
 * Clean dark translucent glass surface for cards, chips, and secondary buttons
 * where no live backdrop blur pass is attached.
 */
@Composable
fun Modifier.glass(shape: Shape = RoundedCornerShape(20.dp), strength: Float = 1f): Modifier {
    val enabled = LocalGlassEnabled.current
    return if (enabled) {
        val alpha = (0.76f * strength.coerceIn(0.65f, 1.25f)).coerceIn(0.58f, 0.88f)
        this
            .graphicsLayer {
                shadowElevation = 10.dp.toPx()
                this.shape = shape
                clip = false
            }
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        GlassCardTop.copy(alpha = alpha),
                        GlassCardBottom.copy(alpha = (alpha + 0.06f).coerceAtMost(0.92f))
                    )
                )
            )
            .border(1.dp, glassRimBrush(topAlpha = 0.20f, bottomAlpha = 0.05f), shape)
    } else {
        this
            .clip(shape)
            .background(LeanTrackColors.GaugeTrack)
            .border(1.dp, LeanTrackColors.MutedSteel.copy(alpha = 0.35f), shape)
    }
}

fun Modifier.glassSheen(shape: Shape): Modifier =
    this.clip(shape).border(1.dp, Color.White.copy(alpha = 0.14f), shape)

fun Modifier.glassRim(shape: Shape): Modifier =
    this.border(1.dp, Color.White.copy(alpha = 0.10f), shape)

/** Kept as a no-op helper for screen consistency. */
fun Modifier.ambientGlow(): Modifier = this

/**
 * Real GPU backdrop blur panel (Android 12+ via RenderEffect / Modifier.blur).
 * Samples [backdrop] aligned to the panel's root coordinates and blurs with edge bleed
 * so no halo or milky white fade appears along panel borders.
 */
@Composable
fun GlassPanel(
    modifier: Modifier,
    shape: Shape,
    backdrop: (DrawScope.(Size) -> Unit)?,
    backdropSize: Size,
    strength: Float = 1.0f,
    blurRadius: Dp = 18.dp,
    contentAlignment: Alignment = Alignment.TopStart,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val enabled = LocalGlassEnabled.current
    val origin = LocalGlassBackdropOrigin.current
    val density = LocalDensity.current
    val blurPx = with(density) { blurRadius.toPx() }
    val bleedPx = (blurPx * 1.5f).roundToInt().coerceAtLeast(1)
    var panelOffset by remember { mutableStateOf(Offset.Zero) }
    val canRealBlur = enabled &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        backdrop != null &&
        backdropSize.width > 0f &&
        backdropSize.height > 0f
    val tintAlpha = (0.40f * strength.coerceIn(0.60f, 1.35f)).coerceIn(0.28f, 0.60f)

    Box(
        modifier = modifier
            .graphicsLayer {
                shadowElevation = if (enabled) 14.dp.toPx() else 0f
                this.shape = shape
                clip = false
            }
            .onGloballyPositioned { coords ->
                panelOffset = coords.positionInRoot() - origin
            }
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick)
                else Modifier
            ),
        contentAlignment = contentAlignment
    ) {
        if (canRealBlur) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        val w = constraints.maxWidth
                        val h = constraints.maxHeight
                        if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight || w <= 0 || h <= 0) {
                            layout(0, 0) {}
                        } else {
                            val placeable = measurable.measure(
                                Constraints.fixed(w + bleedPx * 2, h + bleedPx * 2)
                            )
                            layout(w, h) {
                                placeable.place(-bleedPx, -bleedPx)
                            }
                        }
                    }
                    .blur(blurRadius, BlurredEdgeTreatment.Rectangle)
            ) {
                drawRect(LeanTrackColors.ScreenBackground)
                translate(
                    left = -panelOffset.x + bleedPx,
                    top = -panelOffset.y + bleedPx
                ) {
                    backdrop?.invoke(this, backdropSize)
                }
            }
            Box(
                Modifier
                    .matchParentSize()
                    .background(GlassTintDark.copy(alpha = tintAlpha))
                    .border(1.dp, glassRimBrush(topAlpha = 0.22f, bottomAlpha = 0.05f), shape)
            )
        } else if (enabled) {
            Box(
                Modifier
                    .matchParentSize()
                    .background(GlassTintDark.copy(alpha = 0.78f))
                    .border(1.dp, glassRimBrush(topAlpha = 0.20f, bottomAlpha = 0.05f), shape)
            )
        } else {
            Box(
                Modifier
                    .matchParentSize()
                    .background(LeanTrackColors.GaugeTrack)
                    .border(1.dp, LeanTrackColors.MutedSteel.copy(alpha = 0.35f), shape)
            )
        }
        content()
    }
}
