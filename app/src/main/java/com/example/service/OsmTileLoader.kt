package com.example.service

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.tan

data class MiniMapResult(
    val bitmap: Bitmap,
    val isTileBacked: Boolean
)

class OsmTileLoader {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .dispatcher(okhttp3.Dispatcher().apply {
            maxRequestsPerHost = 2
        })
        .build()

    private val tileCache = object : LruCache<String, Bitmap>(64) {}

    suspend fun loadCenteredMiniMap(
        lat: Double,
        lon: Double,
        zoom: Int,
        outputSizePx: Int = 256
    ): MiniMapResult = withContext(Dispatchers.IO) {
        val clampedZoom = zoom.coerceIn(12, 18)
        val n = 2.0.pow(clampedZoom.toDouble())
        val tileCount = n.toInt()
        val latRad = Math.toRadians(lat.coerceIn(-85.0, 85.0))
        val exactX = ((lon + 180.0) / 360.0) * n
        val exactY = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

        val centerTileX = floor(exactX).toInt()
        val centerTileY = floor(exactY).toInt()
        val offsetInTileX = ((exactX - centerTileX) * 256.0).toFloat()
        val offsetInTileY = ((exactY - centerTileY) * 256.0).toFloat()

        val halfOut = outputSizePx / 2.0
        val minDx = floor((offsetInTileX - halfOut) / 256.0).toInt().coerceAtLeast(-1)
        val maxDx = floor((offsetInTileX + halfOut - 1.0) / 256.0).toInt().coerceAtMost(1)
        val minDy = floor((offsetInTileY - halfOut) / 256.0).toInt().coerceAtLeast(-1)
        val maxDy = floor((offsetInTileY + halfOut - 1.0) / 256.0).toInt().coerceAtMost(1)

        val maxTileIndex = tileCount - 1
        val dxRange = (minDx..maxDx).toList()
        val dyRange = (minDy..maxDy).toList()

        val fetchedTiles: Map<Pair<Int, Int>, Bitmap?> = coroutineScope {
            dyRange.flatMap { dy ->
                dxRange.map { dx ->
                    async {
                        val tx = ((centerTileX + dx) % tileCount + tileCount) % tileCount
                        val ty = (centerTileY + dy).coerceIn(0, maxTileIndex)
                        (dx to dy) to fetchSingleTile(clampedZoom, tx, ty)
                    }
                }
            }.awaitAll().toMap()
        }

        val hasAnyTile = fetchedTiles.values.any { it != null }
        if (!hasAnyTile) {
            return@withContext MiniMapResult(
                bitmap = renderVectorFallbackMap(lat, lon, clampedZoom, outputSizePx),
                isTileBacked = false
            )
        }

        val stitched = Bitmap.createBitmap(outputSizePx, outputSizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(stitched)
        canvas.drawColor(Color.rgb(22, 32, 46))

        val halfOutF = outputSizePx / 2f
        val tilePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        for (dy in dyRange) {
            for (dx in dxRange) {
                val tile = fetchedTiles[dx to dy] ?: continue
                val left = halfOutF - offsetInTileX + dx * 256f
                val top = halfOutF - offsetInTileY + dy * 256f
                canvas.drawBitmap(tile, left, top, tilePaint)
            }
        }

        // Subtle OpenStreetMap attribution pill at bottom-right
        val attrText = "© OSM"
        val attrTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(230, 248, 250, 252)
            textSize = outputSizePx * 0.068f
            isFakeBoldText = true
        }
        val textW = attrTextPaint.measureText(attrText)
        val padH = outputSizePx * 0.03f
        val padV = outputSizePx * 0.02f
        val pillRect = RectF(
            outputSizePx - textW - padH * 2f - 4f,
            outputSizePx - attrTextPaint.textSize - padV * 2f - 4f,
            outputSizePx - 4f,
            outputSizePx - 4f
        )
        val pillBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 9, 12, 16)
        }
        canvas.drawRoundRect(pillRect, 6f, 6f, pillBgPaint)
        canvas.drawText(
            attrText,
            pillRect.left + padH,
            pillRect.bottom - padV - 1f,
            attrTextPaint
        )

        MiniMapResult(bitmap = stitched, isTileBacked = true)
    }

    private fun fetchSingleTile(z: Int, x: Int, y: Int): Bitmap? {
        val key = "$z/$x/$y"
        tileCache.get(key)?.let { return it }

        val urls = buildList {
            add("https://tile.openstreetmap.org/$z/$x/$y.png")
            add("https://tile.openstreetmap.fr/hot/$z/$x/$y.png")
            if (z <= 17) {
                add("https://a.tile.opentopomap.org/$z/$x/$y.png")
            }
        }

        for (url in urls) {
            val bitmap = runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", OSM_USER_AGENT)
                    .header("Accept", "image/png,image/*;q=0.8")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val contentType = response.header("Content-Type").orEmpty()
                    if (contentType.isNotBlank() && !contentType.startsWith("image/", ignoreCase = true)) {
                        return@use null
                    }
                    val bytes = response.body?.bytes() ?: return@use null
                    if (bytes.isEmpty()) return@use null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()

            if (bitmap != null) {
                tileCache.put(key, bitmap)
                return bitmap
            }
        }
        return null
    }

    companion object {
        private const val OSM_USER_AGENT = "FieldCamPro/1.0 (Android; com.aistudio.fieldcampro.k7m2vx)"
    }

    fun renderVectorFallbackMap(
        lat: Double?,
        lon: Double?,
        zoom: Int = 16,
        sizePx: Int = 256
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = sizePx.toFloat()
        val h = sizePx.toFloat()

        // Dark tactical slate map background
        canvas.drawColor(Color.rgb(18, 28, 42))

        // Subtle topographic blocks
        val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 42, 60)
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(w * 0.08f, h * 0.12f, w * 0.42f, h * 0.42f), 8f, 8f, blockPaint)
        canvas.drawRoundRect(RectF(w * 0.56f, h * 0.14f, w * 0.90f, h * 0.46f), 8f, 8f, blockPaint)
        canvas.drawRoundRect(RectF(w * 0.10f, h * 0.56f, w * 0.46f, h * 0.88f), 8f, 8f, blockPaint)
        canvas.drawRoundRect(RectF(w * 0.58f, h * 0.58f, w * 0.88f, h * 0.86f), 8f, 8f, blockPaint)

        // Vector road grid
        val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(52, 74, 102)
            strokeWidth = sizePx * 0.032f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(0f, h * 0.50f, w, h * 0.50f, roadPaint)
        canvas.drawLine(w * 0.50f, 0f, w * 0.50f, h, roadPaint)

        val minorRoadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 74, 105, 138)
            strokeWidth = sizePx * 0.012f
        }
        for (i in 1..3) {
            val pos = w * (i * 0.25f)
            canvas.drawLine(pos, 0f, pos, h, minorRoadPaint)
            canvas.drawLine(0f, pos, w, pos, minorRoadPaint)
        }

        // Radar range ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(110, 56, 189, 248)
            strokeWidth = 2f
            style = Paint.Style.STROKE
        }
        canvas.drawCircle(w / 2f, h / 2f, w * 0.26f, ringPaint)

        // Offline vector badge
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 226, 232, 240)
            textSize = sizePx * 0.075f
            isFakeBoldText = true
        }
        canvas.drawText("MAP VEKTOR Z$zoom", w * 0.07f, h * 0.93f, labelPaint)

        if (lat == null || lon == null) {
            val waitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 245, 158, 11)
                textSize = sizePx * 0.072f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText("MENUNGGU GPS", w / 2f, h * 0.16f, waitPaint)
        }

        return bitmap
    }
}
