package id.neotica.forumpublisher.data.posts

import id.neotica.forumpublisher.data.github.GitHubApi
import id.neotica.forumpublisher.data.github.GitHubContentResponse
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.FrontmatterCodec
import id.neotica.forumpublisher.domain.PublishedPost
import java.util.Base64
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

class PublishedPostRepository(private val api: GitHubApi) {

    suspend fun listPublished(
        token: String,
        owner: String,
        repo: String,
        branch: String = ForumPaths.MAIN_BRANCH,
    ): List<PublishedPost> {
        val items = api.listContents(token, owner, repo, ForumPaths.MARKDOWN_DIR, branch)
        val files = items.filter { it.type == "file" && it.name.endsWith(".md", ignoreCase = true) }
        if (files.isEmpty()) return emptyList()

        val semaphore = Semaphore(4)
        val posts = coroutineScope {
            files.map { item ->
                async {
                    semaphore.withPermit {
                        runCatching { load(token, owner, repo, item.name, branch) }.getOrNull()
                    }
                }
            }.awaitAll().filterNotNull()
        }
        return posts.sortedWith(
            compareByDescending<PublishedPost> { it.frontmatter.date }.thenByDescending { it.slug },
        )
    }

    suspend fun load(
        token: String,
        owner: String,
        repo: String,
        fileName: String,
        branch: String = ForumPaths.MAIN_BRANCH,
    ): PublishedPost {
        val content = api.getContent(
            token = token,
            owner = owner,
            repo = repo,
            path = ForumPaths.markdownPathForFile(fileName),
            ref = branch,
        )
        val markdown = decodeContent(content)
        val fallbackSlug = ForumPaths.slugFromMarkdownFileName(fileName)
        val parsed = FrontmatterCodec.parse(markdown, fallbackSlug = fallbackSlug)
        val slug = parsed.frontmatter.routeOverride.trim().ifBlank { fallbackSlug }
        return PublishedPost(
            fileName = fileName,
            slug = slug,
            frontmatter = parsed.frontmatter.copy(routeOverride = slug),
            body = parsed.body,
        )
    }

    companion object {
        fun decodeContent(content: GitHubContentResponse): String {
            val raw = content.content
                ?: throw IllegalStateException("GitHub returned no content for ${content.path}")
            if (content.encoding == "base64") {
                val cleaned = raw.filterNot { it == '\n' || it == '\r' || it == ' ' }
                return String(Base64.getDecoder().decode(cleaned), Charsets.UTF_8)
            }
            return raw
        }
    }
}
