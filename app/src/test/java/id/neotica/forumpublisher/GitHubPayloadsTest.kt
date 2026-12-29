package id.neotica.forumpublisher

import id.neotica.forumpublisher.data.github.GitHubContentResponse
import id.neotica.forumpublisher.data.posts.PublishedPostRepository
import id.neotica.forumpublisher.domain.CommitPlan
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.PublishImage
import id.neotica.forumpublisher.domain.PublishMode
import id.neotica.forumpublisher.domain.PublishRequest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class GitHubPayloadsTest {

    private fun request(
        isUpdate: Boolean = false,
        editingFileName: String? = null,
        images: List<PublishImage> = emptyList(),
    ) = PublishRequest(
        token = "token",
        owner = "laetuz",
        repo = "neotica-kobweb",
        mode = PublishMode.DIRECT_MAIN,
        slug = "why-holo-ui-aged-well",
        title = "Why Holo UI Aged Well",
        summary = "Summary text.",
        markdown = "---\nrouteOverride: why-holo-ui-aged-well\n---\n\nHello",
        images = images,
        isUpdate = isUpdate,
        editingFileName = editingFileName,
    )

    @Test
    fun blobRequestBase64EncodesContent() {
        val blob = CommitPlan.blobRequest("hello world".toByteArray(Charsets.UTF_8))
        assertEquals("aGVsbG8gd29ybGQ=", blob.content)
        assertEquals("base64", blob.encoding)

        val mdBlob = CommitPlan.blobRequestForMarkdown("héllo")
        assertEquals("héllo", String(Base64.getDecoder().decode(mdBlob.content), Charsets.UTF_8))
    }

    @Test
    fun treeEntriesUseBlobModeAndPaths() {
        val entries = CommitPlan.treeEntries(
            listOf(
                ForumPaths.markdownPath("why-holo-ui-aged-well") to "sha-md",
                ForumPaths.imageRepoPath("why-holo-ui-aged-well-cover.webp") to "sha-cover",
            ),
        )
        assertEquals(2, entries.size)
        assertEquals("site/src/jsMain/resources/markdown/forum/WhyHoloUiAgedWell.md", entries[0].path)
        assertEquals("sha-md", entries[0].sha)
        assertEquals("100644", entries[0].mode)
        assertEquals("blob", entries[0].type)
        assertEquals("site/src/jsMain/resources/public/forum/why-holo-ui-aged-well-cover.webp", entries[1].path)
        assertEquals("sha-cover", entries[1].sha)
    }

    @Test
    fun commitMessagesFollowContract() {
        assertEquals("forum: add \"Why Holo UI Aged Well\"", CommitPlan.commitMessage(false, "why-holo-ui-aged-well", "Why Holo UI Aged Well"))
        assertEquals("forum: add \"Quoted ' title\"", CommitPlan.commitMessage(false, "slug", "Quoted \" title"))
        assertEquals("forum: update \"why-holo-ui-aged-well\"", CommitPlan.commitMessage(true, "why-holo-ui-aged-well", "Changed Title"))
        assertEquals(false, CommitPlan.updateRefRequest("abc").force)
        assertEquals("abc", CommitPlan.updateRefRequest("abc").sha)
    }

    @Test
    fun repoFilesIncludeMarkdownFirstThenImages() {
        val images = listOf(
            PublishImage("why-holo-ui-aged-well-cover.webp", byteArrayOf(1, 2, 3)),
            PublishImage("why-holo-ui-aged-well-img-1.webp", byteArrayOf(4, 5)),
        )
        val files = CommitPlan.repoFiles(request(images = images))
        assertEquals(3, files.size)
        assertEquals("site/src/jsMain/resources/markdown/forum/WhyHoloUiAgedWell.md", files[0].path)
        assertTrue(String(files[0].bytes, Charsets.UTF_8).contains("routeOverride: why-holo-ui-aged-well"))
        assertEquals("site/src/jsMain/resources/public/forum/why-holo-ui-aged-well-cover.webp", files[1].path)
        assertArrayEquals(byteArrayOf(1, 2, 3), files[1].bytes)
        assertEquals("site/src/jsMain/resources/public/forum/why-holo-ui-aged-well-img-1.webp", files[2].path)
        assertArrayEquals(byteArrayOf(4, 5), files[2].bytes)
    }

    @Test
    fun updateUsesOriginalEditingFileName() {
        val files = CommitPlan.repoFiles(request(isUpdate = true, editingFileName = "WhyHoloUiAgedWell.md"))
        assertEquals("site/src/jsMain/resources/markdown/forum/WhyHoloUiAgedWell.md", files.single().path)

        val req = request(isUpdate = true, editingFileName = "WhyHoloUiAgedWell.md")
        assertTrue(CommitPlan.prBody(req, "forum: update \"why-holo-ui-aged-well\"").contains("https://neotica.id/forum/why-holo-ui-aged-well"))
        assertEquals("forum: Why Holo UI Aged Well", CommitPlan.prTitle("Why Holo UI Aged Well"))
    }

    @Test
    fun decodesBase64ContentWithLineBreaks() {
        val original = "---\ntitle: \"Héllo\"\n---\n\nBody ✓"
        val encoded = Base64.getMimeEncoder(20, "\n".toByteArray()).encodeToString(original.toByteArray(Charsets.UTF_8))
        val decoded = PublishedPostRepository.decodeContent(
            GitHubContentResponse(encoding = "base64", content = encoded),
        )
        assertEquals(original, decoded)
    }
}
