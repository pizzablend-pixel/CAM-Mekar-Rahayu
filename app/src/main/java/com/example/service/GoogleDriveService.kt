package com.example.service

import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class DriveUploadResult(
    val fileId: String,
    val fileWebLink: String,
    val rootFolderId: String,
    val rootFolderLink: String,
    val dateFolderId: String,
    val dateFolderLink: String,
    val projectFolderId: String,
    val projectFolderLink: String,
    val categoryFolderId: String,
    val categoryFolderLink: String
)

data class ProjectFoldersResult(
    val rootFolderId: String,
    val rootFolderLink: String,
    val dateFolderId: String,
    val dateFolderLink: String,
    val projectFolderId: String,
    val projectFolderLink: String
)

class DriveFolderCache {
    var rootFolderId: String? = null
    val dateFolderIds = mutableMapOf<Pair<String, String>, String>()
    val projectFolderIds = mutableMapOf<Pair<String, String>, String>()
    val categoryFolderIds = mutableMapOf<Pair<String, String>, String>()
}

data class OAuthPkceRequest(
    val authUrl: String,
    val codeVerifier: String,
    val state: String,
    val redirectUri: String
)

data class OAuthTokenResponse(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSeconds: Long
)

data class DriveFolderVerification(
    val folderId: String,
    val folderName: String,
    val folderLink: String,
    val isSharedDrive: Boolean,
    val isSharedFolder: Boolean,
    val canUpload: Boolean
)

class DriveUnauthorizedException(message: String) : IllegalStateException(message)

class GoogleDriveService internal constructor(
    private val folderFinderCreator: ((accessToken: String, folderName: String, parentId: String?) -> String)? = null
) {

    constructor() : this(folderFinderCreator = null)

    companion object {
        fun sanitizeClientId(raw: String): String {
            return raw
                .trim()
                .removePrefix("https://")
                .removePrefix("http://")
                .trim()
                .trimEnd('/')
                .replace("\\s+".toRegex(), "")
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun createOAuthPkceRequest(clientId: String, redirectUri: String): OAuthPkceRequest {
        val cleanClientId = sanitizeClientId(clientId)
        val random = SecureRandom()
        val verifierBytes = ByteArray(32).also { random.nextBytes(it) }
        val codeVerifier = Base64.encodeToString(
            verifierBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val challengeDigest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        val codeChallenge = Base64.encodeToString(
            challengeDigest,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val stateBytes = ByteArray(16).also { random.nextBytes(it) }
        val state = Base64.encodeToString(
            stateBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        val uri = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
            .appendQueryParameter("client_id", cleanClientId)
            .appendQueryParameter("redirect_uri", redirectUri)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter(
                "scope",
                "https://www.googleapis.com/auth/drive https://www.googleapis.com/auth/userinfo.email"
            )
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .build()

        return OAuthPkceRequest(
            authUrl = uri.toString(),
            codeVerifier = codeVerifier,
            state = state,
            redirectUri = redirectUri
        )
    }

    suspend fun exchangeCodeForAccessToken(
        clientId: String,
        authCode: String,
        codeVerifier: String,
        redirectUri: String
    ): Result<OAuthTokenResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanClientId = sanitizeClientId(clientId)
            val formBody = okhttp3.FormBody.Builder()
                .add("client_id", cleanClientId)
                .add("code", authCode)
                .add("code_verifier", codeVerifier)
                .add("grant_type", "authorization_code")
                .add("redirect_uri", redirectUri)
                .build()

            val request = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(formBody)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching { JSONObject(raw).optString("error_description") }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Gagal menukar kode OAuth (HTTP ${response.code})"
                    error(errMsg)
                }
                val json = JSONObject(raw)
                val token = json.optString("access_token")
                if (token.isBlank()) error("Access token kosong dari Google OAuth.")
                val refreshToken = json.optString("refresh_token").takeIf { it.isNotBlank() }
                val expiresIn = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
                OAuthTokenResponse(
                    accessToken = token,
                    refreshToken = refreshToken,
                    expiresInSeconds = expiresIn
                )
            }
        }
    }

    suspend fun refreshAccessToken(
        clientId: String,
        refreshToken: String
    ): Result<OAuthTokenResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanClientId = sanitizeClientId(clientId)
            if (cleanClientId.isBlank() || refreshToken.isBlank()) {
                error("Sesi Google Drive kedaluwarsa. Silakan login ulang.")
            }
            val formBody = okhttp3.FormBody.Builder()
                .add("client_id", cleanClientId)
                .add("refresh_token", refreshToken.trim())
                .add("grant_type", "refresh_token")
                .build()

            val request = Request.Builder()
                .url("https://oauth2.googleapis.com/token")
                .post(formBody)
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val errMsg = runCatching { JSONObject(raw).optString("error_description") }
                        .getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "Sesi Google Drive kedaluwarsa (HTTP ${response.code}). Silakan login ulang."
                    error(errMsg)
                }
                val json = JSONObject(raw)
                val token = json.optString("access_token")
                if (token.isBlank()) error("Gagal memperbarui token akses Google Drive.")
                val returnedRefresh = json.optString("refresh_token").takeIf { it.isNotBlank() }
                    ?: refreshToken.trim()
                val expiresIn = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
                OAuthTokenResponse(
                    accessToken = token,
                    refreshToken = returnedRefresh,
                    expiresInSeconds = expiresIn
                )
            }
        }
    }

    suspend fun fetchAccountEmail(accessToken: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://www.googleapis.com/oauth2/v2/userinfo")
                .header("Authorization", "Bearer ${accessToken.trim()}")
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Token tidak valid atau kedaluwarsa (HTTP ${response.code})")
                }
                val json = JSONObject(body)
                json.optString("email").takeIf { it.isNotBlank() } ?: "Akun Google Terhubung"
            }
        }
    }

    /**
     * Verifies that the currently signed-in Google account can access and upload into the
     * configured central shared folder (My Drive shared folder OR Google Workspace Shared Drive).
     */
    suspend fun verifyTargetFolderAccess(
        accessToken: String,
        folderIdInput: String
    ): Result<DriveFolderVerification> = withContext(Dispatchers.IO) {
        runCatching {
            val token = accessToken.trim()
            if (token.isBlank()) {
                error("Belum terhubung ke akun Google Drive.")
            }
            val folderId = when (val parsed = DriveFolderIdParser.parse(folderIdInput)) {
                is FolderIdParseResult.Valid -> parsed.folderId
                is FolderIdParseResult.Empty -> error("Link atau ID Folder Pusat belum diisi.")
                is FolderIdParseResult.Invalid -> error(parsed.reason)
            }

            val encodedId = Uri.encode(folderId)
            val requestUri = Uri.parse("https://www.googleapis.com/drive/v3/files/$encodedId")
                .buildUpon()
                .appendQueryParameter(
                    "fields",
                    "id,name,mimeType,driveId,shared,capabilities(canAddChildren),webViewLink"
                )
                .appendQueryParameter("supportsAllDrives", "true")
                .build()
                .toString()

            val request = Request.Builder()
                .url(requestUri)
                .header("Authorization", "Bearer $token")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    if (response.code == 404) {
                        error(
                            "Folder pusat tidak ditemukan atau belum dibagikan ke akun ini. " +
                                "Pastikan admin sudah membagikan folder tersebut ke email ini sebagai Editor."
                        )
                    }
                    throwDriveHttpError(body, response.code)
                }
                val json = JSONObject(body)
                val mimeType = json.optString("mimeType")
                if (mimeType != "application/vnd.google-apps.folder") {
                    error("ID yang dimasukkan bukan folder Google Drive.")
                }
                val capabilities = json.optJSONObject("capabilities")
                val canAddChildren = capabilities?.optBoolean("canAddChildren", false) ?: false
                val folderName = json.optString("name").ifBlank { "Folder Pusat" }
                val driveId = json.optString("driveId")
                val isShared = json.optBoolean("shared", false) || driveId.isNotBlank()
                val webLink = json.optString("webViewLink")
                    .takeIf { it.isNotBlank() }
                    ?: "https://drive.google.com/drive/folders/$folderId"

                if (!canAddChildren) {
                    error(
                        "Akun ini hanya memiliki izin lihat pada folder \"$folderName\". " +
                            "Minta admin mengubah akses akun ini menjadi Editor."
                    )
                }

                DriveFolderVerification(
                    folderId = json.optString("id").ifBlank { folderId },
                    folderName = folderName,
                    folderLink = webLink,
                    isSharedDrive = driveId.isNotBlank(),
                    isSharedFolder = isShared,
                    canUpload = true
                )
            }
        }
    }

    suspend fun ensureProjectWorkFolders(
        accessToken: String,
        rootFolderIdInput: String,
        projectName: String,
        categoryFolderNames: List<String>,
        uploadDateFolderName: String = IndonesianDateFormatter.formatUploadDateFolder(),
        folderCache: DriveFolderCache? = null
    ): Result<ProjectFoldersResult> = withContext(Dispatchers.IO) {
        runCatching {
            val token = accessToken.trim()
            if (token.isBlank()) {
                error("Belum terhubung ke akun Google Drive.")
            }

            val rootId = resolveRootFolderId(token, rootFolderIdInput, folderCache)
            val rootLink = "https://drive.google.com/drive/folders/$rootId"

            val safeDateFolderName = uploadDateFolderName.trim()
                .ifBlank { IndonesianDateFormatter.formatUploadDateFolder() }
            val dateFolderId = resolveDateFolderId(token, rootId, safeDateFolderName, folderCache)
            val dateFolderLink = "https://drive.google.com/drive/folders/$dateFolderId"

            val safeProjectName = projectName.trim().ifBlank { "FieldCam_Project" }
            val projectFolderId = resolveProjectFolderId(token, dateFolderId, safeProjectName, folderCache)
            val projectFolderLink = "https://drive.google.com/drive/folders/$projectFolderId"

            categoryFolderNames.distinct().forEach { catFolder ->
                if (catFolder.isNotBlank()) {
                    resolveCategoryFolderId(token, projectFolderId, catFolder, folderCache)
                }
            }

            ProjectFoldersResult(
                rootFolderId = rootId,
                rootFolderLink = rootLink,
                dateFolderId = dateFolderId,
                dateFolderLink = dateFolderLink,
                projectFolderId = projectFolderId,
                projectFolderLink = projectFolderLink
            )
        }
    }

    suspend fun uploadPhotoToStructuredFolder(
        accessToken: String,
        rootFolderIdInput: String,
        projectName: String,
        categoryFolderName: String,
        photoFile: File,
        uploadFileName: String,
        mimeType: String = "image/jpeg",
        uploadDateFolderName: String = IndonesianDateFormatter.formatUploadDateFolder(),
        folderCache: DriveFolderCache? = null,
        onProgress: (Float) -> Unit
    ): Result<DriveUploadResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!photoFile.exists()) {
                error("File foto lokal tidak ditemukan: ${photoFile.name}")
            }
            val token = accessToken.trim()
            if (token.isBlank()) {
                error("Belum terhubung ke akun Google Drive.")
            }

            onProgress(0.04f)
            // 1. Root folder: custom ID or auto-create FieldCam_Uploads (cached per batch)
            val rootId = resolveRootFolderId(token, rootFolderIdInput, folderCache)
            val rootFolderLink = "https://drive.google.com/drive/folders/$rootId"

            onProgress(0.09f)
            // 2. Upload date subfolder (e.g. "21 November 2026") inside root folder (cached per batch)
            val safeDateFolderName = uploadDateFolderName.trim()
                .ifBlank { IndonesianDateFormatter.formatUploadDateFolder() }
            val dateFolderId = resolveDateFolderId(token, rootId, safeDateFolderName, folderCache)
            val dateFolderLink = "https://drive.google.com/drive/folders/$dateFolderId"

            onProgress(0.14f)
            // 3. Project subfolder inside date folder (cached per batch)
            val safeProjectName = projectName.trim().ifBlank { "FieldCam_Project" }
            val projectFolderId = resolveProjectFolderId(token, dateFolderId, safeProjectName, folderCache)
            val projectFolderLink = "https://drive.google.com/drive/folders/$projectFolderId"

            onProgress(0.20f)
            // 4. Category subfolder (Before | Pengerjaan | After | Berita Acara | Umum)
            val categoryFolderId = resolveCategoryFolderId(token, projectFolderId, categoryFolderName, folderCache)
            val categoryFolderLink = "https://drive.google.com/drive/folders/$categoryFolderId"

            // 5. Multipart upload JPEG file with live byte progress
            val metadataJson = JSONObject().apply {
                put("name", uploadFileName)
                put("mimeType", mimeType)
                put("parents", JSONArray().put(categoryFolderId))
            }.toString()

            val metadataPart = metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())
            val countingFileBody = CountingFileRequestBody(
                file = photoFile,
                contentType = mimeType
            ) { fileFraction ->
                val mapped = 0.22f + (fileFraction.coerceIn(0f, 1f) * 0.75f)
                onProgress(mapped)
            }

            val multipartBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addPart(metadataPart)
                .addPart(countingFileBody)
                .build()

            val uploadRequest = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,webViewLink&supportsAllDrives=true")
                .header("Authorization", "Bearer $token")
                .post(multipartBody)
                .build()

            client.newCall(uploadRequest).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throwDriveHttpError(body, response.code)
                }
                val json = JSONObject(body)
                val fileId = json.getString("id")
                val webLink = json.optString("webViewLink")
                    .takeIf { it.isNotBlank() }
                    ?: "https://drive.google.com/file/d/$fileId/view"

                onProgress(1f)
                DriveUploadResult(
                    fileId = fileId,
                    fileWebLink = webLink,
                    rootFolderId = rootId,
                    rootFolderLink = rootFolderLink,
                    dateFolderId = dateFolderId,
                    dateFolderLink = dateFolderLink,
                    projectFolderId = projectFolderId,
                    projectFolderLink = projectFolderLink,
                    categoryFolderId = categoryFolderId,
                    categoryFolderLink = categoryFolderLink
                )
            }
        }
    }

    private fun resolveRootFolderId(
        accessToken: String,
        rootFolderIdInput: String,
        folderCache: DriveFolderCache?
    ): String {
        folderCache?.rootFolderId?.let { return it }
        val resolved = when (val parsed = DriveFolderIdParser.parse(rootFolderIdInput)) {
            is FolderIdParseResult.Valid -> parsed.folderId
            is FolderIdParseResult.Empty -> findOrCreateFolder(accessToken, "FieldCam_Uploads", parentId = null)
            is FolderIdParseResult.Invalid -> error(parsed.reason)
        }
        folderCache?.rootFolderId = resolved
        return resolved
    }

    private fun resolveDateFolderId(
        accessToken: String,
        rootId: String,
        safeDateFolderName: String,
        folderCache: DriveFolderCache?
    ): String {
        val cacheKey = rootId to safeDateFolderName
        folderCache?.dateFolderIds?.get(cacheKey)?.let { return it }
        val resolved = findOrCreateFolder(accessToken, safeDateFolderName, parentId = rootId)
        folderCache?.dateFolderIds?.put(cacheKey, resolved)
        return resolved
    }

    private fun resolveProjectFolderId(
        accessToken: String,
        dateFolderId: String,
        safeProjectName: String,
        folderCache: DriveFolderCache?
    ): String {
        val cacheKey = dateFolderId to safeProjectName
        folderCache?.projectFolderIds?.get(cacheKey)?.let { return it }
        val resolved = findOrCreateFolder(accessToken, safeProjectName, parentId = dateFolderId)
        folderCache?.projectFolderIds?.put(cacheKey, resolved)
        return resolved
    }

    private fun resolveCategoryFolderId(
        accessToken: String,
        projectFolderId: String,
        categoryFolderName: String,
        folderCache: DriveFolderCache?
    ): String {
        val cacheKey = projectFolderId to categoryFolderName
        folderCache?.categoryFolderIds?.get(cacheKey)?.let { return it }
        val resolved = findOrCreateFolder(accessToken, categoryFolderName, parentId = projectFolderId)
        folderCache?.categoryFolderIds?.put(cacheKey, resolved)
        return resolved
    }

    private fun findOrCreateFolder(
        accessToken: String,
        folderName: String,
        parentId: String?
    ): String {
        folderFinderCreator?.let { return it(accessToken, folderName, parentId) }
        val escapedName = folderName.replace("\\", "\\\\").replace("'", "\\'")
        val parentClause = if (!parentId.isNullOrBlank()) {
            val escapedParent = parentId.replace("\\", "\\\\").replace("'", "\\'")
            " and '$escapedParent' in parents"
        } else {
            " and 'root' in parents"
        }
        val query = "mimeType='application/vnd.google-apps.folder' and name='$escapedName' and trashed=false$parentClause"

        val searchUri = Uri.parse("https://www.googleapis.com/drive/v3/files").buildUpon()
            .appendQueryParameter("q", query)
            .appendQueryParameter("fields", "files(id,name)")
            .appendQueryParameter("pageSize", "1")
            .appendQueryParameter("supportsAllDrives", "true")
            .appendQueryParameter("includeItemsFromAllDrives", "true")
            .build()
            .toString()

        val searchReq = Request.Builder()
            .url(searchUri)
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()

        client.newCall(searchReq).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throwDriveHttpError(body, response.code)
            }
            val files = JSONObject(body).optJSONArray("files")
            if (files != null && files.length() > 0) {
                return files.getJSONObject(0).getString("id")
            }
        }

        // Folder not found -> create it
        val createJson = JSONObject().apply {
            put("name", folderName)
            put("mimeType", "application/vnd.google-apps.folder")
            if (!parentId.isNullOrBlank()) {
                put("parents", JSONArray().put(parentId))
            }
        }

        val createReq = Request.Builder()
            .url("https://www.googleapis.com/drive/v3/files?fields=id&supportsAllDrives=true")
            .header("Authorization", "Bearer $accessToken")
            .post(createJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()

        client.newCall(createReq).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throwDriveHttpError(body, response.code)
            }
            return JSONObject(body).getString("id")
        }
    }

    private fun throwDriveHttpError(rawBody: String, httpCode: Int): Nothing {
        val msg = parseDriveError(rawBody, httpCode)
        if (httpCode == 401) {
            throw DriveUnauthorizedException(msg)
        }
        error(msg)
    }

    private fun parseDriveError(rawBody: String, httpCode: Int): String {
        val message = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message")
        }.getOrNull()
        return when {
            httpCode == 401 -> "Sesi Google Drive kedaluwarsa (401). Silakan hubungkan ulang akun Google."
            httpCode == 403 -> "Akses Google Drive ditolak (403). Pastikan akun memiliki izin Editor pada folder pusat dan login ulang jika izin baru diubah."
            httpCode == 404 -> "Folder tujuan tidak ditemukan (404). Pastikan folder pusat sudah dibagikan ke akun Google ini sebagai Editor."
            !message.isNullOrBlank() -> "Google Drive ($httpCode): $message"
            else -> "Gagal menghubungi Google Drive (HTTP $httpCode)"
        }
    }

    private class CountingFileRequestBody(
        private val file: File,
        private val contentType: String,
        private val onProgress: (Float) -> Unit
    ) : RequestBody() {
        override fun contentType() = contentType.toMediaType()
        override fun contentLength(): Long = file.length()

        override fun writeTo(sink: BufferedSink) {
            val total = contentLength().coerceAtLeast(1L)
            file.source().use { source ->
                var uploaded = 0L
                val buffer = okio.Buffer()
                while (true) {
                    val read = source.read(buffer, 8192L)
                    if (read == -1L) break
                    sink.write(buffer, read)
                    uploaded += read
                    onProgress((uploaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                }
            }
        }
    }
}
