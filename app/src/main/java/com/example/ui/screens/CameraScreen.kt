package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.PhotoEntity
import com.example.data.model.DriveCompressionMode
import com.example.data.model.GpsLockState
import com.example.data.model.PhotoCategory
import com.example.data.model.SyncStatus
import com.example.service.PhotoWatermarkBaker
import com.example.service.ProjectFolderNameFormatter
import com.example.service.WhatsAppShareHelper
import com.example.ui.FieldCamViewModel
import com.example.ui.components.CameraHudOverlayLayer
import com.example.ui.components.CaptureCompressionShutterToggle
import com.example.ui.components.CleanHairlineDivider
import com.example.ui.components.CleanOutlinedPillButton
import com.example.ui.components.CleanPrimaryPillButton
import com.example.ui.components.CleanSecondaryPillButton
import com.example.ui.components.CleanStatusPill
import com.example.ui.components.CompactInfoTrigger
import com.example.ui.components.DriveConnectedQuickUploadBanner
import com.example.ui.components.DriveSettingsSheet
import com.example.ui.components.EditProjectDialog
import com.example.ui.components.ManualAddressAndNoteDialog
import com.example.ui.components.OverlaySettingsSheet
import com.example.ui.components.ProjectManagerSheet
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AlertCoralBorder
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.ui.theme.SoftSlate
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun CameraScreen(
    viewModel: FieldCamViewModel,
    onOpenGallery: () -> Unit,
    onLaunchExternalIntent: (Intent) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val projectPhotos by viewModel.activeProjectPhotos.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val isCapturing by viewModel.isCapturing.collectAsStateWithLifecycle()
    val lastCapturedPhoto by viewModel.lastCapturedPhoto.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val driveAuthError by viewModel.driveAuthError.collectAsStateWithLifecycle()
    val isAuthenticatingDrive by viewModel.isAuthenticatingDrive.collectAsStateWithLifecycle()
    val folderVerificationState by viewModel.folderVerificationState.collectAsStateWithLifecycle()
    val allProjectsSummary by viewModel.allProjectsSyncSummary.collectAsStateWithLifecycle()
    val showDriveConnectedUploadPrompt by viewModel.showDriveConnectedUploadPrompt.collectAsStateWithLifecycle()
    val photoNote by viewModel.photoNote.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val locGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        hasLocationPermission = locGranted
        viewModel.onLocationPermissionResult(locGranted)
    }

    LaunchedEffect(Unit) {
        viewModel.onLocationPermissionResult(hasLocationPermission)
        if (!hasCameraPermission || !hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(statusBanner) {
        if (statusBanner != null) {
            delay(3500L)
            viewModel.clearStatusBanner()
        }
    }

    var useFrontCamera by remember { mutableStateOf(false) }
    var flashEnabled by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoomRatio by remember { mutableFloatStateOf(4f) }
    var cameraBindFailed by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }

    var showOverlaySheet by remember { mutableStateOf(false) }
    var showDriveSheet by remember { mutableStateOf(false) }
    var showProjectSheet by remember { mutableStateOf(false) }
    var showAddressDialog by remember { mutableStateOf(false) }
    var showEditActiveProjectDialog by remember { mutableStateOf(false) }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    LaunchedEffect(hasCameraPermission, useFrontCamera) {
        if (!hasCameraPermission) return@LaunchedEffect
        bindCameraUseCases(
            context = context,
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            imageCapture = imageCapture,
            useFrontCamera = useFrontCamera,
            onBound = { camera ->
                boundCamera = camera
                cameraBindFailed = false
                maxZoomRatio = (camera.cameraInfo.zoomState.value?.maxZoomRatio ?: 4f).coerceAtLeast(1f)
                zoomRatio = 1f
            },
            onFailed = {
                cameraBindFailed = true
                boundCamera = null
            }
        )
    }

    LaunchedEffect(flashEnabled) {
        imageCapture.flashMode = if (flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    LaunchedEffect(zoomRatio, boundCamera) {
        boundCamera?.cameraControl?.setZoomRatio(zoomRatio.coerceIn(1f, maxZoomRatio))
    }

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(140L)
            showShutterFlash = false
        }
    }

    val flashAlpha by animateFloatAsState(
        targetValue = if (showShutterFlash) 0.72f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "shutter_flash"
    )

    val categoryCounts = remember(projectPhotos) {
        PhotoCategory.workCategories.associateWith { cat ->
            projectPhotos.count { it.category == cat.name }
        }
    }

    val projectName = activeProject?.name ?: "Proyek Lapangan 01"
    val projectSpk = activeProject?.spkNumber.orEmpty()
    val effectiveNote = photoNote.ifBlank { activeProject?.notes.orEmpty() }

    fun triggerCapture() {
        if (isCapturing) return
        showShutterFlash = true

        if (hasCameraPermission && !cameraBindFailed && boundCamera != null) {
            val executor = ContextCompat.getMainExecutor(context)
            imageCapture.takePicture(
                executor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bmp = PhotoWatermarkBaker.imageProxyToBitmap(
                            imageProxy = image,
                            mirrorHorizontal = useFrontCamera
                        )
                        image.close()
                        viewModel.processCapturedBitmap(bmp)
                    }

                    override fun onError(exception: ImageCaptureException) {
                        if (settings.simulationModeEnabled) {
                            viewModel.processCapturedBitmap(PhotoWatermarkBaker.createSimulationFallbackFrame())
                        }
                    }
                }
            )
        } else if (settings.simulationModeEnabled) {
            viewModel.processCapturedBitmap(PhotoWatermarkBaker.createSimulationFallbackFrame())
        } else {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CAMERA,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // CLEAN PURE BLACK TOP CONTROL BAR
        val activeUploadedCount = projectPhotos.count { it.syncStatus == SyncStatus.UPLOADED.name }
        val canEditActiveProject = activeProject?.let { proj ->
            ProjectFolderNameFormatter.canEditProjectName(proj, activeUploadedCount) && !uploadProgress.isUploading
        } ?: false

        TopCameraControlBar(
            workModeEnabled = settings.workModeEnabled,
            projectName = projectName,
            projectSpk = projectSpk,
            canEditProject = canEditActiveProject,
            gpsLockState = telemetry.gpsLockState,
            isOffline = telemetry.isOffline,
            isDriveConnected = settings.isDriveConnected,
            isAuthenticatingDrive = isAuthenticatingDrive,
            uploadedCount = activeUploadedCount,
            onToggleWorkMode = {
                viewModel.updateOverlaySettings { it.copy(workModeEnabled = !it.workModeEnabled) }
            },
            onOpenProjects = { showProjectSheet = true },
            onEditProject = { showEditActiveProjectDialog = true },
            onOpenDrive = { showDriveSheet = true },
            onOpenOverlaySettings = { showOverlaySheet = true }
        )

        CleanHairlineDivider()

        // FULL-BLEED CAMERA VIEWFINDER + 4-CORNER HUD OVERLAYS (Zero gradient / blur overhead)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(ObsidianVoid)
                .pointerInput(maxZoomRatio) {
                    detectTransformGestures { _, _, zoomChange, _ ->
                        if (zoomChange != 1f) {
                            zoomRatio = (zoomRatio * zoomChange).coerceIn(1f, maxZoomRatio)
                        }
                    }
                }
        ) {
            if (hasCameraPermission && !cameraBindFailed) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CameraUnavailablePlaceholder(
                    permissionGranted = hasCameraPermission,
                    simulationEnabled = settings.simulationModeEnabled,
                    onRequestPermission = {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.CAMERA,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onEnableSimulation = {
                        viewModel.updateOverlaySettings { it.copy(simulationModeEnabled = true) }
                    }
                )
            }

            // LIVE 4-CORNER OVERLAYS
            CameraHudOverlayLayer(
                settings = settings,
                telemetry = telemetry,
                projectName = projectName,
                projectSpk = projectSpk,
                projectNote = effectiveNote,
                selectedCategory = selectedCategory,
                onEditAddressClick = { showAddressDialog = true }
            )

            // SIMULATION MODE INDICATOR
            if (settings.simulationModeEnabled) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = DesignTokens.Spacing.sm)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(SignalEmeraldContainer)
                        .border(
                            DesignTokens.Border.hairline,
                            EmeraldBorder,
                            RoundedCornerShape(DesignTokens.Radius.pill)
                        )
                        .clickable { showOverlaySheet = true }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("simulation_mode_indicator"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Sensors,
                        contentDescription = null,
                        tint = EmeraldHighlight,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SIMULASI",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = EmeraldHighlight
                    )
                }
            }

            // QUICK ZOOM PILLS (1x / 2x / 3x) — Horizontal segmented control
            if (hasCameraPermission && !cameraBindFailed) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 124.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(ObsidianVoid)
                        .border(
                            DesignTokens.Border.hairline,
                            ObsidianOutline,
                            RoundedCornerShape(DesignTokens.Radius.pill)
                        )
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(1f, 2f, 3f).filter { it <= maxZoomRatio + 0.1f }.forEach { preset ->
                        val active = kotlin.math.abs(zoomRatio - preset) < 0.25f
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                                .background(if (active) ObsidianSurfaceElevated else Color.Transparent)
                                .clickable { zoomRatio = preset }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "${preset.toInt()}x",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = if (active) PureWhite else SoftSlate
                            )
                        }
                    }
                }
            }

            // LIVE UPLOAD PROGRESS FLOATING STRIP (Flat Pure Black OLED card)
            val bannerTopPadding = if (settings.simulationModeEnabled) 38.dp else 8.dp
            if (uploadProgress.isUploading) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = bannerTopPadding)
                        .padding(horizontal = DesignTokens.Spacing.lg)
                        .clip(RoundedCornerShape(DesignTokens.Radius.md))
                        .background(ObsidianVoid)
                        .border(
                            DesignTokens.Border.hairline,
                            EmeraldBorder,
                            RoundedCornerShape(DesignTokens.Radius.md)
                        )
                        .padding(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                ) {
                    if (uploadProgress.isAllProjectsBatch && uploadProgress.currentProjectName.isNotBlank()) {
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
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = PureWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (uploadProgress.currentCategoryName.isNotBlank()) {
                                Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
                                Text(
                                    text = uploadProgress.currentCategoryName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldHighlight
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val headerText = buildString {
                            append(uploadProgress.stageLabel.ifBlank { "Mengunggah..." })
                            if (uploadProgress.totalCount > 1) {
                                append(" (${(uploadProgress.completedCount + 1).coerceAtMost(uploadProgress.totalCount)}/${uploadProgress.totalCount})")
                            }
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldHighlight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                        Text(
                            text = "${(uploadProgress.currentFileProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite
                        )
                        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                        Text(
                            text = "Batal",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = AlertCoral,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.cancelActiveUpload() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .testTag("camera_cancel_upload_button")
                        )
                    }
                    if (!uploadProgress.sizeSummary.isNullOrBlank()) {
                        Text(
                            text = uploadProgress.sizeSummary.orEmpty(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = EmeraldHighlight
                        )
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
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = bannerTopPadding)
                        .padding(horizontal = DesignTokens.Spacing.lg)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(DesignTokens.Radius.md))
                        .background(ObsidianVoid)
                        .border(
                            DesignTokens.Border.hairline,
                            borderCol,
                            RoundedCornerShape(DesignTokens.Radius.md)
                        )
                        .padding(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.sm)
                        .testTag(if (isError) "camera_upload_error_banner" else "camera_upload_success_banner"),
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
                            color = accent,
                            maxLines = 1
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
                                .testTag("camera_open_uploaded_drive_button")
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
            } else if (isAuthenticatingDrive) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = bannerTopPadding)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(ObsidianVoid)
                        .border(
                            DesignTokens.Border.hairline,
                            EmeraldBorder,
                            RoundedCornerShape(DesignTokens.Radius.pill)
                        )
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("camera_drive_authenticating_pill"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = EmeraldHighlight
                    )
                    Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                    Text(
                        text = "Menghubungkan Drive...",
                        style = MaterialTheme.typography.labelMedium,
                        color = PureWhite
                    )
                }
            } else if (
                showDriveConnectedUploadPrompt &&
                settings.isDriveConnected &&
                allProjectsSummary.pendingPhotos > 0
            ) {
                DriveConnectedQuickUploadBanner(
                    connectedEmail = settings.driveConnectedEmail,
                    summary = allProjectsSummary,
                    onUploadAllProjects = { viewModel.uploadAllProjectsToDrive() },
                    onDismiss = { viewModel.dismissDriveConnectedUploadPrompt() },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = bannerTopPadding)
                        .padding(horizontal = DesignTokens.Spacing.lg)
                )
            }

            // STATUS TOAST PILL
            androidx.compose.animation.AnimatedVisibility(
                visible = statusBanner != null,
                enter = fadeIn(tween(150)),
                exit = fadeOut(tween(150)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = DesignTokens.Spacing.xxl)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(ObsidianVoid)
                        .border(
                            DesignTokens.Border.hairline,
                            ObsidianOutline,
                            RoundedCornerShape(DesignTokens.Radius.pill)
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = statusBanner.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite
                    )
                }
            }

            // SHUTTER FLASH OVERLAY
            if (flashAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(flashAlpha)
                        .background(PureWhite)
                )
            }
        }

        // POST-CAPTURE QUICK ACTION BAR
        AnimatedVisibility(visible = lastCapturedPhoto != null) {
            lastCapturedPhoto?.let { captured ->
                PostCaptureActionStrip(
                    photo = captured,
                    isDriveConnected = settings.isDriveConnected,
                    onShareWhatsApp = {
                        WhatsAppShareHelper.shareSinglePhoto(context, captured, activeProject)
                    },
                    onUploadDrive = {
                        val driveLink = captured.driveWebLink
                        if (captured.syncStatus == SyncStatus.UPLOADED.name && !driveLink.isNullOrBlank()) {
                            onLaunchExternalIntent(Intent(Intent.ACTION_VIEW, Uri.parse(driveLink)))
                        } else if (settings.isDriveConnected) {
                            viewModel.uploadSinglePhoto(captured)
                        } else {
                            showDriveSheet = true
                        }
                    },
                    onDismiss = { viewModel.clearLastCapturedBanner() }
                )
            }
        }

        CleanHairlineDivider()

        // CLEAN PURE BLACK BOTTOM CONTROL DECK
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianVoid)
                .navigationBarsPadding()
                .padding(top = DesignTokens.Spacing.md, bottom = DesignTokens.Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md)
        ) {
            // 4 CATEGORY PILLS (Segmented horizontal selection when Mode Pengerjaan ON)
            if (settings.workModeEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = DesignTokens.Spacing.md),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                ) {
                    PhotoCategory.workCategories.forEach { category ->
                        val count = categoryCounts[category] ?: 0
                        val selected = selectedCategory == category
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                                .background(
                                    if (selected) ObsidianSurfaceElevated else ObsidianVoid
                                )
                                .border(
                                    width = DesignTokens.Border.hairline,
                                    color = if (selected) ObsidianSurfaceElevated else ObsidianOutline,
                                    shape = RoundedCornerShape(DesignTokens.Radius.pill)
                                )
                                .clickable { viewModel.selectCategory(category) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                .testTag("category_pill_${category.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${category.displayName} ($count)",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal
                                ),
                                color = if (selected) PureWhite else SoftSlate
                            )
                        }
                    }
                }
            }

            // CAPTURE COMPRESSION TOGGLE
            CaptureCompressionShutterToggle(
                enabled = settings.captureCompressionEnabled,
                compressionMode = settings.driveCompressionMode,
                onToggle = { viewModel.toggleCaptureCompression() },
                onCycleMode = {
                    val nextMode = if (settings.driveCompressionMode == DriveCompressionMode.STANDARD) {
                        DriveCompressionMode.HD
                    } else {
                        DriveCompressionMode.STANDARD
                    }
                    viewModel.setDriveCompressionMode(nextMode)
                }
            )

            // THUMB-FRIENDLY SHUTTER DECK
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = DesignTokens.Spacing.xxl),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT: Project Gallery Thumbnail
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.md))
                        .background(ObsidianVoid)
                        .border(DesignTokens.Border.hairline, ObsidianOutline, RoundedCornerShape(DesignTokens.Radius.md))
                        .clickable(onClick = onOpenGallery)
                        .testTag("open_gallery_button"),
                    contentAlignment = Alignment.Center
                ) {
                    val latest = projectPhotos.firstOrNull()
                    if (latest != null) {
                        AsyncImage(
                            model = File(latest.filePath),
                            contentDescription = "Buka Galeri Proyek",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Buka Galeri Proyek",
                            tint = SoftSlate,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    if (projectPhotos.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianVoid)
                                .border(DesignTokens.Border.hairline, ObsidianOutline, RoundedCornerShape(6.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "${projectPhotos.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 9.sp
                                ),
                                color = EmeraldHighlight
                            )
                        }
                    }
                }

                // CENTER: Minimalist OLED Shutter Button
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.dp,
                            color = if (settings.workModeEnabled) EmeraldHighlight else PureWhite,
                            shape = CircleShape
                        )
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (isCapturing) EmeraldHighlight else PureWhite)
                        .clickable(enabled = !isCapturing) { triggerCapture() }
                        .testTag("shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.dp,
                            color = ObsidianVoid
                        )
                    }
                }

                // RIGHT: Flash + Switch Camera
                Row(
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { flashEnabled = !flashEnabled },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (flashEnabled) SignalEmeraldContainer
                                else ObsidianVoid
                            )
                            .border(
                                DesignTokens.Border.hairline,
                                if (flashEnabled) EmeraldBorder else ObsidianOutline,
                                CircleShape
                            )
                            .testTag("flash_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Toggle Flash",
                            tint = if (flashEnabled) EmeraldHighlight else PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = { useFrontCamera = !useFrontCamera },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianVoid)
                            .border(DesignTokens.Border.hairline, ObsidianOutline, CircleShape)
                            .testTag("switch_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cameraswitch,
                            contentDescription = "Ganti Kamera Depan atau Belakang",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    // SHEETS & DIALOGS
    if (showOverlaySheet) {
        OverlaySettingsSheet(
            settings = settings,
            telemetry = telemetry,
            onDismiss = { showOverlaySheet = false },
            onUpdateSettings = { viewModel.updateOverlaySettings(it) },
            onSimulatedAzimuthChange = { viewModel.updateSimulatedAzimuth(it) },
            onSelectSimulationPreset = { viewModel.applySimulationPreset(it) }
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

    if (showAddressDialog) {
        ManualAddressAndNoteDialog(
            currentAddress = telemetry.effectiveAddress,
            hasManualOverride = telemetry.manualAddressOverride != null,
            currentNote = effectiveNote,
            onDismiss = { showAddressDialog = false },
            onSave = { manualAddr, note ->
                viewModel.setManualAddress(manualAddr)
                viewModel.updatePhotoNote(note)
            }
        )
    }
}

@Composable
private fun TopCameraControlBar(
    workModeEnabled: Boolean,
    projectName: String,
    projectSpk: String,
    canEditProject: Boolean,
    gpsLockState: GpsLockState,
    isOffline: Boolean,
    isDriveConnected: Boolean,
    isAuthenticatingDrive: Boolean,
    uploadedCount: Int,
    onToggleWorkMode: () -> Unit,
    onOpenProjects: () -> Unit,
    onEditProject: () -> Unit,
    onOpenDrive: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianVoid)
            .statusBarsPadding()
            .padding(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left: Mode Pill + Minimal GPS/Offline Indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
            ) {
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(
                            if (workModeEnabled) SignalEmeraldContainer
                            else ObsidianVoid
                        )
                        .border(
                            DesignTokens.Border.hairline,
                            if (workModeEnabled) EmeraldBorder else ObsidianOutline,
                            RoundedCornerShape(DesignTokens.Radius.pill)
                        )
                        .clickable(onClick = onToggleWorkMode)
                        .padding(horizontal = 12.dp)
                        .testTag("toggle_work_mode_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkOutline,
                        contentDescription = null,
                        tint = if (workModeEnabled) EmeraldHighlight else SoftSlate,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (workModeEnabled) "Pengerjaan" else "Standar",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (workModeEnabled) EmeraldHighlight else SoftSlate
                    )
                }

                // Minimal GPS / Offline status icons
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val gpsColor = when (gpsLockState) {
                        GpsLockState.LOCKED -> EmeraldHighlight
                        GpsLockState.SIMULATED -> EmeraldHighlight
                        GpsLockState.SEARCHING -> SoftSlate
                        GpsLockState.PERMISSION_DENIED -> AlertCoral
                    }
                    Icon(
                        imageVector = if (gpsLockState == GpsLockState.PERMISSION_DENIED) Icons.Default.GpsOff else Icons.Default.GpsFixed,
                        contentDescription = gpsLockState.label,
                        tint = gpsColor,
                        modifier = Modifier.size(16.dp)
                    )
                    if (isOffline) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = "Mode Offline",
                            tint = AlertCoral,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Right: Drive Status Pill + Overlay Settings
            Row(
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(DesignTokens.Radius.pill))
                        .background(
                            when {
                                isAuthenticatingDrive -> SignalEmeraldContainer
                                isDriveConnected -> SignalEmeraldContainer
                                else -> ObsidianVoid
                            }
                        )
                        .border(
                            DesignTokens.Border.hairline,
                            when {
                                isAuthenticatingDrive -> EmeraldBorder
                                isDriveConnected -> EmeraldBorder
                                else -> ObsidianOutline
                            },
                            RoundedCornerShape(DesignTokens.Radius.pill)
                        )
                        .clickable(onClick = onOpenDrive)
                        .padding(horizontal = 12.dp)
                        .testTag("drive_settings_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isAuthenticatingDrive) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = EmeraldHighlight
                        )
                    } else {
                        Icon(
                            imageVector = if (isDriveConnected) Icons.Outlined.Cloud else Icons.Outlined.CloudOff,
                            contentDescription = "Pengaturan Google Drive",
                            tint = if (isDriveConnected) EmeraldHighlight else SoftSlate,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    if (isDriveConnected && !isAuthenticatingDrive) {
                        Text(
                            text = if (uploadedCount > 0) "Drive ($uploadedCount)" else "Drive",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = EmeraldHighlight
                        )
                    }
                }

                IconButton(
                    onClick = onOpenOverlaySettings,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(ObsidianVoid)
                        .border(DesignTokens.Border.hairline, ObsidianOutline, CircleShape)
                        .testTag("overlay_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = "Pengaturan Overlay",
                        tint = PureWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // ACTIVE PROJECT SELECTOR BAR (clean pure black single-line bar)
        if (workModeEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(DesignTokens.Radius.md))
                    .background(ObsidianVoid)
                    .border(DesignTokens.Border.hairline, ObsidianOutline, RoundedCornerShape(DesignTokens.Radius.md))
                    .clickable(onClick = onOpenProjects)
                    .padding(horizontal = DesignTokens.Spacing.md, vertical = 10.dp)
                    .testTag("project_selector_bar"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FolderSpecial,
                    contentDescription = null,
                    tint = EmeraldHighlight,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                Text(
                    text = buildString {
                        append(projectName)
                        if (projectSpk.isNotBlank()) append(" · $projectSpk")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (canEditProject) {
                    IconButton(
                        onClick = onEditProject,
                        modifier = Modifier
                            .size(30.dp)
                            .testTag("camera_edit_project_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Nama Proyek",
                            tint = SoftSlate,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Ganti Proyek",
                    tint = SoftSlate,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PostCaptureActionStrip(
    photo: PhotoEntity,
    isDriveConnected: Boolean,
    onShareWhatsApp: () -> Unit,
    onUploadDrive: () -> Unit,
    onDismiss: () -> Unit
) {
    val syncStatus = SyncStatus.fromKey(photo.syncStatus)
    val isUploaded = syncStatus == SyncStatus.UPLOADED
    val isUploading = syncStatus == SyncStatus.UPLOADING
    val isFailed = syncStatus == SyncStatus.FAILED

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianVoid)
            .border(
                width = DesignTokens.Border.hairline,
                color = if (isUploaded) EmeraldBorder else ObsidianOutline
            )
            .padding(horizontal = DesignTokens.Spacing.md, vertical = DesignTokens.Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = File(photo.filePath),
            contentDescription = photo.fileName,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(DesignTokens.Radius.sm))
                .border(DesignTokens.Border.hairline, ObsidianOutline, RoundedCornerShape(DesignTokens.Radius.sm))
        )
        Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = photo.fileName,
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                when {
                    isUploaded -> {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = EmeraldHighlight,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Terkirim",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldHighlight,
                            maxLines = 1
                        )
                    }
                    isUploading -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            strokeWidth = 1.8.dp,
                            color = EmeraldHighlight
                        )
                        Text(
                            text = "Mengirim...",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldHighlight,
                            maxLines = 1
                        )
                    }
                    isFailed -> {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = AlertCoral,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "Gagal kirim",
                            style = MaterialTheme.typography.bodySmall,
                            color = AlertCoral,
                            maxLines = 1
                        )
                    }
                    else -> {
                        Text(
                            text = "Tersimpan",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSlate,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        CleanPrimaryPillButton(
            text = "WA",
            onClick = onShareWhatsApp,
            leadingIcon = Icons.Default.Share,
            compact = true,
            modifier = Modifier.testTag("post_capture_share_wa")
        )
        Spacer(modifier = Modifier.width(DesignTokens.Spacing.xs))
        if (isUploaded) {
            CleanStatusPill(
                text = "Drive",
                accentColor = EmeraldHighlight,
                modifier = Modifier
                    .clickable(onClick = onUploadDrive)
                    .testTag("post_capture_upload_drive")
            )
        } else {
            IconButton(
                onClick = onUploadDrive,
                enabled = !isUploading,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ObsidianSurfaceElevated)
                    .testTag("post_capture_upload_drive")
            ) {
                if (isUploading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = EmeraldHighlight
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CloudUpload,
                        contentDescription = "Upload ke Google Drive",
                        tint = if (isFailed) AlertCoral else if (isDriveConnected) EmeraldHighlight else SoftSlate,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Tutup", tint = SoftSlate, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun CameraUnavailablePlaceholder(
    permissionGranted: Boolean,
    simulationEnabled: Boolean,
    onRequestPermission: () -> Unit,
    onEnableSimulation: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .padding(DesignTokens.Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.VideocamOff,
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
                text = if (!permissionGranted) "Izin Kamera Diperlukan" else "Kamera Tidak Tersedia",
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )
            CompactInfoTrigger(
                title = if (!permissionGranted) "Izin Kamera & GPS" else "Kamera Tidak Tersedia",
                description = if (!permissionGranted) {
                    "FieldCam Pro memerlukan akses kamera dan GPS agar dapat membidik foto lapangan dengan timestamp, kompas, dan mini map secara real-time."
                } else {
                    "Perangkat tidak mendeteksi kamera fisik. Anda tetap dapat mencoba pengambilan foto beserta overlay menggunakan Mode Simulasi Sensor."
                }
            )
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.lg))
        if (!permissionGranted) {
            CleanPrimaryPillButton(
                text = "Berikan Izin",
                onClick = onRequestPermission,
                modifier = Modifier.testTag("request_camera_permission_button")
            )
        }
        if (!simulationEnabled) {
            Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
            CleanSecondaryPillButton(
                text = "Mode Simulasi",
                onClick = onEnableSimulation,
                modifier = Modifier.testTag("enable_sim_fallback_button")
            )
        }
    }
}

private fun bindCameraUseCases(
    context: Context,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    previewView: PreviewView,
    imageCapture: ImageCapture,
    useFrontCamera: Boolean,
    onBound: (Camera) -> Unit,
    onFailed: () -> Unit
) {
    val providerFuture = ProcessCameraProvider.getInstance(context)
    providerFuture.addListener({
        runCatching {
            val provider = providerFuture.get()
            val preferredSelector = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            val selector = when {
                provider.hasCamera(preferredSelector) -> preferredSelector
                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                else -> error("No camera available")
            }
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            provider.unbindAll()
            val camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            onBound(camera)
        }.onFailure {
            onFailed()
        }
    }, ContextCompat.getMainExecutor(context))
}
