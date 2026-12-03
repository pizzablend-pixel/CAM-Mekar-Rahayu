package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val location: String = "",
    val spkNumber: String = "",
    val notes: String = "",
    val driveFolderId: String? = null,
    val driveFolderLink: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "photos",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["projectId"]), Index(value = ["category"])]
)
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val projectId: Long,
    val category: String,
    val fileName: String,
    val filePath: String,
    val capturedAt: Long = System.currentTimeMillis(),
    val formattedDateTime: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val azimuth: Int = 0,
    val cardinalDirection: String = "N",
    val address: String = "",
    val note: String = "",
    val syncStatus: String = "NOT_UPLOADED",
    val driveFileId: String? = null,
    val driveWebLink: String? = null,
    val driveFolderLink: String? = null,
    val fileSizeBytes: Long = 0L,
    val isPreCompressed: Boolean = false
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    suspend fun getAllProjectsOnce(): List<ProjectEntity>

    @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
    suspend fun getProjectById(id: Long): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    suspend fun getProjectCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("UPDATE projects SET driveFolderId = :folderId, driveFolderLink = :folderLink, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateDriveFolder(
        projectId: Long,
        folderId: String,
        folderLink: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE projects SET name = :name, driveFolderId = :folderId, driveFolderLink = :folderLink, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun updateNameAndDriveFolder(
        projectId: Long,
        name: String,
        folderId: String,
        folderLink: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM photos WHERE projectId = :projectId ORDER BY capturedAt DESC")
    fun observePhotosByProject(projectId: Long): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos ORDER BY capturedAt DESC")
    fun observeAllPhotos(): Flow<List<PhotoEntity>>

    @Query("SELECT * FROM photos ORDER BY capturedAt ASC")
    suspend fun getAllPhotosOnce(): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE projectId = :projectId ORDER BY capturedAt DESC")
    suspend fun getPhotosByProjectOnce(projectId: Long): List<PhotoEntity>

    @Query("SELECT * FROM photos WHERE id = :photoId LIMIT 1")
    suspend fun getPhotoById(photoId: Long): PhotoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PhotoEntity): Long

    @Query("UPDATE photos SET category = :newCategory WHERE id = :photoId")
    suspend fun updatePhotoCategory(photoId: Long, newCategory: String)

    @Query(
        "UPDATE photos SET syncStatus = :status, driveFileId = :fileId, driveWebLink = :webLink, driveFolderLink = :folderLink WHERE id = :photoId"
    )
    suspend fun updatePhotoSync(
        photoId: Long,
        status: String,
        fileId: String? = null,
        webLink: String? = null,
        folderLink: String? = null
    )

    @Query("UPDATE photos SET syncStatus = :status WHERE id = :photoId")
    suspend fun updatePhotoSyncStatusOnly(photoId: Long, status: String)

    @Query("DELETE FROM photos WHERE id = :photoId")
    suspend fun deletePhotoById(photoId: Long)
}

@Database(
    entities = [ProjectEntity::class, PhotoEntity::class],
    version = 2,
    exportSchema = false
)
abstract class FieldCamDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
    abstract fun photoDao(): PhotoDao

    companion object {
        @Volatile
        private var INSTANCE: FieldCamDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE photos ADD COLUMN isPreCompressed INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        fun getInstance(context: Context): FieldCamDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FieldCamDatabase::class.java,
                    "fieldcam_pro.db"
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
