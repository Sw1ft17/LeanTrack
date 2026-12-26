package com.leantrack.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.leantrack.ride.Ride
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

enum class RideStoryLayout {
    ROUTE_FOCUS,
    STATS_FOCUS,
    MINIMAL,
    CINEMATIC
}

/** 9:16 transparent (or soft dark) PNG story card. No charts, no map frame border. */
fun createRideActivityStory(
    ride: Ride,
    layout: RideStoryLayout = RideStoryLayout.ROUTE_FOCUS,
    background: Bitmap? = null
): Bitmap {
    val w = 1080
    val h = 1920
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)

    val orange = android.graphics.Color.rgb(255, 85, 20)
    val white = android.graphics.Color.WHITE
    val muted = android.graphics.Color.rgb(190, 195, 204)
    val green = android.graphics.Color.rgb(70, 235, 125)

    fun paint(color: Int, size: Float, bold: Boolean = false, stroke: Float = 0f) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            typeface = if (bold)
                android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
            else
                android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
            strokeWidth = stroke
            style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
        }

    // Optional photo / map background (scaled & cropped to 9:16)
    if (background != null) {
        val srcW = background.width.toFloat()
        val srcH = background.height.toFloat()
        val scale = max(w / srcW, h / srcH)
        val scaledW = srcW * scale
        val scaledH = srcH * scale
        val left = (w - scaledW) / 2f
        val top = (h - scaledH) / 2f
        c.drawBitmap(background, null, RectF(left, top, left + scaledW, top + scaledH), null)
        // Dark vignette so white text stays readable
        val vig = Paint().apply {
            shader = RadialGradient(
                w / 2f, h / 2f, h * 0.75f,
                intArrayOf(0x00000000, 0x99000000.toInt()),
                floatArrayOf(0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vig)
    } else if (layout == RideStoryLayout.CINEMATIC) {
        // Soft dark cinematic base (still usable as Stories background)
        val base = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                intArrayOf(0xCC0C0C0E.toInt(), 0xE00C0C0E.toInt(), 0xF20C0C0E.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), base)
    }
    // else: fully transparent for ROUTE / STATS / MINIMAL

    // ── Header ──────────────────────────────────────────────────────────────
    c.drawText("LEANTRACK", 72f, 110f, paint(orange, 36f, true))
    c.drawText("RIDE ACTIVITY", 72f, 175f, paint(white, 52f, true))
    val date = SimpleDateFormat("EEE, d MMM yyyy  ·  HH:mm", Locale.getDefault())
        .format(Date(ride.summary.id))
    c.drawText(date, 72f, 225f, paint(muted, 26f))

    // ── Route area (layout-dependent) ───────────────────────────────────────
    val routeRect = when (layout) {
        RideStoryLayout.ROUTE_FOCUS -> RectF(48f, 270f, 1032f, 1180f)
        RideStoryLayout.STATS_FOCUS -> RectF(160f, 620f, 920f, 1100f)
        RideStoryLayout.MINIMAL     -> RectF(110f, 380f, 970f, 1020f)
        RideStoryLayout.CINEMATIC   -> RectF(60f, 300f, 1020f, 1240f)
    }

    val pts = ride.points
    if (pts.isNotEmpty()) {
        val lat0 = pts.map { it.lat }.average()
        val kx = cos(Math.toRadians(lat0)) * 111320.0
        val xs = pts.map { (it.lon - pts.first().lon) * kx }
        val ys = pts.map { -(it.lat - pts.first().lat) * 110540.0 }
        val minX = xs.minOrNull() ?: 0.0
        val maxX = xs.maxOrNull() ?: 1.0
        val minY = ys.minOrNull() ?: 0.0
        val maxY = ys.maxOrNull() ?: 1.0
        val sx = max(maxX - minX, 25.0)
        val sy = max(maxY - minY, 25.0)
        val pad = 90.0
        val scale = min(
            (routeRect.width() - pad) / sx,
            (routeRect.height() - pad) / sy
        )
        val ox = routeRect.left + (routeRect.width() - sx * scale) / 2.0 - minX * scale
        val oy = routeRect.top + (routeRect.height() - sy * scale) / 2.0 - minY * scale

        val path = Path()
        pts.forEachIndexed { i, _ ->
            val x = (xs[i] * scale + ox).toFloat()
            val y = (ys[i] * scale + oy).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }

        val strokeW = when (layout) {
            RideStoryLayout.MINIMAL -> 10f
            RideStoryLayout.CINEMATIC -> 14f
            else -> 12f
        }
        val routePaint = paint(orange, 1f, true, strokeW).apply {
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            setShadowLayer(18f, 0f, 0f, android.graphics.Color.argb(160, 255, 85, 20))
        }
        c.drawPath(path, routePaint)

        // Start marker
        val startX = (xs.first() * scale + ox).toFloat()
        val startY = (ys.first() * scale + oy).toFloat()
        c.drawCircle(startX, startY, 22f, paint(green, 1f))
        c.drawCircle(startX, startY, 22f, paint(white, 1f, false, 4f))

        // Checkered finish flag
        val endX = (xs.last() * scale + ox).toFloat()
        val endY = (ys.last() * scale + oy).toFloat()
        c.drawLine(endX, endY - 48f, endX, endY + 36f, paint(white, 1f, false, 5f))
        val flag = RectF(endX, endY - 48f, endX + 56f, endY - 8f)
        c.drawRect(flag, paint(white, 1f))
        for (r in 0..1) for (col in 0..2) {
            if ((r + col) % 2 == 0) {
                c.drawRect(
                    flag.left + col * 18.67f,
                    flag.top + r * 20f,
                    flag.left + (col + 1) * 18.67f,
                    flag.top + (r + 1) * 20f,
                    paint(android.graphics.Color.BLACK, 1f)
                )
            }
        }
    }

    // ── Stats ───────────────────────────────────────────────────────────────
    val s = ride.summary
    val rows = listOf(
        "DISTANCE" to String.format(Locale.US, "%.1f km", s.distanceM / 1000f),
        "DURATION" to formatClock(s.durationMs),
        "TOP SPEED" to "${s.topKmh.toInt()} km/h",
        "AVG SPEED" to "${s.avgKmh.toInt()} km/h",
        "MAX LEAN" to "${max(s.maxLeftDeg, s.maxRightDeg).toInt()}°",
        "LEFT / RIGHT" to "${s.maxLeftDeg.toInt()}°  /  ${s.maxRightDeg.toInt()}°"
    )

    // topY, step, labelSize, valueSize, leftX, rightX
    val cfg = when (layout) {
        RideStoryLayout.ROUTE_FOCUS -> floatArrayOf(1280f, 78f, 24f, 34f, 72f, 1008f)
        RideStoryLayout.STATS_FOCUS -> floatArrayOf(1180f, 95f, 28f, 46f, 90f, 990f)
        RideStoryLayout.MINIMAL     -> floatArrayOf(1180f, 88f, 23f, 32f, 100f, 980f)
        RideStoryLayout.CINEMATIC   -> floatArrayOf(1320f, 72f, 23f, 34f, 72f, 1008f)
    }
    val topY = cfg[0]
    val step = cfg[1]
    val labelSize = cfg[2]
    val valueSize = cfg[3]
    val leftX = cfg[4]
    val rightX = cfg[5]

    rows.forEachIndexed { i, (label, value) ->
        val y = topY + i * step
        c.drawText(label, leftX, y, paint(muted, labelSize, true))
        val valuePaint = paint(white, valueSize, true).apply { textAlign = Paint.Align.RIGHT }
        c.drawText(value, rightX, y, valuePaint)
        // Subtle separator (skip on minimal & last row)
        if (layout != RideStoryLayout.MINIMAL && i < rows.lastIndex) {
            c.drawLine(
                leftX, y + 22f, rightX, y + 22f,
                paint(white, 1f, false, 1f).apply { alpha = 38 }
            )
        }
    }

    // Tagline
    c.drawText("RIDE YOUR LINE.", 72f, 1865f, paint(orange, 28f, true))

    return bmp
}

fun saveRideActivityStory(
    context: Context,
    ride: Ride,
    layout: RideStoryLayout = RideStoryLayout.ROUTE_FOCUS,
    background: Bitmap? = null
): Uri? {
    val bitmap = createRideActivityStory(ride, layout, background)
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "LeanTrack_RideActivity_${ride.summary.id}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        if (Build.VERSION.SDK_INT >= 29) {
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LeanTrack")
        }
    }
    val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return null
    context.contentResolver.openOutputStream(uri)?.use {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
    }
    bitmap.recycle()
    return uri
}

fun shareRideActivityStory(context: Context, uri: Uri) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Share Ride Activity"))
}
