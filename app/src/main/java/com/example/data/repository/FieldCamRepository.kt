package com.example.data.repository

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.FieldCamDatabase
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class FieldCamRepository(private val context: Context) {

    private val database = FieldCamDatabase.getInstance(context)
    private val projectDao = database.projectDao()
    private val photoDao = database.photoDao()

    private val photosDir: File
        get() = File(context.filesDir, "photos").apply { if (!exists()) mkdirs() }

    val allProjects: Flow<List<ProjectEntity>> = projectDao.observeAllProjects()
    val allPhotos: Flow<List<PhotoEntity>> = photoDao.observeAllPhotos()

    fun observePhotosForProject(projectId: Long): Flow<List<PhotoEntity>> {
        return photoDao.observePhotosByProject(projectId)
    }

    suspend fun ensureDefaultProject(): Long {
        if (projectDao.getProjectCount() == 0) {
            return projectDao.insertProject(
                ProjectEntity(
                    name = "Proyek Lapangan 01",
                    location = "Area Kerja Utama",
                    spkNumber = "SPK-2026-001",
                    notes = "Dokumentasi inspeksi dan pengerjaan lapangan"
                )
            )
        }
        return projectDao.getProjectById(1L)?.id ?: 1L
    }

    suspend fun getProjectById(id: Long): ProjectEntity? = projectDao.getProjectById(id)

    suspend fun getAllProjectsOnce(): List<ProjectEntity> = projectDao.getAllProjectsOnce()

    suspend fun getAllPhotosOnce(): List<PhotoEntity> = photoDao.getAllPhotosOnce()

    suspend fun createProject(
        name: String,
        location: String,
        spkNumber: String,
        notes: String
    ): Long {
        return projectDao.insertProject(
            ProjectEntity(
                name = name.trim().ifEmpty { "Proyek Baru" },
                location = location.trim(),
                spkNumber = spkNumber.trim(),
                notes = notes.trim()
            )
        )
    }

    suspend fun updateProject(project: ProjectEntity) {
        projectDao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateProjectDriveFolder(projectId: Long, folderId: String, folderLink: String) {
        projectDao.updateDriveFolder(projectId, folderId, folderLink)
    }

    suspend fun updateProjectNameAndDriveFolder(
        projectId: Long,
        name: String,
        folderId: String,
        folderLink: String
    ) {
        projectDao.updateNameAndDriveFolder(projectId, name, folderId, folderLink)
    }

    suspend fun deleteProject(projectId: Long) {
        val photos = photoDao.getPhotosByProjectOnce(projectId)
        withContext(Dispatchers.IO) {
            photos.forEach { photo ->
                runCatching { File(photo.filePath).delete() }
            }
        }
        projectDao.deleteProjectById(projectId)
    }

    suspend fun saveBakedPhoto(
        bitmap: Bitmap,
        fileName: String,
        projectName: String,
        saveToGallery: Boolean,
        jpegQuality: Int = 92
    ): Pair<File, Long> = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName)
        val outFile = File(photosDir, safeName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(1, 100), fos)
            fos.flush()
        }

        if (saveToGallery) {
            exportToMediaStoreGallery(outFile, safeName, projectName)
        }

        outFile to outFile.length()
    }

    private fun exportToMediaStoreGallery(sourceFile: File, fileName: String, projectName: String) {
        runCatching {
            val safeFolder = sanitizeFolderName(projectName)
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_DCIM}/FieldCamPro/$safeFolder"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                }
            }
        }
    }

    suspend fun insertPhotoRecord(photo: PhotoEntity): Long = photoDao.insertPhoto(photo)

    suspend fun getPhotoById(photoId: Long): PhotoEntity? = photoDao.getPhotoById(photoId)

    suspend fun getPhotosByProjectOnce(projectId: Long): List<PhotoEntity> =
        photoDao.getPhotosByProjectOnce(projectId)

    suspend fun movePhotoCategory(photoId: Long, newCategory: String) {
        photoDao.updatePhotoCategory(photoId, newCategory)
    }

    suspend fun updatePhotoSync(
        photoId: Long,
        status: String,
        fileId: String? = null,
        webLink: String? = null,
        folderLink: String? = null
    ) {
        photoDao.updatePhotoSync(photoId, status, fileId, webLink, folderLink)
    }

    suspend fun updatePhotoSyncStatusOnly(photoId: Long, status: String) {
        photoDao.updatePhotoSyncStatusOnly(photoId, status)
    }

    suspend fun deletePhoto(photo: PhotoEntity) {
        withContext(Dispatchers.IO) {
            runCatching { File(photo.filePath).delete() }
        }
        photoDao.deletePhotoById(photo.id)
    }

    companion object {
        fun sanitizeFileName(raw: String): String {
            return raw
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .replace(Regex("_+"), "_")
                .trim('_')
                .ifBlank { "FieldCam_${System.currentTimeMillis()}.jpg" }
        }

        fun sanitizeFolderName(raw: String): String {
            return raw
                .replace(Regex("[^A-Za-z0-9 _-]"), "")
                .trim()
                .ifBlank { "Umum" }
        }
    }
}
