package com.example.service

import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.PhotoCategory
import com.example.data.model.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectUploadPlannerTest {

    private fun samplePhoto(
        id: Long,
        projectId: Long,
        category: PhotoCategory,
        status: SyncStatus = SyncStatus.NOT_UPLOADED,
        capturedAt: Long = id * 1000L
    ): PhotoEntity {
        return PhotoEntity(
            id = id,
            projectId = projectId,
            category = category.name,
            fileName = "photo_${projectId}_${category.fileToken}_$id.jpg",
            filePath = "/tmp/photo_$id.jpg",
            capturedAt = capturedAt,
            formattedDateTime = "21 Nov 2026 10:00:00 WIB",
            syncStatus = status.name
        )
    }

    @Test
    fun buildAllProjectsUploadQueue_ordersCategoriesBeforePengerjaanAfterBeritaAcaraAcrossAllProjects() {
        val projectA = ProjectEntity(id = 1L, name = "Proyek Gardu A")
        val projectB = ProjectEntity(id = 2L, name = "Proyek Panel B")

        val photos = listOf(
            // Project A out of order + one already uploaded
            samplePhoto(10L, 1L, PhotoCategory.BERITA_ACARA, SyncStatus.NOT_UPLOADED, capturedAt = 4000L),
            samplePhoto(11L, 1L, PhotoCategory.AFTER, SyncStatus.FAILED, capturedAt = 3000L),
            samplePhoto(12L, 1L, PhotoCategory.BEFORE, SyncStatus.NOT_UPLOADED, capturedAt = 2000L),
            samplePhoto(13L, 1L, PhotoCategory.BEFORE, SyncStatus.NOT_UPLOADED, capturedAt = 1000L),
            samplePhoto(14L, 1L, PhotoCategory.PENGERJAAN, SyncStatus.UPLOADED, capturedAt = 2500L),
            samplePhoto(15L, 1L, PhotoCategory.PENGERJAAN, SyncStatus.NOT_UPLOADED, capturedAt = 2600L),
            // Project B out of order
            samplePhoto(20L, 2L, PhotoCategory.UMUM, SyncStatus.NOT_UPLOADED, capturedAt = 5000L),
            samplePhoto(21L, 2L, PhotoCategory.BERITA_ACARA, SyncStatus.NOT_UPLOADED, capturedAt = 4500L),
            samplePhoto(22L, 2L, PhotoCategory.BEFORE, SyncStatus.NOT_UPLOADED, capturedAt = 1500L)
        )

        val queue = ProjectUploadPlanner.buildAllProjectsUploadQueue(
            projects = listOf(projectA, projectB),
            allPhotos = photos,
            includeUploaded = false
        )

        // Photo 14 is UPLOADED so it must be excluded -> 8 photos remaining
        assertEquals(8, queue.size)

        val expectedIdsInOrder = listOf(
            // Project A: Before (1000ms then 2000ms), Pengerjaan (2600ms), After (3000ms), BA (4000ms)
            13L, 12L, 15L, 11L, 10L,
            // Project B: Before, BA, Umum
            22L, 21L, 20L
        )
        assertEquals(expectedIdsInOrder, queue.map { it.photo.id })
        assertEquals(listOf(1L, 1L, 1L, 1L, 1L, 2L, 2L, 2L), queue.map { it.project.id })
    }

    @Test
    fun summarizeAllProjects_aggregatesAllFourWorkCategoriesAndProjectCounts() {
        val projectA = ProjectEntity(id = 1L, name = "Proyek A")
        val projectB = ProjectEntity(id = 2L, name = "Proyek B")
        val emptyProject = ProjectEntity(id = 3L, name = "Proyek Kosong")

        val photos = listOf(
            samplePhoto(1L, 1L, PhotoCategory.BEFORE, SyncStatus.UPLOADED),
            samplePhoto(2L, 1L, PhotoCategory.PENGERJAAN, SyncStatus.NOT_UPLOADED),
            samplePhoto(3L, 1L, PhotoCategory.AFTER, SyncStatus.NOT_UPLOADED),
            samplePhoto(4L, 1L, PhotoCategory.BERITA_ACARA, SyncStatus.UPLOADED),
            samplePhoto(5L, 2L, PhotoCategory.BEFORE, SyncStatus.UPLOADED),
            samplePhoto(6L, 2L, PhotoCategory.BERITA_ACARA, SyncStatus.FAILED)
        )

        val summary = ProjectUploadPlanner.summarizeAllProjects(
            projects = listOf(projectA, projectB, emptyProject),
            allPhotos = photos
        )

        assertEquals(3, summary.totalProjects)
        assertEquals(2, summary.projectsWithPhotos)
        assertEquals(2, summary.projectsWithPending)
        assertEquals(6, summary.totalPhotos)
        assertEquals(3, summary.uploadedPhotos)
        assertEquals(3, summary.pendingPhotos)
        assertFalse(summary.isAllUploaded)

        val byCat = summary.categoryCounts.associateBy { it.category }
        assertEquals(2, byCat[PhotoCategory.BEFORE]?.totalCount)
        assertEquals(2, byCat[PhotoCategory.BEFORE]?.uploadedCount)
        assertEquals(0, byCat[PhotoCategory.BEFORE]?.pendingCount)

        assertEquals(1, byCat[PhotoCategory.PENGERJAAN]?.totalCount)
        assertEquals(1, byCat[PhotoCategory.PENGERJAAN]?.pendingCount)

        assertEquals(1, byCat[PhotoCategory.AFTER]?.totalCount)
        assertEquals(1, byCat[PhotoCategory.AFTER]?.pendingCount)

        assertEquals(2, byCat[PhotoCategory.BERITA_ACARA]?.totalCount)
        assertEquals(1, byCat[PhotoCategory.BERITA_ACARA]?.uploadedCount)
        assertEquals(1, byCat[PhotoCategory.BERITA_ACARA]?.pendingCount)
    }

    @Test
    fun summarizeAllProjects_marksIsAllUploadedTrueWhenEveryPhotoIsSynced() {
        val project = ProjectEntity(id = 1L, name = "Proyek Selesai")
        val photos = listOf(
            samplePhoto(1L, 1L, PhotoCategory.BEFORE, SyncStatus.UPLOADED),
            samplePhoto(2L, 1L, PhotoCategory.PENGERJAAN, SyncStatus.UPLOADED),
            samplePhoto(3L, 1L, PhotoCategory.AFTER, SyncStatus.UPLOADED),
            samplePhoto(4L, 1L, PhotoCategory.BERITA_ACARA, SyncStatus.UPLOADED)
        )

        val summary = ProjectUploadPlanner.summarizeAllProjects(listOf(project), photos)
        assertTrue(summary.isAllUploaded)
        assertEquals(0, summary.pendingPhotos)
        assertEquals(0, summary.projectsWithPending)
        assertTrue(summary.projectSummaries[1L]?.isFullyUploaded == true)
    }
}
