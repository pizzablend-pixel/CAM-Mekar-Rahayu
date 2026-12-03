package com.example.service

import com.example.data.local.PhotoEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.AllProjectsSyncSummary
import com.example.data.model.CategorySyncCount
import com.example.data.model.PhotoCategory
import com.example.data.model.ProjectSyncSummary
import com.example.data.model.SyncStatus

data class ProjectPhotoUploadItem(
    val project: ProjectEntity,
    val photo: PhotoEntity,
    val targetFolderName: String = project.name
)

object ProjectUploadPlanner {

    private val orderedCategories: List<PhotoCategory> = listOf(
        PhotoCategory.BEFORE,
        PhotoCategory.PENGERJAAN,
        PhotoCategory.AFTER,
        PhotoCategory.BERITA_ACARA,
        PhotoCategory.UMUM
    )

    fun categorySortOrder(category: PhotoCategory): Int {
        val idx = orderedCategories.indexOf(category)
        return if (idx >= 0) idx else orderedCategories.size
    }

    fun sortPhotosForStructuredUpload(photos: List<PhotoEntity>): List<PhotoEntity> {
        return photos.sortedWith(
            compareBy<PhotoEntity> { categorySortOrder(PhotoCategory.fromKey(it.category)) }
                .thenBy { it.capturedAt }
                .thenBy { it.id }
        )
    }

    fun summarizeAllProjects(
        projects: List<ProjectEntity>,
        allPhotos: List<PhotoEntity>
    ): AllProjectsSyncSummary {
        val photosByProject = allPhotos.groupBy { it.projectId }
        val projectSummaries = LinkedHashMap<Long, ProjectSyncSummary>()

        var projectsWithPhotos = 0
        var projectsWithPending = 0

        projects.forEach { project ->
            val projectPhotos = photosByProject[project.id].orEmpty()
            val uploadedInProject = projectPhotos.count { it.syncStatus == SyncStatus.UPLOADED.name }
            val pendingInProject = (projectPhotos.size - uploadedInProject).coerceAtLeast(0)

            if (projectPhotos.isNotEmpty()) projectsWithPhotos++
            if (pendingInProject > 0) projectsWithPending++

            val perCategoryMap = orderedCategories.associateWith { cat ->
                val catPhotos = projectPhotos.filter { PhotoCategory.fromKey(it.category) == cat }
                CategorySyncCount(
                    category = cat,
                    totalCount = catPhotos.size,
                    uploadedCount = catPhotos.count { it.syncStatus == SyncStatus.UPLOADED.name }
                )
            }

            projectSummaries[project.id] = ProjectSyncSummary(
                projectId = project.id,
                projectName = project.name,
                totalPhotos = projectPhotos.size,
                uploadedPhotos = uploadedInProject,
                categoryCounts = perCategoryMap
            )
        }

        val validProjectIds = projects.map { it.id }.toSet()
        val scopedPhotos = allPhotos.filter { it.projectId in validProjectIds }
        val totalUploaded = scopedPhotos.count { it.syncStatus == SyncStatus.UPLOADED.name }
        val totalPending = (scopedPhotos.size - totalUploaded).coerceAtLeast(0)

        val globalCategoryCounts = buildList {
            PhotoCategory.workCategories.forEach { cat ->
                val catPhotos = scopedPhotos.filter { PhotoCategory.fromKey(it.category) == cat }
                add(
                    CategorySyncCount(
                        category = cat,
                        totalCount = catPhotos.size,
                        uploadedCount = catPhotos.count { it.syncStatus == SyncStatus.UPLOADED.name }
                    )
                )
            }
            val umumPhotos = scopedPhotos.filter { PhotoCategory.fromKey(it.category) == PhotoCategory.UMUM }
            if (umumPhotos.isNotEmpty()) {
                add(
                    CategorySyncCount(
                        category = PhotoCategory.UMUM,
                        totalCount = umumPhotos.size,
                        uploadedCount = umumPhotos.count { it.syncStatus == SyncStatus.UPLOADED.name }
                    )
                )
            }
        }

        return AllProjectsSyncSummary(
            totalProjects = projects.size,
            projectsWithPhotos = projectsWithPhotos,
            projectsWithPending = projectsWithPending,
            totalPhotos = scopedPhotos.size,
            uploadedPhotos = totalUploaded,
            pendingPhotos = totalPending,
            categoryCounts = globalCategoryCounts,
            projectSummaries = projectSummaries
        )
    }

    /**
     * Builds a deterministic upload queue across ALL projects, ordered by:
     * Project -> Before -> Pengerjaan -> After -> Berita Acara -> Umum -> capturedAt ascending.
     */
    fun buildAllProjectsUploadQueue(
        projects: List<ProjectEntity>,
        allPhotos: List<PhotoEntity>,
        includeUploaded: Boolean = false
    ): List<ProjectPhotoUploadItem> {
        val photosByProject = allPhotos.groupBy { it.projectId }
        val result = mutableListOf<ProjectPhotoUploadItem>()

        projects.forEach { project ->
            val projectPhotos = photosByProject[project.id].orEmpty()
                .filter { photo ->
                    includeUploaded || photo.syncStatus != SyncStatus.UPLOADED.name
                }
            val ordered = sortPhotosForStructuredUpload(projectPhotos)
            ordered.forEach { photo ->
                result.add(ProjectPhotoUploadItem(project = project, photo = photo))
            }
        }

        return result
    }
}
