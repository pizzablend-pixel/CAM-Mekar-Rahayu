package com.example.service

import com.example.data.model.PhotoCategory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class GoogleDriveFolderStructureTest {

    @Test
    fun formatUploadDateFolder_formatsIndonesianFullMonthDate() {
        val tz = TimeZone.getTimeZone("Asia/Jakarta")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.NOVEMBER, 21, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            "21 November 2026",
            IndonesianDateFormatter.formatUploadDateFolder(cal.timeInMillis, tz)
        )

        val janCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JANUARY, 5, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            "5 Januari 2026",
            IndonesianDateFormatter.formatUploadDateFolder(janCal.timeInMillis, tz)
        )

        val augCal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.AUGUST, 17, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(
            "17 Agustus 2026",
            IndonesianDateFormatter.formatUploadDateFolder(augCal.timeInMillis, tz)
        )
    }

    @Test
    fun ensureProjectWorkFolders_createsRootDateProjectAndFourStandardFolders() = runBlocking {
        val createdCalls = mutableListOf<Pair<String, String?>>()
        var idCounter = 1
        val service = GoogleDriveService { _, folderName, parentId ->
            createdCalls.add(folderName to parentId)
            "folder_${idCounter++}_${folderName.replace(" ", "_")}"
        }

        val cache = DriveFolderCache()
        val categories = PhotoCategory.workCategories.map { it.folderName }

        val result = service.ensureProjectWorkFolders(
            accessToken = "test-token",
            rootFolderIdInput = "custom_root_id",
            projectName = "Proyek Gardu 01",
            categoryFolderNames = categories,
            uploadDateFolderName = "21 November 2026",
            folderCache = cache
        )

        assertTrue(result.isSuccess)
        val folders = result.getOrThrow()
        assertEquals("custom_root_id", folders.rootFolderId)
        assertEquals("folder_1_21_November_2026", folders.dateFolderId)
        assertEquals("folder_2_Proyek_Gardu_01", folders.projectFolderId)

        // Verify exact hierarchy: custom_root_id -> 21 November 2026 -> Proyek Gardu 01 -> 4 work categories
        assertEquals(
            listOf(
                "21 November 2026" to "custom_root_id",
                "Proyek Gardu 01" to "folder_1_21_November_2026",
                "Before" to "folder_2_Proyek_Gardu_01",
                "Pengerjaan" to "folder_2_Proyek_Gardu_01",
                "After" to "folder_2_Proyek_Gardu_01",
                "Berita Acara" to "folder_2_Proyek_Gardu_01"
            ),
            createdCalls
        )

        // Second project on same upload date must reuse cached root & date folder
        createdCalls.clear()
        val secondResult = service.ensureProjectWorkFolders(
            accessToken = "test-token",
            rootFolderIdInput = "custom_root_id",
            projectName = "Proyek Panel 02",
            categoryFolderNames = categories,
            uploadDateFolderName = "21 November 2026",
            folderCache = cache
        )

        assertTrue(secondResult.isSuccess)
        val secondFolders = secondResult.getOrThrow()
        assertEquals(folders.dateFolderId, secondFolders.dateFolderId)
        assertEquals(
            listOf(
                "Proyek Panel 02" to "folder_1_21_November_2026",
                "Before" to secondFolders.projectFolderId,
                "Pengerjaan" to secondFolders.projectFolderId,
                "After" to secondFolders.projectFolderId,
                "Berita Acara" to secondFolders.projectFolderId
            ),
            createdCalls
        )
    }

    @Test
    fun ensureProjectWorkFolders_autoCreatesDefaultRootBeforeDateFolder() = runBlocking {
        val createdCalls = mutableListOf<Pair<String, String?>>()
        var idCounter = 1
        val service = GoogleDriveService { _, folderName, parentId ->
            createdCalls.add(folderName to parentId)
            "id_${idCounter++}"
        }

        val result = service.ensureProjectWorkFolders(
            accessToken = "test-token",
            rootFolderIdInput = "",
            projectName = "Instalasi A",
            categoryFolderNames = PhotoCategory.workCategories.map { it.folderName },
            uploadDateFolderName = "21 November 2026",
            folderCache = DriveFolderCache()
        )

        assertTrue(result.isSuccess)
        assertEquals(
            listOf(
                "FieldCam_Uploads" to null,
                "21 November 2026" to "id_1",
                "Instalasi A" to "id_2",
                "Before" to "id_3",
                "Pengerjaan" to "id_3",
                "After" to "id_3",
                "Berita Acara" to "id_3"
            ),
            createdCalls
        )
    }

    @Test
    fun driveFolderIdParser_extractsIdsFromShareUrlsAndRejectsInvalidInput() {
        assertEquals(
            FolderIdParseResult.Empty,
            DriveFolderIdParser.parse("   ")
        )
        assertEquals(
            FolderIdParseResult.Valid("1AbCdEfGhIjKlMnOpQrStUvWxYz_123"),
            DriveFolderIdParser.parse("1AbCdEfGhIjKlMnOpQrStUvWxYz_123")
        )
        assertEquals(
            FolderIdParseResult.Valid("1AbCdEfGhIjKlMnOpQrStUvWxYz-99"),
            DriveFolderIdParser.parse("https://drive.google.com/drive/folders/1AbCdEfGhIjKlMnOpQrStUvWxYz-99?usp=sharing")
        )
        assertEquals(
            FolderIdParseResult.Valid("0ALk9xYzAbCdEfGhIjKlMn"),
            DriveFolderIdParser.parse("https://drive.google.com/drive/u/2/folders/0ALk9xYzAbCdEfGhIjKlMn")
        )
        assertEquals(
            FolderIdParseResult.Valid("1XyZ_1234567890abcdef"),
            DriveFolderIdParser.parse("https://drive.google.com/open?id=1XyZ_1234567890abcdef&authuser=0")
        )

        // Reject untrusted hosts or query injection payloads
        assertTrue(DriveFolderIdParser.parse("https://evil.example.com/drive/folders/1AbCdEfGhIjKlMn") is FolderIdParseResult.Invalid)
        assertTrue(DriveFolderIdParser.parse("12345678' or '1'='1") is FolderIdParseResult.Invalid)
    }

    @Test
    fun ensureProjectWorkFolders_acceptsFullSharedFolderUrlAsCentralRoot() = runBlocking {
        val createdCalls = mutableListOf<Pair<String, String?>>()
        var idCounter = 1
        val service = GoogleDriveService { _, folderName, parentId ->
            createdCalls.add(folderName to parentId)
            "id_${idCounter++}"
        }

        val result = service.ensureProjectWorkFolders(
            accessToken = "member-account-token",
            rootFolderIdInput = "https://drive.google.com/drive/folders/1CentralTeamFolderId999?usp=sharing",
            projectName = "Proyek Tim 05",
            categoryFolderNames = PhotoCategory.workCategories.map { it.folderName },
            uploadDateFolderName = "21 November 2026",
            folderCache = DriveFolderCache()
        )

        assertTrue(result.isSuccess)
        val folders = result.getOrThrow()
        assertEquals("1CentralTeamFolderId999", folders.rootFolderId)
        assertEquals(
            listOf(
                "21 November 2026" to "1CentralTeamFolderId999",
                "Proyek Tim 05" to "id_1",
                "Before" to "id_2",
                "Pengerjaan" to "id_2",
                "After" to "id_2",
                "Berita Acara" to "id_2"
            ),
            createdCalls
        )
    }

    @Test
    fun teamConfigCodec_roundTripsAndExtractsFromWhatsAppMessage() {
        val encodedResult = DriveTeamConfigCodec.encode(
            clientId = "https://1234567890-abc.apps.googleusercontent.com/",
            centralFolderInput = "https://drive.google.com/drive/folders/1CentralTeamFolderId999?usp=sharing",
            folderLabel = "Dokumentasi Pusat"
        )
        assertTrue(encodedResult.isSuccess)
        val code = encodedResult.getOrThrow()
        assertTrue(code.startsWith(DriveTeamConfigCodec.PREFIX))

        val whatsappMessage = "Halo tim, silakan tempel kode ini di FieldCam Pro:\n\n$code\n\nTerima kasih!"
        val decodedResult = DriveTeamConfigCodec.decode(whatsappMessage)
        assertTrue(decodedResult.isSuccess)
        val config = decodedResult.getOrThrow()
        assertEquals("1234567890-abc.apps.googleusercontent.com", config.clientId)
        assertEquals("1CentralTeamFolderId999", config.centralFolderId)
        assertEquals("Dokumentasi Pusat", config.folderLabel)

        assertTrue(DriveTeamConfigCodec.decode("bukan kode tim").isFailure)
    }
}
