package com.example.service

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.camera.core.ImageProxy
import com.example.data.model.OverlaySettings
import com.example.data.model.PhotoCategory
import com.example.data.model.TelemetryState
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object PhotoWatermarkBaker {

    fun imageProxyToBitmap(imageProxy: ImageProxy, mirrorHorizontal: Boolean = false): Bitmap {
        val buffer = imageProxy.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val rawBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: Bitmap.createBitmap(1080, 1440, Bitmap.Config.ARGB_8888)

        val rotation = imageProxy.imageInfo.rotationDegrees
        val matrix = Matrix().apply {
            if (rotation != 0) postRotate(rotation.toFloat())
            if (mirrorHorizontal) postScale(-1f, 1f, rawBitmap.width / 2f, rawBitmap.height / 2f)
        }

        val transformed = if (rotation != 0 || mirrorHorizontal) {
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                .also { if (it != rawBitmap) rawBitmap.recycle() }
        } else {
            rawBitmap
        }
        return transformed.copy(Bitmap.Config.ARGB_8888, true)
            .also { if (it != transformed) transformed.recycle() }
    }

    fun createSimulationFallbackFrame(width: Int = 1080, height: Int = 1440): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(18, 24, 33))

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(60, 148, 163, 184)
            strokeWidth = 2f
        }
        val step = width / 9f
        var x = step
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += step
        }
        var y = step
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += step
        }

        val crosshairPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 245, 158, 11)
            strokeWidth = 3f
            style = Paint.Style.STROKE
        }
        val cx = width / 2f
        val cy = height / 2f
        canvas.drawCircle(cx, cy, width * 0.14f, crosshairPaint)
        canvas.drawLine(cx - 80f, cy, cx + 80f, cy, crosshairPaint)
        canvas.drawLine(cx, cy - 80f, cx, cy + 80f, crosshairPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 248, 250, 252)
            textSize = width * 0.042f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("FRAME SIMULASI KAMERA", cx, cy + width * 0.22f, titlePaint)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(170, 148, 163, 184)
            textSize = width * 0.026f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Perangkat kamera tidak tersedia — Overlay tetap ditanam penuh", cx, cy + width * 0.265f, subPaint)
        return bmp
    }

    fun bakeOverlays(
        source: Bitmap,
        settings: OverlaySettings,
        telemetry: TelemetryState,
        projectName: String,
        projectSpk: String,
        projectNote: String,
        category: PhotoCategory,
        miniMapBitmap: Bitmap?
    ): Bitmap {
        val result = if (source.isMutable && source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, true)
        }

        val canvas = Canvas(result)
        val w = result.width.toFloat()
        val h = result.height.toFloat()
        val scale = (min(w, h) / 1080f).coerceAtLeast(0.55f)
        val margin = 34f * scale

        // 1. TOP-LEFT: Visual Compass Dial & Cardinal Direction
        if (settings.showTopLeftCompass) {
            drawTopLeftCompass(canvas, margin, margin, scale, telemetry)
        }

        // 2. TOP-RIGHT: Azimuth Degrees & Compact GPS Coordinates
        if (settings.showTopRightAzimuthGps) {
            drawTopRightAzimuthGps(canvas, w - margin, margin, scale, telemetry)
        }

        // 3. BOTTOM-LEFT: Transparent Square Mini Map with GPS Pin
        val mapSize = 230f * scale
        if (settings.showMiniMap) {
            drawBottomLeftMiniMap(
                canvas = canvas,
                left = margin,
                bottom = h - margin,
                mapSize = mapSize,
                scale = scale,
                opacity = settings.miniMapOpacity,
                miniMapBitmap = miniMapBitmap ?: telemetry.miniMapBitmap
            )
        }

        // 4. BOTTOM-RIGHT: Right-aligned Timestamp, Address, Category Badge & Project Note
        val maxTextWidth = if (settings.showMiniMap) {
            (w - margin * 2.8f - mapSize).coerceAtLeast(w * 0.45f)
        } else {
            w * 0.84f
        }
        drawBottomRightMetadata(
            canvas = canvas,
            rightX = w - margin,
            bottomY = h - margin,
            maxWidth = maxTextWidth,
            scale = scale,
            settings = settings,
            telemetry = telemetry,
            projectName = projectName,
            projectSpk = projectSpk,
            projectNote = projectNote,
            category = category
        )

        return result
    }

    private fun drawTopLeftCompass(
        canvas: Canvas,
        left: Float,
        top: Float,
        scale: Float,
        telemetry: TelemetryState
    ) {
        val dialSize = 112f * scale
        val radius = dialSize / 2f
        val cx = left + radius
        val cy = top + radius

        // Translucent dark backdrop card
        val bgRect = RectF(left - 8f * scale, top - 8f * scale, left + dialSize + 150f * scale, top + dialSize + 8f * scale)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 9, 12, 16)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 248, 250, 252)
            style = Paint.Style.STROKE
            strokeWidth = 2f * scale
        }
        canvas.drawRoundRect(bgRect, 20f * scale, 20f * scale, bgPaint)
        canvas.drawRoundRect(bgRect, 20f * scale, 20f * scale, borderPaint)

        // Compass ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale
        }
        canvas.drawCircle(cx, cy, radius * 0.88f, ringPaint)

        // Degree ticks
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(160, 226, 232, 240)
            strokeWidth = 2f * scale
        }
        for (deg in 0 until 360 step 45) {
            val rad = Math.toRadians(deg.toDouble() - 90.0)
            val inner = if (deg % 90 == 0) radius * 0.68f else radius * 0.76f
            val outer = radius * 0.88f
            canvas.drawLine(
                cx + (cos(rad) * inner).toFloat(),
                cy + (sin(rad) * inner).toFloat(),
                cx + (cos(rad) * outer).toFloat(),
                cy + (sin(rad) * outer).toFloat(),
                tickPaint
            )
        }

        // Rotating needle pointing North relative to device heading
        canvas.save()
        canvas.rotate(-telemetry.azimuthDegrees, cx, cy)
        val northPath = Path().apply {
            moveTo(cx, cy - radius * 0.64f)
            lineTo(cx - 9f * scale, cy)
            lineTo(cx + 9f * scale, cy)
            close()
        }
        val northPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(239, 68, 68)
            style = Paint.Style.FILL
        }
        canvas.drawPath(northPath, northPaint)

        val southPath = Path().apply {
            moveTo(cx, cy + radius * 0.64f)
            lineTo(cx - 8f * scale, cy)
            lineTo(cx + 8f * scale, cy)
            close()
        }
        val southPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        canvas.drawPath(southPath, southPaint)
        canvas.restore()

        // Center pivot
        val pivotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(245, 158, 11)
        }
        canvas.drawCircle(cx, cy, 5f * scale, pivotPaint)

        // Cardinal text beside dial
        val textX = left + dialSize + 14f * scale
        val shortPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 36f * scale
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f * scale, 1f, 2f, Color.BLACK)
        }
        val indoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 211, 77)
            textSize = 23f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(3f * scale, 1f, 1f, Color.BLACK)
        }
        canvas.drawText(telemetry.cardinalShort, textX, top + 48f * scale, shortPaint)
        canvas.drawText(telemetry.cardinalIndonesian, textX, top + 84f * scale, indoPaint)
    }

    private fun drawTopRightAzimuthGps(
        canvas: Canvas,
        rightX: Float,
        topY: Float,
        scale: Float,
        telemetry: TelemetryState
    ) {
        val azimuthText = telemetry.formattedAzimuth
        val coordsText = telemetry.formattedCoords
        val statusText = if (telemetry.isSimulated) "SIMULASI SENSOR" else "GPS ${telemetry.accuracyMeters?.let { "±${it.toInt()}m" } ?: "AKTIF"}"

        val azPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(252, 211, 77)
            textSize = 34f * scale
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f * scale, 1f, 2f, Color.BLACK)
        }
        val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 23f * scale
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            setShadowLayer(4f * scale, 1f, 2f, Color.BLACK)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (telemetry.isSimulated) Color.rgb(245, 158, 11) else Color.rgb(52, 211, 153)
            textSize = 18f * scale
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val maxW = maxOf(azPaint.measureText(azimuthText), coordPaint.measureText(coordsText), subPaint.measureText(statusText))
        val padH = 18f * scale
        val padV = 14f * scale
        val boxRect = RectF(
            rightX - maxW - padH * 2f,
            topY - 6f * scale,
            rightX + 4f * scale,
            topY + 106f * scale
        )
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 9, 12, 16)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 248, 250, 252)
            style = Paint.Style.STROKE
            strokeWidth = 2f * scale
        }
        canvas.drawRoundRect(boxRect, 18f * scale, 18f * scale, bgPaint)
        canvas.drawRoundRect(boxRect, 18f * scale, 18f * scale, borderPaint)

        val textRight = rightX - padH + 4f * scale
        canvas.drawText(azimuthText, textRight, topY + padV + 22f * scale, azPaint)
        canvas.drawText(coordsText, textRight, topY + padV + 54f * scale, coordPaint)
        canvas.drawText(statusText, textRight, topY + padV + 80f * scale, subPaint)
    }

    private fun drawBottomLeftMiniMap(
        canvas: Canvas,
        left: Float,
        bottom: Float,
        mapSize: Float,
        scale: Float,
        opacity: Float,
        miniMapBitmap: Bitmap?
    ) {
        val top = bottom - mapSize
        val rect = RectF(left, top, left + mapSize, bottom)
        val cornerRadius = 18f * scale
        val alphaInt = (opacity.coerceIn(0.30f, 1.0f) * 255).toInt()

        canvas.save()
        val clipPath = Path().apply {
            addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        val mapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = alphaInt
        }
        if (miniMapBitmap != null) {
            val src = Rect(0, 0, miniMapBitmap.width, miniMapBitmap.height)
            canvas.drawBitmap(miniMapBitmap, src, rect, mapPaint)
        } else {
            val fallbackBg = Paint().apply {
                color = Color.argb(alphaInt, 20, 30, 44)
            }
            canvas.drawRect(rect, fallbackBg)
        }

        // GPS location pin at exact center of the square mini-map
        val cx = rect.centerX()
        val cy = rect.centerY()
        val pulsePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 239, 68, 68)
        }
        val pinOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        }
        val pinInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(239, 68, 68)
        }
        canvas.drawCircle(cx, cy, 18f * scale, pulsePaint)
        canvas.drawCircle(cx, cy, 10f * scale, pinOuter)
        canvas.drawCircle(cx, cy, 7f * scale, pinInner)
        canvas.restore()

        // Semi-transparent border frame
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 248, 250, 252)
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale
        }
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
    }

    private fun drawBottomRightMetadata(
        canvas: Canvas,
        rightX: Float,
        bottomY: Float,
        maxWidth: Float,
        scale: Float,
        settings: OverlaySettings,
        telemetry: TelemetryState,
        projectName: String,
        projectSpk: String,
        projectNote: String,
        category: PhotoCategory
    ) {
        val lines = mutableListOf<StyledLine>()

        // Build bottom-up so bottom-right stays cleanly anchored
        if (settings.showAddress) {
            val addressLines = wrapText(
                text = telemetry.effectiveAddress,
                maxWidth = maxWidth,
                textSize = 24f * scale,
                bold = false
            )
            addressLines.forEach { line ->
                lines.add(StyledLine(line, 24f * scale, Color.WHITE, false, false))
            }
        }

        if (settings.showDateTime) {
            lines.add(
                0,
                StyledLine(
                    text = telemetry.formattedDateTime,
                    textSize = 29f * scale,
                    color = Color.WHITE,
                    bold = true,
                    mono = true
                )
            )
        }

        if (settings.showCategoryProjectLabel) {
            val projLine = buildString {
                if (settings.workModeEnabled) {
                    append(category.badgeText)
                    append(" ")
                }
                append(projectName)
                if (projectSpk.isNotBlank()) {
                    append(" • ")
                    append(projectSpk)
                }
            }
            lines.add(
                0,
                StyledLine(
                    text = projLine,
                    textSize = 24f * scale,
                    color = Color.rgb(252, 211, 77),
                    bold = true,
                    mono = false
                )
            )
            if (projectNote.isNotBlank()) {
                val noteWrapped = wrapText(projectNote, maxWidth, 21f * scale, false).take(2)
                noteWrapped.forEach { nLine ->
                    lines.add(StyledLine(nLine, 21f * scale, Color.rgb(226, 232, 240), false, false))
                }
            }
        }

        if (lines.isEmpty()) return

        // Draw lines from bottom up with crisp dark outline + drop shadow for universal readability
        var cursorY = bottomY - 6f * scale
        for (i in lines.indices.reversed()) {
            val item = lines[i]
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(225, 6, 9, 13)
                textSize = item.textSize
                textAlign = Paint.Align.RIGHT
                style = Paint.Style.STROKE
                strokeWidth = 5.5f * scale
                strokeJoin = Paint.Join.ROUND
                typeface = if (item.mono) {
                    Typeface.create(Typeface.MONOSPACE, if (item.bold) Typeface.BOLD else Typeface.NORMAL)
                } else {
                    Typeface.create(Typeface.SANS_SERIF, if (item.bold) Typeface.BOLD else Typeface.NORMAL)
                }
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = item.color
                textSize = item.textSize
                textAlign = Paint.Align.RIGHT
                style = Paint.Style.FILL
                typeface = strokePaint.typeface
                setShadowLayer(6f * scale, 1.5f * scale, 2f * scale, Color.argb(230, 0, 0, 0))
            }
            canvas.drawText(item.text, rightX, cursorY, strokePaint)
            canvas.drawText(item.text, rightX, cursorY, fillPaint)
            cursorY -= item.textSize * 1.32f
        }
    }

    private fun wrapText(text: String, maxWidth: Float, textSize: Float, bold: Boolean): List<String> {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        val words = text.trim().split(Regex("\\s+"))
        val result = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    result.add(current.toString())
                }
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result.take(4)
    }

    private data class StyledLine(
        val text: String,
        val textSize: Float,
        val color: Int,
        val bold: Boolean,
        val mono: Boolean
    )
}
