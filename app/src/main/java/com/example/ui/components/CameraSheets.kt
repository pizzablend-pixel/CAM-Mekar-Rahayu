package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ProjectEntity
import com.example.data.model.AllProjectsSyncSummary
import com.example.data.model.DriveCompressionMode
import com.example.data.model.DriveFolderVerificationState
import com.example.data.model.OverlaySettings
import com.example.data.model.PhotoCategory
import com.example.data.model.TelemetryState
import com.example.data.model.UploadProgressState
import com.example.service.IndonesianDateFormatter
import com.example.service.ProjectFolderNameFormatter
import com.example.service.SensorTelemetryManager
import com.example.service.SimulationPreset
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.DesignTokens
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldHighlight
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SoftSlate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverlaySettingsSheet(
    settings: OverlaySettings,
    telemetry: TelemetryState,
    onDismiss: () -> Unit,
    onUpdateSettings: ((OverlaySettings) -> OverlaySettings) -> Unit,
    onSimulatedAzimuthChange: (Float) -> Unit,
    onSelectSimulationPreset: (SimulationPreset) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianVoid,
        contentColor = PureWhite,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DesignTokens.Size.maxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignTokens.Spacing.lg, vertical = DesignTokens.Spacing.lg)
                .padding(bottom = DesignTokens.Spacing.xl)
        ) {
            CleanOuterContainerCard(
                verticalSpacing = DesignTokens.Spacing.md
            ) {
                // Sheet Title + Info Trigger
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Pengaturan Overlay",
                        style = MaterialTheme.typography.headlineSmall,
                        color = PureWhite
                    )
                    CompactInfoTrigger(
                        title = "Pengaturan Overlay",
                        description = "Setiap elemen yang diaktifkan tampil langsung di layar kamera dan ikut tertanam permanen pada hasil foto."
                    )
                }

                // Section 1: Camera HUD Toggles
                CleanSectionCard(
                    contentPadding = PaddingValues(
                        horizontal = DesignTokens.Spacing.lg,
                        vertical = DesignTokens.Spacing.sm
                    ),
                    verticalSpacing = 2.dp
                ) {
                    CleanToggleRow(
                        icon = Icons.Default.Map,
                        title = "Mini Map",
                        infoDescription = "Menampilkan peta kotak 1:1 di kiri bawah kamera dengan pin lokasi GPS serta fallback vektor saat offline.",
                        checked = settings.showMiniMap,
                        testTag = "toggle_mini_map",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showMiniMap = v) } }
                    )

                    if (settings.showMiniMap) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = DesignTokens.Spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Transparansi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSlate
                                )
                                Text(
                                    text = "${(settings.miniMapOpacity * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldHighlight
                                )
                            }
                            Slider(
                                value = settings.miniMapOpacity,
                                onValueChange = { v -> onUpdateSettings { it.copy(miniMapOpacity = v) } },
                                valueRange = 0.30f..1.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = EmeraldHighlight,
                                    activeTrackColor = SignalEmerald,
                                    inactiveTrackColor = ObsidianOutline
                                ),
                                modifier = Modifier.testTag("slider_minimap_opacity")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Zoom Peta",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSlate
                                )
                                Text(
                                    text = "Level ${settings.miniMapZoom}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldHighlight
                                )
                            }
                            Slider(
                                value = settings.miniMapZoom.toFloat(),
                                onValueChange = { v ->
                                    onUpdateSettings { it.copy(miniMapZoom = v.roundToInt()) }
                                },
                                valueRange = 13f..18f,
                                steps = 4,
                                colors = SliderDefaults.colors(
                                    thumbColor = EmeraldHighlight,
                                    activeTrackColor = SignalEmerald,
                                    inactiveTrackColor = ObsidianOutline
                                ),
                                modifier = Modifier.testTag("slider_minimap_zoom")
                            )
                        }
                    }

                    CleanHairlineDivider()

                    CleanToggleRow(
                        icon = Icons.Default.Schedule,
                        title = "Waktu & Tanggal",
                        infoDescription = "Menampilkan tanggal dan jam real-time format Indonesia di kanan bawah foto (contoh: 21 Nov 2026 14:30:15 WIB).",
                        checked = settings.showDateTime,
                        testTag = "toggle_datetime",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showDateTime = v) } }
                    )

                    CleanHairlineDivider()

                    CleanToggleRow(
                        icon = Icons.Default.LocationOn,
                        title = "Alamat Lokasi",
                        infoDescription = "Menampilkan alamat otomatis dari GPS (Nominatim OSM) di kanan bawah foto. Ketuk alamat di layar kamera untuk koreksi manual.",
                        checked = settings.showAddress,
                        testTag = "toggle_address",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showAddress = v) } }
                    )

                    CleanHairlineDivider()

                    CleanToggleRow(
                        icon = Icons.Default.CompassCalibration,
                        title = "Kompas",
                        infoDescription = "Menampilkan ikon jarum kompas berputar real-time dan arah mata angin (Utara, Tenggara, dll.) di kiri atas foto.",
                        checked = settings.showTopLeftCompass,
                        testTag = "toggle_top_left_compass",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showTopLeftCompass = v) } }
                    )

                    CleanHairlineDivider()

                    CleanToggleRow(
                        icon = Icons.Default.Sensors,
                        title = "Azimuth & GPS",
                        infoDescription = "Menampilkan sudut derajat azimuth dan koordinat Latitude/Longitude real-time di kanan atas foto.",
                        checked = settings.showTopRightAzimuthGps,
                        testTag = "toggle_top_right_gps",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showTopRightAzimuthGps = v) } }
                    )

                    CleanHairlineDivider()

                    CleanToggleRow(
                        icon = Icons.Default.Tag,
                        title = "Label Proyek",
                        infoDescription = "Menampilkan badge kategori [BEFORE], [PENGERJAAN], [AFTER], atau [BERITA ACARA] beserta nama proyek dan SPK pada foto.",
                        checked = settings.showCategoryProjectLabel,
                        testTag = "toggle_category_label",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(showCategoryProjectLabel = v) } }
                    )
                }

                // Section 2: Storage & Upload Automation
                CleanSectionCard(
                    contentPadding = PaddingValues(
                        horizontal = DesignTokens.Spacing.lg,
                        vertical = DesignTokens.Spacing.sm
                    ),
                    verticalSpacing = 2.dp
                ) {
                    CleanToggleRow(
                        icon = Icons.Default.FolderOpen,
                        title = "Simpan ke Galeri",
                        infoDescription = "Menyalin hasil foto secara otomatis ke folder DCIM/FieldCamPro di galeri perangkat selain database proyek.",
                        checked = settings.autoSaveToGallery,
                        testTag = "toggle_auto_gallery",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoSaveToGallery = v) } }
                    )

                    CleanHairlineDivider()

                    CleanToggleRow(
                        icon = Icons.Default.CloudDone,
                        title = "Auto-Upload Drive",
                        infoDescription = if (settings.isDriveConnected) {
                            "Foto otomatis diunggah ke Google Drive (${settings.driveConnectedEmail}) segera setelah dipotret."
                        } else {
                            "Mengunggah foto ke Google Drive secara otomatis setelah dipotret. Hubungkan akun Google Drive terlebih dahulu."
                        },
                        checked = settings.autoUploadToDrive,
                        testTag = "toggle_auto_drive",
                        statusBadgeText = if (settings.isDriveConnected) "Terhubung" else null,
                        statusBadgeColor = EmeraldHighlight,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoUploadToDrive = v) } }
                    )

                    CleanHairlineDivider()

                    CleanToggleRow(
                        icon = Icons.Default.Compress,
                        title = "Kompresi Langsung",
                        infoDescription = "Foto langsung disimpan dalam ukuran terkompresi (${settings.driveCompressionMode.displayName}) saat memotret agar upload ke Google Drive lebih cepat tanpa kompresi ulang.",
                        checked = settings.captureCompressionEnabled,
                        testTag = "toggle_capture_compression",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(captureCompressionEnabled = v) } }
                    )
                }

                // Upload Quality Selector
                DriveCompressionModeSelector(
                    selectedMode = settings.driveCompressionMode,
                    onModeSelected = { mode ->
                        onUpdateSettings { it.copy(driveCompressionMode = mode) }
                    },
                    testTagPrefix = "settings_drive_compression"
                )

                // Section 3: Sensor Simulation Mode
                CleanSectionCard(
                    contentPadding = PaddingValues(
                        horizontal = DesignTokens.Spacing.lg,
                        vertical = DesignTokens.Spacing.sm
                    ),
                    verticalSpacing = DesignTokens.Spacing.sm
                ) {
                    CleanToggleRow(
                        icon = Icons.Default.Sensors,
                        title = "Mode Simulasi Sensor",
                        infoDescription = "Digunakan untuk pengujian GPS dan kompas pada perangkat atau emulator yang tidak memiliki sensor fisik.",
                        checked = settings.simulationModeEnabled,
                        testTag = "toggle_simulation_mode",
                        onCheckedChange = { v -> onUpdateSettings { it.copy(simulationModeEnabled = v) } }
                    )

                    if (settings.simulationModeEnabled) {
                        CleanHairlineDivider()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = DesignTokens.Spacing.sm),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Arah Kompas",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSlate
                                )
                                Text(
                                    text = "${telemetry.azimuthDegrees.roundToInt()}° ${telemetry.cardinalShort} (${telemetry.cardinalIndonesian})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldHighlight
                                )
                            }
                            Slider(
                                value = telemetry.azimuthDegrees,
                                onValueChange = onSimulatedAzimuthChange,
                                valueRange = 0f..359f,
                                colors = SliderDefaults.colors(
                                    thumbColor = EmeraldHighlight,
                                    activeTrackColor = SignalEmerald,
                                    inactiveTrackColor = ObsidianOutline
                                ),
                                modifier = Modifier.testTag("slider_sim_azimuth")
                            )

                            Text(
                                text = "Preset Lokasi",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSlate
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                            ) {
                                SensorTelemetryManager.defaultSimulationPresets.forEach { preset ->
                                    val isPresetSelected = telemetry.latitude == preset.latitude
                                    FilterChip(
                                        selected = isPresetSelected,
                                        onClick = { onSelectSimulationPreset(preset) },
                                        shape = RoundedCornerShape(DesignTokens.Radius.pill),
                                        border = BorderStroke(
                                            width = DesignTokens.Border.hairline,
                                            color = if (isPresetSelected) ObsidianSurfaceElevated else ObsidianOutline
                                        ),
                                        label = {
                                            Text(
                                                preset.name,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = ObsidianVoid,
                                            labelColor = SoftSlate,
                                            selectedContainerColor = ObsidianSurfaceElevated,
                                            selectedLabelColor = PureWhite
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriveSettingsSheet(
    settings: OverlaySettings,
    isAuthenticating: Boolean,
    authError: String?,
    folderVerificationState: DriveFolderVerificationState = DriveFolderVerificationState(),
    projects: List<ProjectEntity> = emptyList(),
    allProjectsSummary: AllProjectsSyncSummary = AllProjectsSyncSummary(),
    uploadProgress: UploadProgressState = UploadProgressState(),
    onDismiss: () -> Unit,
    onSaveConfig: (clientId: String, rootFolderId: String) -> Unit,
    onSelectCompressionMode: (DriveCompressionMode) -> Unit,
    onStartOAuthLogin: (clientId: String, rootFolderId: String) -> Unit,
    onConnectManualToken: (String) -> Unit,
    onDisconnect: () -> Unit,
    onVerifyCentralFolder: () -> Unit = {},
    onBuildTeamConfigCode: (clientId: String, rootFolderId: String) -> Result<String> = { _, _ ->
        Result.failure(IllegalStateException("Tidak tersedia"))
    },
    onApplyTeamConfigCode: (String) -> Unit = {},
    onLaunchShareIntent: (Intent) -> Unit = {},
    onUploadAllProjects: () -> Unit = {},
    onUploadProject: (Long) -> Unit = {},
    onEditProject: (projectId: Long, name: String, location: String, spk: String, notes: String) -> Unit = { _, _, _, _, _ -> },
    onCancelUpload: () -> Unit = {},
    onOpenDriveLink: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var clientId by remember(settings.driveClientId) { mutableStateOf(settings.driveClientId) }
    var rootFolderId by remember(settings.driveRootFolderId) { mutableStateOf(settings.driveRootFolderId) }
    var manualToken by remember { mutableStateOf("") }
    var showManualTokenBox by remember { mutableStateOf(false) }
    var showAccountConfig by remember(settings.isDriveConnected) { mutableStateOf(!settings.isDriveConnected) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }

    val todayDateFolder = remember { IndonesianDateFormatter.formatUploadDateFolder() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianVoid,
        contentColor = PureWhite,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DesignTokens.Size.maxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignTokens.Spacing.lg, vertical = DesignTokens.Spacing.lg)
                .padding(bottom = DesignTokens.Spacing.xl)
        ) {
            // Outer Container Card (`rounded-2xl` = 16.dp, `#000000` background, `1.dp solid #1F1F1F` border, `16.dp` padding)
            CleanOuterContainerCard(
                verticalSpacing = DesignTokens.Spacing.md
            ) {
                Text(
                    text = "Pengaturan Google Drive",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite
                )

                // 1. Google Drive Connection Status Card (matches reference screenshot 1:1)
                CleanSectionCard(verticalSpacing = DesignTokens.Spacing.sm) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                        ) {
                            Icon(
                                imageVector = if (settings.isDriveConnected) Icons.Outlined.Cloud else Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = if (settings.isDriveConnected) EmeraldHighlight else SoftSlate,
                                modifier = Modifier.size(DesignTokens.Size.iconLg)
                            )
                            Text(
                                text = "Google Drive",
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
                            CleanStatusPill(
                                text = if (settings.isDriveConnected) "Terhubung" else "Belum Terhubung",
                                accentColor = if (settings.isDriveConnected) EmeraldHighlight else SoftSlate
                            )
                            CompactInfoTrigger(
                                title = "Status Google Drive",
                                description = if (settings.isDriveConnected) {
                                    buildString {
                                        append("Akun Google Drive aktif dan siap mengunggah foto proyek.")
                                        if (settings.hasAutoRefresh) {
                                            append("\n\nPembaruan token otomatis (auto-refresh) aktif.")
                                        }
                                        append("\n\nStruktur folder otomatis:\nFolder Utama / [$todayDateFolder] / [Nama Proyek] / [Before | Pengerjaan | After | Berita Acara]")
                                    }
                                } else {
                                    "Masukkan Google OAuth Client ID di bagian Konfigurasi Akun lalu tekan Login Google untuk menghubungkan Google Drive."
                                }
                            )
                        }
                    }

                    if (settings.isDriveConnected) {
                        Text(
                            text = settings.driveConnectedEmail.ifBlank { "Akun Google Aktif" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSlate,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (settings.isCentralStorageEnabled) {
                        CentralStorageDestinationBlock(
                            settings = settings,
                            verificationState = folderVerificationState,
                            onVerifyAccess = onVerifyCentralFolder,
                            onOpenDriveLink = onOpenDriveLink
                        )
                    }
                }

                // 2. Upload All Projects Card (when connected)
                if (settings.isDriveConnected) {
                    val fallbackLink = folderVerificationState.folderLink
                        ?: settings.centralFolderLink
                        ?: projects.firstOrNull { !it.driveFolderLink.isNullOrBlank() }?.driveFolderLink
                    AllProjectsUploadCard(
                        summary = allProjectsSummary,
                        uploadProgress = uploadProgress,
                        onUploadAllProjects = onUploadAllProjects,
                        onCancelUpload = onCancelUpload,
                        onOpenDriveLink = onOpenDriveLink,
                        fallbackDriveLink = fallbackLink
                    )
                }

                // 3. Upload Quality Selector (Standar | HD)
                DriveCompressionModeSelector(
                    selectedMode = settings.driveCompressionMode,
                    onModeSelected = onSelectCompressionMode,
                    testTagPrefix = "drive_sheet_compression"
                )

                // 4. Per-Project Upload Section (when connected)
                if (settings.isDriveConnected && projects.isNotEmpty()) {
                    PerProjectUploadSection(
                        projects = projects,
                        summary = allProjectsSummary,
                        uploadProgress = uploadProgress,
                        onUploadProject = onUploadProject,
                        onOpenDriveLink = onOpenDriveLink,
                        onEditProject = { project -> editingProject = project }
                    )
                }

                // 5. Account & Team Configuration Card (collapsible when already connected)
                CleanSectionCard(verticalSpacing = DesignTokens.Spacing.md) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showAccountConfig = !showAccountConfig },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                        ) {
                            Text(
                                text = "Konfigurasi Akun & Tim",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite
                            )
                            CompactInfoTrigger(
                                title = "Konfigurasi Google Drive",
                                description = "OAuth Client ID (Android): tempel Client ID tanpa https:// (dibersihkan otomatis).\n\n" +
                                    "Link / ID Folder Pusat (Multi-Akun): tempel link folder Google Drive atau Drive Bersama yang sudah dibagikan sebagai Editor ke semua akun tim agar semua akun otomatis menyimpan ke 1 penyimpanan yang sama. Kosongkan untuk menyimpan ke Drive pribadi (FieldCam_Uploads).\n\n" +
                                    "Struktur folder:\nFolder Pusat / [$todayDateFolder] / [Nama Proyek] / [Before | Pengerjaan | After | Berita Acara]"
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                        ) {
                            if (settings.isDriveConnected) {
                                IconButton(
                                    onClick = onDisconnect,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("drive_disconnect_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Logout,
                                        contentDescription = "Putuskan Akun Google",
                                        tint = AlertCoral,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showAccountConfig) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showAccountConfig) "Tutup Konfigurasi" else "Buka Konfigurasi",
                                tint = SoftSlate,
                                modifier = Modifier.size(DesignTokens.Size.iconMd)
                            )
                        }
                    }

                    if (showAccountConfig) {
                        if (!settings.isCentralStorageEnabled) {
                            CentralStorageDestinationBlock(
                                settings = settings,
                                verificationState = folderVerificationState,
                                onVerifyAccess = onVerifyCentralFolder,
                                onOpenDriveLink = onOpenDriveLink
                            )
                        }

                        CleanTextField(
                            value = clientId,
                            onValueChange = { clientId = it },
                            label = "Google OAuth Client ID",
                            placeholder = "xxxx.apps.googleusercontent.com",
                            modifier = Modifier.testTag("drive_client_id_input")
                        )

                        CleanTextField(
                            value = rootFolderId,
                            onValueChange = { rootFolderId = it },
                            label = "Link / ID Folder Pusat (Opsional)",
                            placeholder = "Tempel link folder Drive pusat atau kosongkan",
                            modifier = Modifier.testTag("drive_root_folder_input")
                        )

                        TeamDriveConfigTools(
                            clientIdInput = clientId,
                            rootFolderIdInput = rootFolderId,
                            onBuildTeamCode = onBuildTeamConfigCode,
                            onApplyTeamCode = onApplyTeamConfigCode,
                            onLaunchShareIntent = onLaunchShareIntent
                        )

                        if (!authError.isNullOrBlank()) {
                            Text(
                                text = authError,
                                style = MaterialTheme.typography.bodySmall,
                                color = AlertCoral
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                        ) {
                            CleanSecondaryPillButton(
                                text = "Simpan",
                                onClick = { onSaveConfig(clientId, rootFolderId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("drive_save_config_button")
                            )

                            CleanPrimaryPillButton(
                                text = if (isAuthenticating) "Menghubungkan..." else "Login Google",
                                onClick = { onStartOAuthLogin(clientId, rootFolderId) },
                                enabled = !isAuthenticating,
                                modifier = Modifier
                                    .weight(1.3f)
                                    .testTag("drive_oauth_login_button")
                            )
                        }

                        CleanHairlineDivider()

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showManualTokenBox = !showManualTokenBox }
                                .padding(vertical = DesignTokens.Spacing.xxs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Key,
                                    contentDescription = null,
                                    tint = SoftSlate,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Access Token Manual",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSlate
                                )
                                CompactInfoTrigger(
                                    title = "Access Token Manual",
                                    description = "Opsi lanjutan untuk menghubungkan Google Drive langsung menggunakan token dari Google OAuth Playground (scope: drive & userinfo.email)."
                                )
                            }
                            Icon(
                                imageVector = if (showManualTokenBox) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = SoftSlate,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (showManualTokenBox) {
                            CleanTextField(
                                value = manualToken,
                                onValueChange = { manualToken = it },
                                label = "OAuth2 Access Token",
                                modifier = Modifier.testTag("drive_manual_token_input")
                            )
                            CleanPrimaryPillButton(
                                text = "Verifikasi Token",
                                onClick = {
                                    onSaveConfig(clientId, rootFolderId)
                                    onConnectManualToken(manualToken)
                                },
                                enabled = !isAuthenticating && manualToken.isNotBlank(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("drive_manual_connect_button")
                            )
                        }
                    }
                }
            }
        }
    }
    editingProject?.let { targetProject ->
        EditProjectDialog(
            project = targetProject,
            onDismiss = { editingProject = null },
            onSave = { name, loc, spk, notes ->
                onEditProject(targetProject.id, name, loc, spk, notes)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectManagerSheet(
    projects: List<ProjectEntity>,
    activeProjectId: Long,
    isDriveConnected: Boolean = false,
    allProjectsSummary: AllProjectsSyncSummary = AllProjectsSyncSummary(),
    uploadProgress: UploadProgressState = UploadProgressState(),
    onDismiss: () -> Unit,
    onSelectProject: (Long) -> Unit,
    onCreateProject: (name: String, location: String, spk: String, notes: String) -> Unit,
    onEditProject: (projectId: Long, name: String, location: String, spk: String, notes: String) -> Unit = { _, _, _, _, _ -> },
    onDeleteProject: (Long) -> Unit,
    onUploadAllProjects: () -> Unit = {},
    onUploadProject: (Long) -> Unit = {},
    onCancelUpload: () -> Unit = {},
    onOpenDriveLink: (String) -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newLocation by remember { mutableStateOf("") }
    var newSpk by remember { mutableStateOf("") }
    var newNotes by remember { mutableStateOf("") }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianVoid,
        contentColor = PureWhite,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DesignTokens.Size.maxContentWidth)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignTokens.Spacing.lg, vertical = DesignTokens.Spacing.lg)
                .padding(bottom = DesignTokens.Spacing.xl)
        ) {
            CleanOuterContainerCard(
                verticalSpacing = DesignTokens.Spacing.md
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                    ) {
                        Text(
                            text = "Daftar Proyek",
                            style = MaterialTheme.typography.headlineSmall,
                            color = PureWhite
                        )
                        CompactInfoTrigger(
                            title = "Daftar Proyek",
                            description = "Kelola proyek lapangan secara terpisah. Nama proyek dapat diedit selama proyek belum dikirim ke Google Drive. Saat mengirim ke Drive, Anda akan memilih status Selesai atau Belum Selesai."
                        )
                    }

                    CleanPrimaryPillButton(
                        text = "Baru",
                        onClick = { showCreateForm = !showCreateForm },
                        leadingIcon = Icons.Default.Add,
                        compact = true,
                        modifier = Modifier.testTag("new_project_toggle_button")
                    )
                }

                if (isDriveConnected) {
                    CleanSectionCard(
                        contentPadding = PaddingValues(
                            horizontal = DesignTokens.Spacing.lg,
                            vertical = DesignTokens.Spacing.md
                        )
                    ) {
                        CompactAllProjectsUploadBar(
                            summary = allProjectsSummary,
                            uploadProgress = uploadProgress,
                            onUploadAllProjects = onUploadAllProjects,
                            onCancelUpload = onCancelUpload,
                            buttonTestTag = "project_sheet_upload_all_projects_button"
                        )
                    }
                }

                if (showCreateForm) {
                    CleanSectionCard(verticalSpacing = DesignTokens.Spacing.sm) {
                        Text(
                            text = "Proyek Baru",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite
                        )
                        CleanTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = "Nama Proyek *",
                            placeholder = "Instalasi Panel Gardu 04",
                            modifier = Modifier.testTag("project_name_input")
                        )
                        CleanTextField(
                            value = newSpk,
                            onValueChange = { newSpk = it },
                            label = "Nomor SPK / WO",
                            placeholder = "SPK-2026-042",
                            modifier = Modifier.testTag("project_spk_input")
                        )
                        CleanTextField(
                            value = newLocation,
                            onValueChange = { newLocation = it },
                            label = "Lokasi",
                            placeholder = "Kec. Coblong, Bandung"
                        )
                        CleanTextField(
                            value = newNotes,
                            onValueChange = { newNotes = it },
                            label = "Catatan (Opsional)"
                        )
                        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showCreateForm = false }) {
                                Text("Batal", color = SoftSlate)
                            }
                            Spacer(modifier = Modifier.width(DesignTokens.Spacing.sm))
                            CleanPrimaryPillButton(
                                text = "Simpan",
                                onClick = {
                                    if (newName.isNotBlank()) {
                                        onCreateProject(newName, newLocation, newSpk, newNotes)
                                        newName = ""
                                        newLocation = ""
                                        newSpk = ""
                                        newNotes = ""
                                        showCreateForm = false
                                    }
                                },
                                enabled = newName.isNotBlank(),
                                compact = true,
                                modifier = Modifier.testTag("save_new_project_button")
                            )
                        }
                    }
                }

                // Clean single-card list of projects separated by hairline dividers
                CleanSectionCard(
                    contentPadding = PaddingValues(
                        horizontal = DesignTokens.Spacing.lg,
                        vertical = DesignTokens.Spacing.sm
                    ),
                    verticalSpacing = DesignTokens.Spacing.sm
                ) {
                    projects.forEachIndexed { index, project ->
                        if (index > 0) {
                            CleanHairlineDivider()
                        }

                        val isSelected = project.id == activeProjectId
                        val projectSync = allProjectsSummary.projectSummaries[project.id]
                        val uploadedPhotos = projectSync?.uploadedPhotos ?: 0
                        val pendingPhotos = projectSync?.pendingPhotos ?: 0
                        val isFullyUploaded = projectSync?.isFullyUploaded == true
                        val canEditProject = ProjectFolderNameFormatter.canEditProjectName(project, uploadedPhotos)
                        val isThisProjectUploading = uploadProgress.isUploading &&
                            (uploadProgress.currentProjectId == project.id || uploadProgress.currentProjectName == project.name)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectProject(project.id)
                                    onDismiss()
                                }
                                .padding(vertical = DesignTokens.Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) EmeraldHighlight else ObsidianOutline)
                                )
                                Spacer(modifier = Modifier.width(DesignTokens.Spacing.md))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = project.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) EmeraldHighlight else PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val metaLine = listOf(project.spkNumber, project.location)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · ")
                                    if (metaLine.isNotBlank()) {
                                        Text(
                                            text = metaLine,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SoftSlate,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (projectSync != null && projectSync.totalPhotos > 0) {
                                        val beforeC = projectSync.categoryCounts[PhotoCategory.BEFORE]?.totalCount ?: 0
                                        val kerjaC = projectSync.categoryCounts[PhotoCategory.PENGERJAAN]?.totalCount ?: 0
                                        val afterC = projectSync.categoryCounts[PhotoCategory.AFTER]?.totalCount ?: 0
                                        val baC = projectSync.categoryCounts[PhotoCategory.BERITA_ACARA]?.totalCount ?: 0
                                        Text(
                                            text = "B:$beforeC · P:$kerjaC · A:$afterC · BA:$baC (${projectSync.uploadedPhotos}/${projectSync.totalPhotos})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isFullyUploaded) EmeraldHighlight else SoftSlate
                                        )
                                    }
                                }
                                if (canEditProject && !isThisProjectUploading) {
                                    IconButton(
                                        onClick = { editingProject = project },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("project_sheet_edit_project_${project.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit Nama Proyek",
                                            tint = SoftSlate,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Proyek Aktif",
                                        tint = EmeraldHighlight,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else if (projects.size > 1) {
                                    IconButton(
                                        onClick = { onDeleteProject(project.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Hapus Proyek",
                                            tint = AlertCoral,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            if (isDriveConnected && (pendingPhotos > 0 || isFullyUploaded || isThisProjectUploading)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when {
                                        isThisProjectUploading -> {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CloudSync,
                                                    contentDescription = null,
                                                    tint = EmeraldHighlight,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Mengunggah...",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = EmeraldHighlight
                                                )
                                            }
                                        }

                                        pendingPhotos > 0 -> {
                                            CleanPrimaryPillButton(
                                                text = "Upload ($pendingPhotos)",
                                                onClick = { onUploadProject(project.id) },
                                                enabled = !uploadProgress.isUploading,
                                                leadingIcon = Icons.Default.CloudUpload,
                                                compact = true,
                                                modifier = Modifier.testTag("project_sheet_upload_project_${project.id}")
                                            )
                                        }

                                        isFullyUploaded -> {
                                            CleanStatusPill(
                                                text = "Terupload",
                                                accentColor = EmeraldHighlight
                                            )
                                        }
                                    }

                                    val folderLink = project.driveFolderLink
                                    if (!folderLink.isNullOrBlank()) {
                                        CleanOutlinedPillButton(
                                            text = "Drive",
                                            onClick = { onOpenDriveLink(folderLink) },
                                            accentColor = EmeraldHighlight,
                                            trailingIcon = Icons.Default.OpenInNew,
                                            compact = true,
                                            modifier = Modifier.testTag("project_sheet_open_drive_${project.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingProject?.let { targetProject ->
        EditProjectDialog(
            project = targetProject,
            onDismiss = { editingProject = null },
            onSave = { name, loc, spk, notes ->
                onEditProject(targetProject.id, name, loc, spk, notes)
            }
        )
    }
}

@Composable
fun ManualAddressAndNoteDialog(
    currentAddress: String,
    hasManualOverride: Boolean,
    currentNote: String,
    onDismiss: () -> Unit,
    onSave: (manualAddress: String?, note: String) -> Unit
) {
    var addressText by remember { mutableStateOf(currentAddress) }
    var noteText by remember { mutableStateOf(currentNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianVoid,
        titleContentColor = PureWhite,
        textContentColor = PureWhite,
        shape = RoundedCornerShape(DesignTokens.Radius.lg),
        modifier = Modifier.border(
            width = DesignTokens.Border.hairline,
            color = ObsidianOutline,
            shape = RoundedCornerShape(DesignTokens.Radius.lg)
        ),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Alamat & Catatan",
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite
                )
                CompactInfoTrigger(
                    title = "Alamat & Catatan",
                    description = "Ubah alamat lokasi jika hasil GPS perlu disesuaikan, atau tambahkan catatan singkat yang ikut dicetak pada foto."
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.md)) {
                CleanTextField(
                    value = addressText,
                    onValueChange = { addressText = it },
                    label = "Alamat Lokasi",
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.testTag("manual_address_input")
                )
                CleanTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = "Catatan (Opsional)",
                    placeholder = "Panel utama selesai dipasang",
                    modifier = Modifier.testTag("photo_note_input")
                )
                if (hasManualOverride) {
                    TextButton(
                        onClick = {
                            onSave(null, noteText)
                            onDismiss()
                        }
                    ) {
                        Text("Reset ke GPS Otomatis", color = EmeraldHighlight)
                    }
                }
            }
        },
        confirmButton = {
            CleanPrimaryPillButton(
                text = "Simpan",
                onClick = {
                    onSave(addressText.trim(), noteText.trim())
                    onDismiss()
                },
                compact = true,
                modifier = Modifier.testTag("save_manual_address_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = SoftSlate)
            }
        }
    )
}
