package id.neotica.forumpublisher.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DraftDao {
    @Query("SELECT * FROM drafts ORDER BY updatedAt DESC")
    fun observeDrafts(): Flow<List<DraftEntity>>

    @Query("SELECT * FROM drafts WHERE id = :id")
    fun observeDraft(id: Long): Flow<DraftEntity?>

    @Query("SELECT * FROM drafts WHERE id = :id")
    suspend fun getDraft(id: Long): DraftEntity?

    @Query("SELECT * FROM drafts WHERE editingSlug = :slug LIMIT 1")
    suspend fun findEditingDraft(slug: String): DraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraft(draft: DraftEntity): Long

    @Update
    suspend fun updateDraft(draft: DraftEntity)

    @Delete
    suspend fun deleteDraft(draft: DraftEntity)

    @Query("SELECT * FROM draft_images WHERE draftId = :draftId ORDER BY kind DESC, slot ASC")
    fun observeImages(draftId: Long): Flow<List<DraftImageEntity>>

    @Query("SELECT * FROM draft_images WHERE draftId = :draftId ORDER BY kind DESC, slot ASC")
    suspend fun getImages(draftId: Long): List<DraftImageEntity>

    @Insert
    suspend fun insertImage(image: DraftImageEntity): Long

    @Update
    suspend fun updateImage(image: DraftImageEntity)

    @Delete
    suspend fun deleteImage(image: DraftImageEntity)
}
