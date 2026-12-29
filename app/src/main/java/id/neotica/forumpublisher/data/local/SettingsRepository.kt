package id.neotica.forumpublisher.data.local

import android.content.Context
import id.neotica.forumpublisher.domain.ForumFrontmatter
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.PublishMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val repoOwner: String = ForumPaths.DEFAULT_OWNER,
    val repoName: String = ForumPaths.DEFAULT_REPO,
    val publishMode: PublishMode = PublishMode.DIRECT_MAIN,
    val author: String = ForumFrontmatter.DEFAULT_AUTHOR,
    val role: String = ForumFrontmatter.DEFAULT_ROLE,
) {
    val repoFullName: String get() = "$repoOwner/$repoName"
}

class SettingsRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("neotica_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun read(): AppSettings = AppSettings(
        repoOwner = prefs.getString(KEY_OWNER, null)?.takeIf { it.isNotBlank() } ?: ForumPaths.DEFAULT_OWNER,
        repoName = prefs.getString(KEY_REPO, null)?.takeIf { it.isNotBlank() } ?: ForumPaths.DEFAULT_REPO,
        publishMode = runCatching {
            PublishMode.valueOf(prefs.getString(KEY_MODE, null) ?: PublishMode.DIRECT_MAIN.name)
        }.getOrDefault(PublishMode.DIRECT_MAIN),
        author = prefs.getString(KEY_AUTHOR, null)?.takeIf { it.isNotBlank() } ?: ForumFrontmatter.DEFAULT_AUTHOR,
        role = prefs.getString(KEY_ROLE, null)?.takeIf { it.isNotBlank() } ?: ForumFrontmatter.DEFAULT_ROLE,
    )

    fun update(settings: AppSettings) {
        val clean = settings.copy(
            repoOwner = settings.repoOwner.trim().ifBlank { ForumPaths.DEFAULT_OWNER },
            repoName = settings.repoName.trim().ifBlank { ForumPaths.DEFAULT_REPO },
            author = settings.author.trim().ifBlank { ForumFrontmatter.DEFAULT_AUTHOR },
            role = settings.role.trim().ifBlank { ForumFrontmatter.DEFAULT_ROLE },
        )
        prefs.edit()
            .putString(KEY_OWNER, clean.repoOwner)
            .putString(KEY_REPO, clean.repoName)
            .putString(KEY_MODE, clean.publishMode.name)
            .putString(KEY_AUTHOR, clean.author)
            .putString(KEY_ROLE, clean.role)
            .apply()
        _settings.value = clean
    }

    companion object {
        private const val KEY_OWNER = "repo_owner"
        private const val KEY_REPO = "repo_name"
        private const val KEY_MODE = "publish_mode"
        private const val KEY_AUTHOR = "author"
        private const val KEY_ROLE = "role"

        /** Parses `owner/repo` (also accepts a full GitHub URL). Returns null when invalid. */
        fun parseRepoInput(input: String): Pair<String, String>? {
            var value = input.trim()
            value = value.removePrefix("https://github.com/").removePrefix("http://github.com/")
            value = value.removePrefix("github.com/").trim('/').removeSuffix(".git")
            val parts = value.split('/').filter { it.isNotBlank() }
            if (parts.size != 2) return null
            val owner = parts[0]
            val repo = parts[1]
            val valid = Regex("^[A-Za-z0-9_.-]+$")
            if (!valid.matches(owner) || !valid.matches(repo)) return null
            return owner to repo
        }
    }
}
