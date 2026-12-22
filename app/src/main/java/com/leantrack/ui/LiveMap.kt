package com.leantrack.ui

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.leantrack.crew.CrewRider
import com.leantrack.ride.RidePoint
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.leanColorFor
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.pow

/** Where the rider is now. [bearing] is the direction of travel in degrees, when known. */
data class LiveFix(val lat: Double, val lon: Double, val bearing: Float?)

/** What the rider has done to the live map: zoomed by hand, or dragged it away from their position. */
@Stable
class LiveMapState {
    /** Zoom chosen by pinching; null lets the map ease out with speed. */
    var manualZoom by mutableStateOf<Double?>(null)

    /** Map centre once the rider drags the map; null means it follows the rider. */
    var free by mutableStateOf<LiveFix?>(null)
    var pan by mutableStateOf(Offset.Zero)

    val following: Boolean get() = free == null && manualZoom == null

    fun recenter() {
        manualZoom = null
        free = null
        pan = Offset.Zero
    }
}

/** Draws the whole live map (tiles, trail, rider) at [mapSize]. Glass panels call this too, to blur it behind themselves. */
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
    val proj = FollowProjection(center.lat, center.lon, state.manualZoom ?: autoZoom, mapSize.width, mapSize.height, a.x, a.y)
    drawTiles(ctx, proj.tiles())
    val stroke = 5.dp.toPx()
    for (i in 0 until trail.size - 1) {
        val p1 = proj.at(trail[i].lat, trail[i].lon)
        val p2 = proj.at(trail[i + 1].lat, trail[i + 1].lon)
        drawLine(LeanTrackColors.ScreenBackground.copy(alpha = 0.85f), p1, p2, strokeWidth = stroke + 4.dp.toPx(), cap = StrokeCap.Round)
    }
    for (i in 0 until trail.size - 1) {
        val p1 = proj.at(trail[i].lat, trail[i].lon)
        val p2 = proj.at(trail[i + 1].lat, trail[i + 1].lon)
        drawLine(leanColorFor(abs(trail[i].lean)), p1, p2, strokeWidth = stroke, cap = StrokeCap.Round)
    }
    val me = proj.at(f.lat, f.lon)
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
    // Draw connected Crew Up riders (excluding self, which is drawn as the primary cyan dot).
    val crewR = 7.dp.toPx()
    for (rider in crewRiders) {
        if (rider.isSelf) continue
        val rLat = rider.lat ?: continue
        val rLon = rider.lon ?: continue
        val pt = proj.at(rLat, rLon)
        val col = leanColorFor(abs(rider.leanDeg))
        drawCircle(col.copy(alpha = 0.25f), crewR * 2.1f, pt)
        drawCircle(LeanTrackColors.ScreenBackground, crewR + 2.5.dp.toPx(), pt)
        drawCircle(col, crewR, pt)
    }
    drawCircle(LeanTrackColors.ScreenBackground, r + 3.dp.toPx(), me)
    drawCircle(LeanTrackColors.TelemetryCyan, r, me)
}

/** Dark map that follows the rider (until dragged), with the ride's trail coloured by lean and a heading arrow. */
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
            detectTransformGestures { centroid, panChange, zoomChange, _ ->
                val f = fixNow ?: return@detectTransformGestures
                if (state.free == null) state.free = f
                val base = Offset(size.width / 2f, size.height * 0.40f)
                val old = state.manualZoom ?: autoNow
                val new = (old + log2(zoomChange.toDouble())).coerceIn(2.0, 19.0)
                val g = 2.0.pow(new - old).toFloat()
                val anchor = centroid + (base + state.pan - centroid) * g + panChange
                state.pan = anchor - base
                state.manualZoom = new
            }
        }
    ) {
        drawLiveMap(ctx, size, fix, speedKmh, trail, state, crewRiders)
    }
}
