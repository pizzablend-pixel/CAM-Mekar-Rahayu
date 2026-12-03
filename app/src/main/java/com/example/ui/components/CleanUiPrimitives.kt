package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralBorder
import com.example.ui.theme.AlertCoralContainer
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.DimSlate
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.EmeraldPressedFill
import com.example.ui.theme.ObsidianInputBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianOutlineStrong
import com.example.ui.theme.ObsidianOutlineSubtle
import com.example.ui.theme.ObsidianSecondaryButton
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SoftSlate

/**
 * Small, clean circular info icon (ⓘ) placed beside feature titles or in the top-right corner of cards.
 * Tapping opens a concise popup dialog explaining the feature without cluttering the screen.
 */
@Composable
fun FieldCamInfoButton(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = SoftSlate,
    testTag: String? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable { showDialog = true }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = "Info $title",
            tint = tint,
            modifier = Modifier.size(DesignTokens.Size.infoIcon)
        )
    }

    if (showDialog) {
        FieldCamInfoDialog(
            title = title,
            message = description,
            onDismiss = { showDialog = false }
        )
    }
}

/**
 * Compact inline info icon (#8E8E93) for card headers and pills while preserving accessibility.
 */
@Composable
fun CompactInfoTrigger(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    tint: Color = SoftSlate,
    testTag: String? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable { showDialog = true }
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = "Info $title",
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }

    if (showDialog) {
        FieldCamInfoDialog(
            title = title,
            message = description,
            onDismiss = { showDialog = false }
        )
    }
}

@Composable
fun FieldCamInfoDialog(
    title: String,
    message: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianVoid,
        titleContentColor = PureWhite,
        textContentColor = SoftSlate,
        shape = RoundedCornerShape(DesignTokens.Radius.lg),
        modifier = Modifier.border(
            width = DesignTokens.Border.hairline,
            color = ObsidianOutline,
            shape = RoundedCornerShape(DesignTokens.Radius.lg)
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = EmeraldHighlight,
                    modifier = Modifier.size(DesignTokens.Size.iconMd)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PureWhite
                )
            }
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = SoftSlate
            )
        },
        confirmButton = {
            CleanSecondaryPillButton(
                text = "Mengerti",
                onClick = onDismiss,
                compact = true
            )
        }
    )
}

/**
 * Outer OLED Container Card (`rounded-2xl` = 16.dp, `#000000` background, `1.dp solid #1F1F1F` border, `16.dp` padding).
 * Wraps major sheet sections or screen panels just like the reference screenshot.
 */
@Composable
fun CleanOuterContainerCard(
    modifier: Modifier = Modifier,
    borderColor: Color = ObsidianOutline,
    contentPadding: PaddingValues = PaddingValues(DesignTokens.Spacing.lg),
    verticalSpacing: Dp = DesignTokens.Spacing.md,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DesignTokens.Radius.lg))
            .background(ObsidianVoid)
            .border(
                width = DesignTokens.Border.hairline,
                color = borderColor,
                shape = RoundedCornerShape(DesignTokens.Radius.lg)
            )
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content
    )
}

/**
 * Inner / Nested OLED Section Card (`rounded-xl` = 12.dp, `#000000` background, `1.dp solid #1F1F1F` border, `16.dp` padding).
 * Zero shadow, zero blur, pure flat OLED hierarchy defined solely by crisp 1dp borders.
 */
@Composable
fun CleanSectionCard(
    modifier: Modifier = Modifier,
    containerColor: Color = ObsidianVoid,
    borderColor: Color = ObsidianOutline,
    cornerRadius: Dp = DesignTokens.Radius.md,
    contentPadding: PaddingValues = PaddingValues(DesignTokens.Spacing.lg),
    verticalSpacing: Dp = DesignTokens.Spacing.md,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .background(containerColor)
            .border(
                width = DesignTokens.Border.hairline,
                color = borderColor,
                shape = RoundedCornerShape(cornerRadius)
            )
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content
    )
}

/**
 * Clean section header with optional leading icon, white title, right-aligned trailing slot, and `#8E8E93` (ⓘ) info button.
 */
@Composable
fun CleanSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = EmeraldHighlight,
    infoTitle: String = title,
    infoDescription: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(DesignTokens.Size.iconMd)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            trailing?.invoke()
            if (!infoDescription.isNullOrBlank()) {
                CompactInfoTrigger(
                    title = infoTitle,
                    description = infoDescription
                )
            }
        }
    }
}

/**
 * Capsule Status / Badge Pill (`rounded-full`, `px-3 py-1` -> 12.dp horizontal, 4.dp vertical,
 * `12.sp` medium `#34D399` text over `rgba(34, 197, 94, 0.14)` `#0B2616` background).
 */
@Composable
fun CleanStatusPill(
    text: String,
    accentColor: Color = EmeraldHighlight,
    modifier: Modifier = Modifier,
    backgroundColor: Color = when (accentColor) {
        AlertCoral -> AlertCoralContainer
        SoftSlate, DimSlate -> ObsidianSecondaryButton
        else -> SignalEmeraldContainer
    }
) {
    val resolvedTextColor = when (accentColor) {
        AlertCoral -> AlertCoral
        SoftSlate, DimSlate -> SoftSlate
        else -> EmeraldHighlight
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(DesignTokens.Radius.pill))
            .background(backgroundColor)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            ),
            color = resolvedTextColor,
            maxLines = 1
        )
    }
}

/**
 * Clean settings toggle row with icon, title, optional badge, (ⓘ) info trigger, and OLED Switch.
 */
@Composable
fun CleanToggleRow(
    icon: ImageVector,
    title: String,
    infoDescription: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    statusBadgeText: String? = null,
    statusBadgeColor: Color = EmeraldHighlight
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = DesignTokens.Size.touchTarget)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = DesignTokens.Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) EmeraldHighlight else SoftSlate,
            modifier = Modifier.size(DesignTokens.Size.iconMd)
        )
        Spacer(modifier = Modifier.width(DesignTokens.Spacing.md))
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!statusBadgeText.isNullOrBlank()) {
                CleanStatusPill(
                    text = statusBadgeText,
                    accentColor = statusBadgeColor
                )
            }
            CompactInfoTrigger(
                title = title,
                description = infoDescription
            )
        }
        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = SignalEmerald,
                uncheckedThumbColor = SoftSlate,
                uncheckedTrackColor = ObsidianVoid,
                uncheckedBorderColor = ObsidianOutlineStrong
            )
        )
    }
}

@Composable
fun CleanHairlineDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = DesignTokens.Border.hairline,
        color = ObsidianOutline
    )
}

/**
 * Primary Action Capsule Button (Tombol Aksi Utama):
 * - Full capsule (`rounded-full`)
 * - Pure Black background (`#000000`), pressed state with dark emerald tint `rgba(34, 197, 94, 0.12)`
 * - Thin emerald border (`1.dp solid #1E5631`)
 * - Medium `#34D399` text, min height `44.dp`
 * Matches the "Buka Drive" primary action button in the reference screenshot.
 */
@Composable
fun CleanPrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = ObsidianVoid,
    contentColor: Color = EmeraldHighlight,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    compact: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isDanger = contentColor == AlertCoral || containerColor == AlertCoral
    val resolvedBg = when {
        !enabled -> ObsidianVoid
        isDanger -> AlertCoralContainer
        isPressed -> EmeraldPressedFill
        else -> ObsidianVoid
    }
    val resolvedBorder = when {
        !enabled -> ObsidianOutline
        isDanger -> AlertCoralBorder
        else -> EmeraldBorder
    }
    val resolvedText = when {
        !enabled -> DimSlate
        isDanger -> AlertCoral
        else -> EmeraldHighlight
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(DesignTokens.Radius.pill),
        border = BorderStroke(
            width = DesignTokens.Border.hairline,
            color = resolvedBorder
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = resolvedBg,
            contentColor = resolvedText,
            disabledContainerColor = ObsidianVoid,
            disabledContentColor = DimSlate
        ),
        contentPadding = if (compact) {
            PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        } else {
            PaddingValues(horizontal = 18.dp, vertical = 11.dp)
        },
        modifier = modifier.heightIn(
            min = if (compact) DesignTokens.Size.compactButtonHeight else DesignTokens.Size.buttonHeight
        )
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(DesignTokens.Size.iconSm)
            )
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(DesignTokens.Size.iconXs)
            )
        }
    }
}

/**
 * Outlined / Action Pill Button:
 * - For emerald/primary actions: `#000000` background, `1.dp solid #1E5631` border, `#34D399` text.
 * - For danger/cancel actions (`AlertCoral`): `rgba(239, 68, 68, 0.14)` background, `1.dp solid #451A1A` border, `#F87171` text.
 * - For neutral/secondary actions: `#1C1C1E` or `#000000` background with `#1F1F1F` border and `#FFFFFF` text.
 */
@Composable
fun CleanOutlinedPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = EmeraldHighlight,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    compact: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isDanger = accentColor == AlertCoral
    val isNeutral = accentColor == PureWhite || accentColor == SoftSlate

    val resolvedBg = when {
        !enabled -> ObsidianVoid
        isDanger -> AlertCoralContainer
        isNeutral -> if (isPressed) ObsidianSurfaceElevated else ObsidianSecondaryButton
        isPressed -> EmeraldPressedFill
        else -> ObsidianVoid
    }

    val resolvedBorder = when {
        !enabled -> ObsidianOutline
        isDanger -> AlertCoralBorder
        isNeutral -> ObsidianOutlineStrong
        else -> EmeraldBorder
    }

    val resolvedContent = when {
        !enabled -> DimSlate
        isDanger -> AlertCoral
        isNeutral -> PureWhite
        else -> EmeraldHighlight
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(DesignTokens.Radius.pill),
        border = BorderStroke(
            width = DesignTokens.Border.hairline,
            color = resolvedBorder
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = resolvedBg,
            contentColor = resolvedContent,
            disabledContainerColor = ObsidianVoid,
            disabledContentColor = DimSlate
        ),
        contentPadding = if (compact) {
            PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        } else {
            PaddingValues(horizontal = 18.dp, vertical = 11.dp)
        },
        modifier = modifier.heightIn(
            min = if (compact) DesignTokens.Size.compactButtonHeight else DesignTokens.Size.buttonHeight
        )
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(DesignTokens.Size.iconSm)
            )
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                modifier = Modifier.size(DesignTokens.Size.iconXs)
            )
        }
    }
}

/**
 * Secondary Neutral Capsule Button (`rounded-full`, background `#262626` or `#1C1C1E`, text `#FFFFFF`, no shadow).
 */
@Composable
fun CleanSecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    compact: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(DesignTokens.Radius.pill),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ObsidianSurfaceElevated,
            contentColor = PureWhite,
            disabledContainerColor = ObsidianSecondaryButton,
            disabledContentColor = DimSlate
        ),
        contentPadding = if (compact) {
            PaddingValues(horizontal = 16.dp, vertical = 8.dp)
        } else {
            PaddingValues(horizontal = 20.dp, vertical = 10.dp)
        },
        modifier = modifier.heightIn(
            min = if (compact) DesignTokens.Size.compactButtonHeight else DesignTokens.Size.buttonHeight
        )
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(DesignTokens.Size.iconSm)
            )
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pure Black OLED Input Field:
 * - Background `#0A0A0A` / `#000000`
 * - Border `1.dp solid #262626` (`ObsidianOutlineStrong`)
 * - Rounded-xl (`12.dp`)
 * - Text `#FFFFFF`, Placeholder `#6B7280` (`DimSlate`)
 * - Focus border `#22C55E` (`SignalEmerald`) without heavy glow ring
 */
@Composable
fun CleanTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        placeholder = placeholder?.let {
            { Text(it, style = MaterialTheme.typography.bodyMedium, color = DimSlate) }
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = RoundedCornerShape(DesignTokens.Radius.md),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = SignalEmerald,
            unfocusedBorderColor = ObsidianOutlineStrong,
            focusedContainerColor = ObsidianInputBg,
            unfocusedContainerColor = ObsidianVoid,
            focusedTextColor = PureWhite,
            unfocusedTextColor = PureWhite,
            focusedLabelColor = EmeraldHighlight,
            unfocusedLabelColor = SoftSlate,
            cursorColor = EmeraldHighlight
        ),
        modifier = modifier.fillMaxWidth()
    )
}
