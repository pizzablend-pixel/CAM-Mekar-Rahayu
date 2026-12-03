package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.DriveCompressionMode
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftSlate

private const val COMPRESSION_INFO_TITLE = "Kualitas Upload"
private const val COMPRESSION_INFO_DESC =
    "Standar: cepat & ringan (maks. 1600px, JPEG 78%, setara WhatsApp Standar).\n\n" +
        "HD: resolusi tinggi (maks. 4096px, JPEG 85%, setara WhatsApp HD).\n\n" +
        "Pengaturan ini hanya berlaku untuk salinan upload Google Drive; foto asli di perangkat tetap berkualitas penuh."

/**
 * Pure Black OLED Minimalist segmented card for choosing Google Drive upload quality (Standar | HD).
 * Active option uses a `#262626` capsule with `#FFFFFF` text; inactive option has no background and `#8E8E93` text.
 */
@Composable
fun DriveCompressionModeSelector(
    selectedMode: DriveCompressionMode,
    onModeSelected: (DriveCompressionMode) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "drive_compression"
) {
    CleanSectionCard(
        modifier = modifier,
        verticalSpacing = DesignTokens.Spacing.md
    ) {
        CleanSectionHeader(
            title = stringResource(R.string.drive_compression_title),
            infoTitle = COMPRESSION_INFO_TITLE,
            infoDescription = COMPRESSION_INFO_DESC
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DriveCompressionMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) ObsidianSurfaceElevated else Color.Transparent,
                    animationSpec = tween(durationMillis = 150),
                    label = "compression_pill_bg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) PureWhite else SoftSlate,
                    animationSpec = tween(durationMillis = 150),
                    label = "compression_pill_fg"
                )

                Box(
                    modifier = Modifier
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(bgColor)
                        .clickable { onModeSelected(mode) }
                        .padding(horizontal = 20.dp, vertical = 9.dp)
                        .testTag("${testTagPrefix}_${mode.storageKey}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = fgColor
                    )
                }
            }
        }
    }
}

/**
 * Compact single-row quality selector for ProjectGalleryScreen following the same segmented pill pattern.
 */
@Composable
fun CompactDriveCompressionBar(
    selectedMode: DriveCompressionMode,
    enabled: Boolean,
    onModeSelected: (DriveCompressionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
        ) {
            Text(
                text = "Kualitas Upload",
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite
            )
            CompactInfoTrigger(
                title = COMPRESSION_INFO_TITLE,
                description = COMPRESSION_INFO_DESC
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DriveCompressionMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) ObsidianSurfaceElevated else Color.Transparent,
                    animationSpec = tween(durationMillis = 150),
                    label = "gallery_compression_bg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) PureWhite else SoftSlate,
                    animationSpec = tween(durationMillis = 150),
                    label = "gallery_compression_fg"
                )
                Box(
                    modifier = Modifier
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(bgColor)
                        .clickable(enabled = enabled) { onModeSelected(mode) }
                        .padding(horizontal = 16.dp, vertical = 7.dp)
                        .testTag("gallery_compression_${mode.storageKey}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.displayName,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = fgColor
                    )
                }
            }
        }
    }
}
