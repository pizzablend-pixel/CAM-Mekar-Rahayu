package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.DriveCompressionMode
import com.example.data.model.PhotoCategory
import com.example.data.model.SyncStatus
import com.example.service.ProjectFolderNameFormatter
import com.example.service.WhatsAppShareHelper
import com.example.ui.FieldCamViewModel
import com.example.ui.components.CleanHairlineDivider
import com.example.ui.components.CleanOutlinedPillButton
import com.example.ui.components.CleanPrimaryPillButton
import com.example.ui.components.CleanSecondaryPillButton
import com.example.ui.components.CleanSectionCard
import com.example.ui.components.CleanStatusPill
import com.example.ui.components.CompactAllProjectsUploadBar
import com.example.ui.components.CompactDriveCompressionBar
import com.example.ui.components.CompactInfoTrigger
import com.example.ui.components.DriveSettingsSheet
import com.example.ui.components.EditProjectDialog
import com.example.ui.components.ProjectManagerSheet
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralBorder
import com.example.ui.theme.AlertCoralContainer
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SoftSlate
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectGalleryScreen(
    viewModel: FieldCamViewModel,
    onBack: () -> Unit,
    onLaunchExternalIntent: (Intent) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val photos by viewModel.activeProjectPhotos.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val driveAuthError by viewModel.driveAuthError.collectAsStateWithLifecycle()
    val isAuthenticatingDrive by viewModel.isAuthenticatingDrive.collectAsStateWithLifecycle()
    val folderVerificationState by viewModel.folderVerificationState.collectAsStateWithLifecycle()
    val allProjectsSummary by viewModel.allProjectsSyncSummary.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf<PhotoCategory?>(null) }
    var previewPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var showProjectSheet by remember { mutableStateOf(false) }
    var showDriveSheet by remember { mutableStateOf(false) }
    var showEditActiveProjectDialog by remember { mutableStateOf(false) }

    val filteredPhotos = remember(photos, selectedTab) {
        if (selectedTab == null) photos
        else photos.filter { it.category == selectedTab!!.name }
    }

    val uploadedCount = remember(photos) {
        photos.count { it.syncStatus == SyncStatus.UPLOADED.name }
    }
    val pendingCount = photos.size - uploadedCount
    val canEditActiveProject = activeProject?.let { proj ->
        ProjectFolderNameFormatter.canEditProjectName(proj, uploadedCount) && !uploadProgress.isUploading
    } ?: false

    Scaffold(
        containerColor = ObsidianVoid,
        topBar = {
            Column(modifier = Modifier.background(ObsidianVoid)) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ObsidianVoid,
                        titleContentColor = PureWhite
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("gallery_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali ke Kamera",
                                tint = PureWhite
                            )
                        }
                    },
                    title = {
                        Column(
                            modifier = Modifier.clickable { showProjectSheet = true }
                        ) {
                            Text(
                                text = activeProject?.name ?: "Galeri Proyek",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${photos.size} foto")
                                    if (photos.isNotEmpty()) {
                                        append(" · $uploadedCount/${photos.size} Drive")
                                    }
                                    activeProject?.spkNumber?.takeIf { it.isNotBlank() }?.let {
                                        append(" · $it")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (photos.isNotEmpty() && uploadedCount == photos.size) EmeraldHighlight else SoftSlate,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (canEditActiveProject) {
                            IconButton(
                                onClick = { showEditActiveProjectDialog = true },
                                modifier = Modifier.testTag("gallery_edit_project_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit Nama Proyek",
                                    tint = SoftSlate
                                )
                            }
                        }
                        IconButton(
                            onClick = { showProjectSheet = true },
                            modifier = Modifier.testTag("gallery_switch_project_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Ganti Proyek",
                                tint = PureWhite
                            )
                        }
                        IconButton(
                            onClick = { showDriveSheet = true },
                            modifier = Modifier.testTag("gallery_drive_config_button")
                        ) {
                            Icon(
                                imageVector = if (settings.isDriveConnected) Icons.Outlined.Cloud else Icons.Outlined.CloudOff,
                                contentDescription = "Pengaturan Drive",
                                tint = if (settings.isDriveConnected) EmeraldHighlight else SoftSlate
                            )
                        }
                    }
                )
                CleanHairlineDivider()
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            // LIVE UPLOAD PROGRESS OR RESULT BANNER
            if (uploadProgress.isUploading) {
                CleanSectionCard(
                    borderColor = EmeraldBorder,
                    contentPadding = PaddingValues(DesignTokens.Spacing.md),
                    verticalSpacing = DesignTokens.Spacing.xs,
                    modifier = Modifier.padding(
                        horizontal = DesignTokens.Spacing.lg,
                        vertical = DesignTokens.Spacing.sm
                    )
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
                            color = EmeraldHighlight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                        Text(
                            text = "${(uploadProgress.currentFileProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                        Text(
                            text = "Batal",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = AlertCoral,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.cancelActiveUpload() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("gallery_cancel_upload_button")
                        )
                    }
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
                            Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                            Text(
                                text = uploadProgress.sizeSummary.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldHighlight
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { uploadProgress.currentFileProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(DesignTokens.Radius.pill)),
                        color = SignalEmerald,
                        trackColor = ObsidianOutline
                    )
                }
            } else if (!uploadProgress.lastMessage.isNullOrBlank() || !uploadProgress.lastError.isNullOrBlank()) {
                val isError = !uploadProgress.lastError.isNullOrBlank()
                val accent = if (isError) AlertCoral else EmeraldHighlight
                val borderCol = if (isError) AlertCoralBorder else EmeraldBorder
                CleanSectionCard(
                    borderColor = borderCol,
                    contentPadding = PaddingValues(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.sm),
                    verticalSpacing = DesignTokens.Spacing.xxs,
                    modifier = Modifier.padding(
                        horizontal = DesignTokens.Spacing.lg,
                        vertical = DesignTokens.Spacing.sm
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Default.ErrorOutline else Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(DesignTokens.Size.iconMd)
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isError) "Upload Gagal" else "Upload Berhasil",
                                style = MaterialTheme.typography.labelLarge,
                                color = accent
                            )
                            Text(
                                text = uploadProgress.lastError ?: uploadProgress.lastMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSlate,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!isError && !uploadProgress.lastUploadedLink.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
                            CleanStatusPill(
                                text = "Buka",
                                accentColor = EmeraldHighlight,
                                modifier = Modifier
                                    .clickable {
                                        val link = uploadProgress.lastUploadedLink ?: return@clickable
                                        onLaunchExternalIntent(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
                                    }
                                    .testTag("gallery_open_uploaded_drive_button")
                            )
                        }
                        IconButton(
                            onClick = { viewModel.clearUploadSummary() },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Tutup",
                                tint = SoftSlate,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (!uploadProgress.warningMessage.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = AlertCoral,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = uploadProgress.warningMessage.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = AlertCoral
                            )
                        }
                    }
                }
            }

            // UNIFIED PURE BLACK OLED ACTION PANEL
            CleanSectionCard(
                cornerRadius = DesignTokens.Radius.lg,
                contentPadding = PaddingValues(DesignTokens.Spacing.lg),
                verticalSpacing = DesignTokens.Spacing.md,
                modifier = Modifier.padding(
                    horizontal = DesignTokens.Spacing.lg,
                    vertical = DesignTokens.Spacing.sm
                )
            ) {
                CompactDriveCompressionBar(
                    selectedMode = settings.driveCompressionMode,
                    enabled = !uploadProgress.isUploading,
                    onModeSelected = { mode -> viewModel.setDriveCompressionMode(mode) }
                )

                if (settings.isDriveConnected) {
                    CleanHairlineDivider()
                    CompactAllProjectsUploadBar(
                        summary = allProjectsSummary,
                        uploadProgress = uploadProgress,
                        onUploadAllProjects = { viewModel.uploadAllProjectsToDrive() },
                        onCancelUpload = { viewModel.cancelActiveUpload() },
                        buttonTestTag = "gallery_upload_all_projects_button"
                    )
                }

                CleanHairlineDivider()

                // Primary Actions Row: Upload Proyek | WA Semua
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                ) {
                    CleanPrimaryPillButton(
                        text = if (pendingCount > 0) "Upload ($pendingCount)" else "Di Drive",
                        onClick = {
                            if (settings.isDriveConnected) {
                                viewModel.uploadAllProjectPhotos()
                            } else {
                                showDriveSheet = true
                            }
                        },
                        enabled = photos.isNotEmpty() && !uploadProgress.isUploading,
                        leadingIcon = Icons.Default.CloudUpload,
                        compact = true,
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("upload_all_drive_button")
                    )

                    CleanSecondaryPillButton(
                        text = "WA Semua",
                        onClick = {
                            WhatsAppShareHelper.shareMultiplePhotos(
                                context = context,
                                photos = photos,
                                project = activeProject,
                                categoryFilter = null
                            )
                        },
                        enabled = photos.isNotEmpty(),
                        leadingIcon = Icons.Default.Share,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_all_whatsapp_button")
                    )
                }

                // Secondary Compact Links Row: Rekap WA (+ Buka Drive if available)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CleanOutlinedPillButton(
                        text = "Rekap WA + Link",
                        onClick = {
                            WhatsAppShareHelper.shareSummaryAndDriveLinkViaWaMe(
                                context = context,
                                project = activeProject,
                                photos = photos,
                                categoryFilter = selectedTab
                            )
                        },
                        enabled = photos.isNotEmpty(),
                        accentColor = PureWhite,
                        leadingIcon = Icons.Default.Link,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_summary_drive_wa_button")
                    )

                    val driveFolderLink = activeProject?.driveFolderLink
                    if (!driveFolderLink.isNullOrBlank()) {
                        CleanPrimaryPillButton(
                            text = "Buka Drive",
                            onClick = {
                                onLaunchExternalIntent(Intent(Intent.ACTION_VIEW, Uri.parse(driveFolderLink)))
                            },
                            trailingIcon = Icons.Default.OpenInNew,
                            compact = true
                        )
                    }
                }
            }

            // CATEGORY FILTER TABS (Segmented Horizontal Options)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = DesignTokens.Spacing.lg, vertical = DesignTokens.Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                CategoryTabChip(
                    label = "Semua (${photos.size})",
                    selected = selectedTab == null,
                    onClick = { selectedTab = null }
                )
                PhotoCategory.workCategories.forEach { cat ->
                    val count = photos.count { it.category == cat.name }
                    CategoryTabChip(
                        label = "${cat.displayName} ($count)",
                        selected = selectedTab == cat,
                        onClick = { selectedTab = cat }
                    )
                }
            }

            // PER-CATEGORY ACTION BAR
            if (selectedTab != null && filteredPhotos.isNotEmpty()) {
                val activeCat = selectedTab!!
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.Spacing.lg)
                        .padding(bottom = DesignTokens.Spacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                ) {
                    CleanPrimaryPillButton(
                        text = "Drive ${activeCat.displayName}",
                        onClick = {
                            if (settings.isDriveConnected) {
                                viewModel.uploadCategoryPhotos(activeCat)
                            } else {
                                showDriveSheet = true
                            }
                        },
                        enabled = !uploadProgress.isUploading,
                        leadingIcon = Icons.Default.CloudUpload,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("upload_category_drive_button")
                    )
                    CleanSecondaryPillButton(
                        text = "WA ${activeCat.displayName} (${filteredPhotos.size})",
                        onClick = {
                            WhatsAppShareHelper.shareMultiplePhotos(
                                context = context,
                                photos = filteredPhotos,
                                project = activeProject,
                                categoryFilter = activeCat
                            )
                        },
                        leadingIcon = Icons.Default.Share,
                        compact = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_category_wa_button")
                    )
                }
            }

            // PHOTO GRID OR CLEAN EMPTY STATE
            if (filteredPhotos.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(DesignTokens.Spacing.xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PhotoCamera,
                        contentDescription = null,
                        tint = SoftSlate,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.md))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                    ) {
                        Text(
                            text = if (selectedTab == null) "Belum Ada Foto"
                            else "Belum Ada Foto ${selectedTab!!.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        CompactInfoTrigger(
                            title = "Galeri Proyek",
                            description = "Kembali ke layar kamera untuk memotret dokumentasi lapangan. Timestamp, kompas, dan peta lokasi akan ditanamkan secara otomatis."
                        )
                    }
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.lg))
                    CleanPrimaryPillButton(
                        text = "Ambil Foto",
                        onClick = onBack,
                        leadingIcon = Icons.Default.PhotoCamera
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    contentPadding = PaddingValues(
                        horizontal = DesignTokens.Spacing.lg,
                        vertical = DesignTokens.Spacing.xs
                    ),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredPhotos, key = { it.id }) { photo ->
                        PhotoGridTile(
                            photo = photo,
                            onClick = { previewPhoto = photo }
                        )
                    }
                }
            }
        }
    }

    // FULLSCREEN PHOTO DETAIL PREVIEW
    previewPhoto?.let { selected ->
        val latestPhoto = photos.firstOrNull { it.id == selected.id } ?: selected
        PhotoDetailPreviewDialog(
            photo = latestPhoto,
            project = activeProject,
            isDriveConnected = settings.isDriveConnected,
            compressionMode = settings.driveCompressionMode,
            onDismiss = { previewPhoto = null },
            onMoveCategory = { newCat ->
                viewModel.movePhotoCategory(latestPhoto, newCat)
            },
            onUploadDrive = {
                val webLink = latestPhoto.driveWebLink
                if (latestPhoto.syncStatus == SyncStatus.UPLOADED.name && !webLink.isNullOrBlank()) {
                    onLaunchExternalIntent(Intent(Intent.ACTION_VIEW, Uri.parse(webLink)))
                } else if (settings.isDriveConnected) {
                    viewModel.uploadSinglePhoto(latestPhoto)
                } else {
                    previewPhoto = null
                    showDriveSheet = true
                }
            },
            onShareWhatsApp = {
                WhatsAppShareHelper.shareSinglePhoto(context, latestPhoto, activeProject)
            },
            onDelete = {
                viewModel.deletePhoto(latestPhoto)
                previewPhoto = null
            }
        )
    }

    if (showEditActiveProjectDialog) {
        activeProject?.let { currentProject ->
            EditProjectDialog(
                project = currentProject,
                onDismiss = { showEditActiveProjectDialog = false },
                onSave = { name, loc, spk, notes ->
                    viewModel.updateUnsentProject(currentProject.id, name, loc, spk, notes)
                }
            )
        }
    }

    if (showProjectSheet) {
        ProjectManagerSheet(
            projects = projects,
            activeProjectId = activeProject?.id ?: settings.activeProjectId,
            isDriveConnected = settings.isDriveConnected,
            allProjectsSummary = allProjectsSummary,
            uploadProgress = uploadProgress,
            onDismiss = { showProjectSheet = false },
            onSelectProject = { viewModel.selectProject(it) },
            onCreateProject = { name, loc, spk, notes ->
                viewModel.createProject(name, loc, spk, notes)
            },
            onEditProject = { projectId, name, loc, spk, notes ->
                viewModel.updateUnsentProject(projectId, name, loc, spk, notes)
            },
            onDeleteProject = { viewModel.deleteProject(it) },
            onUploadAllProjects = { viewModel.uploadAllProjectsToDrive() },
            onUploadProject = { projectId -> viewModel.uploadProjectToDrive(projectId) },
            onCancelUpload = { viewModel.cancelActiveUpload() },
            onOpenDriveLink = { link ->
                onLaunchExternalIntent(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
            }
        )
    }

    if (showDriveSheet) {
        DriveSettingsSheet(
            settings = settings,
            isAuthenticating = isAuthenticatingDrive,
            authError = driveAuthError,
            folderVerificationState = folderVerificationState,
            projects = projects,
            allProjectsSummary = allProjectsSummary,
            uploadProgress = uploadProgress,
            onDismiss = { showDriveSheet = false },
            onSaveConfig = { clientId, rootFolder ->
                viewModel.saveDriveConfig(clientId, rootFolder)
            },
            onSelectCompressionMode = { mode ->
                viewModel.setDriveCompressionMode(mode)
            },
            onStartOAuthLogin = { clientId, rootFolder ->
                viewModel.startGoogleDriveOAuth(
                    clientIdInput = clientId,
                    rootFolderIdInput = rootFolder,
                    launchBrowser = onLaunchExternalIntent
                )
            },
            onConnectManualToken = { token ->
                viewModel.connectDriveWithManualToken(token)
            },
            onDisconnect = { viewModel.disconnectGoogleDrive() },
            onVerifyCentralFolder = { viewModel.verifyCentralFolderAccess() },
            onBuildTeamConfigCode = { clientId, rootFolder ->
                viewModel.buildShareableTeamConfigCode(clientId, rootFolder)
            },
            onApplyTeamConfigCode = { code ->
                viewModel.applyTeamConfigCode(code)
            },
            onLaunchShareIntent = onLaunchExternalIntent,
            onUploadAllProjects = { viewModel.uploadAllProjectsToDrive() },
            onUploadProject = { projectId -> viewModel.uploadProjectToDrive(projectId) },
            onEditProject = { projectId, name, loc, spk, notes ->
                viewModel.updateUnsentProject(projectId, name, loc, spk, notes)
            },
            onCancelUpload = { viewModel.cancelActiveUpload() },
            onOpenDriveLink = { link ->
                onLaunchExternalIntent(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
            }
        )
    }
}

@Composable
private fun CategoryTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(DesignTokens.Radius.pill))
            .background(if (selected) ObsidianSurfaceElevated else ObsidianVoid)
            .border(
                DesignTokens.Border.hairline,
                if (selected) ObsidianSurfaceElevated else ObsidianOutline,
                RoundedCornerShape(DesignTokens.Radius.pill)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
            ),
            color = if (selected) PureWhite else SoftSlate
        )
    }
}

@Composable
private fun PhotoGridTile(
    photo: PhotoEntity,
    onClick: () -> Unit
) {
    val category = PhotoCategory.fromKey(photo.category)
    val syncStatus = SyncStatus.fromKey(photo.syncStatus)

    Box(
        modifier = Modifier
            .aspectRatio(0.85f)
            .clip(RoundedCornerShape(DesignTokens.Radius.md))
            .background(ObsidianVoid)
            .border(DesignTokens.Border.hairline, ObsidianOutline, RoundedCornerShape(DesignTokens.Radius.md))
            .clickable(onClick = onClick)
            .testTag("gallery_photo_tile_${photo.id}")
    ) {
        AsyncImage(
            model = File(photo.filePath),
            contentDescription = photo.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Minimal category pill top-left
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(5.dp)
                .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                .background(ObsidianVoid.copy(alpha = 0.85f))
                .border(DesignTokens.Border.hairline, ObsidianOutline, RoundedCornerShape(DesignTokens.Radius.pill))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
            Text(
                text = category.displayName,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp
                ),
                color = EmeraldHighlight
            )
        }

        // Clean sync indicator top-right
        when (syncStatus) {
            SyncStatus.UPLOADED -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(SignalEmeraldContainer)
                        .border(DesignTokens.Border.hairline, EmeraldBorder, RoundedCornerShape(DesignTokens.Radius.pill))
                        .padding(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDone,
                        contentDescription = "Terkirim ke Google Drive",
                        tint = EmeraldHighlight,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            SyncStatus.UPLOADING -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(SignalEmeraldContainer)
                        .padding(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudSync,
                        contentDescription = "Sedang mengunggah",
                        tint = EmeraldHighlight,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            SyncStatus.FAILED -> {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(AlertCoralContainer)
                        .border(DesignTokens.Border.hairline, AlertCoralBorder, RoundedCornerShape(DesignTokens.Radius.pill))
                        .padding(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = "Upload Gagal",
                        tint = AlertCoral,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
            SyncStatus.NOT_UPLOADED -> Unit
        }

        // Subtle timestamp footer
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(ObsidianVoid.copy(alpha = 0.82f))
                .padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Text(
                text = photo.formattedDateTime.take(17),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PhotoDetailPreviewDialog(
    photo: PhotoEntity,
    project: ProjectEntity?,
    isDriveConnected: Boolean,
    compressionMode: DriveCompressionMode,
    onDismiss: () -> Unit,
    onMoveCategory: (PhotoCategory) -> Unit,
    onUploadDrive: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onDelete: () -> Unit
) {
    val currentCategory = PhotoCategory.fromKey(photo.category)
    val syncStatus = SyncStatus.fromKey(photo.syncStatus)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianVoid)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Preview Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DesignTokens.Spacing.sm, vertical = DesignTokens.Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Tutup Preview",
                        tint = PureWhite
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = photo.fileName,
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (syncStatus) {
                            SyncStatus.UPLOADED -> "Terupload di Drive"
                            SyncStatus.UPLOADING -> "Mengunggah..."
                            SyncStatus.FAILED -> "Upload gagal"
                            SyncStatus.NOT_UPLOADED -> "Lokal"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = when (syncStatus) {
                            SyncStatus.UPLOADED -> EmeraldHighlight
                            SyncStatus.FAILED -> AlertCoral
                            SyncStatus.UPLOADING -> EmeraldHighlight
                            SyncStatus.NOT_UPLOADED -> SoftSlate
                        }
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AlertCoralContainer)
                        .border(DesignTokens.Border.hairline, AlertCoralBorder, CircleShape)
                        .testTag("detail_delete_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus Foto",
                        tint = AlertCoral,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            CleanHairlineDivider()

            // Fullscreen Photo
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = File(photo.filePath),
                    contentDescription = photo.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }

            CleanHairlineDivider()

            // Clean Metadata & Actions Panel (Pure Black OLED)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianVoid)
                    .verticalScroll(rememberScrollState())
                    .padding(DesignTokens.Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = photo.formattedDateTime,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldHighlight
                    )
                    Text(
                        text = "${photo.azimuth}° ${photo.cardinalDirection}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftSlate
                    )
                }
                if (photo.address.isNotBlank()) {
                    Text(
                        text = photo.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSlate
                    )
                }

                // Category switcher
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Pindah Kategori",
                        tint = SoftSlate,
                        modifier = Modifier.size(16.dp)
                    )
                    PhotoCategory.workCategories.forEach { cat ->
                        val isSelected = currentCategory == cat
                        FilterChip(
                            selected = isSelected,
                            onClick = { onMoveCategory(cat) },
                            shape = RoundedCornerShape(DesignTokens.Radius.pill),
                            border = BorderStroke(
                                width = DesignTokens.Border.hairline,
                                color = if (isSelected) ObsidianSurfaceElevated else ObsidianOutline
                            ),
                            label = { Text(cat.displayName, style = MaterialTheme.typography.bodySmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ObsidianVoid,
                                labelColor = SoftSlate,
                                selectedContainerColor = ObsidianSurfaceElevated,
                                selectedLabelColor = PureWhite
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                ) {
                    if (syncStatus == SyncStatus.UPLOADED) {
                        CleanPrimaryPillButton(
                            text = "Buka Drive",
                            onClick = onUploadDrive,
                            trailingIcon = Icons.Default.OpenInNew,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_upload_drive_button")
                        )
                    } else {
                        CleanPrimaryPillButton(
                            text = if (isDriveConnected) "Upload (${compressionMode.displayName})" else "Hubungkan Drive",
                            onClick = onUploadDrive,
                            leadingIcon = Icons.Default.CloudUpload,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("detail_upload_drive_button")
                        )
                    }

                    CleanSecondaryPillButton(
                        text = "Bagikan WA",
                        onClick = onShareWhatsApp,
                        leadingIcon = Icons.Default.Share,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_share_whatsapp_button")
                    )
                }
            }
        }
    }
}
