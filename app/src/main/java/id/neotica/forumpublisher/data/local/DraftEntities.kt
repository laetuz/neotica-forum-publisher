package id.neotica.forumpublisher.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import id.neotica.forumpublisher.domain.ForumFrontmatter
import id.neotica.forumpublisher.domain.ForumTopic
import id.neotica.forumpublisher.domain.PostPrefix
import java.time.LocalDate

object DraftImageKind {
    const val COVER = "cover"
    const val INLINE = "inline"
}

@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val slug: String = "",
    val summary: String = "",
    val topic: String = ForumTopic.HOLOMARKET.value,
    val prefix: String = PostPrefix.OPINION.value,
    val tags: String = "",
    val body: String = "",
    val author: String = ForumFrontmatter.DEFAULT_AUTHOR,
    val role: String = ForumFrontmatter.DEFAULT_ROLE,
    val date: String = LocalDate.now().toString(),
    val sticky: Boolean = false,
    val coverMarkdownPath: String? = null,
    val showCover: Boolean = true,
    /** Slug of the published post currently being edited, if any. */
    val editingSlug: String? = null,
    /** Original markdown filename when editing a published post (e.g. `WhyHoloUiAgedWell.md`). */
    val editingFileName: String? = null,
    /** Last commit or PR URL from a successful publish, shown in the drafts list. */
    val publishedUrl: String? = null,
    val publishedLiveUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isEditingPublished: Boolean get() = !editingSlug.isNullOrBlank()
}

@Entity(
    tableName = "draft_images",
    foreignKeys = [
        ForeignKey(
            entity = DraftEntity::class,
            parentColumns = ["id"],
            childColumns = ["draftId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("draftId")],
)
data class DraftImageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val draftId: Long,
    val kind: String,
    /** 0 for the cover image; 1..N for inline images. */
    val slot: Int,
    val localPath: String,
    val remoteName: String,
    val markdownPath: String,
    val sizeBytes: Long,
)
