package id.neotica.forumpublisher.ui.composer

import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import id.neotica.forumpublisher.AppContainer
import id.neotica.forumpublisher.data.local.DraftEntity
import id.neotica.forumpublisher.data.local.DraftImageEntity
import id.neotica.forumpublisher.data.local.DraftImageKind
import id.neotica.forumpublisher.domain.CommitPlan
import id.neotica.forumpublisher.domain.ForumFrontmatter
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.ForumTopic
import id.neotica.forumpublisher.domain.FrontmatterCodec
import id.neotica.forumpublisher.domain.MarkdownEditing
import id.neotica.forumpublisher.domain.PostPrefix
import id.neotica.forumpublisher.domain.PublishImage
import id.neotica.forumpublisher.domain.PublishRequest
import id.neotica.forumpublisher.domain.PublishResult
import id.neotica.forumpublisher.domain.Slug
import id.neotica.forumpublisher.domain.TopicRules
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FormatAction { H2, H3, BOLD, ITALIC, QUOTE, CODE, LINK }

data class ComposerUiState(
    val loading: Boolean = true,
    val draftId: Long = -1L,
    val title: String = "",
    val slug: String = "",
    val summary: String = "",
    val topic: String = ForumTopic.HOLOMARKET.value,
    val topicCustom: Boolean = false,
    val prefix: PostPrefix = PostPrefix.OPINION,
    val tags: String = "",
    val body: String = "",
    val author: String = "",
    val role: String = "",
    val date: String = "",
    val sticky: Boolean = false,
    val coverMarkdownPath: String? = null,
    val showCover: Boolean = true,
    val editingSlug: String? = null,
    val editingFileName: String? = null,
    val images: List<DraftImageEntity> = emptyList(),
    val imageBusy: Boolean = false,
    val imageError: String? = null,
    val publishing: Boolean = false,
    val publishError: String? = null,
    val publishResult: PublishResult? = null,
) {
    val isEditingPublished: Boolean get() = !editingSlug.isNullOrBlank()
}

class ComposerViewModel(
    private val container: AppContainer,
    private val draftId: Long,
) : ViewModel() {

    private val draftRepo = container.draftRepository
    private val settingsRepo = container.settingsRepository

    private val _ui = MutableStateFlow(ComposerUiState(draftId = draftId))
    val ui: StateFlow<ComposerUiState> = _ui.asStateFlow()

    private val _bodyField = MutableStateFlow(TextFieldValue(""))
    val bodyField: StateFlow<TextFieldValue> = _bodyField.asStateFlow()

    private var persisted: DraftEntity? = null
    private var saveJob: Job? = null
    private var slugTouched = false

    init {
        viewModelScope.launch {
            val draft = draftRepo.getDraft(draftId)
            if (draft == null) {
                _ui.update { it.copy(loading = false, publishError = "Draft not found.") }
                return@launch
            }
            persisted = draft
            slugTouched = draft.slug.isNotBlank()
            _bodyField.value = TextFieldValue(draft.body)
            val loadedTopic = draft.topic.trim().ifBlank { ForumTopic.HOLOMARKET.value }
            _ui.update {
                it.copy(
                    loading = false,
                    title = draft.title,
                    slug = draft.slug,
                    summary = draft.summary,
                    topic = loadedTopic,
                    topicCustom = ForumTopic.fromValue(loadedTopic) == null,
                    prefix = PostPrefix.resolve(draft.prefix),
                    tags = draft.tags,
                    body = draft.body,
                    author = draft.author,
                    role = draft.role,
                    date = draft.date,
                    sticky = draft.sticky,
                    coverMarkdownPath = draft.coverMarkdownPath,
                    showCover = draft.showCover,
                    editingSlug = draft.editingSlug,
                    editingFileName = draft.editingFileName,
                )
            }
            draftRepo.observeImages(draftId).collect { images ->
                _ui.update { it.copy(images = images) }
            }
        }
    }

    // ----- Draft persistence -------------------------------------------------------------------

    private fun DraftEntity.withState(state: ComposerUiState): DraftEntity = copy(
        title = state.title,
        slug = state.slug,
        summary = state.summary,
        topic = state.topic.trim(),
        prefix = state.prefix.value,
        tags = state.tags,
        body = state.body,
        author = state.author,
        role = state.role,
        date = state.date,
        sticky = state.sticky,
        coverMarkdownPath = state.coverMarkdownPath,
        showCover = state.showCover,
    )

    private fun buildCurrent(): DraftEntity? {
        val base = persisted ?: return null
        return base.withState(_ui.value)
    }

    private fun scheduleSave() {
        val entity = buildCurrent() ?: return
        persisted = entity
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(200)
            draftRepo.save(entity)
        }
    }

    fun saveNow() {
        val entity = buildCurrent() ?: return
        persisted = entity
        saveJob?.cancel()
        saveJob = null
        viewModelScope.launch { draftRepo.save(entity) }
    }

    // ----- Metadata ----------------------------------------------------------------------------

    fun onTitleChange(value: String) {
        val oldSlug = _ui.value.slug
        val editing = _ui.value.isEditingPublished
        val newSlug = if (!editing && !slugTouched) Slug.generate(value) else oldSlug
        _ui.update { it.copy(title = value, slug = newSlug) }
        if (newSlug != oldSlug) renameLocalImages(oldSlug, newSlug)
        scheduleSave()
    }

    fun onSlugChange(raw: String) {
        if (_ui.value.isEditingPublished) return
        slugTouched = true
        val cleaned = Slug.sanitizeInput(raw)
        val oldSlug = _ui.value.slug
        if (cleaned != oldSlug) {
            _ui.update { it.copy(slug = cleaned) }
            renameLocalImages(oldSlug, cleaned)
        }
        scheduleSave()
    }

    private fun renameLocalImages(oldSlug: String, newSlug: String) {
        if (newSlug.isBlank() || oldSlug == newSlug) return
        val images = _ui.value.images
        if (images.isEmpty()) return
        val planned = images.map { image ->
            val ext = image.localPath.substringAfterLast('.', "webp")
            val newRemoteName = if (image.kind == DraftImageKind.COVER) {
                ForumPaths.coverRemoteName(newSlug, ext)
            } else {
                ForumPaths.inlineRemoteName(newSlug, image.slot, ext)
            }
            val newMarkdownPath = ForumPaths.imagePublicPath(newRemoteName)
            image to image.copy(remoteName = newRemoteName, markdownPath = newMarkdownPath)
        }
        var body = _ui.value.body
        var cover = _ui.value.coverMarkdownPath
        planned.forEach { (old, new) ->
            if (old.markdownPath != new.markdownPath) {
                body = body.replace(old.markdownPath, new.markdownPath)
                if (cover == old.markdownPath) cover = new.markdownPath
            }
        }
        val oldField = _bodyField.value
        if (oldField.text != body) {
            _bodyField.value = oldField.copy(
                text = body,
                selection = TextRange(
                    oldField.selection.start.coerceAtMost(body.length),
                    oldField.selection.end.coerceAtMost(body.length),
                ),
            )
        }
        _ui.update {
            it.copy(
                body = body,
                coverMarkdownPath = cover,
                images = planned.map { (_, new) -> new },
            )
        }
        viewModelScope.launch {
            planned.forEach { (old, new) ->
                if (old.remoteName != new.remoteName) draftRepo.updateImage(new)
            }
        }
    }

    fun onSummaryChange(value: String) {
        _ui.update { it.copy(summary = value) }
        scheduleSave()
    }

    fun onPresetTopicSelected(topic: ForumTopic) {
        _ui.update { it.copy(topic = topic.value, topicCustom = false) }
        scheduleSave()
    }

    fun onCustomTopicSelected() {
        _ui.update { state ->
            val startBlank = ForumTopic.fromValue(state.topic) != null
            state.copy(
                topic = if (startBlank) "" else state.topic,
                topicCustom = true,
            )
        }
        scheduleSave()
    }

    fun onCustomTopicChange(raw: String) {
        val singleLine = raw.replace('\n', ' ').replace('\r', ' ')
        _ui.update { it.copy(topic = singleLine.take(TopicRules.MAX_LENGTH + 5), topicCustom = true) }
        scheduleSave()
    }

    fun onPrefixChange(prefix: PostPrefix) {
        _ui.update { it.copy(prefix = prefix) }
        scheduleSave()
    }

    fun onTagsChange(value: String) {
        _ui.update { it.copy(tags = value) }
        scheduleSave()
    }

    fun onDateChange(isoDate: String) {
        _ui.update { it.copy(date = isoDate) }
        scheduleSave()
    }

    fun onStickyChange(value: Boolean) {
        _ui.update { it.copy(sticky = value) }
        scheduleSave()
    }

    fun onShowCoverChange(value: Boolean) {
        _ui.update { it.copy(showCover = value) }
        scheduleSave()
    }

    // ----- Body editor -------------------------------------------------------------------------

    fun onBodyChange(value: TextFieldValue) {
        _bodyField.value = value
        _ui.update { it.copy(body = value.text) }
        scheduleSave()
    }

    fun applyFormat(action: FormatAction) {
        val field = _bodyField.value
        val start = field.selection.start
        val end = field.selection.end
        val result = when (action) {
            FormatAction.H2 -> MarkdownEditing.toggleLinePrefix(field.text, start, end, "## ")
            FormatAction.H3 -> MarkdownEditing.toggleLinePrefix(field.text, start, end, "### ")
            FormatAction.BOLD -> MarkdownEditing.wrapSelection(field.text, start, end, "**")
            FormatAction.ITALIC -> MarkdownEditing.wrapSelection(field.text, start, end, "*")
            FormatAction.QUOTE -> MarkdownEditing.toggleLinePrefix(field.text, start, end, "> ")
            FormatAction.CODE -> MarkdownEditing.wrapSelection(field.text, start, end, "`")
            FormatAction.LINK -> MarkdownEditing.wrapSelection(field.text, start, end, "[", "](https://)")
        }
        _bodyField.value = TextFieldValue(result.text, TextRange(result.selectionStart, result.selectionEnd))
        _ui.update { it.copy(body = result.text) }
        scheduleSave()
    }

    private fun insertIntoBody(snippet: String) {
        val field = _bodyField.value
        val result = MarkdownEditing.insertAtCursor(field.text, field.selection.start, field.selection.end, snippet)
        _bodyField.value = TextFieldValue(result.text, TextRange(result.selectionStart, result.selectionEnd))
        _ui.update { it.copy(body = result.text) }
        scheduleSave()
    }

    // ----- Images ------------------------------------------------------------------------------

    private fun ensureSlug(): String {
        val current = _ui.value.slug
        if (current.isNotBlank()) return current
        val generated = Slug.generate(_ui.value.title).ifBlank { "post" }
        _ui.update { it.copy(slug = generated) }
        return generated
    }

    private fun nextInlineSlot(slug: String, body: String, images: List<DraftImageEntity>): Int {
        var max = images.filter { it.kind == DraftImageKind.INLINE }.maxOfOrNull { it.slot } ?: 0
        val regex = Regex(Regex.escape("$slug-img-") + "(\\d+)\\.")
        regex.findAll(body).forEach { match ->
            match.groupValues[1].toIntOrNull()?.let { if (it > max) max = it }
        }
        return max + 1
    }

    fun attachCover(uri: Uri) {
        viewModelScope.launch {
            _ui.update { it.copy(imageBusy = true, imageError = null) }
            try {
                val compressed = container.imageCompressor.compress(uri)
                val slug = ensureSlug()
                val oldCovers = _ui.value.images.filter { it.kind == DraftImageKind.COVER }
                oldCovers.forEach { old -> draftRepo.deleteImage(old) }
                val remoteName = ForumPaths.coverRemoteName(slug, compressed.extension)
                val markdownPath = ForumPaths.imagePublicPath(remoteName)
                val entity = DraftImageEntity(
                    draftId = draftId,
                    kind = DraftImageKind.COVER,
                    slot = 0,
                    localPath = compressed.file.absolutePath,
                    remoteName = remoteName,
                    markdownPath = markdownPath,
                    sizeBytes = compressed.sizeBytes,
                )
                val id = draftRepo.addImage(entity)
                val saved = entity.copy(id = id)
                _ui.update { state ->
                    state.copy(
                        images = state.images.filter { it.kind != DraftImageKind.COVER } + saved,
                        coverMarkdownPath = markdownPath,
                        showCover = true,
                    )
                }
                scheduleSave()
            } catch (e: Exception) {
                _ui.update { it.copy(imageError = e.message ?: "Could not process the cover image.") }
            } finally {
                _ui.update { it.copy(imageBusy = false) }
            }
        }
    }

    fun attachInlineImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _ui.update { it.copy(imageBusy = true, imageError = null) }
            try {
                for (uri in uris) {
                    val compressed = container.imageCompressor.compress(uri)
                    val slug = ensureSlug()
                    val slot = nextInlineSlot(slug, _ui.value.body, _ui.value.images)
                    val remoteName = ForumPaths.inlineRemoteName(slug, slot, compressed.extension)
                    val markdownPath = ForumPaths.imagePublicPath(remoteName)
                    val entity = DraftImageEntity(
                        draftId = draftId,
                        kind = DraftImageKind.INLINE,
                        slot = slot,
                        localPath = compressed.file.absolutePath,
                        remoteName = remoteName,
                        markdownPath = markdownPath,
                        sizeBytes = compressed.sizeBytes,
                    )
                    val id = draftRepo.addImage(entity)
                    val saved = entity.copy(id = id)
                    _ui.update { state -> state.copy(images = state.images + saved) }
                    insertIntoBody("![Image]($markdownPath)")
                }
            } catch (e: Exception) {
                _ui.update { it.copy(imageError = e.message ?: "Could not process the selected image.") }
            } finally {
                _ui.update { it.copy(imageBusy = false) }
            }
        }
    }

    fun removeCover() {
        val covers = _ui.value.images.filter { it.kind == DraftImageKind.COVER }
        _ui.update {
            it.copy(
                images = it.images.filter { image -> image.kind != DraftImageKind.COVER },
                coverMarkdownPath = null,
            )
        }
        viewModelScope.launch { covers.forEach { draftRepo.deleteImage(it) } }
        scheduleSave()
    }

    fun removeImage(image: DraftImageEntity) {
        if (image.kind == DraftImageKind.COVER) {
            _ui.update { state ->
                state.copy(
                    images = state.images.filter { it.id != image.id },
                    coverMarkdownPath = if (state.coverMarkdownPath == image.markdownPath) null else state.coverMarkdownPath,
                )
            }
            viewModelScope.launch { draftRepo.deleteImage(image) }
            scheduleSave()
            return
        }
        val oldBody = _ui.value.body
        val newBody = oldBody.replace(Regex("!?\\[[^\\]]*\\]\\(${Regex.escape(image.markdownPath)}\\)\\n?"), "")
        if (newBody != oldBody) {
            val field = _bodyField.value
            _bodyField.value = field.copy(
                text = newBody,
                selection = TextRange(
                    field.selection.start.coerceAtMost(newBody.length),
                    field.selection.end.coerceAtMost(newBody.length),
                ),
            )
        }
        _ui.update { state ->
            state.copy(
                body = newBody,
                images = state.images.filter { it.id != image.id },
            )
        }
        viewModelScope.launch { draftRepo.deleteImage(image) }
        scheduleSave()
    }

    fun clearImageError() {
        _ui.update { it.copy(imageError = null) }
    }

    // ----- Publishing --------------------------------------------------------------------------

    private fun validate(state: ComposerUiState): String? = when {
        state.title.isBlank() -> "Title is required."
        !Slug.isValid(state.slug.trim()) ->
            "Slug must use lowercase letters, digits and single hyphens (for example why-holo-ui-aged-well)."
        !TopicRules.isValid(state.topic) ->
            if (state.topic.isBlank()) "Topic is required." else
                "Topic can use letters, digits, spaces and & + / . _ - (max ${TopicRules.MAX_LENGTH} characters)."
        state.summary.isBlank() -> "Summary is required so the post shows up nicely on /forum."
        state.date.isBlank() -> "Pick a date."
        state.author.isBlank() -> "Author is required."
        state.role.isBlank() -> "Role is required."
        state.body.isBlank() -> "Write some content before publishing."
        else -> null
    }

    fun publish() {
        val state = _ui.value
        val validation = validate(state)
        if (validation != null) {
            _ui.update { it.copy(publishError = validation) }
            return
        }
        val token = container.secureTokenStore.getToken()?.trim()
        if (token.isNullOrBlank()) {
            _ui.update { it.copy(publishError = "Add your GitHub personal access token in Settings before publishing.") }
            return
        }
        val settings = settingsRepo.settings.value
        val markdown = FrontmatterCodec.serializePost(
            ForumFrontmatter(
                routeOverride = state.slug.trim(),
                title = state.title.trim(),
                summary = state.summary.trim(),
                topic = TopicRules.normalize(state.topic),
                tags = state.tags,
                prefix = state.prefix.value,
                author = state.author.trim(),
                role = state.role.trim(),
                date = state.date.trim(),
                sticky = state.sticky,
                image = state.coverMarkdownPath?.takeIf { it.isNotBlank() },
                showCover = state.showCover,
            ),
            state.body,
        )
        val images = ArrayList<PublishImage>(state.images.size)
        for (image in state.images) {
            val file = File(image.localPath)
            if (!file.exists()) {
                _ui.update { it.copy(publishError = "Image file is missing on this device: ${image.remoteName}") }
                return
            }
            images += PublishImage(image.remoteName, file.readBytes())
        }
        val isUpdate = state.isEditingPublished
        val request = PublishRequest(
            token = token,
            owner = settings.repoOwner,
            repo = settings.repoName,
            mode = settings.publishMode,
            slug = state.slug.trim(),
            title = state.title.trim(),
            summary = state.summary.trim(),
            markdown = markdown,
            images = images,
            isUpdate = isUpdate,
            editingFileName = if (isUpdate) {
                state.editingFileName?.takeIf { it.isNotBlank() } ?: ForumPaths.markdownFileName(state.slug.trim())
            } else {
                null
            },
        )
        saveNow()
        _ui.update { it.copy(publishing = true, publishError = null, publishResult = null) }
        viewModelScope.launch {
            try {
                val result = container.forumPublisher.publish(request)
                persisted?.let { base ->
                    val updated = base.copy(
                        publishedUrl = result.prUrl ?: result.commitUrl,
                        publishedLiveUrl = result.liveUrl,
                    )
                    persisted = updated
                    draftRepo.save(updated)
                }
                _ui.update { it.copy(publishing = false, publishResult = result) }
            } catch (e: Exception) {
                _ui.update { it.copy(publishing = false, publishError = e.message ?: "Publishing failed.") }
            }
        }
    }

    fun clearPublishError() {
        _ui.update { it.copy(publishError = null) }
    }

    fun dismissPublishResult() {
        _ui.update { it.copy(publishResult = null) }
    }

    fun commitMessagePreview(): String {
        val state = _ui.value
        val isUpdate = state.isEditingPublished
        val slug = if (isUpdate) state.editingSlug.orEmpty() else state.slug.trim()
        return CommitPlan.commitMessage(isUpdate, slug, state.title.trim())
    }

    companion object {
        fun factory(container: AppContainer, draftId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { ComposerViewModel(container, draftId) }
        }
    }
}
