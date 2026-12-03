package com.example.service

import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.encodeUtf8
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Optional compile-time defaults for centralized team deployment.
 *
 * If an administrator fills [DEFAULT_OAUTH_CLIENT_ID] and [DEFAULT_CENTRAL_FOLDER_ID]
 * before building the APK for all team devices (e.g. 20 accounts), every newly installed
 * device automatically targets the same 1 central shared Google Drive folder right after
 * each team member logs in with their own Google account.
 *
 * NOTE: OAuth Android Client IDs and Google Drive Folder IDs are public identifiers
 * (PKCE has no client secret). Never place access tokens or refresh tokens here.
 */
object DriveCentralDefaults {
    const val DEFAULT_OAUTH_CLIENT_ID: String = ""
    const val DEFAULT_CENTRAL_FOLDER_ID: String = ""
}

data class DriveTeamConfig(
    val clientId: String,
    val centralFolderId: String,
    val folderLabel: String = ""
)

sealed class FolderIdParseResult {
    data object Empty : FolderIdParseResult()
    data class Valid(val folderId: String) : FolderIdParseResult()
    data class Invalid(val reason: String) : FolderIdParseResult()
}

/**
 * Parses either a raw Google Drive Folder ID or a full Google Drive share URL
 * (regular Shared Folder or Google Workspace Shared Drive) into a validated folder ID.
 */
object DriveFolderIdParser {

    private val validIdRegex = Regex("^[A-Za-z0-9_-]{8,128}$")
    private val foldersPathRegex = Regex(
        pattern = "^https?://(?:drive|docs)\\.google\\.com/(?:drive/(?:u/\\d+/)?(?:mobile/)?)?folders/([A-Za-z0-9_-]{8,128})(?:[/?#].*)?$",
        option = RegexOption.IGNORE_CASE
    )
    private val openIdParamRegex = Regex(
        pattern = "^https?://(?:drive|docs)\\.google\\.com/open\\?(?:[^#]*&)?id=([A-Za-z0-9_-]{8,128})(?:[&#].*)?$",
        option = RegexOption.IGNORE_CASE
    )

    fun parse(rawInput: String): FolderIdParseResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return FolderIdParseResult.Empty

        val isUrlLike = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.contains("drive.google.com", ignoreCase = true) ||
            trimmed.contains("docs.google.com", ignoreCase = true) ||
            trimmed.contains("/")

        if (isUrlLike) {
            val normalizedUrl = if (
                !trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                "https://$trimmed"
            } else {
                trimmed
            }

            val fromFolders = foldersPathRegex.matchEntire(normalizedUrl)?.groupValues?.getOrNull(1)
            if (!fromFolders.isNullOrBlank() && validIdRegex.matches(fromFolders)) {
                return FolderIdParseResult.Valid(fromFolders)
            }

            val fromOpenId = openIdParamRegex.matchEntire(normalizedUrl)?.groupValues?.getOrNull(1)
            if (!fromOpenId.isNullOrBlank() && validIdRegex.matches(fromOpenId)) {
                return FolderIdParseResult.Valid(fromOpenId)
            }

            return FolderIdParseResult.Invalid(
                "Link folder Google Drive tidak valid. Salin link folder dari Google Drive (contoh: https://drive.google.com/drive/folders/...)."
            )
        }

        val cleaned = trimmed.replace("\\s+".toRegex(), "")
        return if (validIdRegex.matches(cleaned)) {
            FolderIdParseResult.Valid(cleaned)
        } else {
            FolderIdParseResult.Invalid(
                "ID Folder tidak valid. Gunakan ID folder Google Drive atau tempel link folder lengkap."
            )
        }
    }

    /**
     * Best-effort extraction used internally by upload APIs.
     * Returns empty string when blank or invalid.
     */
    fun extractFolderIdOrEmpty(rawInput: String): String {
        return when (val parsed = parse(rawInput)) {
            is FolderIdParseResult.Valid -> parsed.folderId
            is FolderIdParseResult.Empty -> ""
            is FolderIdParseResult.Invalid -> ""
        }
    }
}

/**
 * Encodes and decodes a WhatsApp-friendly team configuration code containing ONLY public
 * non-secret identifiers (Android OAuth Client ID + Central Shared Folder ID) so an admin
 * can distribute centralized storage settings to 20+ devices in one tap.
 */
object DriveTeamConfigCodec {

    const val PREFIX = "FIELDCAM-TIM-V1:"
    private const val MAX_CODE_LENGTH = 2048

    fun encode(clientId: String, centralFolderInput: String, folderLabel: String = ""): Result<String> {
        val cleanClientId = GoogleDriveService.sanitizeClientId(clientId)
        val parsedFolder = DriveFolderIdParser.parse(centralFolderInput)
        val cleanFolderId = when (parsedFolder) {
            is FolderIdParseResult.Valid -> parsedFolder.folderId
            is FolderIdParseResult.Empty -> ""
            is FolderIdParseResult.Invalid -> return Result.failure(IllegalArgumentException(parsedFolder.reason))
        }
        if (cleanClientId.isBlank() && cleanFolderId.isBlank()) {
            return Result.failure(
                IllegalArgumentException("Isi minimal OAuth Client ID atau Link/ID Folder Pusat sebelum menyalin konfigurasi tim.")
            )
        }
        val safeLabel = folderLabel.trim().take(80)
        val payload = buildString {
            append("v=1")
            append("&cid=").append(URLEncoder.encode(cleanClientId, "UTF-8"))
            append("&fid=").append(URLEncoder.encode(cleanFolderId, "UTF-8"))
            if (safeLabel.isNotBlank()) {
                append("&lbl=").append(URLEncoder.encode(safeLabel, "UTF-8"))
            }
        }

        val encoded = payload.encodeUtf8().base64Url().trimEnd('=')
        return Result.success("$PREFIX$encoded")
    }

    fun decode(rawText: String): Result<DriveTeamConfig> {
        val trimmed = rawText.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Kode konfigurasi tim kosong."))
        }
        if (trimmed.length > MAX_CODE_LENGTH) {
            return Result.failure(IllegalArgumentException("Kode konfigurasi tim terlalu panjang."))
        }

        // Allow pasting a WhatsApp message that includes explanatory text around the code
        val prefixIndex = trimmed.indexOf(PREFIX, ignoreCase = false)
        if (prefixIndex == -1) {
            return Result.failure(
                IllegalArgumentException("Format kode tidak dikenali. Pastikan diawali \"$PREFIX\".")
            )
        }
        val payloadToken = trimmed.substring(prefixIndex + PREFIX.length)
            .takeWhile { !it.isWhitespace() }
        if (payloadToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Isi kode konfigurasi tim tidak lengkap."))
        }

        return runCatching {
            val decodedString = payloadToken.decodeBase64()?.utf8()
                ?: throw IllegalArgumentException("Kode konfigurasi tim rusak atau tidak valid.")
            val pairs = decodedString.split('&')
                .mapNotNull { entry ->
                    val eq = entry.indexOf('=')
                    if (eq <= 0) null
                    else entry.substring(0, eq) to URLDecoder.decode(entry.substring(eq + 1), "UTF-8")
                }
                .toMap()

            val clientId = GoogleDriveService.sanitizeClientId(pairs["cid"].orEmpty())
            val rawFolderId = pairs["fid"].orEmpty().trim()
            val folderId = when (val parsed = DriveFolderIdParser.parse(rawFolderId)) {
                is FolderIdParseResult.Valid -> parsed.folderId
                is FolderIdParseResult.Empty -> ""
                is FolderIdParseResult.Invalid -> throw IllegalArgumentException(parsed.reason)
            }
            if (clientId.isBlank() && folderId.isBlank()) {
                throw IllegalArgumentException("Kode konfigurasi tidak berisi Client ID maupun Folder Pusat.")
            }
            val label = pairs["lbl"].orEmpty().trim().take(80)
            DriveTeamConfig(
                clientId = clientId,
                centralFolderId = folderId,
                folderLabel = label
            )
        }
    }
}
