package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.DriveCompressionMode
import com.example.data.model.OverlaySettings
import com.example.service.DriveCentralDefaults
import com.example.service.DriveFolderIdParser
import com.example.service.GoogleDriveService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.fieldCamDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fieldcam_pro_settings"
)

data class PendingPkceState(
    val clientId: String,
    val codeVerifier: String,
    val state: String,
    val redirectUri: String
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SHOW_MINI_MAP = booleanPreferencesKey("show_mini_map")
        val MINI_MAP_OPACITY = floatPreferencesKey("mini_map_opacity")
        val MINI_MAP_ZOOM = intPreferencesKey("mini_map_zoom")
        val SHOW_DATE_TIME = booleanPreferencesKey("show_date_time")
        val SHOW_ADDRESS = booleanPreferencesKey("show_address")
        val SHOW_TOP_LEFT_COMPASS = booleanPreferencesKey("show_top_left_compass")
        val SHOW_TOP_RIGHT_AZIMUTH_GPS = booleanPreferencesKey("show_top_right_azimuth_gps")
        val SHOW_CATEGORY_PROJECT_LABEL = booleanPreferencesKey("show_category_project_label")
        val AUTO_SAVE_TO_GALLERY = booleanPreferencesKey("auto_save_to_gallery")
        val AUTO_UPLOAD_TO_DRIVE = booleanPreferencesKey("auto_upload_to_drive")
        val WORK_MODE_ENABLED = booleanPreferencesKey("work_mode_enabled")
        val SIMULATION_MODE_ENABLED = booleanPreferencesKey("simulation_mode_enabled")
        val ACTIVE_PROJECT_ID = longPreferencesKey("active_project_id")
        val DRIVE_CLIENT_ID = stringPreferencesKey("drive_client_id")
        val DRIVE_ROOT_FOLDER_ID = stringPreferencesKey("drive_root_folder_id")
        val DRIVE_ROOT_FOLDER_NAME = stringPreferencesKey("drive_root_folder_name")
        val DRIVE_ACCESS_TOKEN = stringPreferencesKey("drive_access_token")
        val DRIVE_REFRESH_TOKEN = stringPreferencesKey("drive_refresh_token")
        val DRIVE_TOKEN_EXPIRES_AT_MS = longPreferencesKey("drive_token_expires_at_ms")
        val DRIVE_CONNECTED_EMAIL = stringPreferencesKey("drive_connected_email")
        val DRIVE_COMPRESSION_MODE = stringPreferencesKey("drive_compression_mode")
        val CAPTURE_COMPRESSION_ENABLED = booleanPreferencesKey("capture_compression_enabled")

        // Pending OAuth PKCE state (survives process death while Chrome is in foreground)
        val PKCE_CLIENT_ID = stringPreferencesKey("pkce_client_id")
        val PKCE_CODE_VERIFIER = stringPreferencesKey("pkce_code_verifier")
        val PKCE_STATE = stringPreferencesKey("pkce_state")
        val PKCE_REDIRECT_URI = stringPreferencesKey("pkce_redirect_uri")
    }

    val settingsFlow: Flow<OverlaySettings> = context.fieldCamDataStore.data.map { prefs ->
        OverlaySettings(
            showMiniMap = prefs[Keys.SHOW_MINI_MAP] ?: true,
            miniMapOpacity = (prefs[Keys.MINI_MAP_OPACITY] ?: 0.75f).coerceIn(0.30f, 1.0f),
            miniMapZoom = (prefs[Keys.MINI_MAP_ZOOM] ?: 16).coerceIn(13, 18),
            showDateTime = prefs[Keys.SHOW_DATE_TIME] ?: true,
            showAddress = prefs[Keys.SHOW_ADDRESS] ?: true,
            showTopLeftCompass = prefs[Keys.SHOW_TOP_LEFT_COMPASS] ?: true,
            showTopRightAzimuthGps = prefs[Keys.SHOW_TOP_RIGHT_AZIMUTH_GPS] ?: true,
            showCategoryProjectLabel = prefs[Keys.SHOW_CATEGORY_PROJECT_LABEL] ?: true,
            autoSaveToGallery = prefs[Keys.AUTO_SAVE_TO_GALLERY] ?: true,
            autoUploadToDrive = prefs[Keys.AUTO_UPLOAD_TO_DRIVE] ?: false,
            workModeEnabled = prefs[Keys.WORK_MODE_ENABLED] ?: true,
            simulationModeEnabled = prefs[Keys.SIMULATION_MODE_ENABLED] ?: false,
            activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID] ?: 1L,
            driveClientId = prefs[Keys.DRIVE_CLIENT_ID]
                ?: GoogleDriveService.sanitizeClientId(DriveCentralDefaults.DEFAULT_OAUTH_CLIENT_ID),
            driveRootFolderId = prefs[Keys.DRIVE_ROOT_FOLDER_ID]
                ?: DriveFolderIdParser.extractFolderIdOrEmpty(DriveCentralDefaults.DEFAULT_CENTRAL_FOLDER_ID),
            driveRootFolderName = prefs[Keys.DRIVE_ROOT_FOLDER_NAME] ?: "",
            driveAccessToken = prefs[Keys.DRIVE_ACCESS_TOKEN] ?: "",
            driveRefreshToken = prefs[Keys.DRIVE_REFRESH_TOKEN] ?: "",
            driveTokenExpiresAtMs = prefs[Keys.DRIVE_TOKEN_EXPIRES_AT_MS] ?: 0L,
            driveConnectedEmail = prefs[Keys.DRIVE_CONNECTED_EMAIL] ?: "",
            driveCompressionMode = DriveCompressionMode.fromStorageKey(prefs[Keys.DRIVE_COMPRESSION_MODE]),
            captureCompressionEnabled = prefs[Keys.CAPTURE_COMPRESSION_ENABLED] ?: false
        )
    }

    suspend fun getCurrentSettings(): OverlaySettings = settingsFlow.first()

    suspend fun updateSettings(transform: (OverlaySettings) -> OverlaySettings) {
        context.fieldCamDataStore.edit { prefs ->
            val current = OverlaySettings(
                showMiniMap = prefs[Keys.SHOW_MINI_MAP] ?: true,
                miniMapOpacity = prefs[Keys.MINI_MAP_OPACITY] ?: 0.75f,
                miniMapZoom = prefs[Keys.MINI_MAP_ZOOM] ?: 16,
                showDateTime = prefs[Keys.SHOW_DATE_TIME] ?: true,
                showAddress = prefs[Keys.SHOW_ADDRESS] ?: true,
                showTopLeftCompass = prefs[Keys.SHOW_TOP_LEFT_COMPASS] ?: true,
                showTopRightAzimuthGps = prefs[Keys.SHOW_TOP_RIGHT_AZIMUTH_GPS] ?: true,
                showCategoryProjectLabel = prefs[Keys.SHOW_CATEGORY_PROJECT_LABEL] ?: true,
                autoSaveToGallery = prefs[Keys.AUTO_SAVE_TO_GALLERY] ?: true,
                autoUploadToDrive = prefs[Keys.AUTO_UPLOAD_TO_DRIVE] ?: false,
                workModeEnabled = prefs[Keys.WORK_MODE_ENABLED] ?: true,
                simulationModeEnabled = prefs[Keys.SIMULATION_MODE_ENABLED] ?: false,
                activeProjectId = prefs[Keys.ACTIVE_PROJECT_ID] ?: 1L,
                driveClientId = prefs[Keys.DRIVE_CLIENT_ID]
                    ?: GoogleDriveService.sanitizeClientId(DriveCentralDefaults.DEFAULT_OAUTH_CLIENT_ID),
                driveRootFolderId = prefs[Keys.DRIVE_ROOT_FOLDER_ID]
                    ?: DriveFolderIdParser.extractFolderIdOrEmpty(DriveCentralDefaults.DEFAULT_CENTRAL_FOLDER_ID),
                driveRootFolderName = prefs[Keys.DRIVE_ROOT_FOLDER_NAME] ?: "",
                driveAccessToken = prefs[Keys.DRIVE_ACCESS_TOKEN] ?: "",
                driveRefreshToken = prefs[Keys.DRIVE_REFRESH_TOKEN] ?: "",
                driveTokenExpiresAtMs = prefs[Keys.DRIVE_TOKEN_EXPIRES_AT_MS] ?: 0L,
                driveConnectedEmail = prefs[Keys.DRIVE_CONNECTED_EMAIL] ?: "",
                driveCompressionMode = DriveCompressionMode.fromStorageKey(prefs[Keys.DRIVE_COMPRESSION_MODE]),
                captureCompressionEnabled = prefs[Keys.CAPTURE_COMPRESSION_ENABLED] ?: false
            )
            val updated = transform(current)
            prefs[Keys.SHOW_MINI_MAP] = updated.showMiniMap
            prefs[Keys.MINI_MAP_OPACITY] = updated.miniMapOpacity.coerceIn(0.30f, 1.0f)
            prefs[Keys.MINI_MAP_ZOOM] = updated.miniMapZoom.coerceIn(13, 18)
            prefs[Keys.SHOW_DATE_TIME] = updated.showDateTime
            prefs[Keys.SHOW_ADDRESS] = updated.showAddress
            prefs[Keys.SHOW_TOP_LEFT_COMPASS] = updated.showTopLeftCompass
            prefs[Keys.SHOW_TOP_RIGHT_AZIMUTH_GPS] = updated.showTopRightAzimuthGps
            prefs[Keys.SHOW_CATEGORY_PROJECT_LABEL] = updated.showCategoryProjectLabel
            prefs[Keys.AUTO_SAVE_TO_GALLERY] = updated.autoSaveToGallery
            prefs[Keys.AUTO_UPLOAD_TO_DRIVE] = updated.autoUploadToDrive
            prefs[Keys.WORK_MODE_ENABLED] = updated.workModeEnabled
            prefs[Keys.SIMULATION_MODE_ENABLED] = updated.simulationModeEnabled
            prefs[Keys.ACTIVE_PROJECT_ID] = updated.activeProjectId
            prefs[Keys.DRIVE_CLIENT_ID] = updated.driveClientId.trim()
            prefs[Keys.DRIVE_ROOT_FOLDER_ID] = updated.driveRootFolderId.trim()
            prefs[Keys.DRIVE_ROOT_FOLDER_NAME] = updated.driveRootFolderName.trim()
            prefs[Keys.DRIVE_ACCESS_TOKEN] = updated.driveAccessToken.trim()
            prefs[Keys.DRIVE_REFRESH_TOKEN] = updated.driveRefreshToken.trim()
            prefs[Keys.DRIVE_TOKEN_EXPIRES_AT_MS] = updated.driveTokenExpiresAtMs
            prefs[Keys.DRIVE_CONNECTED_EMAIL] = updated.driveConnectedEmail.trim()
            prefs[Keys.DRIVE_COMPRESSION_MODE] = updated.driveCompressionMode.storageKey
            prefs[Keys.CAPTURE_COMPRESSION_ENABLED] = updated.captureCompressionEnabled
        }
    }

    suspend fun savePendingPkce(pkce: PendingPkceState) {
        context.fieldCamDataStore.edit { prefs ->
            prefs[Keys.PKCE_CLIENT_ID] = pkce.clientId
            prefs[Keys.PKCE_CODE_VERIFIER] = pkce.codeVerifier
            prefs[Keys.PKCE_STATE] = pkce.state
            prefs[Keys.PKCE_REDIRECT_URI] = pkce.redirectUri
        }
    }

    suspend fun loadPendingPkce(): PendingPkceState? {
        val prefs = context.fieldCamDataStore.data.first()
        val clientId = prefs[Keys.PKCE_CLIENT_ID].orEmpty()
        val verifier = prefs[Keys.PKCE_CODE_VERIFIER].orEmpty()
        val state = prefs[Keys.PKCE_STATE].orEmpty()
        val redirectUri = prefs[Keys.PKCE_REDIRECT_URI].orEmpty()
        if (verifier.isBlank() || state.isBlank() || redirectUri.isBlank()) return null
        return PendingPkceState(
            clientId = clientId,
            codeVerifier = verifier,
            state = state,
            redirectUri = redirectUri
        )
    }

    suspend fun clearPendingPkce() {
        context.fieldCamDataStore.edit { prefs ->
            prefs.remove(Keys.PKCE_CLIENT_ID)
            prefs.remove(Keys.PKCE_CODE_VERIFIER)
            prefs.remove(Keys.PKCE_STATE)
            prefs.remove(Keys.PKCE_REDIRECT_URI)
        }
    }

    suspend fun clearDriveSession() {
        context.fieldCamDataStore.edit { prefs ->
            prefs[Keys.DRIVE_ACCESS_TOKEN] = ""
            prefs[Keys.DRIVE_REFRESH_TOKEN] = ""
            prefs[Keys.DRIVE_TOKEN_EXPIRES_AT_MS] = 0L
            prefs[Keys.DRIVE_CONNECTED_EMAIL] = ""
        }
    }
}
