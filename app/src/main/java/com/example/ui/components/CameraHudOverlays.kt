package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OverlaySettings
import com.example.data.model.PhotoCategory
import com.example.data.model.TelemetryState
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.PureWhite
import kotlin.math.cos
import kotlin.math.sin

// Exact Timestamp & HUD Overlay colors matching PhotoWatermarkBaker and reference photo
private val HudBackdropColor = Color(0x91090C10)
private val HudBorderColor = Color(0x5FF8FAFC)
private val HudMapBorderColor = Color(0xAFF8FAFC)
private val HudAmberYellow = Color(0xFFFCD34D)
private val HudAmberPivot = Color(0xFFF59E0B)
private val HudNorthRed = Color(0xFFEF4444)
private val HudGpsEmerald = Color(0xFF34D399)
private val HudRingSlate = Color(0xB494A3B8)
private val HudTickSlate = Color(0xA0E2E8F0)

@Composable
fun CameraHudOverlayLayer(
    settings: OverlaySettings,
    telemetry: TelemetryState,
    projectName: String,
    projectSpk: String,
    projectNote: String,
    selectedCategory: PhotoCategory,
    onEditAddressClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.sm)
    ) {
        // TOP-LEFT: Visual Compass Dial & Cardinal Direction
        if (settings.showTopLeftCompass) {
            TopLeftCompassOverlay(
                azimuthDegrees = telemetry.azimuthDegrees,
                cardinalShort = telemetry.cardinalShort,
                cardinalIndonesian = telemetry.cardinalIndonesian,
                modifier = Modifier.align(Alignment.TopStart)
            )
        }

        // TOP-RIGHT: Azimuth Degrees & Compact GPS Coordinates
        if (settings.showTopRightAzimuthGps) {
            TopRightAzimuthGpsOverlay(
                telemetry = telemetry,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }

        // BOTTOM-LEFT: Square 1:1 Semi-Transparent Mini Map with Red GPS Pin
        if (settings.showMiniMap) {
            BottomLeftMiniMapOverlay(
                telemetry = telemetry,
                opacity = settings.miniMapOpacity,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(104.dp)
            )
        }

        // BOTTOM-RIGHT: Right-aligned Floating Timestamp, Address, Category Label & Note (No box)
        BottomRightMetadataOverlay(
            settings = settings,
            telemetry = telemetry,
            projectName = projectName,
            projectSpk = projectSpk,
            projectNote = projectNote,
            selectedCategory = selectedCategory,
            onEditAddressClick = onEditAddressClick,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(start = if (settings.showMiniMap) 114.dp else 16.dp)
        )
    }
}

@Composable
fun TopLeftCompassOverlay(
    azimuthDegrees: Float,
    cardinalShort: String,
    cardinalIndonesian: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(HudBackdropColor)
            .border(
                DesignTokens.Border.hairline,
                HudBorderColor,
                RoundedCornerShape(DesignTokens.Radius.md)
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(modifier = Modifier.size(40.dp)) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = HudRingSlate,
                radius = radius * 0.88f,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )

            for (deg in 0 until 360 step 45) {
                val rad = Math.toRadians(deg.toDouble() - 90.0)
                val inner = if (deg % 90 == 0) radius * 0.68f else radius * 0.76f
                val outer = radius * 0.88f
                drawLine(
                    color = HudTickSlate,
                    start = Offset(
                        center.x + (cos(rad) * inner).toFloat(),
                        center.y + (sin(rad) * inner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(rad) * outer).toFloat(),
                        center.y + (sin(rad) * outer).toFloat()
                    ),
                    strokeWidth = if (deg % 90 == 0) 1.4.dp.toPx() else 1.dp.toPx()
                )
            }

            rotate(degrees = -azimuthDegrees, pivot = center) {
                val northPath = Path().apply {
                    moveTo(center.x, center.y - radius * 0.64f)
                    lineTo(center.x - 4.dp.toPx(), center.y)
                    lineTo(center.x + 4.dp.toPx(), center.y)
                    close()
                }
                drawPath(northPath, color = HudNorthRed)

                val southPath = Path().apply {
                    moveTo(center.x, center.y + radius * 0.64f)
                    lineTo(center.x - 3.5.dp.toPx(), center.y)
                    lineTo(center.x + 3.5.dp.toPx(), center.y)
                    close()
                }
                drawPath(southPath, color = PureWhite)
            }

            drawCircle(
                color = HudAmberPivot,
                radius = 2.2.dp.toPx(),
                center = center
            )
        }

        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))

        Column {
            Text(
                text = cardinalShort,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = PureWhite,
                    shadow = Shadow(Color.Black, Offset(1f, 1.5f), 3f)
                )
            )
            Text(
                text = cardinalIndonesian,
                style = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    color = HudAmberYellow,
                    shadow = Shadow(Color.Black, Offset(1f, 1f), 2f)
                )
            )
        }
    }
}

@Composable
fun TopRightAzimuthGpsOverlay(
    telemetry: TelemetryState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(HudBackdropColor)
            .border(
                DesignTokens.Border.hairline,
                HudBorderColor,
                RoundedCornerShape(DesignTokens.Radius.md)
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = telemetry.formattedAzimuth,
            style = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = HudAmberYellow,
                shadow = Shadow(Color.Black, Offset(1f, 1.5f), 3f)
            )
        )
        Text(
            text = telemetry.formattedCoords,
            style = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 10.sp,
                color = PureWhite,
                shadow = Shadow(Color.Black, Offset(1f, 1f), 2f)
            )
        )
        val statusText = when {
            telemetry.isSimulated -> "SIMULASI SENSOR"
            telemetry.accuracyMeters != null -> "GPS ±${telemetry.accuracyMeters.toInt()}m"
            else -> telemetry.gpsLockState.label
        }
        val statusColor = when {
            telemetry.isSimulated -> HudAmberPivot
            telemetry.latitude != null -> HudGpsEmerald
            else -> HudNorthRed
        }
        Text(
            text = statusText,
            style = TextStyle(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = statusColor
            )
        )
    }
}

@Composable
fun BottomLeftMiniMapOverlay(
    telemetry: TelemetryState,
    opacity: Float,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(telemetry.miniMapBitmap) {
        telemetry.miniMapBitmap?.asImageBitmap()
    }
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .border(
                1.5.dp,
                HudMapBorderColor,
                RoundedCornerShape(DesignTokens.Radius.md)
            )
            .background(Color(0xFF141E2C).copy(alpha = opacity.coerceIn(0.30f, 1.0f)))
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Mini Map Lokasi GPS",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(opacity.coerceIn(0.30f, 1.0f))
            )
        }

        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(HudNorthRed.copy(alpha = 0.37f))
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(PureWhite)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(HudNorthRed)
            )
        }
    }
}

@Composable
fun BottomRightMetadataOverlay(
    settings: OverlaySettings,
    telemetry: TelemetryState,
    projectName: String,
    projectSpk: String,
    projectNote: String,
    selectedCategory: PhotoCategory,
    onEditAddressClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.92f),
        offset = Offset(1.5f, 2f),
        blurRadius = 5f
    )

    Column(
        modifier = modifier.widthIn(max = 260.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (settings.showCategoryProjectLabel) {
            val projLine = buildString {
                if (settings.workModeEnabled) {
                    append(selectedCategory.badgeText)
                    append(" ")
                }
                append(projectName)
                if (projectSpk.isNotBlank()) {
                    append(" • ")
                    append(projectSpk)
                }
            }
            Text(
                text = projLine,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                style = TextStyle(
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = HudAmberYellow,
                    shadow = textShadow
                )
            )
            if (projectNote.isNotBlank()) {
                Text(
                    text = projectNote,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    style = TextStyle(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 10.sp,
                        color = PureWhite.copy(alpha = 0.92f),
                        shadow = textShadow
                    )
                )
            }
        }

        if (settings.showDateTime) {
            Text(
                text = telemetry.formattedDateTime,
                textAlign = TextAlign.End,
                style = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = PureWhite,
                    shadow = textShadow
                )
            )
        }

        if (settings.showAddress) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(DesignTokens.Radius.sm))
                    .clickable(onClick = onEditAddressClick)
                    .padding(vertical = 2.dp)
                    .testTag("edit_address_overlay_trigger"),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = telemetry.effectiveAddress,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false),
                    style = TextStyle(
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        color = PureWhite,
                        shadow = textShadow
                    )
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edit Alamat Manual",
                    tint = HudAmberYellow,
                    modifier = Modifier
                        .size(13.dp)
                        .padding(top = 1.dp)
                )
            }
        }
    }
}
