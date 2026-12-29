package id.neotica.forumpublisher.data.local

import android.content.Context
import id.neotica.forumpublisher.domain.ForumFrontmatter
import id.neotica.forumpublisher.domain.ForumTopic
import id.neotica.forumpublisher.domain.PostPrefix
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class DraftRepository(
    private val context: Context,
    private val dao: DraftDao,
    private val settingsRepository: SettingsRepository,
) {
    fun observeDrafts(): Flow<List<DraftEntity>> = dao.observeDrafts()

    fun observeDraft(id: Long): Flow<DraftEntity?> = dao.observeDraft(id)

    fun observeImages(draftId: Long): Flow<List<DraftImageEntity>> = dao.observeImages(draftId)

    suspend fun getDraft(id: Long): DraftEntity? = dao.getDraft(id)

    suspend fun getImages(draftId: Long): List<DraftImageEntity> = dao.getImages(draftId)

    suspend fun findEditingDraft(slug: String): DraftEntity? = dao.findEditingDraft(slug)

    suspend fun createNewDraft(): Long {
        val settings = settingsRepository.settings.value
        val now = System.currentTimeMillis()
        val draft = DraftEntity(
            author = settings.author,
            role = settings.role,
            date = LocalDate.now().toString(),
            createdAt = now,
            updatedAt = now,
        )
        return dao.insertDraft(draft)
    }

    /** Creates a local draft mirroring a published post so it can be edited and re-committed. */
    suspend fun createEditingDraft(
        fileName: String,
        slug: String,
        title: String,
        summary: String,
        topic: String,
        prefix: String,
        tags: String,
        body: String,
        author: String,
        role: String,
        date: String,
        sticky: Boolean,
        coverMarkdownPath: String?,
        showCover: Boolean,
    ): Long {
        val existing = dao.findEditingDraft(slug)
        if (existing != null) return existing.id
        val now = System.currentTimeMillis()
        return dao.insertDraft(
            DraftEntity(
                title = title,
                slug = slug,
                summary = summary,
                topic = topic.trim().ifBlank { ForumTopic.HOLOMARKET.value },
                prefix = PostPrefix.resolve(prefix).value,
                tags = tags,
                body = body,
                author = author.ifBlank { ForumFrontmatter.DEFAULT_AUTHOR },
                role = role.ifBlank { ForumFrontmatter.DEFAULT_ROLE },
                date = date.ifBlank { LocalDate.now().toString() },
                sticky = sticky,
                coverMarkdownPath = coverMarkdownPath,
                showCover = showCover,
                editingSlug = slug,
                editingFileName = fileName,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    suspend fun save(draft: DraftEntity) {
        dao.updateDraft(draft.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteDraft(draft: DraftEntity) {
        val images = dao.getImages(draft.id)
        dao.deleteDraft(draft)
        images.forEach { image -> runCatching { File(image.localPath).delete() } }
    }

    suspend fun addImage(image: DraftImageEntity): Long = dao.insertImage(image)

    suspend fun updateImage(image: DraftImageEntity) = dao.updateImage(image)

    suspend fun deleteImage(image: DraftImageEntity) {
        dao.deleteImage(image)
        runCatching { File(image.localPath).delete() }
    }

    /** Working directory for locally compressed draft images. */
    val imagesDir: File
        get() = File(context.filesDir, "draft-images").apply { mkdirs() }
}
