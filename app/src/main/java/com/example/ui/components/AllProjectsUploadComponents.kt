package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ProjectEntity
import com.example.data.model.AllProjectsSyncSummary
import com.example.data.model.CategorySyncCount
import com.example.data.model.DriveCompressionMode
import com.example.data.model.PhotoCategory
import com.example.data.model.UploadProgressState
import com.example.service.ProjectFolderNameFormatter
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralBorder
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.DimSlate
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SoftSlate

private const val UPLOAD_ALL_INFO_TITLE = "Upload Semua Proyek"
private const val UPLOAD_ALL_INFO_DESC =
    "Mengunggah semua proyek secara otomatis ke folder tanggal hari ini di Google Drive beserta subfolder Before, Pengerjaan, After, dan Berita Acara (BA). Foto kategori Umum juga ikut diunggah jika ada."

private const val UPLOAD_PER_PROJECT_INFO_TITLE = "Upload Per Proyek"
private const val UPLOAD_PER_PROJECT_INFO_DESC =
    "Pilih proyek tertentu untuk diunggah secara terpisah ke folder tanggal hari ini beserta subfolder Before, Pengerjaan, After, dan BA."

private const val CAPTURE_COMPRESSION_INFO_TITLE = "Kompresi Langsung"
private const val CAPTURE_COMPRESSION_INFO_DESC =
    "Saat aktif, foto langsung disimpan dalam ukuran terkompresi (Standar atau HD) saat dipotret sehingga upload ke Google Drive lebih cepat tanpa kompresi ulang.\n\nSaat nonaktif, foto disimpan ukuran penuh dan baru dikompresi saat upload."

/**
 * Pure Black OLED Minimalist multi-project sync card for DriveSettingsSheet.
 * Faithfully matches the reference image:
 * - Header "Upload Semua Proyek" with right-aligned `#8E8E93` (ⓘ) button
 * - Emerald status pills `[2 Proyek]` `[13/13 Foto]`
 * - Symmetrical 4-column category grid (`Before`, `Kerja`, `After`, `BA`) with white 13sp medium label & 15sp semibold emerald ratio
 * - Emerald check icon + "Semua proyek terupload"
 * - Full-width capsule "Buka Drive" button (`#000000` bg, `1dp solid #1E5631` border, `#34D399` text)
 */
@Composable
fun AllProjectsUploadCard(
    summary: AllProjectsSyncSummary,
    uploadProgress: UploadProgressState,
    onUploadAllProjects: () -> Unit,
    onCancelUpload: () -> Unit,
    onOpenDriveLink: (String) -> Unit,
    fallbackDriveLink: String? = null,
    modifier: Modifier = Modifier
) {
    val pillAccent = if (summary.totalPhotos == 0 && !uploadProgress.isUploading) {
        SoftSlate
    } else {
        EmeraldHighlight
    }

    val umumCount = summary.categoryCounts.firstOrNull { it.category == PhotoCategory.UMUM }
    val infoMessage = if (umumCount != null && umumCount.totalCount > 0) {
        "$UPLOAD_ALL_INFO_DESC\n\nTerdapat ${umumCount.totalCount} foto kategori Umum (${umumCount.pendingCount} belum terupload)."
    } else {
        UPLOAD_ALL_INFO_DESC
    }

    CleanSectionCard(
        modifier = modifier,
        verticalSpacing = DesignTokens.Spacing.md
    ) {
        // Header with info trigger
        CleanSectionHeader(
            title = stringResource(R.string.upload_all_projects_title),
            infoTitle = UPLOAD_ALL_INFO_TITLE,
            infoDescription = infoMessage
        )

        // Compact summary pills: [2 Proyek] [13/13 Foto]
        Row(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CleanStatusPill(
                text = "${summary.totalProjects} Proyek",
                accentColor = pillAccent
            )
            CleanStatusPill(
                text = "${summary.uploadedPhotos}/${summary.totalPhotos} Foto",
                accentColor = pillAccent
            )
        }

        // 4-Category Breakdown Grid (Before | Kerja | After | BA)
        val workCounts = PhotoCategory.workCategories.map { cat ->
            summary.categoryCounts.firstOrNull { it.category == cat }
                ?: CategorySyncCount(category = cat, totalCount = 0, uploadedCount = 0)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
        ) {
            workCounts.forEach { catCount ->
                CategorySyncMiniTile(
                    item = catCount,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Live Upload Progress Block
        AnimatedVisibility(visible = uploadProgress.isUploading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(DesignTokens.Radius.md))
                    .background(ObsidianVoid)
                    .border(
                        DesignTokens.Border.hairline,
                        EmeraldBorder,
                        RoundedCornerShape(DesignTokens.Radius.md)
                    )
                    .padding(DesignTokens.Spacing.md),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                if (uploadProgress.currentProjectName.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (uploadProgress.totalProjectsCount > 1) {
                                "${uploadProgress.currentProjectIndex}/${uploadProgress.totalProjectsCount} · ${uploadProgress.currentProjectName}"
                            } else {
                                uploadProgress.currentProjectName
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (uploadProgress.currentCategoryName.isNotBlank()) {
                            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
                            CleanStatusPill(
                                text = uploadProgress.currentCategoryName,
                                accentColor = EmeraldHighlight
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${uploadProgress.stageLabel.ifBlank { "Mengunggah..." }} (${(uploadProgress.completedCount + 1).coerceAtMost(uploadProgress.totalCount.coerceAtLeast(1))}/${uploadProgress.totalCount})",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                    Text(
                        text = "${(uploadProgress.currentFileProgress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldHighlight
                    )
                }

                val overallProgress = if (uploadProgress.totalCount > 0) {
                    ((uploadProgress.completedCount + uploadProgress.currentFileProgress.coerceIn(0f, 1f)) /
                        uploadProgress.totalCount.toFloat()).coerceIn(0f, 1f)
                } else {
                    uploadProgress.currentFileProgress.coerceIn(0f, 1f)
                }

                LinearProgressIndicator(
                    progress = { overallProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill)),
                    color = SignalEmerald,
                    trackColor = ObsidianOutline
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uploadProgress.currentFileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!uploadProgress.sizeSummary.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
                        Text(
                            text = uploadProgress.sizeSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldHighlight
                        )
                    }
                }
            }
        }

        // Error status line (only when idle & present)
        if (!uploadProgress.isUploading && !uploadProgress.lastError.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = AlertCoral,
                    modifier = Modifier.size(DesignTokens.Size.iconSm)
                )
                Text(
                    text = uploadProgress.lastError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = AlertCoral,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Status & Primary Action
        when {
            uploadProgress.isUploading -> {
                CleanOutlinedPillButton(
                    text = "Batalkan Upload",
                    onClick = onCancelUpload,
                    accentColor = AlertCoral,
                    leadingIcon = Icons.Default.StopCircle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cancel_all_projects_upload_button")
                )
            }

            summary.pendingPhotos > 0 -> {
                CleanPrimaryPillButton(
                    text = "Upload Semua (${summary.pendingPhotos} Foto)",
                    onClick = onUploadAllProjects,
                    leadingIcon = Icons.Default.CloudUpload,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drive_sheet_upload_all_projects_button")
                )
            }

            summary.isAllUploaded -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = SignalEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.upload_all_projects_done),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = EmeraldHighlight
                    )
                }

                val rootLink = uploadProgress.rootFolderLink
                    ?: uploadProgress.lastUploadedLink
                    ?: fallbackDriveLink
                    ?: "https://drive.google.com/drive/my-drive"
                CleanPrimaryPillButton(
                    text = "Buka Drive",
                    onClick = { onOpenDriveLink(rootLink) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("drive_sheet_open_root_folder_button")
                )
            }

            else -> {
                Text(
                    text = "Belum ada foto",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlate
                )
            }
        }
    }
}

/**
 * Symmetrical stat grid box:
 * - `1.dp solid #1F1F1F` border (`ObsidianOutline`)
 * - `rounded-xl` (`12.dp`)
 * - `#000000` background (`ObsidianVoid`)
 * - Centered white category label (`13.sp` Medium) on top
 * - Centered emerald ratio (`15.sp` SemiBold `#34D399`) on bottom
 */
@Composable
private fun CategorySyncMiniTile(
    item: CategorySyncCount,
    modifier: Modifier = Modifier
) {
    val shortLabel = when (item.category) {
        PhotoCategory.BEFORE -> "Before"
        PhotoCategory.PENGERJAAN -> "Kerja"
        PhotoCategory.AFTER -> "After"
        PhotoCategory.BERITA_ACARA -> "BA"
        PhotoCategory.UMUM -> "Umum"
    }
    val countColor = if (item.totalCount > 0) EmeraldHighlight else DimSlate

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(ObsidianVoid)
            .border(
                width = DesignTokens.Border.hairline,
                color = ObsidianOutline,
                shape = RoundedCornerShape(DesignTokens.Radius.md)
            )
            .padding(horizontal = DesignTokens.Spacing.xs, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = shortLabel,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            ),
            color = PureWhite,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
        Text(
            text = "${item.uploadedCount}/${item.totalCount}",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = countColor,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/**
 * Compact single-row Upload All Projects bar for ProjectGalleryScreen and ProjectManagerSheet.
 */
@Composable
fun CompactAllProjectsUploadBar(
    summary: AllProjectsSyncSummary,
    uploadProgress: UploadProgressState,
    onUploadAllProjects: () -> Unit,
    onCancelUpload: () -> Unit,
    buttonTestTag: String = "compact_upload_all_projects_button",
    modifier: Modifier = Modifier
) {
    val statusColor = if (summary.totalPhotos > 0 || uploadProgress.isUploading) {
        EmeraldHighlight
    } else {
        SoftSlate
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            Icon(
                imageVector = when {
                    uploadProgress.isUploading -> Icons.Default.CloudSync
                    summary.isAllUploaded -> Icons.Default.CloudDone
                    else -> Icons.Default.CloudUpload
                },
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(DesignTokens.Size.iconSm)
            )
            Text(
                text = "Semua Proyek",
                style = MaterialTheme.typography.titleSmall,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            CleanStatusPill(
                text = "${summary.uploadedPhotos}/${summary.totalPhotos}",
                accentColor = statusColor
            )
            CompactInfoTrigger(
                title = UPLOAD_ALL_INFO_TITLE,
                description = UPLOAD_ALL_INFO_DESC
            )
        }

        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))

        if (uploadProgress.isUploading) {
            CleanOutlinedPillButton(
                text = stringResource(R.string.upload_cancel),
                onClick = onCancelUpload,
                accentColor = AlertCoral,
                compact = true,
                modifier = Modifier.testTag("${buttonTestTag}_cancel")
            )
        } else if (summary.pendingPhotos > 0) {
            CleanPrimaryPillButton(
                text = "Upload (${summary.pendingPhotos})",
                onClick = onUploadAllProjects,
                compact = true,
                modifier = Modifier.testTag(buttonTestTag)
            )
        } else {
            CleanStatusPill(
                text = if (summary.totalPhotos > 0) "Terupload" else "Kosong",
                accentColor = if (summary.totalPhotos > 0) EmeraldHighlight else SoftSlate,
                modifier = Modifier.testTag(buttonTestTag)
            )
        }
    }
}

/**
 * Clean dismissible quick prompt shown on CameraScreen right after connecting Google Drive.
 */
@Composable
fun DriveConnectedQuickUploadBanner(
    connectedEmail: String,
    summary: AllProjectsSyncSummary,
    onUploadAllProjects: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(ObsidianVoid)
            .border(
                DesignTokens.Border.hairline,
                EmeraldBorder,
                RoundedCornerShape(DesignTokens.Radius.md)
            )
            .padding(DesignTokens.Spacing.md)
            .testTag("drive_connected_upload_all_banner"),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CloudDone,
                contentDescription = null,
                tint = EmeraldHighlight,
                modifier = Modifier.size(DesignTokens.Size.iconMd)
            )
            Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Google Drive Terhubung",
                    style = MaterialTheme.typography.titleSmall,
                    color = EmeraldHighlight,
                    maxLines = 1
                )
                Text(
                    text = buildString {
                        append("${summary.pendingPhotos} foto · ${summary.projectsWithPending} proyek")
                        if (connectedEmail.isNotBlank()) append(" · $connectedEmail")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            CompactInfoTrigger(
                title = UPLOAD_ALL_INFO_TITLE,
                description = UPLOAD_ALL_INFO_DESC
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Tutup",
                    tint = SoftSlate,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        CleanPrimaryPillButton(
            text = "Upload Semua (${summary.pendingPhotos} Foto)",
            onClick = onUploadAllProjects,
            leadingIcon = Icons.Default.CloudUpload,
            compact = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("camera_quick_upload_all_projects_button")
        )
    }
}

/**
 * Clean per-project upload list card for DriveSettingsSheet without nested border clutter.
 */
@Composable
fun PerProjectUploadSection(
    projects: List<ProjectEntity>,
    summary: AllProjectsSyncSummary,
    uploadProgress: UploadProgressState,
    onUploadProject: (Long) -> Unit,
    onOpenDriveLink: (String) -> Unit,
    onEditProject: ((ProjectEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (projects.isEmpty()) return

    CleanSectionCard(
        modifier = modifier,
        verticalSpacing = DesignTokens.Spacing.sm
    ) {
        CleanSectionHeader(
            title = stringResource(R.string.upload_per_project_title),
            infoTitle = UPLOAD_PER_PROJECT_INFO_TITLE,
            infoDescription = UPLOAD_PER_PROJECT_INFO_DESC
        )

        projects.forEachIndexed { index, project ->
            if (index > 0) {
                CleanHairlineDivider()
            }

            val projectSync = summary.projectSummaries[project.id]
            val totalPhotos = projectSync?.totalPhotos ?: 0
            val uploadedPhotos = projectSync?.uploadedPhotos ?: 0
            val pendingPhotos = projectSync?.pendingPhotos ?: 0
            val isFullyUploaded = projectSync?.isFullyUploaded == true
            val canEdit = ProjectFolderNameFormatter.canEditProjectName(project, uploadedPhotos)
            val isThisProjectUploading = uploadProgress.isUploading &&
                (uploadProgress.currentProjectId == project.id || uploadProgress.currentProjectName == project.name)

            val beforeC = projectSync?.categoryCounts?.get(PhotoCategory.BEFORE)?.totalCount ?: 0
            val kerjaC = projectSync?.categoryCounts?.get(PhotoCategory.PENGERJAAN)?.totalCount ?: 0
            val afterC = projectSync?.categoryCounts?.get(PhotoCategory.AFTER)?.totalCount ?: 0
            val baC = projectSync?.categoryCounts?.get(PhotoCategory.BERITA_ACARA)?.totalCount ?: 0

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = DesignTokens.Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (totalPhotos > 0) {
                            "B:$beforeC · P:$kerjaC · A:$afterC · BA:$baC ($uploadedPhotos/$totalPhotos)"
                        } else {
                            "Kosong"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFullyUploaded) EmeraldHighlight else SoftSlate,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (canEdit && !isThisProjectUploading && onEditProject != null) {
                    IconButton(
                        onClick = { onEditProject(project) },
                        enabled = !uploadProgress.isUploading,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("drive_sheet_edit_project_${project.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = stringResource(R.string.cd_edit_project_name),
                            tint = SoftSlate,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                when {
                    isThisProjectUploading -> {
                        CleanStatusPill(
                            text = "Mengunggah...",
                            accentColor = EmeraldHighlight
                        )
                    }

                    pendingPhotos > 0 -> {
                        CleanPrimaryPillButton(
                            text = "Upload ($pendingPhotos)",
                            onClick = { onUploadProject(project.id) },
                            enabled = !uploadProgress.isUploading,
                            compact = true,
                            modifier = Modifier.testTag("drive_sheet_upload_project_${project.id}")
                        )
                    }

                    isFullyUploaded -> {
                        val folderLink = project.driveFolderLink
                        if (!folderLink.isNullOrBlank()) {
                            CleanOutlinedPillButton(
                                text = "Drive",
                                onClick = { onOpenDriveLink(folderLink) },
                                accentColor = EmeraldHighlight,
                                compact = true,
                                modifier = Modifier.testTag("drive_sheet_open_project_${project.id}")
                            )
                        } else {
                            CleanStatusPill(
                                text = "Terupload",
                                accentColor = EmeraldHighlight
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.labelSmall,
                            color = DimSlate,
                            modifier = Modifier.padding(horizontal = DesignTokens.Spacing.sm)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Minimalist Pure Black OLED ON/OFF camera capture compression pill placed cleanly above the shutter row.
 */
@Composable
fun CaptureCompressionShutterToggle(
    enabled: Boolean,
    compressionMode: DriveCompressionMode,
    onToggle: () -> Unit,
    onCycleMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DesignTokens.Spacing.lg),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                .background(ObsidianVoid)
                .border(
                    width = DesignTokens.Border.hairline,
                    color = if (enabled) EmeraldBorder else ObsidianOutline,
                    shape = RoundedCornerShape(DesignTokens.Radius.pill)
                )
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("camera_capture_compression_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Compress,
                    contentDescription = stringResource(R.string.capture_compression_label),
                    tint = if (enabled) EmeraldHighlight else SoftSlate,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Kompresi",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = PureWhite
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(
                            if (enabled) SignalEmeraldContainer
                            else ObsidianSurfaceElevated
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (enabled) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp
                        ),
                        color = if (enabled) EmeraldHighlight else SoftSlate
                    )
                }
            }

            if (enabled) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(ObsidianSurfaceElevated)
                        .clickable(onClick = onCycleMode)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("camera_capture_compression_mode_chip")
                ) {
                    Text(
                        text = compressionMode.displayName,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = PureWhite
                    )
                }
            }

            CompactInfoTrigger(
                title = CAPTURE_COMPRESSION_INFO_TITLE,
                description = CAPTURE_COMPRESSION_INFO_DESC,
                testTag = "camera_capture_compression_info"
            )
        }
    }
}
