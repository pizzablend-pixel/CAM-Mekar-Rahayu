package com.example.data.model

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CategoryAfterColor
import com.example.ui.theme.CategoryBaColor
import com.example.ui.theme.CategoryBeforeColor
import com.example.ui.theme.CategoryGeneralColor
import com.example.ui.theme.CategoryWorkColor

enum class PhotoCategory(
    val displayName: String,
    val badgeText: String,
    val folderName: String,
    val fileToken: String,
    val accentColor: Color
) {
    BEFORE(
        displayName = "Before",
        badgeText = "[BEFORE]",
        folderName = "Before",
        fileToken = "Before",
        accentColor = CategoryBeforeColor
    ),
    PENGERJAAN(
        displayName = "Pengerjaan",
        badgeText = "[PENGERJAAN]",
        folderName = "Pengerjaan",
        fileToken = "Pengerjaan",
        accentColor = CategoryWorkColor
    ),
    AFTER(
        displayName = "After",
        badgeText = "[AFTER]",
        folderName = "After",
        fileToken = "After",
        accentColor = CategoryAfterColor
    ),
    BERITA_ACARA(
        displayName = "Berita Acara",
        badgeText = "[BERITA ACARA]",
        folderName = "Berita Acara",
        fileToken = "BeritaAcara",
        accentColor = CategoryBaColor
    ),
    UMUM(
        displayName = "Umum",
        badgeText = "[UMUM]",
        folderName = "Umum",
        fileToken = "Umum",
        accentColor = CategoryGeneralColor
    );

    companion object {
        val workCategories: List<PhotoCategory> = listOf(BEFORE, PENGERJAAN, AFTER, BERITA_ACARA)

        fun fromKey(key: String): PhotoCategory {
            return entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: UMUM
        }
    }
}

enum class SyncStatus {
    NOT_UPLOADED,
    UPLOADING,
    UPLOADED,
    FAILED;

    companion object {
        fun fromKey(key: String): SyncStatus {
            return entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: NOT_UPLOADED
        }
    }
}

enum class GpsLockState(val label: String) {
    LOCKED("GPS Terkunci"),
    SEARCHING("Mencari GPS..."),
    PERMISSION_DENIED("Izin GPS Ditolak"),
    SIMULATED("Simulasi GPS")
}

enum class DriveCompressionMode(
    val storageKey: String,
    val displayName: String,
    val description: String,
    val maxLongSidePx: Int,
    val jpegQuality: Int
) {
    STANDARD(
        storageKey = "standard",
        displayName = "Standar",
        description = "Cepat & ringan (maks. 1600px, setara WA Standar)",
        maxLongSidePx = 1600,
        jpegQuality = 78
    ),
    HD(
        storageKey = "hd",
        displayName = "HD",
        description = "Resolusi tinggi (maks. 4096px, setara WA HD)",
        maxLongSidePx = 4096,
        jpegQuality = 85
    );

    companion object {
        fun fromStorageKey(key: String?): DriveCompressionMode {
            return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: STANDARD
        }
    }
}

enum class UploadStage {
    IDLE,
    COMPRESSING,
    UPLOADING
}

data class OverlaySettings(
    val showMiniMap: Boolean = true,
    val miniMapOpacity: Float = 0.75f,
    val miniMapZoom: Int = 16,
    val showDateTime: Boolean = true,
    val showAddress: Boolean = true,
    val showTopLeftCompass: Boolean = true,
    val showTopRightAzimuthGps: Boolean = true,
    val showCategoryProjectLabel: Boolean = true,
    val autoSaveToGallery: Boolean = true,
    val autoUploadToDrive: Boolean = false,
    val workModeEnabled: Boolean = true,
    val simulationModeEnabled: Boolean = false,
    val activeProjectId: Long = 1L,
    val driveClientId: String = "",
    val driveRootFolderId: String = "",
    val driveRootFolderName: String = "",
    val driveAccessToken: String = "",
    val driveRefreshToken: String = "",
    val driveTokenExpiresAtMs: Long = 0L,
    val driveConnectedEmail: String = "",
    val driveCompressionMode: DriveCompressionMode = DriveCompressionMode.STANDARD,
    val captureCompressionEnabled: Boolean = false
) {
    val isDriveConnected: Boolean
        get() = driveAccessToken.isNotBlank() || driveRefreshToken.isNotBlank()

    val hasAutoRefresh: Boolean
        get() = driveRefreshToken.isNotBlank() && driveClientId.isNotBlank()

    val isCentralStorageEnabled: Boolean
        get() = driveRootFolderId.isNotBlank()

    val centralFolderLink: String?
        get() = driveRootFolderId.takeIf { it.isNotBlank() }
            ?.let { "https://drive.google.com/drive/folders/$it" }
}

data class DriveFolderVerificationState(
    val isChecking: Boolean = false,
    val isVerified: Boolean = false,
    val folderName: String = "",
    val folderLink: String? = null,
    val isSharedDrive: Boolean = false,
    val errorMessage: String? = null
)

data class TelemetryState(
    val azimuthDegrees: Float = 0f,
    val cardinalShort: String = "N",
    val cardinalIndonesian: String = "Utara",
    val hasCompassSensor: Boolean = true,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val gpsLockState: GpsLockState = GpsLockState.SEARCHING,
    val formattedDateTime: String = "",
    val autoAddress: String = "Mencari alamat lokasi...",
    val manualAddressOverride: String? = null,
    val isGeocoding: Boolean = false,
    val isOffline: Boolean = false,
    val isSimulated: Boolean = false,
    val miniMapBitmap: Bitmap? = null,
    val miniMapIsTileBacked: Boolean = false
) {
    val effectiveAddress: String
        get() = manualAddressOverride?.takeIf { it.isNotBlank() } ?: autoAddress

    val formattedCoords: String
        get() = if (latitude != null && longitude != null) {
            String.format(java.util.Locale.US, "%.6f, %.6f", latitude, longitude)
        } else {
            "--.------, ---.------"
        }

    val formattedAzimuth: String
        get() = "${azimuthDegrees.toInt().coerceIn(0, 359)}° $cardinalShort"
}

data class CategorySyncCount(
    val category: PhotoCategory,
    val totalCount: Int,
    val uploadedCount: Int
) {
    val pendingCount: Int
        get() = (totalCount - uploadedCount).coerceAtLeast(0)
}

data class ProjectSyncSummary(
    val projectId: Long,
    val projectName: String,
    val totalPhotos: Int,
    val uploadedPhotos: Int,
    val categoryCounts: Map<PhotoCategory, CategorySyncCount> = emptyMap()
) {
    val pendingPhotos: Int
        get() = (totalPhotos - uploadedPhotos).coerceAtLeast(0)

    val isFullyUploaded: Boolean
        get() = totalPhotos > 0 && pendingPhotos == 0
}

data class AllProjectsSyncSummary(
    val totalProjects: Int = 0,
    val projectsWithPhotos: Int = 0,
    val projectsWithPending: Int = 0,
    val totalPhotos: Int = 0,
    val uploadedPhotos: Int = 0,
    val pendingPhotos: Int = 0,
    val categoryCounts: List<CategorySyncCount> = PhotoCategory.workCategories.map {
        CategorySyncCount(category = it, totalCount = 0, uploadedCount = 0)
    },
    val projectSummaries: Map<Long, ProjectSyncSummary> = emptyMap()
) {
    val isAllUploaded: Boolean
        get() = totalPhotos > 0 && pendingPhotos == 0
}

data class UploadProgressState(
    val isUploading: Boolean = false,
    val isAllProjectsBatch: Boolean = false,
    val stage: UploadStage = UploadStage.IDLE,
    val stageLabel: String = "",
    val compressionMode: DriveCompressionMode = DriveCompressionMode.STANDARD,
    val currentProjectId: Long? = null,
    val currentProjectName: String = "",
    val currentProjectIndex: Int = 0,
    val totalProjectsCount: Int = 0,
    val currentCategoryName: String = "",
    val currentFileName: String = "",
    val currentFileProgress: Float = 0f,
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val sizeSummary: String? = null,
    val warningMessage: String? = null,
    val lastMessage: String? = null,
    val lastError: String? = null,
    val lastUploadedLink: String? = null,
    val rootFolderLink: String? = null,
    val lastUploadedCount: Int = 0
)

sealed class PendingUploadAction {
    data class SingleProject(val projectId: Long) : PendingUploadAction()
    data class ProjectCategory(val projectId: Long, val category: PhotoCategory) : PendingUploadAction()
    data class SinglePhoto(val projectId: Long, val photoId: Long) : PendingUploadAction()
    data object AllProjects : PendingUploadAction()
}

data class ProjectUploadCandidate(
    val projectId: Long,
    val projectName: String,
    val pendingPhotoCount: Int,
    val defaultStatus: com.example.service.ProjectCompletionStatus? = null
)

data class UploadConfirmationRequest(
    val action: PendingUploadAction,
    val candidates: List<ProjectUploadCandidate>
)

object CompassFormatter {
    data class CardinalInfo(val shortCode: String, val indonesian: String)

    fun fromAzimuth(degrees: Float): CardinalInfo {
        val normalized = ((degrees % 360f) + 360f) % 360f
        return when {
            normalized >= 337.5f || normalized < 22.5f -> CardinalInfo("N", "Utara")
            normalized < 67.5f -> CardinalInfo("NE", "Timur Laut")
            normalized < 112.5f -> CardinalInfo("E", "Timur")
            normalized < 157.5f -> CardinalInfo("SE", "Tenggara")
            normalized < 202.5f -> CardinalInfo("S", "Selatan")
            normalized < 247.5f -> CardinalInfo("SW", "Barat Daya")
            normalized < 292.5f -> CardinalInfo("W", "Barat")
            else -> CardinalInfo("NW", "Barat Laut")
        }
    }
}
