package com.leantrack.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.leantrack.crew.CrewRider
import com.leantrack.ride.RidePoint
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.GlassPanel
import com.leantrack.ui.theme.leanColorFor
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sin

/** Where the rider is now. [bearing] is the direction of travel in degrees, when known. */
data class LiveFix(val lat: Double, val lon: Double, val bearing: Float?)

internal fun normalizeHeadingDeg(deg: Float): Float {
    var d = deg % 360f
    if (d > 180f) d -= 360f
    if (d <= -180f) d += 360f
    return d
}

internal fun rotateOffset(v: Offset, deg: Float): Offset {
    if (abs(deg) < 0.001f) return v
    val r = Math.toRadians(deg.toDouble())
    val c = cos(r).toFloat()
    val s = sin(r).toFloat()
    return Offset(v.x * c - v.y * s, v.x * s + v.y * c)
}

/** What the rider has done to the live map: zoomed, dragged, or twisted it away from North-up. */
@Stable
class LiveMapState {
    /** Zoom chosen by pinching; null lets the map ease out with speed. */
    var manualZoom by mutableStateOf<Double?>(null)

    /** Map centre once the rider drags the map; null means it follows the rider. */
    var free by mutableStateOf<LiveFix?>(null)
    var pan by mutableStateOf(Offset.Zero)

    /** Clockwise map rotation in degrees (0 = North-up). */
    var rotationDeg by mutableFloatStateOf(0f)

    val following: Boolean get() = free == null && manualZoom == null
    val isRotated: Boolean get() = abs(normalizeHeadingDeg(rotationDeg)) >= 1.5f

    fun recenter() {
        manualZoom = null
        free = null
        pan = Offset.Zero
        rotationDeg = 0f
    }

    fun resetNorth() {
        rotationDeg = 0f
    }
}

/** Draws the whole live map (tiles, trail, crew, rider) at [mapSize]. */
internal fun DrawScope.drawLiveMap(
    ctx: Context,
    mapSize: Size,
    fix: LiveFix?,
    speedKmh: Int?,
    trail: List<RidePoint>,
    state: LiveMapState,
    crewRiders: List<CrewRider> = emptyList()
) {
    drawRect(LeanTrackColors.ScreenBackground, size = mapSize)
    val f = fix ?: return
    val autoZoom = 17.0 - ((speedKmh ?: 0) - 20).coerceIn(0, 60) / 30.0
    val center = state.free ?: f
    val a = Offset(mapSize.width / 2f, mapSize.height * 0.40f) + state.pan
    val rot = normalizeHeadingDeg(state.rotationDeg)
    val isRotated = abs(rot) >= 0.5f

    // Only pad the tile viewport when rotated, so North-up never over-fetches off-screen tiles.
    val pad = if (isRotated) hypotRadius(mapSize.width, mapSize.height) else 0f
    val proj = FollowProjection(
        center.lat, center.lon,
        state.manualZoom ?: autoZoom,
        mapSize.width + pad * 2f,
        mapSize.height + pad * 2f,
        a.x + pad,
        a.y + pad
    )

    rotate(degrees = if (isRotated) rot else 0f, pivot = a) {
        val shiftedTiles = proj.tiles().map { t ->
            Tile(t.z, t.x, t.y, Offset(t.at.x - pad, t.at.y - pad), t.size)
        }
        drawTiles(ctx, shiftedTiles)

        fun screenAt(lat: Double, lon: Double): Offset = proj.at(lat, lon) - Offset(pad, pad)

        val stroke = 5.dp.toPx()
        for (i in 0 until trail.size - 1) {
            val p1 = screenAt(trail[i].lat, trail[i].lon)
            val p2 = screenAt(trail[i + 1].lat, trail[i + 1].lon)
            drawLine(LeanTrackColors.ScreenBackground.copy(alpha = 0.85f), p1, p2, strokeWidth = stroke + 4.dp.toPx(), cap = StrokeCap.Round)
        }
        for (i in 0 until trail.size - 1) {
            val p1 = screenAt(trail[i].lat, trail[i].lon)
            val p2 = screenAt(trail[i + 1].lat, trail[i + 1].lon)
            drawLine(leanColorFor(abs(trail[i].lean)), p1, p2, strokeWidth = stroke, cap = StrokeCap.Round)
        }

        val me = screenAt(f.lat, f.lon)
        val r = 9.dp.toPx()
        drawCircle(LeanTrackColors.TelemetryCyan.copy(alpha = 0.22f), r * 2.4f, me)
        f.bearing?.let { bearing ->
            rotate(bearing, pivot = me) {
                val arrow = Path().apply {
                    moveTo(me.x, me.y - r * 2.6f)
                    lineTo(me.x + r * 0.9f, me.y - r * 1.3f)
                    lineTo(me.x - r * 0.9f, me.y - r * 1.3f)
                    close()
                }
                drawPath(arrow, LeanTrackColors.TelemetryCyan)
            }
        }

        // Connected Crew Up riders (excluding self, which is drawn as the primary cyan dot).
        val crewR = 7.dp.toPx()
        for (rider in crewRiders) {
            if (rider.isSelf) continue
            val rLat = rider.lat ?: continue
            val rLon = rider.lon ?: continue
            val pt = screenAt(rLat, rLon)
            val col = leanColorFor(abs(rider.leanDeg))
            // Keep riders visible even when their map position is outside the viewport.
            if (pt.x < 0f || pt.x > mapSize.width || pt.y < 0f || pt.y > mapSize.height) {
                val cx = mapSize.width * 0.5f
                val cy = mapSize.height * 0.5f
                val dx = pt.x - cx
                val dy = pt.y - cy
                val scale = minOf((mapSize.width * 0.44f) / abs(dx).coerceAtLeast(1f), (mapSize.height * 0.44f) / abs(dy).coerceAtLeast(1f))
                val edge = Offset(cx + dx * scale, cy + dy * scale)
                drawCircle(LeanTrackColors.ScreenBackground, crewR + 3.dp.toPx(), edge)
                drawCircle(col, crewR + 1.dp.toPx(), edge)
                val initials = rider.name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 10.dp.toPx(); textAlign = android.graphics.Paint.Align.CENTER; typeface = android.graphics.Typeface.DEFAULT_BOLD }
                drawContext.canvas.nativeCanvas.drawText(initials.ifBlank { "R" }, edge.x, edge.y + 3.dp.toPx(), paint)
                continue
            }
            drawCircle(col.copy(alpha = 0.25f), crewR * 2.1f, pt)
            rider.bearing?.let { b ->
                rotate(b, pivot = pt) {
                    val arrow = Path().apply {
                        moveTo(pt.x, pt.y - crewR * 2.2f)
                        lineTo(pt.x + crewR * 0.78f, pt.y - crewR * 1.15f)
                        lineTo(pt.x - crewR * 0.78f, pt.y - crewR * 1.15f)
                        close()
                    }
                    drawPath(arrow, col)
                }
            }
            drawCircle(LeanTrackColors.ScreenBackground, crewR + 2.5.dp.toPx(), pt)
            drawCircle(col, crewR, pt)
        }

        drawCircle(LeanTrackColors.ScreenBackground, r + 3.dp.toPx(), me)
        drawCircle(LeanTrackColors.TelemetryCyan, r, me)
    }
}

private fun hypotRadius(w: Float, h: Float): Float =
    (kotlin.math.hypot(w.toDouble(), h.toDouble()).toFloat() - minOf(w, h)) * 0.5f

/** Minimal glass compass pill that fades in when the map is rotated and snaps back to North-up on tap. */
@Composable
internal fun FadingCompass(
    rotationDeg: Float,
    visible: Boolean,
    onResetNorth: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: (DrawScope.(Size) -> Unit)? = null,
    backdropSize: Size = Size.Zero
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(260)),
        modifier = modifier
    ) {
        GlassPanel(
            modifier = Modifier
                .size(42.dp)
                .semantics {
                    role = Role.Button
                    contentDescription = "Reset map to North"
                },
            shape = CircleShape,
            backdrop = backdrop,
            backdropSize = backdropSize,
            strength = 1.0f,
            blurRadius = 14.dp,
            contentAlignment = Alignment.Center,
            onClick = onResetNorth
        ) {
            Canvas(Modifier.size(24.dp)) {
                val r = size.minDimension / 2f
                drawCircle(
                    color = LeanTrackColors.MutedSteel.copy(alpha = 0.32f),
                    radius = r - 1.dp.toPx(),
                    style = Stroke(width = 1.dp.toPx())
                )
                rotate(degrees = rotationDeg, pivot = center) {
                    val needleLen = r * 0.76f
                    val halfW = r * 0.24f
                    val north = Path().apply {
                        moveTo(center.x, center.y - needleLen)
                        lineTo(center.x + halfW, center.y)
                        lineTo(center.x - halfW, center.y)
                        close()
                    }
                    val south = Path().apply {
                        moveTo(center.x, center.y + needleLen)
                        lineTo(center.x + halfW, center.y)
                        lineTo(center.x - halfW, center.y)
                        close()
                    }
                    drawPath(north, LeanTrackColors.ApexOrangeRed)
                    drawPath(south, LeanTrackColors.MutedSteel.copy(alpha = 0.75f))
                    drawPath(
                        north,
                        LeanTrackColors.ApexOrangeRed,
                        style = Stroke(width = 0.8.dp.toPx(), join = StrokeJoin.Round)
                    )
                    drawCircle(LeanTrackColors.ScreenBackground, r * 0.14f, center)
                    drawCircle(LeanTrackColors.CrispWhite, r * 0.08f, center)
                }
            }
        }
    }
}

/** Dark map that follows the rider (until dragged), with pinch-zoom, two-finger rotation, and lean-colored trail. */
@Composable
internal fun LiveMap(
    fix: LiveFix?,
    speedKmh: Int?,
    trail: List<RidePoint>,
    state: LiveMapState,
    modifier: Modifier = Modifier,
    crewRiders: List<CrewRider> = emptyList()
) {
    val ctx = LocalContext.current
    val autoZoom = 17.0 - ((speedKmh ?: 0) - 20).coerceIn(0, 60) / 30.0
    val autoNow by rememberUpdatedState(autoZoom)
    val fixNow by rememberUpdatedState(fix)
    Canvas(
        modifier.pointerInput(Unit) {
            detectTransformGestures { centroid, panChange, zoomChange, rotationChange ->
                val f = fixNow ?: return@detectTransformGestures
                if (state.free == null) state.free = f
                val base = Offset(size.width / 2f, size.height * 0.40f)
                val old = state.manualZoom ?: autoNow
                val new = (old + log2(zoomChange.toDouble())).coerceIn(2.0, 19.0)
                val g = 2.0.pow(new - old).toFloat()

                // Apply scale + rotation around gesture centroid, then pan.
                val anchorBefore = base + state.pan
                val rel = anchorBefore - centroid
                val scaledAndRotated = rotateOffset(rel * g, rotationChange)
                val anchorAfter = centroid + scaledAndRotated + panChange
                state.pan = anchorAfter - base
                state.manualZoom = new

                val nextRot = normalizeHeadingDeg(state.rotationDeg + rotationChange)
                // Gentle magnetic snap within 2° of North-up when twisting back.
                state.rotationDeg = if (abs(nextRot) < 2f && abs(rotationChange) < 2.5f) 0f else nextRot
            }
        }
    ) {
        drawLiveMap(ctx, size, fix, speedKmh, trail, state, crewRiders)
    }
}
