package com.example.service

import com.example.data.local.ProjectEntity
import com.example.data.model.PhotoCategory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectFolderNameFormatterTest {

    @Test
    fun formatFolderName_appendsSelesaiAndBelumSelesaiSuffixes() {
        assertEquals(
            "Proyek Gardu 01_Selesai",
            ProjectFolderNameFormatter.formatFolderName(
                rawProjectName = "Proyek Gardu 01",
                status = ProjectCompletionStatus.SELESAI
            )
        )
        assertEquals(
            "Proyek Gardu 01_Belum Selesai",
            ProjectFolderNameFormatter.formatFolderName(
                rawProjectName = "Proyek Gardu 01",
                status = ProjectCompletionStatus.BELUM_SELESAI
            )
        )
    }

    @Test
    fun formatFolderName_replacesExistingSuffixWithoutDuplicating() {
        assertEquals(
            "Proyek Panel 02_Selesai",
            ProjectFolderNameFormatter.formatFolderName(
                rawProjectName = "Proyek Panel 02_Belum Selesai",
                status = ProjectCompletionStatus.SELESAI
            )
        )
        assertEquals(
            "Proyek Panel 02_Belum Selesai",
            ProjectFolderNameFormatter.formatFolderName(
                rawProjectName = "Proyek Panel 02_Belum Selesai",
                status = ProjectCompletionStatus.BELUM_SELESAI
            )
        )
        assertEquals(
            "Proyek Panel 02_Belum Selesai",
            ProjectFolderNameFormatter.formatFolderName(
                rawProjectName = "Proyek Panel 02_Selesai",
                status = ProjectCompletionStatus.BELUM_SELESAI
            )
        )
        assertEquals(
            "Proyek Panel 02_Selesai",
            ProjectFolderNameFormatter.formatFolderName(
                rawProjectName = "Proyek Panel 02_belum selesai_selesai",
                status = ProjectCompletionStatus.SELESAI
            )
        )
    }

    @Test
    fun detectStatusFromName_recognizesManualStatusTags() {
        assertNull(ProjectFolderNameFormatter.detectStatusFromName("Proyek Gardu 01"))
        assertEquals(
            ProjectCompletionStatus.BELUM_SELESAI,
            ProjectFolderNameFormatter.detectStatusFromName("Proyek Gardu 01_Belum Selesai")
        )
        assertEquals(
            ProjectCompletionStatus.SELESAI,
            ProjectFolderNameFormatter.detectStatusFromName("Proyek Gardu 01_Selesai")
        )
        assertEquals(
            ProjectCompletionStatus.BELUM_SELESAI,
            ProjectFolderNameFormatter.detectStatusFromName("Proyek Gardu 01 (Belum Selesai)")
        )
    }

    @Test
    fun applyOrToggleManualTag_switchesAndTogglesCleanly() {
        val taggedUnfinished = ProjectFolderNameFormatter.applyOrToggleManualTag(
            currentInput = "Instalasi Kabel",
            status = ProjectCompletionStatus.BELUM_SELESAI
        )
        assertEquals("Instalasi Kabel_Belum Selesai", taggedUnfinished)

        val switchedFinished = ProjectFolderNameFormatter.applyOrToggleManualTag(
            currentInput = taggedUnfinished,
            status = ProjectCompletionStatus.SELESAI
        )
        assertEquals("Instalasi Kabel_Selesai", switchedFinished)

        val toggledOff = ProjectFolderNameFormatter.applyOrToggleManualTag(
            currentInput = switchedFinished,
            status = ProjectCompletionStatus.SELESAI
        )
        assertEquals("Instalasi Kabel", toggledOff)
    }

    @Test
    fun canEditProjectName_trueOnlyWhenUnsent() {
        val unsent = ProjectEntity(id = 1L, name = "Proyek Baru", driveFolderId = null)
        assertTrue(ProjectFolderNameFormatter.canEditProjectName(unsent, uploadedPhotosCount = 0))

        val partiallyUploaded = ProjectEntity(id = 2L, name = "Proyek Berjalan", driveFolderId = null)
        assertFalse(ProjectFolderNameFormatter.canEditProjectName(partiallyUploaded, uploadedPhotosCount = 1))

        val alreadyLinkedToDrive = ProjectEntity(
            id = 3L,
            name = "Proyek Terkirim_Selesai",
            driveFolderId = "drive_folder_123"
        )
        assertFalse(ProjectFolderNameFormatter.canEditProjectName(alreadyLinkedToDrive, uploadedPhotosCount = 0))
    }

    @Test
    fun ensureProjectWorkFolders_usesFormattedStatusFolderNameInDriveHierarchy() = runBlocking {
        val createdCalls = mutableListOf<Pair<String, String?>>()
        var idCounter = 1
        val service = GoogleDriveService { _, folderName, parentId ->
            createdCalls.add(folderName to parentId)
            "id_${idCounter++}"
        }

        val targetFolderName = ProjectFolderNameFormatter.formatFolderName(
            rawProjectName = "Perbaikan Gardu 07",
            status = ProjectCompletionStatus.BELUM_SELESAI
        )

        val result = service.ensureProjectWorkFolders(
            accessToken = "token",
            rootFolderIdInput = "central_root",
            projectName = targetFolderName,
            categoryFolderNames = PhotoCategory.workCategories.map { it.folderName },
            uploadDateFolderName = "21 November 2026",
            folderCache = DriveFolderCache()
        )

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(
                "21 November 2026" to "central_root",
                "Perbaikan Gardu 07_Belum Selesai" to "id_1",
                "Before" to "id_2",
                "Pengerjaan" to "id_2",
                "After" to "id_2",
                "Berita Acara" to "id_2"
            ),
            createdCalls
        )
    }
}
