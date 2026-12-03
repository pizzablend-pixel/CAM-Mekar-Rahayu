package com.example.service

import com.example.data.local.ProjectEntity

enum class ProjectCompletionStatus(
    val label: String,
    val suffix: String,
    val description: String
) {
    SELESAI(
        label = "Selesai",
        suffix = "_Selesai",
        description = "Pekerjaan proyek sudah tuntas"
    ),
    BELUM_SELESAI(
        label = "Belum Selesai",
        suffix = "_Belum Selesai",
        description = "Proyek masih berlanjut / belum tuntas"
    )
}

object ProjectFolderNameFormatter {

    private val trailingStatusRegex = Regex(
        pattern = """[\s_-]*(?:\(\s*)?(?:belum[\s_]+selesai|selesai)(?:\s*\))?[\s_-]*$""",
        option = RegexOption.IGNORE_CASE
    )

    private val detectBelumSelesaiRegex = Regex(
        pattern = """(?:_|[\s(])belum[\s_]+selesai\)?\s*$""",
        option = RegexOption.IGNORE_CASE
    )

    private val detectSelesaiRegex = Regex(
        pattern = """(?:_|[\s(])selesai\)?\s*$""",
        option = RegexOption.IGNORE_CASE
    )

    /**
     * Strips any existing trailing `_Selesai` or `_Belum Selesai` status marker so
     * repeated edits or re-uploads never produce duplicated suffixes.
     */
    fun stripStatusSuffix(rawName: String): String {
        var current = rawName.trim()
        while (current.isNotEmpty()) {
            val next = trailingStatusRegex.replace(current, "").trim().trimEnd('_', '-')
            if (next == current) break
            current = next
        }
        return current
    }

    /**
     * Detects whether a project name already carries a `_Selesai` or `_Belum Selesai` marker.
     */
    fun detectStatusFromName(rawName: String): ProjectCompletionStatus? {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return null
        return when {
            detectBelumSelesaiRegex.containsMatchIn(trimmed) -> ProjectCompletionStatus.BELUM_SELESAI
            detectSelesaiRegex.containsMatchIn(trimmed) -> ProjectCompletionStatus.SELESAI
            else -> null
        }
    }

    /**
     * Produces the final Drive project folder name with `_Selesai` or `_Belum Selesai` appended.
     */
    fun formatFolderName(
        rawProjectName: String,
        status: ProjectCompletionStatus
    ): String {
        val base = stripStatusSuffix(rawProjectName).ifBlank {
            rawProjectName.trim().ifBlank { "FieldCam_Project" }
        }
        return "$base${status.suffix}"
    }

    /**
     * Helper for quick status-tag chips when editing an unsent project name.
     * Selecting the already-applied status removes the suffix; selecting the other replaces it.
     */
    fun applyOrToggleManualTag(
        currentInput: String,
        status: ProjectCompletionStatus
    ): String {
        val trimmed = currentInput.trim()
        if (trimmed.isEmpty()) return ""
        val existing = detectStatusFromName(trimmed)
        val base = stripStatusSuffix(trimmed).ifBlank { trimmed }
        return if (existing == status) {
            base
        } else {
            "$base${status.suffix}"
        }
    }

    /**
     * A project's name can be manually edited while it has not yet been sent to Google Drive.
     */
    fun canEditProjectName(
        project: ProjectEntity,
        uploadedPhotosCount: Int
    ): Boolean {
        return uploadedPhotosCount == 0 && project.driveFolderId.isNullOrBlank()
    }
}
