package com.leantrack.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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

enum class RideStoryLayout { ROUTE_FOCUS, STATS_FOCUS, MINIMAL }

/** 9:16 transparent PNG story card with selectable layouts; no charts or opaque background. */
fun createRideActivityStory(ride: Ride, layout: RideStoryLayout = RideStoryLayout.ROUTE_FOCUS): Bitmap {
    val w = 1080
    val h = 1920
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp) // intentionally transparent; no background fill
    val orange = android.graphics.Color.rgb(255, 85, 20)
    val white = android.graphics.Color.WHITE
    val muted = android.graphics.Color.rgb(190, 195, 204)
    val green = android.graphics.Color.rgb(70, 235, 125)
    fun paint(color: Int, size: Float, bold: Boolean = false, stroke: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color; textSize = size
        typeface = if (bold) android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD)
                   else android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL)
        this.strokeWidth = stroke
        style = if (stroke > 0f) Paint.Style.STROKE else Paint.Style.FILL
    }
    val p = paint(white, 52f, true)
    c.drawText("LEANTRACK", 76f, 105f, paint(orange, 38f, true))
    c.drawText("RIDE ACTIVITY", 76f, 172f, p)
    val date = SimpleDateFormat("EEE, d MMM yyyy  ·  HH:mm", Locale.getDefault()).format(Date(ride.summary.id))
    c.drawText(date, 76f, 225f, paint(muted, 27f))
    // Unframed route map: transparent canvas, just the route and its start/finish markers.
    val routeRect = when (layout) {
        RideStoryLayout.ROUTE_FOCUS -> RectF(55f, 285f, 1025f, 1195f)
        RideStoryLayout.STATS_FOCUS -> RectF(180f, 650f, 900f, 1120f)
        RideStoryLayout.MINIMAL -> RectF(130f, 400f, 950f, 1040f)
    }
    val pts = ride.points
    if (pts.isNotEmpty()) {
        val lat0 = pts.map { it.lat }.average()
        val kx = cos(Math.toRadians(lat0)) * 111320.0
        val xs = pts.map { (it.lon - pts.first().lon) * kx }
        val ys = pts.map { -(it.lat - pts.first().lat) * 110540.0 }
        val minX = xs.minOrNull() ?: 0.0; val maxX = xs.maxOrNull() ?: 1.0
        val minY = ys.minOrNull() ?: 0.0; val maxY = ys.maxOrNull() ?: 1.0
        val sx = max(maxX-minX, 30.0); val sy = max(maxY-minY, 30.0)
        val scale = min((routeRect.width()-120f).toDouble()/sx, (routeRect.height()-120f).toDouble()/sy)
        val ox = routeRect.left.toDouble() + (routeRect.width().toDouble()-sx*scale)/2.0 - minX*scale
        val oy = routeRect.top.toDouble() + (routeRect.height().toDouble()-sy*scale)/2.0 - minY*scale
        val path = Path()
        pts.forEachIndexed { i, pt ->
            val x=(xs[i]*scale+ox).toFloat(); val y=(ys[i]*scale+oy).toFloat()
            if (i==0) path.moveTo(x,y) else path.lineTo(x,y)
        }
        c.drawPath(path, paint(orange, 12f, true, 12f).apply { strokeCap=Paint.Cap.ROUND; strokeJoin=Paint.Join.ROUND })
        val start=OffsetStory((xs.first()*scale+ox).toFloat(),(ys.first()*scale+oy).toFloat())
        c.drawCircle(start.x,start.y,24f,paint(green,1f))
        c.drawCircle(start.x,start.y,24f,paint(white,2f,false,4f))
        val end=OffsetStory((xs.last()*scale+ox).toFloat(),(ys.last()*scale+oy).toFloat())
        // checkered finish flag on a short pole
        c.drawLine(end.x,end.y-45f,end.x,end.y+40f,paint(white,5f,false))
        val flag=RectF(end.x,end.y-45f,end.x+58f,end.y-5f)
        c.drawRect(flag,paint(white,1f))
        for (r in 0..1) for (col in 0..2) if ((r+col)%2==0)
            c.drawRect(flag.left+col*19.3f,flag.top+r*20f,flag.left+(col+1)*19.3f,flag.top+(r+1)*20f,paint(android.graphics.Color.BLACK,1f))
    }
    val s=ride.summary
    val rows=listOf(
        "DISTANCE" to String.format(Locale.US,"%.1f km",s.distanceM/1000f),
        "DURATION" to formatClock(s.durationMs),
        "TOP SPEED" to "${s.topKmh.toInt()} km/h",
        "AVG SPEED" to "${s.avgKmh.toInt()} km/h",
        "MAX LEAN" to "${max(s.maxLeftDeg,s.maxRightDeg).toInt()}°",
        "LEFT / RIGHT" to "${s.maxLeftDeg.toInt()}°  /  ${s.maxRightDeg.toInt()}°"
    )
    val config = when(layout) {
        RideStoryLayout.ROUTE_FOCUS -> listOf(1270f, 82f, 26f, 36f, 76f, 1004f)
        RideStoryLayout.STATS_FOCUS -> listOf(1200f, 100f, 30f, 48f, 100f, 980f)
        RideStoryLayout.MINIMAL -> listOf(1200f, 92f, 24f, 34f, 110f, 970f)
    }
    val top = config[0]
    val step = config[1]
    val labelSize = config[2]
    val valueSize = config[3]
    val left = config[4]
    val right = config[5]
    rows.forEachIndexed { i, row ->
        val y=top+i*step
        c.drawText(row.first,left,y,paint(muted,labelSize,true))
        c.drawText(row.second,right,y,paint(white,valueSize,true).apply{textAlign=Paint.Align.RIGHT})
        if (layout != RideStoryLayout.MINIMAL) c.drawLine(left,y+25f,right,y+25f,paint(white,1f,false,1f).apply{alpha=45})
    }
    c.drawText("RIDE YOUR LINE.",76f,1880f,paint(orange,30f,true))
    return bmp
}
private data class OffsetStory(val x:Float,val y:Float)

fun saveRideActivityStory(context: Context, ride: Ride, layout: RideStoryLayout = RideStoryLayout.ROUTE_FOCUS): Uri? {
    val bitmap=createRideActivityStory(ride, layout)
    val values=ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME,"LeanTrack_RideActivity_${ride.summary.id}.png")
        put(MediaStore.Images.Media.MIME_TYPE,"image/png")
        if (Build.VERSION.SDK_INT>=29) put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/LeanTrack")
    }
    val uri=context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values) ?: return null
    context.contentResolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    bitmap.recycle()
    return uri
}
fun shareRideActivityStory(context: Context, uri: Uri) {
    val send=Intent(Intent.ACTION_SEND).apply {
        type="image/png"; putExtra(Intent.EXTRA_STREAM,uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send,"Share Ride Activity"))
}
