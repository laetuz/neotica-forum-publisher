package id.neotica.forumpublisher

import android.app.Application
import android.content.Context
import id.neotica.forumpublisher.data.github.GitHubApi
import id.neotica.forumpublisher.data.github.applyGitHubDefaults
import id.neotica.forumpublisher.data.local.AppDatabase
import id.neotica.forumpublisher.data.local.DraftRepository
import id.neotica.forumpublisher.data.local.SecureTokenStore
import id.neotica.forumpublisher.data.local.SettingsRepository
import id.neotica.forumpublisher.data.posts.ForumPublisher
import id.neotica.forumpublisher.data.posts.PublishedPostRepository
import id.neotica.forumpublisher.media.ImageCompressor
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp

class NeoticaForumApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = AppDatabase.create(appContext)

    val secureTokenStore = SecureTokenStore(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val draftRepository = DraftRepository(appContext, database.draftDao(), settingsRepository)

    private val httpClient = HttpClient(OkHttp) {
        applyGitHubDefaults()
    }
    val githubApi = GitHubApi(httpClient)
    val publishedPostRepository = PublishedPostRepository(githubApi)
    val forumPublisher = ForumPublisher(githubApi)
    val imageCompressor = ImageCompressor(appContext)
}
