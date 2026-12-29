package id.neotica.forumpublisher.data.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class GitHubPermissions(
    val admin: Boolean = false,
    val maintain: Boolean = false,
    val push: Boolean = false,
    val triage: Boolean = false,
    val pull: Boolean = false,
)

@Serializable
data class GitHubRepo(
    val id: Long? = null,
    @SerialName("full_name") val fullName: String = "",
    @SerialName("default_branch") val defaultBranch: String = "main",
    val private: Boolean = false,
    val permissions: GitHubPermissions? = null,
) {
    val canWrite: Boolean
        get() = permissions?.let { it.push || it.admin || it.maintain } ?: false
}

@Serializable
data class GitHubRefObject(
    val sha: String = "",
    val type: String = "",
)

@Serializable
data class GitHubRef(
    val ref: String = "",
    @SerialName("object") val target: GitHubRefObject? = null,
)

@Serializable
data class GitHubTreeRef(
    val sha: String = "",
)

@Serializable
data class GitHubCommitDetails(
    val sha: String = "",
    val tree: GitHubTreeRef? = null,
    val message: String = "",
)

@Serializable
data class GitHubCreateRefRequest(
    val ref: String,
    val sha: String,
)

@Serializable
data class GitHubBlobRequest(
    val content: String,
    val encoding: String = "base64",
)

@Serializable
data class GitHubBlobResponse(
    val sha: String = "",
)

@Serializable
data class GitHubTreeEntry(
    val path: String,
    val mode: String = "100644",
    val type: String = "blob",
    val sha: String? = null,
    val content: String? = null,
)

@Serializable
data class GitHubCreateTreeRequest(
    @SerialName("base_tree") val baseTree: String,
    val tree: List<GitHubTreeEntry>,
)

@Serializable
data class GitHubTreeResponse(
    val sha: String = "",
)

@Serializable
data class GitHubCreateCommitRequest(
    val message: String,
    val tree: String,
    val parents: List<String>,
)

@Serializable
data class GitHubCommitResponse(
    val sha: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
)

@Serializable
data class GitHubUpdateRefRequest(
    val sha: String,
    val force: Boolean = false,
)

@Serializable
data class GitHubContentItem(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val type: String = "",
    val size: Long = 0,
)

@Serializable
data class GitHubContentResponse(
    val name: String = "",
    val path: String = "",
    val sha: String = "",
    val type: String = "",
    val encoding: String? = null,
    val content: String? = null,
    val size: Long = 0,
    @SerialName("download_url") val downloadUrl: String? = null,
)

@Serializable
data class GitHubPullRequestRequest(
    val title: String,
    val head: String,
    val base: String,
    val body: String = "",
)

@Serializable
data class GitHubPullResponse(
    val number: Int = 0,
    val state: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val title: String = "",
)

@Serializable
data class GitHubApiError(
    val message: String = "",
    @SerialName("documentation_url") val documentationUrl: String? = null,
    val errors: JsonElement? = null,
)
