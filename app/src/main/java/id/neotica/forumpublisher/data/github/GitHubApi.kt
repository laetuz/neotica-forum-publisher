package id.neotica.forumpublisher.data.github

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.get
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class GitHubApiException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

class GitHubApi(
    private val client: HttpClient,
    private val baseUrl: String = DEFAULT_BASE_URL,
) {

    private fun HttpRequestBuilder.auth(token: String) {
        header(HttpHeaders.Authorization, "Bearer ${token.trim()}")
        header("X-GitHub-Api-Version", API_VERSION)
        accept(ContentType.Application.Json)
    }

    private suspend fun errorFrom(response: HttpResponse): GitHubApiException {
        val raw = runCatching { response.bodyAsText() }.getOrDefault("")
        val parsed = runCatching { json.decodeFromString(GitHubApiError.serializer(), raw) }.getOrNull()
        val apiMessage = parsed?.message?.takeIf { it.isNotBlank() } ?: raw.take(240).ifBlank { response.status.description }
        val detail = parsed?.errors?.toString()?.takeIf { it.isNotBlank() && it != "null" }
        val status = response.status.value
        val message = when {
            status == 401 -> "GitHub rejected the token (401). Check the PAT in Settings."
            status == 403 && apiMessage.contains("rate limit", ignoreCase = true) ->
                "GitHub API rate limit reached. Try again later."
            status == 403 -> "GitHub refused the request (403): $apiMessage"
            status == 404 -> "Not found (404): $apiMessage. Check the repository name, branch, and token scope."
            status == 409 -> "Conflict (409): $apiMessage"
            status == 422 -> "GitHub rejected the request (422): $apiMessage" + (detail?.let { " ($it)" } ?: "")
            else -> "GitHub error ($status): $apiMessage"
        }
        return GitHubApiException(status, message)
    }

    private suspend inline fun <reified T> decode(response: HttpResponse): T {
        if (response.status.isSuccess()) return response.body()
        throw errorFrom(response)
    }

    suspend fun getRepo(token: String, owner: String, repo: String): GitHubRepo {
        val response = client.get("$baseUrl/repos/$owner/$repo") { auth(token) }
        return decode(response)
    }

    suspend fun getBranchRef(token: String, owner: String, repo: String, branch: String): GitHubRef? {
        val response = client.get("$baseUrl/repos/$owner/$repo/git/ref/heads/$branch") { auth(token) }
        if (response.status == HttpStatusCode.NotFound) return null
        return decode(response)
    }

    suspend fun createRef(token: String, owner: String, repo: String, ref: String, sha: String): GitHubRef {
        val response = client.post("$baseUrl/repos/$owner/$repo/git/refs") {
            auth(token)
            contentType(ContentType.Application.Json)
            setBody(GitHubCreateRefRequest(ref = ref, sha = sha))
        }
        return decode(response)
    }

    suspend fun getCommit(token: String, owner: String, repo: String, sha: String): GitHubCommitDetails {
        val response = client.get("$baseUrl/repos/$owner/$repo/git/commits/$sha") { auth(token) }
        return decode(response)
    }

    suspend fun createBlob(token: String, owner: String, repo: String, request: GitHubBlobRequest): GitHubBlobResponse {
        val response = client.post("$baseUrl/repos/$owner/$repo/git/blobs") {
            auth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return decode(response)
    }

    suspend fun createTree(token: String, owner: String, repo: String, request: GitHubCreateTreeRequest): GitHubTreeResponse {
        val response = client.post("$baseUrl/repos/$owner/$repo/git/trees") {
            auth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return decode(response)
    }

    suspend fun createCommit(token: String, owner: String, repo: String, request: GitHubCreateCommitRequest): GitHubCommitResponse {
        val response = client.post("$baseUrl/repos/$owner/$repo/git/commits") {
            auth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return decode(response)
    }

    suspend fun updateRef(token: String, owner: String, repo: String, branch: String, sha: String): GitHubRef {
        val response = client.patch("$baseUrl/repos/$owner/$repo/git/refs/heads/$branch") {
            auth(token)
            contentType(ContentType.Application.Json)
            setBody(GitHubUpdateRefRequest(sha = sha, force = false))
        }
        return decode(response)
    }

    suspend fun listContents(token: String, owner: String, repo: String, path: String, ref: String): List<GitHubContentItem> {
        val response = client.get("$baseUrl/repos/$owner/$repo/contents/$path") {
            auth(token)
            parameter("ref", ref)
        }
        if (response.status == HttpStatusCode.NotFound) return emptyList()
        return decode(response)
    }

    suspend fun getContent(token: String, owner: String, repo: String, path: String, ref: String): GitHubContentResponse {
        val response = client.get("$baseUrl/repos/$owner/$repo/contents/$path") {
            auth(token)
            parameter("ref", ref)
        }
        return decode(response)
    }

    suspend fun getContentOrNull(token: String, owner: String, repo: String, path: String, ref: String): GitHubContentResponse? {
        val response = client.get("$baseUrl/repos/$owner/$repo/contents/$path") {
            auth(token)
            parameter("ref", ref)
        }
        if (response.status == HttpStatusCode.NotFound) return null
        return decode(response)
    }

    suspend fun findOpenPull(
        token: String,
        owner: String,
        repo: String,
        headOwner: String,
        headBranch: String,
        baseBranch: String,
    ): GitHubPullResponse? {
        val response = client.get("$baseUrl/repos/$owner/$repo/pulls") {
            auth(token)
            parameter("state", "open")
            parameter("head", "$headOwner:$headBranch")
            parameter("base", baseBranch)
        }
        if (response.status == HttpStatusCode.NotFound) return null
        val pulls: List<GitHubPullResponse> = decode(response)
        return pulls.firstOrNull()
    }

    suspend fun createPull(token: String, owner: String, repo: String, request: GitHubPullRequestRequest): GitHubPullResponse {
        val response = client.post("$baseUrl/repos/$owner/$repo/pulls") {
            auth(token)
            contentType(ContentType.Application.Json)
            setBody(request)
        }
        return decode(response)
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.github.com"
        const val API_VERSION = "2022-11-28"

        val json: Json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
            isLenient = true
            coerceInputValues = true
        }
    }
}

/** Applies the shared Ktor configuration for the GitHub API client. */
fun HttpClientConfig<*>.applyGitHubDefaults() {
    install(ContentNegotiation) {
        json(GitHubApi.json)
    }
    install(HttpTimeout) {
        requestTimeoutMillis = 90_000
        connectTimeoutMillis = 15_000
        socketTimeoutMillis = 90_000
    }
    defaultRequest {
        header(HttpHeaders.UserAgent, "NeoticaForumPublisher/1.0")
        header("X-GitHub-Api-Version", GitHubApi.API_VERSION)
        accept(ContentType.Application.Json)
    }
}
