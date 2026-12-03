package com.example.service

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.PhotoCategory
import java.io.File
import java.net.URLEncoder

object WhatsAppShareHelper {

    fun shareSinglePhoto(
        context: Context,
        photo: PhotoEntity,
        project: ProjectEntity?
    ) {
        val file = File(photo.filePath)
        if (!file.exists()) {
            Toast.makeText(context, "File foto tidak ditemukan.", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = fileToContentUri(context, file)
        val cat = PhotoCategory.fromKey(photo.category)
        val caption = buildString {
            append("*Laporan Dokumentasi FieldCam Pro*\n")
            if (project != null) {
                append("Proyek: ${project.name}\n")
                if (project.spkNumber.isNotBlank()) append("No. SPK: ${project.spkNumber}\n")
            }
            append("Kategori: ${cat.displayName}\n")
            append("Waktu: ${photo.formattedDateTime}\n")
            if (photo.address.isNotBlank()) append("Lokasi: ${photo.address}\n")
            if (!photo.driveWebLink.isNullOrBlank()) append("Link Drive: ${photo.driveWebLink}\n")
        }.trim()

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        launchWhatsAppOrChooser(context, intent, "Bagikan Foto ke WhatsApp")
    }

    fun shareMultiplePhotos(
        context: Context,
        photos: List<PhotoEntity>,
        project: ProjectEntity?,
        categoryFilter: PhotoCategory? = null
    ) {
        val uris = ArrayList<Uri>()
        photos.forEach { photo ->
            val file = File(photo.filePath)
            if (file.exists()) {
                uris.add(fileToContentUri(context, file))
            }
        }
        if (uris.isEmpty()) {
            Toast.makeText(context, "Belum ada foto untuk dibagikan.", Toast.LENGTH_SHORT).show()
            return
        }

        val caption = buildProjectSummaryText(project, photos, categoryFilter)
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uris.first())
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/jpeg"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        launchWhatsAppOrChooser(context, intent, "Bagikan Dokumentasi ke WhatsApp")
    }

    fun shareSummaryAndDriveLinkViaWaMe(
        context: Context,
        project: ProjectEntity?,
        photos: List<PhotoEntity>,
        categoryFilter: PhotoCategory? = null
    ) {
        val text = buildProjectSummaryText(project, photos, categoryFilter)
        val encoded = URLEncoder.encode(text, "UTF-8")
        val waUrl = "https://wa.me/?text=$encoded"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl))
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(fallback, "Bagikan Ringkasan Laporan"))
        }
    }

    fun buildProjectSummaryText(
        project: ProjectEntity?,
        photos: List<PhotoEntity>,
        categoryFilter: PhotoCategory?
    ): String {
        val beforeCount = photos.count { it.category == PhotoCategory.BEFORE.name }
        val workCount = photos.count { it.category == PhotoCategory.PENGERJAAN.name }
        val afterCount = photos.count { it.category == PhotoCategory.AFTER.name }
        val baCount = photos.count { it.category == PhotoCategory.BERITA_ACARA.name }
        val latestPhoto = photos.firstOrNull()
        val driveLink = project?.driveFolderLink
            ?: photos.firstNotNullOfOrNull { it.driveFolderLink }

        return buildString {
            append("*REKAP DOKUMENTASI FIELDCAM PRO*\n")
            append("Proyek: ${project?.name ?: "Dokumentasi Lapangan"}\n")
            if (!project?.spkNumber.isNullOrBlank()) {
                append("No. SPK: ${project?.spkNumber}\n")
            }
            if (!project?.location.isNullOrBlank()) {
                append("Area: ${project?.location}\n")
            }
            if (categoryFilter != null) {
                append("Kategori: ${categoryFilter.displayName} (${photos.size} foto)\n")
            } else {
                append("\n*Ringkasan Foto (${photos.size} total):*\n")
                append("• Before: $beforeCount foto\n")
                append("• Pengerjaan: $workCount foto\n")
                append("• After: $afterCount foto\n")
                append("• Berita Acara: $baCount foto\n")
            }
            if (latestPhoto != null) {
                append("\nWaktu Terakhir: ${latestPhoto.formattedDateTime}\n")
                if (latestPhoto.address.isNotBlank()) {
                    append("Lokasi GPS: ${latestPhoto.address}\n")
                }
            }
            if (!driveLink.isNullOrBlank()) {
                append("\n*Folder Google Drive:*\n$driveLink")
            } else {
                append("\n(Belum diupload ke Google Drive)")
            }
        }.trim()
    }

    private fun fileToContentUri(context: Context, file: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    private fun launchWhatsAppOrChooser(context: Context, intent: Intent, chooserTitle: String) {
        val waPackage = resolveInstalledWhatsAppPackage(context)
        if (waPackage != null) {
            intent.setPackage(waPackage)
            runCatching {
                context.startActivity(intent)
                return
            }
        }
        intent.setPackage(null)
        runCatching {
            context.startActivity(Intent.createChooser(intent, chooserTitle))
        }.onFailure {
            Toast.makeText(context, "Tidak ada aplikasi berbagi yang tersedia.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun resolveInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        val candidates = listOf("com.whatsapp", "com.whatsapp.w4b")
        return candidates.firstOrNull { pkg ->
            runCatching {
                pm.getPackageInfo(pkg, PackageManager.GET_ACTIVITIES)
                true
            }.getOrDefault(false)
        }
    }
}
