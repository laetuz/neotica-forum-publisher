package id.neotica.forumpublisher.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import id.neotica.forumpublisher.AppContainer
import id.neotica.forumpublisher.data.github.GitHubRepo
import id.neotica.forumpublisher.data.local.AppSettings
import id.neotica.forumpublisher.data.local.SettingsRepository
import id.neotica.forumpublisher.domain.PublishMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val repo: GitHubRepo) : ConnectionTestState
    data class Failure(val message: String) : ConnectionTestState
}

data class SettingsUiState(
    val tokenInput: String = "",
    val tokenVisible: Boolean = false,
    val repoInput: String = "",
    val publishMode: PublishMode = PublishMode.DIRECT_MAIN,
    val author: String = "",
    val role: String = "",
    val validationError: String? = null,
    val savedMessage: String? = null,
    val connection: ConnectionTestState = ConnectionTestState.Idle,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val tokenStore = container.secureTokenStore
    private val settingsRepo = container.settingsRepository

    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private fun initialState(): SettingsUiState {
        val settings = settingsRepo.settings.value
        return SettingsUiState(
            tokenInput = tokenStore.getToken().orEmpty(),
            repoInput = settings.repoFullName,
            publishMode = settings.publishMode,
            author = settings.author,
            role = settings.role,
        )
    }

    fun onTokenChange(value: String) {
        _state.value = _state.value.copy(tokenInput = value, validationError = null, connection = ConnectionTestState.Idle)
    }

    fun toggleTokenVisibility() {
        _state.value = _state.value.copy(tokenVisible = !_state.value.tokenVisible)
    }

    fun onRepoChange(value: String) {
        _state.value = _state.value.copy(repoInput = value, validationError = null, connection = ConnectionTestState.Idle)
    }

    fun onModeChange(mode: PublishMode) {
        _state.value = _state.value.copy(publishMode = mode, validationError = null)
    }

    fun onAuthorChange(value: String) {
        _state.value = _state.value.copy(author = value)
    }

    fun onRoleChange(value: String) {
        _state.value = _state.value.copy(role = value)
    }

    fun consumeSavedMessage() {
        _state.value = _state.value.copy(savedMessage = null)
    }

    private fun parsedRepoOrError(repoInput: String): Pair<Pair<String, String>?, String?> {
        val parsed = SettingsRepository.parseRepoInput(repoInput)
        return if (parsed == null) null to "Repository must look like owner/repo (for example laetuz/neotica-kobweb)." else parsed to null
    }

    fun save() {
        val current = _state.value
        val (parsed, error) = parsedRepoOrError(current.repoInput)
        if (parsed == null) {
            _state.value = current.copy(validationError = error)
            return
        }
        val (owner, repo) = parsed
        settingsRepo.update(
            AppSettings(
                repoOwner = owner,
                repoName = repo,
                publishMode = current.publishMode,
                author = current.author.trim().ifBlank { "Martin" },
                role = current.role.trim().ifBlank { "Neotica Maintainer" },
            ),
        )
        tokenStore.saveToken(current.tokenInput)
        val saved = settingsRepo.settings.value
        _state.value = current.copy(
            tokenInput = current.tokenInput.trim(),
            repoInput = saved.repoFullName,
            author = saved.author,
            role = saved.role,
            validationError = null,
            savedMessage = "Settings saved",
        )
    }

    fun testConnection() {
        val current = _state.value
        val (parsed, error) = parsedRepoOrError(current.repoInput)
        if (parsed == null) {
            _state.value = current.copy(validationError = error, connection = ConnectionTestState.Idle)
            return
        }
        val token = current.tokenInput.trim()
        if (token.isBlank()) {
            _state.value = current.copy(connection = ConnectionTestState.Failure("Enter a GitHub token first."))
            return
        }
        val (owner, repo) = parsed
        _state.value = current.copy(validationError = null, connection = ConnectionTestState.Testing)
        viewModelScope.launch {
            try {
                val info = container.forumPublisher.testConnection(token, owner, repo)
                _state.value = _state.value.copy(connection = ConnectionTestState.Success(info))
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    connection = ConnectionTestState.Failure(e.message ?: "Connection failed."),
                )
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { SettingsViewModel(container) }
        }
    }
}
