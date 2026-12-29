package id.neotica.forumpublisher.domain

import id.neotica.forumpublisher.data.github.GitHubBlobRequest
import id.neotica.forumpublisher.data.github.GitHubTreeEntry
import id.neotica.forumpublisher.data.github.GitHubUpdateRefRequest
import java.util.Base64

data class RepoFile(
    val path: String,
    val bytes: ByteArray,
)

data class PublishImage(
    val remoteName: String,
    val bytes: ByteArray,
)

data class PublishRequest(
    val token: String,
    val owner: String,
    val repo: String,
    val mode: PublishMode,
    val slug: String,
    val title: String,
    val summary: String,
    val markdown: String,
    val images: List<PublishImage>,
    val isUpdate: Boolean,
    val editingFileName: String? = null,
)

data class PublishResult(
    val mode: PublishMode,
    val branch: String,
    val commitSha: String,
    val commitUrl: String,
    val prUrl: String?,
    val liveUrl: String,
    val commitMessage: String,
    val fileCount: Int,
)

/** Pure builders for the GitHub Git Data API payloads (unit-tested without network). */
object CommitPlan {

    fun base64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun blobRequest(bytes: ByteArray): GitHubBlobRequest =
        GitHubBlobRequest(content = base64(bytes), encoding = "base64")

    fun markdownBytes(markdown: String): ByteArray = markdown.toByteArray(Charsets.UTF_8)

    fun blobRequestForMarkdown(markdown: String): GitHubBlobRequest = blobRequest(markdownBytes(markdown))

    fun treeEntries(uploadedBlobs: List<Pair<String, String>>): List<GitHubTreeEntry> =
        uploadedBlobs.map { (path, sha) ->
            GitHubTreeEntry(path = path, mode = "100644", type = "blob", sha = sha)
        }

    fun commitMessage(isUpdate: Boolean, slug: String, title: String): String =
        if (isUpdate) {
            "forum: update \"${slug.trim()}\""
        } else {
            val cleanTitle = title.replace('"', '\'').replace(Regex("\\s+"), " ").trim()
            "forum: add \"$cleanTitle\""
        }

    fun updateRefRequest(sha: String): GitHubUpdateRefRequest = GitHubUpdateRefRequest(sha = sha, force = false)

    fun markdownPathFor(request: PublishRequest): String =
        if (request.isUpdate && !request.editingFileName.isNullOrBlank()) {
            ForumPaths.markdownPathForFile(request.editingFileName.trim())
        } else {
            ForumPaths.markdownPath(request.slug)
        }

    /** Markdown file first, then every queued image, for a single atomic commit. */
    fun repoFiles(request: PublishRequest): List<RepoFile> {
        val files = ArrayList<RepoFile>(1 + request.images.size)
        files += RepoFile(markdownPathFor(request), markdownBytes(request.markdown))
        request.images.forEach { image ->
            files += RepoFile(ForumPaths.imageRepoPath(image.remoteName), image.bytes)
        }
        return files
    }

    fun prTitle(title: String): String = "forum: ${title.replace(Regex("\\s+"), " ").trim()}"

    fun prBody(request: PublishRequest, commitMessage: String): String {
        val imageCount = request.images.size
        val sb = StringBuilder()
        sb.append(request.summary.trim().ifBlank { "Forum post: ${request.title.trim()}" })
        sb.append("\n\n")
        sb.append("- Slug: `${request.slug}`\n")
        sb.append("- URL: ${ForumPaths.liveUrl(request.slug)}\n")
        sb.append("- Markdown file: `${markdownPathFor(request)}`\n")
        sb.append("- Files: ${1 + imageCount} (1 markdown + $imageCount image${if (imageCount == 1) "" else "s"})\n")
        sb.append("- Commit: `$commitMessage`\n")
        sb.append("\nMerge this pull request to publish the post. Cloudflare Pages deploys from `main` in about 4 minutes.")
        return sb.toString()
    }
}
