package com.leantrack.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.leantrack.ride.RidePoint
import com.leantrack.ui.theme.LeanTrackColors
import com.leantrack.ui.theme.leanColorFor
import kotlin.math.abs

/** Where the rider is now. [bearing] is the direction of travel in degrees, when known. */
data class LiveFix(val lat: Double, val lon: Double, val bearing: Float?)

/** Dark map that follows the rider, with the ride's trail coloured by lean and a heading arrow. */
@Composable
internal fun LiveMap(fix: LiveFix?, speedKmh: Int?, trail: List<RidePoint>, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    Canvas(modifier) {
        drawRect(LeanTrackColors.ScreenBackground)
        val f = fix ?: return@Canvas
        val zoom = 17.0 - ((speedKmh ?: 0) - 20).coerceIn(0, 60) / 30.0
        val anchor = Offset(size.width / 2f, size.height * 0.40f)
        val proj = FollowProjection(f.lat, f.lon, zoom, size.width, size.height, anchor.y)
        drawTiles(ctx, proj.tiles())
        val stroke = 5.dp.toPx()
        for (i in 0 until trail.size - 1) {
            val a = proj.at(trail[i].lat, trail[i].lon)
            val b = proj.at(trail[i + 1].lat, trail[i + 1].lon)
            drawLine(LeanTrackColors.ScreenBackground.copy(alpha = 0.85f), a, b, strokeWidth = stroke + 4.dp.toPx(), cap = StrokeCap.Round)
        }
        for (i in 0 until trail.size - 1) {
            val a = proj.at(trail[i].lat, trail[i].lon)
            val b = proj.at(trail[i + 1].lat, trail[i + 1].lon)
            drawLine(leanColorFor(abs(trail[i].lean)), a, b, strokeWidth = stroke, cap = StrokeCap.Round)
        }
        val r = 9.dp.toPx()
        drawCircle(LeanTrackColors.TelemetryCyan.copy(alpha = 0.22f), r * 2.4f, anchor)
        f.bearing?.let { bearing ->
            rotate(bearing, pivot = anchor) {
                val arrow = Path().apply {
                    moveTo(anchor.x, anchor.y - r * 2.6f)
                    lineTo(anchor.x + r * 0.9f, anchor.y - r * 1.3f)
                    lineTo(anchor.x - r * 0.9f, anchor.y - r * 1.3f)
                    close()
                }
                drawPath(arrow, LeanTrackColors.TelemetryCyan)
            }
        }
        drawCircle(LeanTrackColors.ScreenBackground, r + 3.dp.toPx(), anchor)
        drawCircle(LeanTrackColors.TelemetryCyan, r, anchor)
    }
}
