package com.example.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.PendingPkceState
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.SettingsDataStore
import com.example.data.model.AllProjectsSyncSummary
import com.example.data.model.DriveCompressionMode
import com.example.data.model.DriveFolderVerificationState
import com.example.data.model.OverlaySettings
import com.example.data.model.PendingUploadAction
import com.example.data.model.PhotoCategory
import com.example.data.model.ProjectUploadCandidate
import com.example.data.model.SyncStatus
import com.example.data.model.TelemetryState
import com.example.data.model.UploadConfirmationRequest
import com.example.data.model.UploadProgressState
import com.example.data.model.UploadStage
import com.example.data.repository.FieldCamRepository
import com.example.service.DriveFolderCache
import com.example.service.DriveFolderIdParser
import com.example.service.DriveImageCompressor
import com.example.service.DriveTeamConfigCodec
import com.example.service.DriveUnauthorizedException
import com.example.service.FolderIdParseResult
import com.example.service.GoogleDriveService
import com.example.service.IndonesianDateFormatter
import com.example.service.OAuthTokenResponse
import com.example.service.PhotoWatermarkBaker
import com.example.service.ProjectCompletionStatus
import com.example.service.ProjectFolderNameFormatter
import com.example.service.ProjectPhotoUploadItem
import com.example.service.ProjectUploadPlanner
import com.example.service.SensorTelemetryManager
import com.example.service.SimulationPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class FieldCamViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val settingsStore = SettingsDataStore(appContext)
    private val repository = FieldCamRepository(appContext)
    private val driveService = GoogleDriveService()
    val telemetryManager = SensorTelemetryManager(appContext, viewModelScope)

    val settings: StateFlow<OverlaySettings> = settingsStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OverlaySettings()
    )

    val telemetry: StateFlow<TelemetryState> = telemetryManager.telemetry

    val projects: StateFlow<List<ProjectEntity>> = repository.allProjects.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allPhotos: StateFlow<List<PhotoEntity>> = repository.allPhotos.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val allProjectsSyncSummary: StateFlow<AllProjectsSyncSummary> = combine(projects, allPhotos) { projList, photoList ->
        ProjectUploadPlanner.summarizeAllProjects(projList, photoList)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AllProjectsSyncSummary()
    )

    val activeProject: StateFlow<ProjectEntity?> = combine(projects, settings) { list, cfg ->
        list.firstOrNull { it.id == cfg.activeProjectId } ?: list.firstOrNull()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeProjectPhotos: StateFlow<List<PhotoEntity>> = activeProject.flatMapLatest { proj ->
        repository.observePhotosForProject(proj?.id ?: 1L)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedCategory = MutableStateFlow(PhotoCategory.BEFORE)
    val selectedCategory: StateFlow<PhotoCategory> = _selectedCategory.asStateFlow()

    private val _isCapturing = MutableStateFlow(false)
    val isCapturing: StateFlow<Boolean> = _isCapturing.asStateFlow()

    private val _lastCapturedPhoto = MutableStateFlow<PhotoEntity?>(null)
    val lastCapturedPhoto: StateFlow<PhotoEntity?> = _lastCapturedPhoto.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _driveAuthError = MutableStateFlow<String?>(null)
    val driveAuthError: StateFlow<String?> = _driveAuthError.asStateFlow()

    private val _isAuthenticatingDrive = MutableStateFlow(false)
    val isAuthenticatingDrive: StateFlow<Boolean> = _isAuthenticatingDrive.asStateFlow()

    private val _folderVerificationState = MutableStateFlow(DriveFolderVerificationState())
    val folderVerificationState: StateFlow<DriveFolderVerificationState> = _folderVerificationState.asStateFlow()

    private val _showDriveConnectedUploadPrompt = MutableStateFlow(false)
    val showDriveConnectedUploadPrompt: StateFlow<Boolean> = _showDriveConnectedUploadPrompt.asStateFlow()

    private val _pendingUploadConfirmation = MutableStateFlow<UploadConfirmationRequest?>(null)
    val pendingUploadConfirmation: StateFlow<UploadConfirmationRequest?> = _pendingUploadConfirmation.asStateFlow()

    private val _photoNote = MutableStateFlow("")
    val photoNote: StateFlow<String> = _photoNote.asStateFlow()

    private var pendingPkce: PendingPkceState? = null
    private var activeUploadJob: Job? = null

    init {
        viewModelScope.launch {
            val defaultId = repository.ensureDefaultProject()
            settingsStore.settingsFlow.collect { cfg ->
                telemetryManager.setMiniMapZoom(cfg.miniMapZoom)
                telemetryManager.setSimulationMode(cfg.simulationModeEnabled)
                if (cfg.activeProjectId <= 0L) {
                    settingsStore.updateSettings { it.copy(activeProjectId = defaultId) }
                }
            }
        }
    }

    fun startSensors() = telemetryManager.start()
    fun stopSensors() = telemetryManager.stop()

    fun onLocationPermissionResult(granted: Boolean) {
        telemetryManager.onLocationPermissionChanged(granted)
    }

    fun selectCategory(category: PhotoCategory) {
        _selectedCategory.value = category
    }

    fun updatePhotoNote(note: String) {
        _photoNote.value = note
    }

    fun setManualAddress(address: String?) {
        telemetryManager.setManualAddressOverride(address)
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearLastCapturedBanner() {
        _lastCapturedPhoto.value = null
    }

    fun updateOverlaySettings(transform: (OverlaySettings) -> OverlaySettings) {
        viewModelScope.launch {
            settingsStore.updateSettings(transform)
        }
    }

    fun setDriveCompressionMode(mode: DriveCompressionMode) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(driveCompressionMode = mode) }
        }
    }

    fun setCaptureCompressionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(captureCompressionEnabled = enabled) }
            val modeLabel = settings.value.driveCompressionMode.displayName
            _statusBanner.value = if (enabled) {
                "Mode Kompresi Kamera ON ($modeLabel) — Foto langsung ringan & upload cepat"
            } else {
                "Mode Kompresi Kamera OFF — Foto disimpan resolusi penuh"
            }
        }
    }

    fun toggleCaptureCompression() {
        setCaptureCompressionEnabled(!settings.value.captureCompressionEnabled)
    }

    fun dismissDriveConnectedUploadPrompt() {
        _showDriveConnectedUploadPrompt.value = false
    }

    fun clearUploadSummary() {
        _uploadProgress.update {
            if (it.isUploading) it
            else it.copy(
                lastMessage = null,
                lastError = null,
                warningMessage = null,
                sizeSummary = null,
                lastUploadedLink = null,
                lastUploadedCount = 0
            )
        }
    }

    fun updateSimulatedAzimuth(degrees: Float) {
        telemetryManager.updateSimulatedAzimuth(degrees)
    }

    fun applySimulationPreset(preset: SimulationPreset) {
        telemetryManager.applySimulationPreset(preset)
    }

    fun createProject(name: String, location: String, spkNumber: String, notes: String) {
        viewModelScope.launch {
            val id = repository.createProject(name, location, spkNumber, notes)
            settingsStore.updateSettings { it.copy(activeProjectId = id) }
            _statusBanner.value = "Proyek \"$name\" dibuat dan diaktifkan."
        }
    }

    fun selectProject(projectId: Long) {
        viewModelScope.launch {
            settingsStore.updateSettings { it.copy(activeProjectId = projectId) }
        }
    }

    fun updateActiveProjectDetails(name: String, location: String, spkNumber: String, notes: String) {
        val current = activeProject.value ?: return
        updateUnsentProject(
            projectId = current.id,
            name = name,
            location = location,
            spkNumber = spkNumber,
            notes = notes
        )
    }

    fun updateUnsentProject(
        projectId: Long,
        name: String,
        location: String,
        spkNumber: String,
        notes: String
    ) {
        val cleanedName = name.trim()
        if (cleanedName.isBlank()) {
            _statusBanner.value = "Nama proyek tidak boleh kosong."
            return
        }
        viewModelScope.launch {
            val target = repository.getProjectById(projectId)
            if (target == null) {
                _statusBanner.value = "Proyek tidak ditemukan."
                return@launch
            }
            val projectPhotos = repository.getPhotosByProjectOnce(projectId)
            val uploadedCount = projectPhotos.count { it.syncStatus == SyncStatus.UPLOADED.name }
            if (!ProjectFolderNameFormatter.canEditProjectName(target, uploadedCount)) {
                _statusBanner.value = "Proyek sudah dikirim ke Drive — nama proyek tidak dapat diedit."
                return@launch
            }
            repository.updateProject(
                target.copy(
                    name = cleanedName,
                    location = location.trim(),
                    spkNumber = spkNumber.trim(),
                    notes = notes.trim()
                )
            )
            _statusBanner.value = "Nama proyek diperbarui: \"$cleanedName\""
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
            val remaining = projects.value.filter { it.id != projectId }
            if (remaining.isEmpty()) {
                val newDefault = repository.ensureDefaultProject()
                settingsStore.updateSettings { it.copy(activeProjectId = newDefault) }
            } else if (settings.value.activeProjectId == projectId) {
                settingsStore.updateSettings { it.copy(activeProjectId = remaining.first().id) }
            }
            _statusBanner.value = "Proyek dihapus."
        }
    }

    fun processCapturedBitmap(rawBitmap: Bitmap) {
        if (_isCapturing.value) return
        _isCapturing.value = true

        viewModelScope.launch {
            try {
                val cfg = settings.value
                val tele = telemetry.value
                val project = activeProject.value ?: ProjectEntity(
                    id = repository.ensureDefaultProject(),
                    name = "Proyek Lapangan 01"
                )
                val category = if (cfg.workModeEnabled) _selectedCategory.value else PhotoCategory.UMUM
                val now = System.currentTimeMillis()
                val formattedTime = IndonesianDateFormatter.formatTimestamp(now)
                val fileTs = IndonesianDateFormatter.formatFileTimestamp(now)
                val projectToken = FieldCamRepository.sanitizeFolderName(project.name)
                    .replace(" ", "_")
                val fileName = "${projectToken}_${category.fileToken}_${fileTs}.jpg"
                val activeNote = _photoNote.value.ifBlank { project.notes }

                val miniMapForBake = withContext(Dispatchers.IO) {
                    if (cfg.showMiniMap && tele.latitude != null && tele.longitude != null) {
                        tele.miniMapBitmap ?: telemetryManager.tileLoader.loadCenteredMiniMap(
                            lat = tele.latitude,
                            lon = tele.longitude,
                            zoom = cfg.miniMapZoom,
                            outputSizePx = 256
                        ).bitmap
                    } else if (cfg.showMiniMap) {
                        tele.miniMapBitmap ?: telemetryManager.tileLoader.renderVectorFallbackMap(
                            null,
                            null,
                            cfg.miniMapZoom
                        )
                    } else {
                        null
                    }
                }

                val useCaptureCompression = cfg.captureCompressionEnabled
                val captureMode = cfg.driveCompressionMode

                val bakedBitmap = withContext(Dispatchers.Default) {
                    val preparedSource = if (useCaptureCompression) {
                        DriveImageCompressor.downscaleBitmapForCapture(
                            source = rawBitmap,
                            mode = captureMode
                        )
                    } else {
                        rawBitmap
                    }
                    PhotoWatermarkBaker.bakeOverlays(
                        source = preparedSource,
                        settings = cfg,
                        telemetry = tele.copy(formattedDateTime = formattedTime),
                        projectName = project.name,
                        projectSpk = project.spkNumber,
                        projectNote = activeNote,
                        category = category,
                        miniMapBitmap = miniMapForBake
                    )
                }

                val targetJpegQuality = if (useCaptureCompression) captureMode.jpegQuality else 92
                val (savedFile, fileSize) = repository.saveBakedPhoto(
                    bitmap = bakedBitmap,
                    fileName = fileName,
                    projectName = project.name,
                    saveToGallery = cfg.autoSaveToGallery,
                    jpegQuality = targetJpegQuality
                )

                val photoEntity = PhotoEntity(
                    projectId = project.id,
                    category = category.name,
                    fileName = savedFile.name,
                    filePath = savedFile.absolutePath,
                    capturedAt = now,
                    formattedDateTime = formattedTime,
                    latitude = tele.latitude,
                    longitude = tele.longitude,
                    azimuth = tele.azimuthDegrees.toInt(),
                    cardinalDirection = "${tele.cardinalShort} (${tele.cardinalIndonesian})",
                    address = tele.effectiveAddress,
                    note = activeNote,
                    syncStatus = SyncStatus.NOT_UPLOADED.name,
                    fileSizeBytes = fileSize,
                    isPreCompressed = useCaptureCompression
                )
                val insertedId = repository.insertPhotoRecord(photoEntity)
                val savedRecord = photoEntity.copy(id = insertedId)
                _lastCapturedPhoto.value = savedRecord

                if (cfg.autoUploadToDrive && cfg.isDriveConnected) {
                    uploadPhotosBatch(listOf(savedRecord), project)
                } else {
                    val sizeLabel = DriveImageCompressor.formatFileSize(fileSize)
                    _statusBanner.value = when {
                        useCaptureCompression && cfg.autoSaveToGallery ->
                            "Tersimpan terkompresi ($sizeLabel • ${captureMode.displayName}) — Siap upload cepat"
                        useCaptureCompression ->
                            "Tersimpan terkompresi ($sizeLabel • ${captureMode.displayName})"
                        cfg.autoSaveToGallery ->
                            "Tersimpan: ${savedRecord.fileName} ($sizeLabel • Galeri & Proyek)"
                        else ->
                            "Tersimpan di proyek: ${savedRecord.fileName} ($sizeLabel)"
                    }
                }
            } catch (e: Exception) {
                _statusBanner.value = "Gagal memproses foto: ${e.message}"
            } finally {
                _isCapturing.value = false
            }
        }
    }

    fun movePhotoCategory(photo: PhotoEntity, newCategory: PhotoCategory) {
        viewModelScope.launch {
            repository.movePhotoCategory(photo.id, newCategory.name)
            _statusBanner.value = "Foto dipindah ke ${newCategory.displayName}."
        }
    }

    fun deletePhoto(photo: PhotoEntity) {
        viewModelScope.launch {
            repository.deletePhoto(photo)
            if (_lastCapturedPhoto.value?.id == photo.id) {
                _lastCapturedPhoto.value = null
            }
            _statusBanner.value = "Foto dihapus."
        }
    }

    // --- GOOGLE DRIVE OAUTH & UPLOAD ---

    fun saveDriveConfig(clientIdInput: String, rootFolderIdInput: String) {
        val cleanClientId = GoogleDriveService.sanitizeClientId(clientIdInput)
        val parsedFolder = DriveFolderIdParser.parse(rootFolderIdInput)
        val cleanFolderId = when (parsedFolder) {
            is FolderIdParseResult.Valid -> parsedFolder.folderId
            is FolderIdParseResult.Empty -> ""
            is FolderIdParseResult.Invalid -> {
                _driveAuthError.value = parsedFolder.reason
                return
            }
        }
        viewModelScope.launch {
            val previousFolderId = settingsStore.getCurrentSettings().driveRootFolderId
            settingsStore.updateSettings {
                it.copy(
                    driveClientId = cleanClientId,
                    driveRootFolderId = cleanFolderId,
                    driveRootFolderName = if (cleanFolderId == previousFolderId) it.driveRootFolderName else ""
                )
            }
            _driveAuthError.value = null
            if (cleanFolderId.isBlank()) {
                _folderVerificationState.value = DriveFolderVerificationState()
                _statusBanner.value = "Konfigurasi disimpan (Mode Drive Pribadi)."
            } else if (settings.value.isDriveConnected) {
                verifyCentralFolderAccess(cleanFolderId)
            } else {
                _folderVerificationState.value = DriveFolderVerificationState()
                _statusBanner.value = "Folder Pusat disimpan. Login Google untuk memverifikasi akses Editor."
            }
        }
    }

    fun buildShareableTeamConfigCode(
        clientIdInput: String,
        rootFolderIdInput: String
    ): Result<String> {
        val label = settings.value.driveRootFolderName
        return DriveTeamConfigCodec.encode(
            clientId = clientIdInput,
            centralFolderInput = rootFolderIdInput,
            folderLabel = label
        )
    }

    fun applyTeamConfigCode(rawCode: String) {
        val decoded = DriveTeamConfigCodec.decode(rawCode)
        decoded.onSuccess { teamConfig ->
            viewModelScope.launch {
                val prev = settingsStore.getCurrentSettings()
                val nextClientId = teamConfig.clientId.ifBlank { prev.driveClientId }
                val nextFolderId = teamConfig.centralFolderId
                val nextFolderName = when {
                    nextFolderId.isBlank() -> ""
                    teamConfig.folderLabel.isNotBlank() -> teamConfig.folderLabel
                    nextFolderId == prev.driveRootFolderId -> prev.driveRootFolderName
                    else -> ""
                }
                settingsStore.updateSettings {
                    it.copy(
                        driveClientId = nextClientId,
                        driveRootFolderId = nextFolderId,
                        driveRootFolderName = nextFolderName
                    )
                }
                _driveAuthError.value = null
                if (nextFolderId.isNotBlank() && settings.value.isDriveConnected) {
                    verifyCentralFolderAccess(nextFolderId)
                } else {
                    _folderVerificationState.value = DriveFolderVerificationState(
                        folderName = nextFolderName,
                        folderLink = nextFolderId.takeIf { it.isNotBlank() }
                            ?.let { "https://drive.google.com/drive/folders/$it" }
                    )
                    _statusBanner.value = if (nextFolderId.isNotBlank()) {
                        "Konfigurasi Tim diterapkan! Login dengan akun Google Anda untuk upload ke Folder Pusat."
                    } else {
                        "Konfigurasi Tim diterapkan."
                    }
                }
            }
        }.onFailure { err ->
            val msg = err.message ?: "Kode konfigurasi tim tidak valid."
            _driveAuthError.value = msg
            _statusBanner.value = msg
        }
    }

    fun verifyCentralFolderAccess(folderIdOverride: String? = null) {
        viewModelScope.launch {
            val cfg = settingsStore.getCurrentSettings()
            val rawTarget = folderIdOverride ?: cfg.driveRootFolderId
            val targetId = when (val parsed = DriveFolderIdParser.parse(rawTarget)) {
                is FolderIdParseResult.Valid -> parsed.folderId
                is FolderIdParseResult.Empty -> {
                    _folderVerificationState.value = DriveFolderVerificationState()
                    return@launch
                }
                is FolderIdParseResult.Invalid -> {
                    _folderVerificationState.value = DriveFolderVerificationState(
                        isChecking = false,
                        isVerified = false,
                        errorMessage = parsed.reason
                    )
                    return@launch
                }
            }

            if (!cfg.isDriveConnected) {
                _folderVerificationState.value = DriveFolderVerificationState(
                    isChecking = false,
                    isVerified = false,
                    errorMessage = "Hubungkan akun Google terlebih dahulu untuk mengecek akses folder pusat."
                )
                return@launch
            }

            _folderVerificationState.value = _folderVerificationState.value.copy(
                isChecking = true,
                errorMessage = null
            )

            val tokenResult = ensureValidAccessToken()
            val token = tokenResult.getOrNull()
            if (token.isNullOrBlank()) {
                val errMsg = tokenResult.exceptionOrNull()?.message
                    ?: "Sesi Google Drive kedaluwarsa. Silakan login ulang."
                _folderVerificationState.value = DriveFolderVerificationState(
                    isChecking = false,
                    isVerified = false,
                    errorMessage = errMsg
                )
                return@launch
            }

            var verifyResult = driveService.verifyTargetFolderAccess(token, targetId)
            if (verifyResult.exceptionOrNull() is DriveUnauthorizedException) {
                val refreshed = ensureValidAccessToken(forceRefresh = true).getOrNull()
                if (!refreshed.isNullOrBlank()) {
                    verifyResult = driveService.verifyTargetFolderAccess(refreshed, targetId)
                }
            }

            verifyResult.onSuccess { info ->
                settingsStore.updateSettings {
                    it.copy(
                        driveRootFolderId = info.folderId,
                        driveRootFolderName = info.folderName
                    )
                }
                _folderVerificationState.value = DriveFolderVerificationState(
                    isChecking = false,
                    isVerified = true,
                    folderName = info.folderName,
                    folderLink = info.folderLink,
                    isSharedDrive = info.isSharedDrive,
                    errorMessage = null
                )
                _statusBanner.value = "Folder Pusat terverifikasi: ${info.folderName}"
            }.onFailure { err ->
                val msg = err.message ?: "Gagal memverifikasi akses Folder Pusat."
                _folderVerificationState.value = DriveFolderVerificationState(
                    isChecking = false,
                    isVerified = false,
                    folderName = cfg.driveRootFolderName,
                    folderLink = "https://drive.google.com/drive/folders/$targetId",
                    errorMessage = msg
                )
                _statusBanner.value = msg
            }
        }
    }

    fun startGoogleDriveOAuth(
        clientIdInput: String = settings.value.driveClientId,
        rootFolderIdInput: String = settings.value.driveRootFolderId,
        launchBrowser: (Intent) -> Unit
    ) {
        val cleanClientId = GoogleDriveService.sanitizeClientId(clientIdInput)
        val cleanFolderId = when (val parsed = DriveFolderIdParser.parse(rootFolderIdInput)) {
            is FolderIdParseResult.Valid -> parsed.folderId
            is FolderIdParseResult.Empty -> ""
            is FolderIdParseResult.Invalid -> {
                _driveAuthError.value = parsed.reason
                return
            }
        }
        if (cleanClientId.isBlank()) {
            _driveAuthError.value = "Masukkan Google OAuth Client ID terlebih dahulu."
            return
        }
        _driveAuthError.value = null
        val redirectUri = "${appContext.packageName}:/oauth2redirect"
        val pkce = driveService.createOAuthPkceRequest(cleanClientId, redirectUri)
        val persistedPkce = PendingPkceState(
            clientId = cleanClientId,
            codeVerifier = pkce.codeVerifier,
            state = pkce.state,
            redirectUri = pkce.redirectUri
        )
        pendingPkce = persistedPkce

        viewModelScope.launch {
            val prevFolderId = settingsStore.getCurrentSettings().driveRootFolderId
            settingsStore.updateSettings {
                it.copy(
                    driveClientId = cleanClientId,
                    driveRootFolderId = cleanFolderId,
                    driveRootFolderName = if (cleanFolderId == prevFolderId) it.driveRootFolderName else ""
                )
            }
            settingsStore.savePendingPkce(persistedPkce)
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(pkce.authUrl))
            launchBrowser(browserIntent)
        }
    }

    fun handleOAuthRedirectUri(uri: Uri) {
        val matchesScheme = uri.scheme == appContext.packageName
        val matchesPathOrHost = uri.path == "/oauth2redirect" || uri.host == "oauth2redirect"
        if (!matchesScheme || !matchesPathOrHost) return

        val errorParam = uri.getQueryParameter("error")
        if (!errorParam.isNullOrBlank()) {
            _driveAuthError.value = "Login Google dibatalkan: $errorParam"
            _statusBanner.value = "Login Google dibatalkan."
            viewModelScope.launch {
                pendingPkce = null
                settingsStore.clearPendingPkce()
            }
            return
        }

        val code = uri.getQueryParameter("code")
        val returnedState = uri.getQueryParameter("state")

        viewModelScope.launch {
            _isAuthenticatingDrive.value = true
            _driveAuthError.value = null

            val pkce = pendingPkce ?: settingsStore.loadPendingPkce()
            pendingPkce = null
            settingsStore.clearPendingPkce()

            if (code.isNullOrBlank() || pkce == null || returnedState != pkce.state) {
                _driveAuthError.value = "Respons OAuth tidak valid atau sesi login sudah kedaluwarsa. Silakan ulangi Login Google Drive."
                _isAuthenticatingDrive.value = false
                return@launch
            }

            val effectiveClientId = pkce.clientId.ifBlank {
                GoogleDriveService.sanitizeClientId(settingsStore.getCurrentSettings().driveClientId)
            }
            val tokenResult = driveService.exchangeCodeForAccessToken(
                clientId = effectiveClientId,
                authCode = code,
                codeVerifier = pkce.codeVerifier,
                redirectUri = pkce.redirectUri
            )
            tokenResult.onSuccess { tokenResponse ->
                verifyAndSaveTokenResponse(tokenResponse)
            }.onFailure { err ->
                val msg = err.message ?: "Gagal menukar token Google OAuth."
                _driveAuthError.value = msg
                _statusBanner.value = msg
            }
            _isAuthenticatingDrive.value = false
        }
    }

    fun connectDriveWithManualToken(accessToken: String) {
        val trimmed = accessToken.trim()
        if (trimmed.isBlank()) {
            _driveAuthError.value = "Access Token tidak boleh kosong."
            return
        }
        viewModelScope.launch {
            _isAuthenticatingDrive.value = true
            _driveAuthError.value = null
            verifyAndSaveTokenResponse(
                OAuthTokenResponse(
                    accessToken = trimmed,
                    refreshToken = null,
                    expiresInSeconds = 3600L
                )
            )
            _isAuthenticatingDrive.value = false
        }
    }

    private suspend fun verifyAndSaveTokenResponse(tokenResponse: OAuthTokenResponse) {
        val emailResult = driveService.fetchAccountEmail(tokenResponse.accessToken)
        emailResult.onSuccess { email ->
            val expiresAtMs = System.currentTimeMillis() + (tokenResponse.expiresInSeconds * 1000L)
            settingsStore.updateSettings { current ->
                current.copy(
                    driveAccessToken = tokenResponse.accessToken,
                    driveRefreshToken = tokenResponse.refreshToken ?: current.driveRefreshToken,
                    driveTokenExpiresAtMs = expiresAtMs,
                    driveConnectedEmail = email
                )
            }
            _driveAuthError.value = null
            _statusBanner.value = "Google Drive terhubung: $email"
            val updatedSettings = settingsStore.getCurrentSettings()
            if (updatedSettings.driveRootFolderId.isNotBlank()) {
                verifyCentralFolderAccess(updatedSettings.driveRootFolderId)
            } else {
                _folderVerificationState.value = DriveFolderVerificationState()
            }
            val allProjs = repository.getAllProjectsOnce()
            val allPh = repository.getAllPhotosOnce()
            val summary = ProjectUploadPlanner.summarizeAllProjects(allProjs, allPh)
            if (summary.pendingPhotos > 0) {
                _showDriveConnectedUploadPrompt.value = true
            }
        }.onFailure { err ->
            val msg = err.message ?: "Gagal memverifikasi akun Google."
            _driveAuthError.value = msg
            _statusBanner.value = msg
        }
    }

    private suspend fun ensureValidAccessToken(forceRefresh: Boolean = false): Result<String> {
        val current = settingsStore.getCurrentSettings()
        val now = System.currentTimeMillis()
        val hasValidCachedToken = !forceRefresh &&
            current.driveAccessToken.isNotBlank() &&
            (current.driveTokenExpiresAtMs == 0L || now < current.driveTokenExpiresAtMs - 60_000L)

        if (hasValidCachedToken) {
            return Result.success(current.driveAccessToken)
        }

        if (current.driveRefreshToken.isNotBlank() && current.driveClientId.isNotBlank()) {
            val refreshed = driveService.refreshAccessToken(
                clientId = current.driveClientId,
                refreshToken = current.driveRefreshToken
            )
            return refreshed.map { tokenResponse ->
                val expiresAtMs = System.currentTimeMillis() + (tokenResponse.expiresInSeconds * 1000L)
                settingsStore.updateSettings { prev ->
                    prev.copy(
                        driveAccessToken = tokenResponse.accessToken,
                        driveRefreshToken = tokenResponse.refreshToken ?: prev.driveRefreshToken,
                        driveTokenExpiresAtMs = expiresAtMs
                    )
                }
                tokenResponse.accessToken
            }
        }

        if (!forceRefresh && current.driveAccessToken.isNotBlank()) {
            return Result.success(current.driveAccessToken)
        }

        return Result.failure(
            DriveUnauthorizedException("Sesi Google Drive kedaluwarsa. Silakan login ulang di menu Server Drive.")
        )
    }

    fun disconnectGoogleDrive() {
        viewModelScope.launch {
            activeUploadJob?.cancel()
            activeUploadJob = null
            settingsStore.clearDriveSession()
            settingsStore.clearPendingPkce()
            pendingPkce = null
            _driveAuthError.value = null
            _folderVerificationState.value = DriveFolderVerificationState()
            _showDriveConnectedUploadPrompt.value = false
            _statusBanner.value = "Akun Google Drive diputus."
        }
    }

    fun cancelActiveUpload() {
        val job = activeUploadJob
        if (job != null && job.isActive) {
            job.cancel()
        }
    }

    fun dismissUploadConfirmation() {
        _pendingUploadConfirmation.value = null
    }

    fun uploadSinglePhoto(photo: PhotoEntity) {
        val cfg = settings.value
        if (!cfg.isDriveConnected) {
            _statusBanner.value = "Hubungkan akun Google Drive dulu di menu Server Drive."
            return
        }
        if (_uploadProgress.value.isUploading) {
            _statusBanner.value = "Proses upload lain sedang berjalan..."
            return
        }
        val project = activeProject.value ?: return
        _pendingUploadConfirmation.value = UploadConfirmationRequest(
            action = PendingUploadAction.SinglePhoto(projectId = project.id, photoId = photo.id),
            candidates = listOf(
                ProjectUploadCandidate(
                    projectId = project.id,
                    projectName = project.name,
                    pendingPhotoCount = 1,
                    defaultStatus = ProjectFolderNameFormatter.detectStatusFromName(project.name)
                )
            )
        )
    }

    fun uploadCategoryPhotos(category: PhotoCategory) {
        val cfg = settings.value
        if (!cfg.isDriveConnected) {
            _statusBanner.value = "Hubungkan akun Google Drive dulu di menu Server Drive."
            return
        }
        if (_uploadProgress.value.isUploading) {
            _statusBanner.value = "Proses upload lain sedang berjalan..."
            return
        }
        val project = activeProject.value ?: return
        val targets = ProjectUploadPlanner.sortPhotosForStructuredUpload(
            activeProjectPhotos.value.filter {
                it.category == category.name && it.syncStatus != SyncStatus.UPLOADED.name
            }
        )
        if (targets.isEmpty()) {
            _statusBanner.value = "Semua foto ${category.displayName} sudah tersimpan di Drive."
            return
        }
        _pendingUploadConfirmation.value = UploadConfirmationRequest(
            action = PendingUploadAction.ProjectCategory(projectId = project.id, category = category),
            candidates = listOf(
                ProjectUploadCandidate(
                    projectId = project.id,
                    projectName = project.name,
                    pendingPhotoCount = targets.size,
                    defaultStatus = ProjectFolderNameFormatter.detectStatusFromName(project.name)
                )
            )
        )
    }

    fun uploadAllProjectPhotos() {
        val project = activeProject.value ?: return
        uploadProjectToDrive(project.id)
    }

    /**
     * Prompts the user to choose Selesai / Belum Selesai before uploading all pending photos
     * (Before, Pengerjaan, After, Berita Acara, Umum) for a specific project selected by ID.
     */
    fun uploadProjectToDrive(projectId: Long) {
        val cfg = settings.value
        if (!cfg.isDriveConnected) {
            _statusBanner.value = "Hubungkan akun Google Drive dulu di menu Server Drive."
            return
        }
        if (_uploadProgress.value.isUploading) {
            _statusBanner.value = "Proses upload lain sedang berjalan..."
            return
        }

        viewModelScope.launch {
            val project = repository.getProjectById(projectId)
            if (project == null) {
                _statusBanner.value = "Proyek tidak ditemukan."
                return@launch
            }
            val projectPhotos = repository.getPhotosByProjectOnce(projectId)
            val targets = ProjectUploadPlanner.sortPhotosForStructuredUpload(
                projectPhotos.filter { it.syncStatus != SyncStatus.UPLOADED.name }
            )
            if (targets.isEmpty()) {
                _statusBanner.value = if (projectPhotos.isEmpty()) {
                    "Proyek \"${project.name}\" belum memiliki foto untuk diupload."
                } else {
                    "Semua foto proyek \"${project.name}\" sudah tersinkron ke Google Drive."
                }
                return@launch
            }
            _pendingUploadConfirmation.value = UploadConfirmationRequest(
                action = PendingUploadAction.SingleProject(projectId = project.id),
                candidates = listOf(
                    ProjectUploadCandidate(
                        projectId = project.id,
                        projectName = project.name,
                        pendingPhotoCount = targets.size,
                        defaultStatus = ProjectFolderNameFormatter.detectStatusFromName(project.name)
                    )
                )
            )
        }
    }

    /**
     * Prompts the user to choose Selesai / Belum Selesai for every pending project before
     * uploading ALL local pending photos into structured Google Drive folders:
     * Root / [Tanggal Upload] / [Nama Proyek_Selesai atau _Belum Selesai] / [Before | Pengerjaan | After | Berita Acara]
     */
    fun uploadAllProjectsToDrive() {
        val cfg = settings.value
        if (!cfg.isDriveConnected) {
            _statusBanner.value = "Hubungkan akun Google Drive dulu di menu Server Drive."
            return
        }
        if (_uploadProgress.value.isUploading) {
            _statusBanner.value = "Proses upload lain sedang berjalan..."
            return
        }

        _showDriveConnectedUploadPrompt.value = false

        viewModelScope.launch {
            val allProjectsList = repository.getAllProjectsOnce()
            val allPhotosList = repository.getAllPhotosOnce()
            val queue = ProjectUploadPlanner.buildAllProjectsUploadQueue(
                projects = allProjectsList,
                allPhotos = allPhotosList,
                includeUploaded = false
            )

            if (queue.isEmpty()) {
                val summary = ProjectUploadPlanner.summarizeAllProjects(allProjectsList, allPhotosList)
                _statusBanner.value = if (summary.totalPhotos == 0) {
                    "Belum ada foto di proyek mana pun untuk diupload."
                } else {
                    "Semua proyek (${summary.projectsWithPhotos} proyek, ${summary.totalPhotos} foto) sudah terupload di Google Drive."
                }
                return@launch
            }

            val candidates = queue.groupBy { it.project.id }.values.map { projectItems ->
                val proj = projectItems.first().project
                ProjectUploadCandidate(
                    projectId = proj.id,
                    projectName = proj.name,
                    pendingPhotoCount = projectItems.size,
                    defaultStatus = ProjectFolderNameFormatter.detectStatusFromName(proj.name)
                )
            }
            _pendingUploadConfirmation.value = UploadConfirmationRequest(
                action = PendingUploadAction.AllProjects,
                candidates = candidates
            )
        }
    }

    fun confirmPendingUpload(statusByProjectId: Map<Long, ProjectCompletionStatus>) {
        val request = _pendingUploadConfirmation.value ?: return
        _pendingUploadConfirmation.value = null

        viewModelScope.launch {
            when (val action = request.action) {
                is PendingUploadAction.SinglePhoto -> {
                    val project = repository.getProjectById(action.projectId) ?: return@launch
                    val photo = repository.getPhotoById(action.photoId) ?: return@launch
                    val status = statusByProjectId[project.id] ?: ProjectCompletionStatus.SELESAI
                    val folderName = ProjectFolderNameFormatter.formatFolderName(project.name, status)
                    uploadProjectItemsBatch(
                        items = listOf(
                            ProjectPhotoUploadItem(
                                project = project,
                                photo = photo,
                                targetFolderName = folderName
                            )
                        ),
                        isAllProjectsBatch = false,
                        ensureAllFourWorkFolders = false
                    )
                }

                is PendingUploadAction.ProjectCategory -> {
                    val project = repository.getProjectById(action.projectId) ?: return@launch
                    val projectPhotos = repository.getPhotosByProjectOnce(action.projectId)
                    val targets = ProjectUploadPlanner.sortPhotosForStructuredUpload(
                        projectPhotos.filter {
                            it.category == action.category.name && it.syncStatus != SyncStatus.UPLOADED.name
                        }
                    )
                    if (targets.isEmpty()) return@launch
                    val status = statusByProjectId[project.id] ?: ProjectCompletionStatus.SELESAI
                    val folderName = ProjectFolderNameFormatter.formatFolderName(project.name, status)
                    uploadProjectItemsBatch(
                        items = targets.map {
                            ProjectPhotoUploadItem(
                                project = project,
                                photo = it,
                                targetFolderName = folderName
                            )
                        },
                        isAllProjectsBatch = false,
                        ensureAllFourWorkFolders = false
                    )
                }

                is PendingUploadAction.SingleProject -> {
                    val project = repository.getProjectById(action.projectId) ?: return@launch
                    val projectPhotos = repository.getPhotosByProjectOnce(action.projectId)
                    val targets = ProjectUploadPlanner.sortPhotosForStructuredUpload(
                        projectPhotos.filter { it.syncStatus != SyncStatus.UPLOADED.name }
                    )
                    if (targets.isEmpty()) return@launch
                    val status = statusByProjectId[project.id] ?: ProjectCompletionStatus.SELESAI
                    val folderName = ProjectFolderNameFormatter.formatFolderName(project.name, status)
                    uploadProjectItemsBatch(
                        items = targets.map {
                            ProjectPhotoUploadItem(
                                project = project,
                                photo = it,
                                targetFolderName = folderName
                            )
                        },
                        isAllProjectsBatch = false,
                        ensureAllFourWorkFolders = true
                    )
                }

                is PendingUploadAction.AllProjects -> {
                    val allProjectsList = repository.getAllProjectsOnce()
                    val allPhotosList = repository.getAllPhotosOnce()
                    val queue = ProjectUploadPlanner.buildAllProjectsUploadQueue(
                        projects = allProjectsList,
                        allPhotos = allPhotosList,
                        includeUploaded = false
                    ).map { item ->
                        val status = statusByProjectId[item.project.id] ?: ProjectCompletionStatus.SELESAI
                        item.copy(
                            targetFolderName = ProjectFolderNameFormatter.formatFolderName(
                                rawProjectName = item.project.name,
                                status = status
                            )
                        )
                    }
                    if (queue.isEmpty()) return@launch
                    uploadProjectItemsBatch(
                        items = queue,
                        isAllProjectsBatch = true,
                        ensureAllFourWorkFolders = true
                    )
                }
            }
        }
    }

    private fun uploadPhotosBatch(photos: List<PhotoEntity>, project: ProjectEntity) {
        uploadProjectItemsBatch(
            items = ProjectUploadPlanner.sortPhotosForStructuredUpload(photos).map {
                ProjectPhotoUploadItem(project = project, photo = it, targetFolderName = project.name)
            },
            isAllProjectsBatch = false,
            ensureAllFourWorkFolders = false
        )
    }

    private fun uploadProjectItemsBatch(
        items: List<ProjectPhotoUploadItem>,
        isAllProjectsBatch: Boolean,
        ensureAllFourWorkFolders: Boolean
    ) {
        val cfg = settings.value
        if (!cfg.isDriveConnected) {
            _statusBanner.value = "Hubungkan akun Google Drive dulu di menu Server Drive."
            return
        }
        if (_uploadProgress.value.isUploading) {
            _statusBanner.value = "Proses upload lain sedang berjalan..."
            return
        }
        if (items.isEmpty()) return

        val compressionMode = cfg.driveCompressionMode
        val distinctProjectIds = items.map { it.project.id }.distinct()
        val projectIndexMap = distinctProjectIds.withIndex().associate { (idx, id) -> id to (idx + 1) }
        val totalProjectsCount = distinctProjectIds.size

        activeUploadJob = viewModelScope.launch {
            val firstItem = items.first()
            val firstCategory = PhotoCategory.fromKey(firstItem.photo.category)
            _uploadProgress.value = UploadProgressState(
                isUploading = true,
                isAllProjectsBatch = isAllProjectsBatch,
                stage = UploadStage.COMPRESSING,
                stageLabel = if (isAllProjectsBatch) {
                    "Menyiapkan upload semua proyek..."
                } else {
                    "Mengompresi foto (Mode ${compressionMode.displayName})..."
                },
                compressionMode = compressionMode,
                currentProjectId = firstItem.project.id,
                currentProjectName = firstItem.targetFolderName,
                currentProjectIndex = 1,
                totalProjectsCount = totalProjectsCount,
                currentCategoryName = firstCategory.displayName,
                completedCount = 0,
                totalCount = items.size,
                currentFileName = firstItem.photo.fileName,
                currentFileProgress = 0f,
                rootFolderLink = _uploadProgress.value.rootFolderLink
            )

            var successCount = 0
            var failCount = 0
            var fallbackCount = 0
            var directPreCompressedCount = 0
            var totalOriginalBytes = 0L
            var totalUploadedBytes = 0L
            var lastErrorMsg: String? = null
            var lastWarningMsg: String? = null
            var lastUploadedFileLink: String? = null
            var lastUploadedFolderLink: String? = null
            var resolvedRootFolderLink: String? = _uploadProgress.value.rootFolderLink
            var resolvedDateFolderLink: String? = null
            val uploadedProjectIds = mutableSetOf<Long>()
            val preparedProjectIds = mutableSetOf<Long>()
            val folderCache = DriveFolderCache()
            val uploadDateFolderName = IndonesianDateFormatter.formatUploadDateFolder()
            val standardWorkFolderNames = PhotoCategory.workCategories.map { it.folderName }

            val initialTokenResult = ensureValidAccessToken()
            var activeAccessToken = initialTokenResult.getOrNull()
            if (activeAccessToken.isNullOrBlank()) {
                val authErrMsg = initialTokenResult.exceptionOrNull()?.message
                    ?: "Sesi Google Drive kedaluwarsa. Silakan hubungkan ulang akun Google."
                _uploadProgress.value = UploadProgressState(
                    isUploading = false,
                    isAllProjectsBatch = isAllProjectsBatch,
                    stage = UploadStage.IDLE,
                    compressionMode = compressionMode,
                    lastError = authErrMsg,
                    rootFolderLink = resolvedRootFolderLink
                )
                _statusBanner.value = authErrMsg
                activeUploadJob = null
                return@launch
            }

            var currentInFlightPhotoId: Long? = null

            try {
                // Sequential loop (one photo at a time) to prevent memory spikes during large all-project uploads
                items.forEachIndexed { index, item ->
                    val project = item.project
                    val targetFolderName = item.targetFolderName
                    val photo = item.photo
                    val cat = PhotoCategory.fromKey(photo.category)
                    val projectIdx = projectIndexMap[project.id] ?: 1

                    // Pre-create date folder + all 4 structured work folders (Before, Pengerjaan, After, Berita Acara) once per project
                    if (ensureAllFourWorkFolders && preparedProjectIds.add(project.id)) {
                        _uploadProgress.update {
                            it.copy(
                                stage = UploadStage.UPLOADING,
                                stageLabel = "Menyiapkan folder $uploadDateFolderName (Before, Pengerjaan, After & BA)...",
                                currentProjectId = project.id,
                                currentProjectName = targetFolderName,
                                currentProjectIndex = projectIdx,
                                totalProjectsCount = totalProjectsCount,
                                currentCategoryName = cat.displayName,
                                currentFileName = photo.fileName,
                                completedCount = index,
                                currentFileProgress = 0.03f
                            )
                        }
                        var folderPrepResult = driveService.ensureProjectWorkFolders(
                            accessToken = activeAccessToken!!,
                            rootFolderIdInput = cfg.driveRootFolderId,
                            projectName = targetFolderName,
                            categoryFolderNames = standardWorkFolderNames,
                            uploadDateFolderName = uploadDateFolderName,
                            folderCache = folderCache
                        )
                        if (folderPrepResult.exceptionOrNull() is DriveUnauthorizedException) {
                            val refreshed = ensureValidAccessToken(forceRefresh = true)
                            val refreshedToken = refreshed.getOrNull()
                            if (!refreshedToken.isNullOrBlank()) {
                                activeAccessToken = refreshedToken
                                folderPrepResult = driveService.ensureProjectWorkFolders(
                                    accessToken = refreshedToken,
                                    rootFolderIdInput = cfg.driveRootFolderId,
                                    projectName = targetFolderName,
                                    categoryFolderNames = standardWorkFolderNames,
                                    uploadDateFolderName = uploadDateFolderName,
                                    folderCache = folderCache
                                )
                            }
                        }
                        folderPrepResult.onSuccess { folderInfo ->
                            resolvedRootFolderLink = folderInfo.rootFolderLink
                            resolvedDateFolderLink = folderInfo.dateFolderLink
                            lastUploadedFolderLink = folderInfo.projectFolderLink
                            repository.updateProjectNameAndDriveFolder(
                                projectId = project.id,
                                name = targetFolderName,
                                folderId = folderInfo.projectFolderId,
                                folderLink = folderInfo.projectFolderLink
                            )
                        }
                    }

                    currentInFlightPhotoId = photo.id
                    repository.updatePhotoSyncStatusOnly(photo.id, SyncStatus.UPLOADING.name)
                    if (_lastCapturedPhoto.value?.id == photo.id) {
                        _lastCapturedPhoto.value = _lastCapturedPhoto.value?.copy(
                            syncStatus = SyncStatus.UPLOADING.name
                        )
                    }
                    // Step 1: If photo was already compressed at capture time, skip re-compression completely!
                    val sourceFile = File(photo.filePath)
                    val payload = if (photo.isPreCompressed && sourceFile.exists() && sourceFile.length() > 0L) {
                        DriveImageCompressor.buildDirectUploadPayload(
                            sourceFile = sourceFile,
                            originalFileName = photo.fileName,
                            mode = compressionMode
                        )
                    } else {
                        _uploadProgress.update {
                            it.copy(
                                stage = UploadStage.COMPRESSING,
                                stageLabel = "Mengompresi foto (Mode ${compressionMode.displayName})...",
                                currentProjectId = project.id,
                                currentProjectName = targetFolderName,
                                currentProjectIndex = projectIdx,
                                totalProjectsCount = totalProjectsCount,
                                currentCategoryName = cat.displayName,
                                currentFileName = photo.fileName,
                                currentFileProgress = 0.05f,
                                completedCount = index,
                                sizeSummary = null
                            )
                        }
                        DriveImageCompressor.compressForDrive(
                            context = appContext,
                            sourceFile = sourceFile,
                            originalFileName = photo.fileName,
                            mode = compressionMode
                        )
                    }

                    try {
                        if (payload.usedFallback) {
                            fallbackCount++
                            lastWarningMsg = "Kompresi gagal pada ${photo.fileName}, mengunggah file asli."
                        }

                        val currentSavingsLabel = if (!payload.usedFallback && payload.originalSizeBytes > 0L) {
                            payload.formatSavingsLabel()
                        } else {
                            null
                        }

                        // Step 2: Upload pre-compressed original directly OR compressed temp copy to Google Drive
                        _uploadProgress.update {
                            it.copy(
                                stage = UploadStage.UPLOADING,
                                stageLabel = if (payload.skippedRecompression) {
                                    "Mengunggah langsung (Sudah terkompresi)..."
                                } else {
                                    "Mengunggah ke Google Drive..."
                                },
                                currentProjectId = project.id,
                                currentProjectName = targetFolderName,
                                currentProjectIndex = projectIdx,
                                totalProjectsCount = totalProjectsCount,
                                currentCategoryName = cat.displayName,
                                currentFileName = payload.uploadFileName,
                                currentFileProgress = if (payload.skippedRecompression) 0.10f else 0.15f,
                                completedCount = index,
                                sizeSummary = currentSavingsLabel,
                                warningMessage = lastWarningMsg
                            )
                        }

                        var result = driveService.uploadPhotoToStructuredFolder(
                            accessToken = activeAccessToken!!,
                            rootFolderIdInput = cfg.driveRootFolderId,
                            projectName = targetFolderName,
                            categoryFolderName = cat.folderName,
                            photoFile = payload.uploadFile,
                            uploadFileName = payload.uploadFileName,
                            mimeType = payload.mimeType,
                            uploadDateFolderName = uploadDateFolderName,
                            folderCache = folderCache,
                            onProgress = { progress ->
                                // Map network upload progress smoothly into 0.15..1.0 range
                                val combined = 0.15f + (progress.coerceIn(0f, 1f) * 0.85f)
                                _uploadProgress.update { it.copy(currentFileProgress = combined) }
                            }
                        )

                        // Transparent 1x auto-refresh & retry if access token expired mid-session (HTTP 401)
                        if (result.exceptionOrNull() is DriveUnauthorizedException) {
                            val refreshed = ensureValidAccessToken(forceRefresh = true)
                            val refreshedToken = refreshed.getOrNull()
                            if (!refreshedToken.isNullOrBlank()) {
                                activeAccessToken = refreshedToken
                                result = driveService.uploadPhotoToStructuredFolder(
                                    accessToken = refreshedToken,
                                    rootFolderIdInput = cfg.driveRootFolderId,
                                    projectName = targetFolderName,
                                    categoryFolderName = cat.folderName,
                                    photoFile = payload.uploadFile,
                                    uploadFileName = payload.uploadFileName,
                                    mimeType = payload.mimeType,
                                    uploadDateFolderName = uploadDateFolderName,
                                    folderCache = folderCache,
                                    onProgress = { progress ->
                                        val combined = 0.15f + (progress.coerceIn(0f, 1f) * 0.85f)
                                        _uploadProgress.update { it.copy(currentFileProgress = combined) }
                                    }
                                )
                            }
                        }

                        result.onSuccess { uploaded ->
                            successCount++
                            if (payload.skippedRecompression) {
                                directPreCompressedCount++
                            }
                            uploadedProjectIds.add(project.id)
                            totalOriginalBytes += payload.originalSizeBytes
                            totalUploadedBytes += payload.outputSizeBytes
                            lastUploadedFileLink = uploaded.fileWebLink
                            lastUploadedFolderLink = uploaded.projectFolderLink
                            resolvedRootFolderLink = uploaded.rootFolderLink
                            resolvedDateFolderLink = uploaded.dateFolderLink

                            repository.updatePhotoSync(
                                photoId = photo.id,
                                status = SyncStatus.UPLOADED.name,
                                fileId = uploaded.fileId,
                                webLink = uploaded.fileWebLink,
                                folderLink = uploaded.projectFolderLink
                            )
                            repository.updateProjectNameAndDriveFolder(
                                projectId = project.id,
                                name = targetFolderName,
                                folderId = uploaded.projectFolderId,
                                folderLink = uploaded.projectFolderLink
                            )
                            if (_lastCapturedPhoto.value?.id == photo.id) {
                                _lastCapturedPhoto.value = _lastCapturedPhoto.value?.copy(
                                    syncStatus = SyncStatus.UPLOADED.name,
                                    driveFileId = uploaded.fileId,
                                    driveWebLink = uploaded.fileWebLink,
                                    driveFolderLink = uploaded.projectFolderLink
                                )
                            }
                        }.onFailure { err ->
                            failCount++
                            lastErrorMsg = err.message
                            repository.updatePhotoSyncStatusOnly(photo.id, SyncStatus.FAILED.name)
                            if (_lastCapturedPhoto.value?.id == photo.id) {
                                _lastCapturedPhoto.value = _lastCapturedPhoto.value?.copy(
                                    syncStatus = SyncStatus.FAILED.name
                                )
                            }
                        }
                    } finally {
                        // Immediately release temp compressed file after each photo finishes
                        payload.cleanupTempFile()
                        currentInFlightPhotoId = null
                    }
                }
            } catch (cancelled: CancellationException) {
                // Reset any photo left in UPLOADING state so it can be retried cleanly later
                val stuckId = currentInFlightPhotoId
                if (stuckId != null) {
                    withContext(kotlinx.coroutines.NonCancellable) {
                        repository.updatePhotoSyncStatusOnly(stuckId, SyncStatus.NOT_UPLOADED.name)
                        if (_lastCapturedPhoto.value?.id == stuckId) {
                            _lastCapturedPhoto.value = _lastCapturedPhoto.value?.copy(
                                syncStatus = SyncStatus.NOT_UPLOADED.name
                            )
                        }
                    }
                }
                val cancelMsg = if (successCount > 0) {
                    "Upload dibatalkan ($successCount dari ${items.size} foto sudah terkirim ke Drive)."
                } else {
                    "Upload ke Google Drive dibatalkan."
                }
                _uploadProgress.value = UploadProgressState(
                    isUploading = false,
                    isAllProjectsBatch = isAllProjectsBatch,
                    stage = UploadStage.IDLE,
                    compressionMode = compressionMode,
                    completedCount = successCount,
                    totalCount = items.size,
                    lastMessage = if (successCount > 0) cancelMsg else null,
                    lastError = if (successCount == 0) cancelMsg else null,
                    lastUploadedLink = resolvedRootFolderLink ?: lastUploadedFolderLink,
                    rootFolderLink = resolvedRootFolderLink,
                    lastUploadedCount = successCount
                )
                _statusBanner.value = cancelMsg
                activeUploadJob = null
                throw cancelled
            }

            val totalSavingsSummary = if (successCount > 0 && totalOriginalBytes > 0L && totalUploadedBytes > 0L) {
                if (directPreCompressedCount == successCount) {
                    "${DriveImageCompressor.formatFileSize(totalUploadedBytes)} (Upload langsung)"
                } else {
                    "${DriveImageCompressor.formatFileSize(totalOriginalBytes)} → ${DriveImageCompressor.formatFileSize(totalUploadedBytes)}"
                }
            } else {
                null
            }

            val fallbackWarning = if (fallbackCount > 0) {
                if (fallbackCount == 1) {
                    "Peringatan: 1 foto gagal dikompresi, diunggah dengan kualitas asli."
                } else {
                    "Peringatan: $fallbackCount foto gagal dikompresi, diunggah dengan kualitas asli."
                }
            } else {
                null
            }

            val summaryMsg = when {
                isAllProjectsBatch && failCount == 0 && totalSavingsSummary != null ->
                    "Semua proyek selesai: $successCount foto dari ${uploadedProjectIds.size} proyek terkirim ke folder \"$uploadDateFolderName\" ($totalSavingsSummary)"
                isAllProjectsBatch && failCount == 0 ->
                    "Semua proyek selesai: $successCount foto dari ${uploadedProjectIds.size} proyek berhasil terkirim ke folder \"$uploadDateFolderName\"."
                failCount == 0 && totalSavingsSummary != null ->
                    "$successCount foto terkirim ke Drive/$uploadDateFolderName (Mode ${compressionMode.displayName}: $totalSavingsSummary)"
                failCount == 0 ->
                    "$successCount foto berhasil terkirim ke Google Drive ($uploadDateFolderName)."
                successCount == 0 ->
                    lastErrorMsg ?: "Upload Google Drive gagal."
                isAllProjectsBatch ->
                    "$successCount terkirim dari ${uploadedProjectIds.size} proyek, $failCount gagal. ${lastErrorMsg.orEmpty()}"
                else ->
                    "$successCount terkirim, $failCount gagal. ${lastErrorMsg.orEmpty()}"
            }

            val bestOpenLink = when {
                isAllProjectsBatch -> resolvedDateFolderLink ?: resolvedRootFolderLink ?: lastUploadedFolderLink ?: lastUploadedFileLink
                successCount == 1 -> lastUploadedFileLink ?: lastUploadedFolderLink
                else -> lastUploadedFolderLink ?: lastUploadedFileLink
            }

            _uploadProgress.value = UploadProgressState(
                isUploading = false,
                isAllProjectsBatch = isAllProjectsBatch,
                stage = UploadStage.IDLE,
                stageLabel = "",
                compressionMode = compressionMode,
                completedCount = items.size,
                totalCount = items.size,
                currentFileProgress = 1f,
                sizeSummary = totalSavingsSummary,
                warningMessage = fallbackWarning,
                lastMessage = if (failCount == 0) summaryMsg else null,
                lastError = if (failCount > 0) summaryMsg else null,
                lastUploadedLink = bestOpenLink,
                rootFolderLink = resolvedRootFolderLink,
                lastUploadedCount = successCount
            )
            _statusBanner.value = if (fallbackWarning != null && failCount == 0) {
                "$summaryMsg • $fallbackWarning"
            } else {
                summaryMsg
            }
            activeUploadJob = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSensors()
    }
}
