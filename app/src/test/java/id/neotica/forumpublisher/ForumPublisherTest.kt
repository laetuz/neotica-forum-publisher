package id.neotica.forumpublisher

import id.neotica.forumpublisher.data.github.GitHubApi
import id.neotica.forumpublisher.data.github.GitHubApiException
import id.neotica.forumpublisher.data.github.applyGitHubDefaults
import id.neotica.forumpublisher.data.posts.ForumPublisher
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.PublishImage
import id.neotica.forumpublisher.domain.PublishMode
import id.neotica.forumpublisher.domain.PublishRequest
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumPublisherTest {

    private val repoBase = "/repos/laetuz/neotica-kobweb"
    private val mdPath = repoBase + "/contents/site/src/jsMain/resources/markdown/forum/WhyHoloUiAgedWell.md"

    private fun jsonHeaders() = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString())

    private fun request(mode: PublishMode = PublishMode.DIRECT_MAIN, images: List<PublishImage> = listOf(
        PublishImage("why-holo-ui-aged-well-cover.webp", byteArrayOf(1, 2, 3)),
        PublishImage("why-holo-ui-aged-well-img-1.webp", byteArrayOf(4, 5)),
    )) = PublishRequest(
        token = "test-token",
        owner = "laetuz",
        repo = "neotica-kobweb",
        mode = mode,
        slug = "why-holo-ui-aged-well",
        title = "Why Holo UI Aged Well",
        summary = "A concise summary.",
        markdown = "---\nrouteOverride: why-holo-ui-aged-well\n---\n\nHello",
        images = images,
        isUpdate = false,
        editingFileName = null,
    )

    @Test
    fun directPublishCommitsMarkdownAndImagesAtomically() = runTest {
        val calls = mutableListOf<String>()
        var blobs = 0
        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            val key = "${req.method.value} $path"
            calls += key
            when {
                key == "GET $mdPath" -> respond("{\"message\":\"Not Found\"}", HttpStatusCode.NotFound, jsonHeaders())
                key == "GET $repoBase/git/ref/heads/main" ->
                    respond("{\"ref\":\"refs/heads/main\",\"object\":{\"sha\":\"base-sha\",\"type\":\"commit\"}}", HttpStatusCode.OK, jsonHeaders())
                key == "GET $repoBase/git/commits/base-sha" ->
                    respond("{\"sha\":\"base-sha\",\"tree\":{\"sha\":\"base-tree\"}}", HttpStatusCode.OK, jsonHeaders())
                key == "POST $repoBase/git/blobs" -> {
                    blobs += 1
                    respond("{\"sha\":\"blob-$blobs\"}", HttpStatusCode.Created, jsonHeaders())
                }
                key == "POST $repoBase/git/trees" ->
                    respond("{\"sha\":\"new-tree\"}", HttpStatusCode.Created, jsonHeaders())
                key == "POST $repoBase/git/commits" ->
                    respond(
                        "{\"sha\":\"new-commit\",\"html_url\":\"https://github.com/laetuz/neotica-kobweb/commit/new-commit\"}",
                        HttpStatusCode.Created,
                        jsonHeaders(),
                    )
                key == "PATCH $repoBase/git/refs/heads/main" ->
                    respond("{\"ref\":\"refs/heads/main\",\"object\":{\"sha\":\"new-commit\",\"type\":\"commit\"}}", HttpStatusCode.OK, jsonHeaders())
                else -> respond("{\"message\":\"unexpected $key\"}", HttpStatusCode.InternalServerError, jsonHeaders())
            }
        }
        val client = HttpClient(engine) { applyGitHubDefaults() }
        val publisher = ForumPublisher(GitHubApi(client))

        val result = publisher.publish(request())

        assertEquals(
            listOf(
                "GET $mdPath",
                "GET $repoBase/git/ref/heads/main",
                "GET $repoBase/git/commits/base-sha",
                "POST $repoBase/git/blobs",
                "POST $repoBase/git/blobs",
                "POST $repoBase/git/blobs",
                "POST $repoBase/git/trees",
                "POST $repoBase/git/commits",
                "PATCH $repoBase/git/refs/heads/main",
            ),
            calls,
        )
        assertEquals(3, blobs)
        assertEquals(PublishMode.DIRECT_MAIN, result.mode)
        assertEquals("main", result.branch)
        assertEquals("new-commit", result.commitSha)
        assertEquals("https://github.com/laetuz/neotica-kobweb/commit/new-commit", result.commitUrl)
        assertNull(result.prUrl)
        assertEquals(ForumPaths.liveUrl("why-holo-ui-aged-well"), result.liveUrl)
        assertEquals("forum: add \"Why Holo UI Aged Well\"", result.commitMessage)
        assertEquals(3, result.fileCount)
    }

    @Test
    fun existingPostFileStopsBeforeUploading() = runTest {
        val calls = mutableListOf<String>()
        val engine = MockEngine { req ->
            val key = "${req.method.value} ${req.url.encodedPath}"
            calls += key
            when (key) {
                "GET $mdPath" -> respond(
                    "{\"name\":\"WhyHoloUiAgedWell.md\",\"path\":\"x\",\"sha\":\"abc\",\"type\":\"file\"}",
                    HttpStatusCode.OK,
                    jsonHeaders(),
                )
                else -> respond("{\"message\":\"unexpected\"}", HttpStatusCode.InternalServerError, jsonHeaders())
            }
        }
        val client = HttpClient(engine) { applyGitHubDefaults() }
        val publisher = ForumPublisher(GitHubApi(client))

        val error = runCatching { publisher.publish(request()) }.exceptionOrNull()

        assertTrue(error is GitHubApiException)
        assertEquals(409, (error as GitHubApiException).statusCode)
        assertTrue(error.message!!.contains("already exists"))
        assertEquals(listOf("GET $mdPath"), calls)
    }

    @Test
    fun prModeCreatesProductionBranchAndOpensPullRequest() = runTest {
        val calls = mutableListOf<String>()
        var productionRefCalls = 0
        val engine = MockEngine { req ->
            val path = req.url.encodedPath
            val key = "${req.method.value} $path"
            calls += key
            when {
                key == "GET $repoBase/contents/site/src/jsMain/resources/markdown/forum/WhyHoloUiAgedWell.md" ->
                    respond("{\"message\":\"Not Found\"}", HttpStatusCode.NotFound, jsonHeaders())
                key == "GET $repoBase/git/ref/heads/production" -> {
                    productionRefCalls += 1
                    if (productionRefCalls == 1) {
                        respond("{\"message\":\"Not Found\"}", HttpStatusCode.NotFound, jsonHeaders())
                    } else {
                        respond("{\"ref\":\"refs/heads/production\",\"object\":{\"sha\":\"base-sha\",\"type\":\"commit\"}}", HttpStatusCode.OK, jsonHeaders())
                    }
                }
                key == "GET $repoBase/git/ref/heads/main" ->
                    respond("{\"ref\":\"refs/heads/main\",\"object\":{\"sha\":\"base-sha\",\"type\":\"commit\"}}", HttpStatusCode.OK, jsonHeaders())
                key == "POST $repoBase/git/refs" ->
                    respond("{\"ref\":\"refs/heads/production\",\"object\":{\"sha\":\"base-sha\",\"type\":\"commit\"}}", HttpStatusCode.Created, jsonHeaders())
                key == "GET $repoBase/git/commits/base-sha" ->
                    respond("{\"sha\":\"base-sha\",\"tree\":{\"sha\":\"base-tree\"}}", HttpStatusCode.OK, jsonHeaders())
                key == "POST $repoBase/git/blobs" -> respond("{\"sha\":\"blob-1\"}", HttpStatusCode.Created, jsonHeaders())
                key == "POST $repoBase/git/trees" -> respond("{\"sha\":\"new-tree\"}", HttpStatusCode.Created, jsonHeaders())
                key == "POST $repoBase/git/commits" ->
                    respond("{\"sha\":\"new-commit\",\"html_url\":\"https://github.com/laetuz/neotica-kobweb/commit/new-commit\"}", HttpStatusCode.Created, jsonHeaders())
                key == "PATCH $repoBase/git/refs/heads/production" ->
                    respond("{\"ref\":\"refs/heads/production\",\"object\":{\"sha\":\"new-commit\",\"type\":\"commit\"}}", HttpStatusCode.OK, jsonHeaders())
                key == "GET $repoBase/pulls" ->
                    respond("[]", HttpStatusCode.OK, jsonHeaders())
                key == "POST $repoBase/pulls" ->
                    respond(
                        "{\"number\":7,\"state\":\"open\",\"html_url\":\"https://github.com/laetuz/neotica-kobweb/pull/7\",\"title\":\"forum: Why Holo UI Aged Well\"}",
                        HttpStatusCode.Created,
                        jsonHeaders(),
                    )
                else -> respond("{\"message\":\"unexpected $key\"}", HttpStatusCode.InternalServerError, jsonHeaders())
            }
        }
        val client = HttpClient(engine) { applyGitHubDefaults() }
        val publisher = ForumPublisher(GitHubApi(client))

        val result = publisher.publish(request(mode = PublishMode.PR_FROM_PRODUCTION, images = emptyList()))

        assertEquals(PublishMode.PR_FROM_PRODUCTION, result.mode)
        assertEquals("production", result.branch)
        assertEquals("https://github.com/laetuz/neotica-kobweb/pull/7", result.prUrl)
        assertEquals(
            listOf(
                "GET $repoBase/git/ref/heads/production",
                "GET $repoBase/git/ref/heads/main",
                "POST $repoBase/git/refs",
                "GET $repoBase/contents/site/src/jsMain/resources/markdown/forum/WhyHoloUiAgedWell.md",
                "GET $repoBase/git/ref/heads/production",
                "GET $repoBase/git/commits/base-sha",
                "POST $repoBase/git/blobs",
                "POST $repoBase/git/trees",
                "POST $repoBase/git/commits",
                "PATCH $repoBase/git/refs/heads/production",
                "GET $repoBase/pulls",
                "POST $repoBase/pulls",
            ),
            calls,
        )
    }
}
