package id.neotica.forumpublisher.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import id.neotica.forumpublisher.AppContainer
import id.neotica.forumpublisher.data.local.DraftEntity
import id.neotica.forumpublisher.domain.PublishedPost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    DRAFTS("Drafts"),
    PUBLISHED("Published"),
}

sealed interface PublishedUiState {
    data object Idle : PublishedUiState
    data object Loading : PublishedUiState
    data class Success(val posts: List<PublishedPost>) : PublishedUiState
    data class Error(val message: String) : PublishedUiState
}

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val draftRepo = container.draftRepository
    private val publishedRepo = container.publishedPostRepository

    val drafts: StateFlow<List<DraftEntity>> = draftRepo.observeDrafts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedTab = MutableStateFlow(HomeTab.DRAFTS)
    val selectedTab: StateFlow<HomeTab> = _selectedTab.asStateFlow()

    private val _selectedTopic = MutableStateFlow<String?>(null)
    val selectedTopic: StateFlow<String?> = _selectedTopic.asStateFlow()

    private val _publishedState = MutableStateFlow<PublishedUiState>(PublishedUiState.Idle)
    val publishedState: StateFlow<PublishedUiState> = _publishedState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var loadingPublished = false

    fun selectTab(tab: HomeTab) {
        _selectedTab.value = tab
        if (tab == HomeTab.PUBLISHED && _publishedState.value is PublishedUiState.Idle) {
            refreshPublished()
        }
    }

    fun selectTopic(topic: String?) {
        _selectedTopic.value = topic
    }

    fun refreshPublished() {
        if (loadingPublished) return
        val token = container.secureTokenStore.getToken()?.trim()
        if (token.isNullOrBlank()) {
            _publishedState.value = PublishedUiState.Error(
                "Add your GitHub personal access token in Settings to load published posts.",
            )
            return
        }
        val settings = container.settingsRepository.settings.value
        loadingPublished = true
        viewModelScope.launch {
            val hadContent = _publishedState.value is PublishedUiState.Success
            if (hadContent) {
                _isRefreshing.value = true
            } else {
                _publishedState.value = PublishedUiState.Loading
            }
            try {
                val posts = publishedRepo.listPublished(token, settings.repoOwner, settings.repoName)
                _publishedState.value = PublishedUiState.Success(posts)
            } catch (e: Exception) {
                val text = e.message ?: "Failed to load published posts"
                if (hadContent) {
                    _message.value = text
                } else {
                    _publishedState.value = PublishedUiState.Error(text)
                }
            } finally {
                _isRefreshing.value = false
                loadingPublished = false
            }
        }
    }

    fun createDraft(onCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val id = draftRepo.createNewDraft()
            onCreated(id)
        }
    }

    fun deleteDraft(draft: DraftEntity) {
        viewModelScope.launch {
            draftRepo.deleteDraft(draft)
        }
    }

    fun openPublishedForEdit(post: PublishedPost, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            try {
                val id = draftRepo.createEditingDraft(
                    fileName = post.fileName,
                    slug = post.slug,
                    title = post.frontmatter.title,
                    summary = post.frontmatter.summary,
                    topic = post.frontmatter.topic,
                    prefix = post.frontmatter.prefix,
                    tags = post.frontmatter.tags,
                    body = post.body,
                    author = post.frontmatter.author,
                    role = post.frontmatter.role,
                    date = post.frontmatter.date,
                    sticky = post.frontmatter.sticky,
                    coverMarkdownPath = post.frontmatter.image,
                    showCover = post.frontmatter.showCover,
                )
                onReady(id)
            } catch (e: Exception) {
                _message.value = e.message ?: "Could not open the post for editing."
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { HomeViewModel(container) }
        }
    }
}
