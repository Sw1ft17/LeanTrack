package com.leantrack.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.leantrack.ride.RidePoint
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlin.math.*

/** Turns the light OpenStreetMap tiles dark: inverts lightness but keeps hues (water stays blue-ish, parks green-ish). */
private val DarkTiles = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.574f, -1.430f, -0.144f, 0f, 255f,
            -0.426f, -0.430f, -0.144f, 0f, 255f,
            -0.426f, -1.430f, 0.856f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    )
)

private val cartoKey: String = com.leantrack.BuildConfig.CARTO_KEY
private val useCarto = cartoKey.isNotBlank()

/** Credit line the tile providers require on the map. */
internal val MapAttribution = if (useCarto) "© OpenStreetMap contributors © CARTO" else "© OpenStreetMap contributors"

private fun tileUrl(t: Tile) =
    if (useCarto) "https://basemaps.cartocdn.com/rastertiles/dark_all/${t.z}/${t.x}/${t.y}.png?key=$cartoKey"
    else "https://tile.openstreetmap.org/${t.z}/${t.x}/${t.y}.png"

private fun worldX(lon: Double) = (lon + 180.0) / 360.0

private fun worldY(lat: Double): Double {
    val s = sin(Math.toRadians(lat.coerceIn(-85.0511, 85.0511)))
    return 0.5 - ln((1 + s) / (1 - s)) / (4 * PI)
}

internal class Tile(val z: Int, val x: Int, val y: Int, val at: Offset, val size: Float)

/** Web Mercator projection fitted to the box, so the route lines up with OpenStreetMap tiles behind it. */
internal class MapProjection(
    points: List<RidePoint>,
    private val width: Float,
    private val height: Float,
    pad: Float,
    zoom: Float = 1f,
    pan: Offset = Offset.Zero
) {
    private val xs = FloatArray(points.size)
    private val ys = FloatArray(points.size)
    private var scale = 0.0
    private var baseScale = 0.0
    private var left = 0.0
    private var top = 0.0

    init {
        val n = points.size
        if (n > 0 && width > 2f * pad && height > 2f * pad) {
            val wx = DoubleArray(n) { worldX(points[it].lon) }
            val wy = DoubleArray(n) { worldY(points[it].lat) }
            val spanX = max(wx.max() - wx.min(), MIN_SPAN)
            val spanY = max(wy.max() - wy.min(), MIN_SPAN)
            baseScale = min((width - 2f * pad) / spanX, (height - 2f * pad) / spanY)
            scale = baseScale * zoom
            left = (wx.max() + wx.min()) / 2 - (width / 2 + pan.x) / scale
            top = (wy.max() + wy.min()) / 2 - (height / 2 + pan.y) / scale
            for (i in 0 until n) {
                xs[i] = ((wx[i] - left) * scale).toFloat()
                ys[i] = ((wy[i] - top) * scale).toFloat()
            }
        }
    }

    fun at(i: Int) = Offset(xs[i], ys[i])

    /** Lowest zoom: out to a thin strip of the whole world. */
    fun minZoom(): Float = if (baseScale <= 0.0) 1f else min(1f, (60.0 / baseScale).toFloat())

    /** Highest zoom that keeps map tiles sensible. */
    fun maxZoom(): Float = if (baseScale <= 0.0) 1f else max(1f, min(64f, (2.5e8 / baseScale).toFloat()))

    fun metersPerPixel(): Double {
        if (scale <= 0.0) return 0.0
        val y = top + height / 2 / scale
        val lat = Math.toDegrees(atan(sinh(PI * (1 - 2 * y))))
        return 40_075_016.686 * cos(Math.toRadians(lat)) / scale
    }

    fun tiles(): List<Tile> {
        if (scale <= 0.0) return emptyList()
        val z = floor(log2(scale / 192.0)).toInt().coerceIn(0, 18)
        val n = 1 shl z
        val size = (scale / n).toFloat()
        val tx0 = floor(left * n).toInt()
        val tx1 = floor((left + width / scale) * n).toInt()
        val ty0 = max(floor(top * n).toInt(), 0)
        val ty1 = min(floor((top + height / scale) * n).toInt(), n - 1)
        return buildList {
            for (ty in ty0..ty1) for (tx in tx0..tx1) {
                val at = Offset(((tx.toDouble() / n - left) * scale).toFloat(), ((ty.toDouble() / n - top) * scale).toFloat())
                add(Tile(z, ((tx % n) + n) % n, ty, at, size))
            }
        }
    }

    private companion object {
        const val MIN_SPAN = 7.5e-7 // about 30 m
    }
}

/** Loads OpenStreetMap tiles in the background and keeps them on disk, so a ride's map works offline after the first view. */
internal object TileCache {
    private val memory = LruCache<String, ImageBitmap>(48)
    private val pending = HashSet<String>()
    private val pool = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    /** Bumped when a tile arrives, so drawing code that reads it redraws. */
    val version = mutableIntStateOf(0)

    /** Counts failed tile downloads, so the map can say when it can't load. */
    val failures = mutableIntStateOf(0)

    fun get(ctx: Context, t: Tile): ImageBitmap? {
        val key = "${t.z}/${t.x}/${t.y}"
        memory.get(key)?.let { return it }
        synchronized(pending) { if (!pending.add(key)) return null }
        val dir = File(ctx.applicationContext.cacheDir, if (useCarto) "tiles-carto-dark" else "tiles-osm")
        pool.execute {
            try {
                val file = File(dir, "$key.png")
                if (!file.exists()) download(t, file)
                val bmp = BitmapFactory.decodeFile(file.path)
                if (bmp == null) {
                    file.delete()
                } else {
                    memory.put(key, bmp.asImageBitmap())
                    main.post { version.intValue++ }
                }
            } catch (e: Exception) {
                android.util.Log.w("LeanTrack", "tile $key failed: $e")
                main.post { failures.intValue++ }
            } finally {
                synchronized(pending) { pending.remove(key) }
            }
        }
        return null
    }

    private fun download(t: Tile, file: File) {
        file.parentFile?.mkdirs()
        val c = URL(tileUrl(t)).openConnection() as HttpURLConnection
        c.setRequestProperty("User-Agent", "LeanTrack/0.0.1 (com.leantrack; Android; personal ride logger)")
        c.connectTimeout = 8000
        c.readTimeout = 8000
        try {
            if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
            val tmp = File(file.path + ".tmp")
            c.inputStream.use { input -> tmp.outputStream().use { input.copyTo(it) } }
            tmp.renameTo(file)
        } finally {
            c.disconnect()
        }
    }
}

internal fun DrawScope.drawTiles(ctx: Context, tiles: List<Tile>) {
    if (TileCache.version.intValue < 0) return
    for (t in tiles) {
        val img = TileCache.get(ctx, t) ?: continue
        val s = ceil(t.size).toInt() + 1
        drawImage(img, dstOffset = IntOffset(t.at.x.roundToInt(), t.at.y.roundToInt()), dstSize = IntSize(s, s), colorFilter = if (useCarto) null else DarkTiles)
    }
}
