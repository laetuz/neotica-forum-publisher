package id.neotica.forumpublisher.data.posts

import id.neotica.forumpublisher.data.github.GitHubApi
import id.neotica.forumpublisher.data.github.GitHubApiException
import id.neotica.forumpublisher.data.github.GitHubCreateCommitRequest
import id.neotica.forumpublisher.data.github.GitHubCreateTreeRequest
import id.neotica.forumpublisher.data.github.GitHubPullRequestRequest
import id.neotica.forumpublisher.data.github.GitHubRepo
import id.neotica.forumpublisher.domain.CommitPlan
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.PublishMode
import id.neotica.forumpublisher.domain.PublishRequest
import id.neotica.forumpublisher.domain.PublishResult

class ForumPublisher(private val api: GitHubApi) {

    suspend fun testConnection(token: String, owner: String, repo: String): GitHubRepo =
        api.getRepo(token, owner, repo)

    /**
     * Publishes a post in one atomic commit (markdown + all images) using the GitHub Git Data API.
     *
     * Direct mode commits to `main`. PR mode commits to `production` (creating it from `main` when
     * missing) and opens a pull request into `main` if one is not already open.
     */
    suspend fun publish(request: PublishRequest): PublishResult {
        val token = request.token
        val owner = request.owner
        val repo = request.repo
        val isPrMode = request.mode == PublishMode.PR_FROM_PRODUCTION
        val targetBranch = if (isPrMode) ForumPaths.PR_BRANCH else ForumPaths.MAIN_BRANCH

        if (isPrMode) {
            ensureProductionBranch(token, owner, repo)
        }

        if (!request.isUpdate) {
            val mdPath = ForumPaths.markdownPath(request.slug)
            val existing = api.getContentOrNull(token, owner, repo, mdPath, targetBranch)
            if (existing != null) {
                throw GitHubApiException(
                    409,
                    "A post file already exists at \"$mdPath\" on $targetBranch. Choose a different slug.",
                )
            }
        }

        val ref = api.getBranchRef(token, owner, repo, targetBranch)
            ?: throw GitHubApiException(404, "Branch \"$targetBranch\" was not found in $owner/$repo.")
        val baseCommitSha = ref.target?.sha?.takeIf { it.isNotBlank() }
            ?: throw GitHubApiException(500, "Branch \"$targetBranch\" has no commit SHA.")
        val baseCommit = api.getCommit(token, owner, repo, baseCommitSha)
        val baseTreeSha = baseCommit.tree?.sha?.takeIf { it.isNotBlank() }
            ?: throw GitHubApiException(500, "Could not read the base tree for \"$targetBranch\".")

        val files = CommitPlan.repoFiles(request)
        val uploaded = ArrayList<Pair<String, String>>(files.size)
        for (file in files) {
            val blob = api.createBlob(token, owner, repo, CommitPlan.blobRequest(file.bytes))
            uploaded += file.path to blob.sha
        }

        val newTree = api.createTree(
            token,
            owner,
            repo,
            GitHubCreateTreeRequest(
                baseTree = baseTreeSha,
                tree = CommitPlan.treeEntries(uploaded),
            ),
        )
        val message = CommitPlan.commitMessage(request.isUpdate, request.slug, request.title)
        val newCommit = api.createCommit(
            token,
            owner,
            repo,
            GitHubCreateCommitRequest(
                message = message,
                tree = newTree.sha,
                parents = listOf(baseCommitSha),
            ),
        )

        try {
            api.updateRef(token, owner, repo, targetBranch, newCommit.sha)
        } catch (e: GitHubApiException) {
            if (e.statusCode == 422) {
                throw GitHubApiException(422, "Branch \"$targetBranch\" moved while publishing. Refresh and try again.")
            }
            throw e
        }

        var prUrl: String? = null
        if (isPrMode) {
            val existingPr = api.findOpenPull(
                token = token,
                owner = owner,
                repo = repo,
                headOwner = owner,
                headBranch = ForumPaths.PR_BRANCH,
                baseBranch = ForumPaths.MAIN_BRANCH,
            )
            val pr = existingPr ?: api.createPull(
                token = token,
                owner = owner,
                repo = repo,
                request = GitHubPullRequestRequest(
                    title = CommitPlan.prTitle(request.title),
                    head = ForumPaths.PR_BRANCH,
                    base = ForumPaths.MAIN_BRANCH,
                    body = CommitPlan.prBody(request, message),
                ),
            )
            prUrl = pr.htmlUrl
        }

        return PublishResult(
            mode = request.mode,
            branch = targetBranch,
            commitSha = newCommit.sha,
            commitUrl = newCommit.htmlUrl,
            prUrl = prUrl,
            liveUrl = ForumPaths.liveUrl(request.slug),
            commitMessage = message,
            fileCount = files.size,
        )
    }

    private suspend fun ensureProductionBranch(token: String, owner: String, repo: String) {
        val existing = api.getBranchRef(token, owner, repo, ForumPaths.PR_BRANCH)
        if (existing != null) return
        val mainRef = api.getBranchRef(token, owner, repo, ForumPaths.MAIN_BRANCH)
            ?: throw GitHubApiException(404, "Branch \"${ForumPaths.MAIN_BRANCH}\" was not found in $owner/$repo.")
        val mainSha = mainRef.target?.sha?.takeIf { it.isNotBlank() }
            ?: throw GitHubApiException(500, "Branch \"${ForumPaths.MAIN_BRANCH}\" has no commit SHA.")
        try {
            api.createRef(token, owner, repo, "refs/heads/${ForumPaths.PR_BRANCH}", mainSha)
        } catch (e: GitHubApiException) {
            // Someone created the branch between our check and create call: fine, use it.
            if (e.statusCode != 422) throw e
        }
    }
}
