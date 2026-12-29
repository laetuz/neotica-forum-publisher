package id.neotica.forumpublisher.ui.composer

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import id.neotica.forumpublisher.NeoticaForumApp
import id.neotica.forumpublisher.data.local.AppSettings
import id.neotica.forumpublisher.data.local.DraftImageEntity
import id.neotica.forumpublisher.data.local.DraftImageKind
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.ForumTopic
import id.neotica.forumpublisher.domain.PostPrefix
import id.neotica.forumpublisher.domain.PublishMode
import id.neotica.forumpublisher.domain.Slug
import id.neotica.forumpublisher.domain.TopicRules
import id.neotica.forumpublisher.media.ImageCompressor
import id.neotica.forumpublisher.ui.theme.NeoticaAccent
import id.neotica.forumpublisher.ui.theme.NeoticaBackground
import id.neotica.forumpublisher.ui.theme.NeoticaBorder
import id.neotica.forumpublisher.ui.theme.NeoticaError
import id.neotica.forumpublisher.ui.theme.NeoticaSuccess
import id.neotica.forumpublisher.ui.theme.NeoticaSurface
import id.neotica.forumpublisher.ui.theme.NeoticaSurfaceAlt
import id.neotica.forumpublisher.ui.theme.NeoticaTextPrimary
import id.neotica.forumpublisher.ui.theme.NeoticaTextSecondary
import id.neotica.forumpublisher.ui.theme.NeoticaWarning
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun ComposerRoute(
    draftId: Long,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as NeoticaForumApp
    val viewModel: ComposerViewModel = viewModel(
        key = "composer-$draftId",
        factory = ComposerViewModel.factory(app.container, draftId),
    )
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val bodyField by viewModel.bodyField.collectAsStateWithLifecycle()
    val settings by app.container.settingsRepository.settings.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) viewModel.attachCover(uri)
    }
    val inlinePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris: List<Uri> ->
        if (uris.isNotEmpty()) viewModel.attachInlineImages(uris)
    }

    val handleBack: () -> Unit = {
        viewModel.saveNow()
        onBack()
    }
    BackHandler { handleBack() }
    DisposableEffect(Unit) {
        onDispose { viewModel.saveNow() }
    }

    ComposerScreen(
        ui = ui,
        bodyField = bodyField,
        settings = settings,
        viewModel = viewModel,
        onBack = handleBack,
        onPickCover = {
            coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onPickInlineImages = {
            inlinePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ComposerScreen(
    ui: ComposerUiState,
    bodyField: TextFieldValue,
    settings: AppSettings,
    viewModel: ComposerViewModel,
    onBack: () -> Unit,
    onPickCover: () -> Unit,
    onPickInlineImages: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var detailsExpanded by rememberSaveable { mutableStateOf(true) }
    var showPublishDialog by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }

    val publishDialogFileNames = remember(ui.images, ui.slug, ui.editingFileName, ui.isEditingPublished) {
        val mdName = when {
            ui.isEditingPublished -> ui.editingFileName?.takeIf { it.isNotBlank() }
                ?: ForumPaths.markdownFileName(ui.editingSlug ?: ui.slug.ifBlank { "post" })
            ui.slug.isNotBlank() -> ForumPaths.markdownFileName(ui.slug)
            else -> "Post.md"
        }
        listOf(mdName) + ui.images.map { it.remoteName }
    }

    if (showDatePicker) {
        val initialMillis = remember(ui.date) {
            runCatching {
                LocalDate.parse(ui.date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            }.getOrNull()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        val iso = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        viewModel.onDateChange(iso)
                    }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        containerColor = NeoticaBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (ui.isEditingPublished) "Edit Post" else "New Post",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!ui.loading) {
                            Text(
                                text = if (ui.slug.isNotBlank()) ForumPaths.markdownFileName(ui.editingSlug ?: ui.slug) else "Draft",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeoticaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NeoticaBackground,
                    titleContentColor = NeoticaTextPrimary,
                    navigationIconContentColor = NeoticaTextPrimary,
                ),
            )
        },
        bottomBar = {
            Surface(color = NeoticaBackground) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding(),
                ) {
                    Button(
                        onClick = {
                            viewModel.saveNow()
                            showPublishDialog = true
                        },
                        enabled = !ui.publishing && !ui.loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .height(52.dp),
                    ) {
                        if (ui.publishing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("Publishing…")
                        } else {
                            Text(
                                text = when {
                                    ui.isEditingPublished && settings.publishMode == PublishMode.PR_FROM_PRODUCTION -> "Update via PR"
                                    ui.isEditingPublished -> "Update post"
                                    settings.publishMode == PublishMode.PR_FROM_PRODUCTION -> "Publish via PR"
                                    else -> "Publish"
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        if (ui.loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = NeoticaAccent)
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "metadata") {
                MetadataSection(
                    ui = ui,
                    expanded = detailsExpanded,
                    onToggleExpanded = { detailsExpanded = !detailsExpanded },
                    onPickCover = onPickCover,
                    onRemoveCover = viewModel::removeCover,
                    onRequestDatePicker = { showDatePicker = true },
                    viewModel = viewModel,
                )
            }
            if (ui.images.isNotEmpty()) {
                item(key = "attachments") {
                    AttachedImagesSection(
                        images = ui.images,
                        busy = ui.imageBusy,
                        onRemove = viewModel::removeImage,
                    )
                }
            } else if (ui.imageBusy) {
                item(key = "image-busy") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NeoticaAccent)
                        Text("Processing image…", color = NeoticaTextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item(key = "editor-tabs") {
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = NeoticaSurface,
                    contentColor = NeoticaAccent,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Write") },
                        selectedContentColor = NeoticaTextPrimary,
                        unselectedContentColor = NeoticaTextSecondary,
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Preview") },
                        selectedContentColor = NeoticaTextPrimary,
                        unselectedContentColor = NeoticaTextSecondary,
                    )
                }
            }
            item(key = "editor-content") {
                if (selectedTab == 0) {
                    EditorPane(
                        bodyField = bodyField,
                        onBodyChange = viewModel::onBodyChange,
                        onFormat = viewModel::applyFormat,
                        onPickImage = onPickInlineImages,
                        imageBusy = ui.imageBusy,
                    )
                } else {
                    PreviewPane(ui = ui)
                }
            }
        }
    }

    if (showPublishDialog) {
        val mode = settings.publishMode
        AlertDialog(
            onDismissRequest = { if (!ui.publishing) showPublishDialog = false },
            containerColor = NeoticaSurface,
            title = { Text(if (ui.isEditingPublished) "Update published post?" else "Publish post?", color = NeoticaTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Repository: ${settings.repoFullName}", color = NeoticaTextPrimary)
                    Text(
                        text = if (mode == PublishMode.DIRECT_MAIN) {
                            "Target: commit directly to main (auto-deploys to neotica.id)"
                        } else {
                            "Target: commit to ${ForumPaths.PR_BRANCH}, then open/update a PR into ${ForumPaths.MAIN_BRANCH}"
                        },
                        color = NeoticaTextPrimary,
                    )
                    Text("Commit message: ${viewModel.commitMessagePreview()}", color = NeoticaTextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Files (${publishDialogFileNames.size}):", color = NeoticaTextSecondary, style = MaterialTheme.typography.labelMedium)
                    publishDialogFileNames.forEach { name ->
                        Text("• $name", color = NeoticaTextPrimary, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "All files are uploaded as blobs and committed atomically in a single Git commit.",
                        color = NeoticaTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPublishDialog = false
                        viewModel.publish()
                    },
                ) {
                    Text(if (mode == PublishMode.DIRECT_MAIN) "Commit to main" else "Commit & open PR")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPublishDialog = false }) { Text("Cancel") }
            },
        )
    }

    ui.publishError?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearPublishError,
            containerColor = NeoticaSurface,
            title = { Text("Something went wrong", color = NeoticaTextPrimary) },
            text = { Text(error, color = NeoticaTextSecondary) },
            confirmButton = {
                TextButton(onClick = viewModel::clearPublishError) { Text("OK") }
            },
        )
    }

    ui.imageError?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearImageError,
            containerColor = NeoticaSurface,
            title = { Text("Image problem", color = NeoticaTextPrimary) },
            text = { Text(error, color = NeoticaTextSecondary) },
            confirmButton = {
                TextButton(onClick = viewModel::clearImageError) { Text("OK") }
            },
        )
    }

    ui.publishResult?.let { result ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPublishResult,
            containerColor = NeoticaSurface,
            title = {
                Text(
                    text = when {
                        result.prUrl != null -> "Pull request ready"
                        result.mode == PublishMode.PR_FROM_PRODUCTION -> "Commit pushed"
                        else -> "Published"
                    },
                    color = NeoticaTextPrimary,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(result.commitMessage, color = NeoticaTextPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text("Branch: ${result.branch} · Files committed: ${result.fileCount}", color = NeoticaTextSecondary, style = MaterialTheme.typography.bodySmall)
                    if (result.prUrl != null) {
                        Text("Merge the pull request to deploy the post.", color = NeoticaTextSecondary, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Cloudflare Pages will deploy the post in about 4 minutes.", color = NeoticaTextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Live URL: ${result.liveUrl}", color = NeoticaSuccess, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = viewModel::dismissPublishResult) { Text("Done") }
            },
            dismissButton = {
                Row {
                    result.prUrl?.let { prUrl ->
                        TextButton(onClick = { onOpenUrl(prUrl) }) { Text("Open PR") }
                    }
                    TextButton(onClick = { onOpenUrl(result.commitUrl) }) { Text("Commit") }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MetadataSection(
    ui: ComposerUiState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onPickCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onRequestDatePicker: () -> Unit,
    viewModel: ComposerViewModel,
) {
    var topicExpanded by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = NeoticaSurface),
        border = BorderStroke(1.dp, NeoticaBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpanded)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Post details",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeoticaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${ui.topic.ifBlank { "No topic" }} · ${ui.prefix.value} · ${ui.date}",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeoticaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse details" else "Expand details",
                    tint = NeoticaTextSecondary,
                )
            }
            if (expanded) {
                HorizontalDivider(color = NeoticaBorder)
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = ui.title,
                        onValueChange = viewModel::onTitleChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Title") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = ui.slug,
                        onValueChange = viewModel::onSlugChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Slug (routeOverride)") },
                        singleLine = true,
                        enabled = !ui.isEditingPublished,
                        isError = ui.slug.isNotBlank() && !Slug.isValid(ui.slug),
                        supportingText = {
                            val helper = when {
                                ui.isEditingPublished -> "Slug is fixed while editing a published post."
                                ui.slug.isNotBlank() && !Slug.isValid(ui.slug) ->
                                    "Use lowercase letters, digits and single hyphens."
                                ui.slug.isNotBlank() -> "File: ${ForumPaths.markdownFileName(ui.slug)}"
                                else -> "Leave empty to generate from the title."
                            }
                            Text(helper)
                        },
                    )
                    OutlinedTextField(
                        value = ui.summary,
                        onValueChange = viewModel::onSummaryChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Summary") },
                        minLines = 2,
                        maxLines = 4,
                        supportingText = { Text("Shown on /forum, in the TL;DR callout and as the SEO description.") },
                    )

                    ExposedDropdownMenuBox(
                        expanded = topicExpanded,
                        onExpandedChange = { topicExpanded = !topicExpanded },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedTextField(
                            value = ui.topic.ifBlank { if (ui.topicCustom) "Custom topic…" else "Select a topic" },
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Topic") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = topicExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = topicExpanded,
                            onDismissRequest = { topicExpanded = false },
                        ) {
                            ForumTopic.all.forEach { topic ->
                                DropdownMenuItem(
                                    text = { Text(topic.value) },
                                    onClick = {
                                        viewModel.onPresetTopicSelected(topic)
                                        topicExpanded = false
                                    },
                                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                                )
                            }
                            HorizontalDivider(color = NeoticaBorder)
                            DropdownMenuItem(
                                text = { Text("Custom topic…") },
                                onClick = {
                                    viewModel.onCustomTopicSelected()
                                    topicExpanded = false
                                },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                        }
                    }

                    if (ui.topicCustom) {
                        val topicInvalid = ui.topic.isNotBlank() && !TopicRules.isValid(ui.topic)
                        OutlinedTextField(
                            value = ui.topic,
                            onValueChange = viewModel::onCustomTopicChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Custom topic") },
                            singleLine = true,
                            isError = topicInvalid,
                            supportingText = {
                                Text(
                                    if (topicInvalid) {
                                        "Use letters, digits, spaces and & + / . _ - (max ${TopicRules.MAX_LENGTH} characters)."
                                    } else {
                                        "Shown under All Topics right away; its own filter tab appears after the website is updated to list topics dynamically."
                                    },
                                )
                            },
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Prefix",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeoticaTextSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            PostPrefix.all.forEach { prefix ->
                                FilterChip(
                                    selected = ui.prefix == prefix,
                                    onClick = { viewModel.onPrefixChange(prefix) },
                                    label = { Text(prefix.value) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = NeoticaSurfaceAlt,
                                        labelColor = NeoticaTextSecondary,
                                        selectedContainerColor = NeoticaAccent,
                                        selectedLabelColor = Color.White,
                                    ),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = ui.tags,
                        onValueChange = viewModel::onTagsChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Tags (comma separated)") },
                        singleLine = true,
                        supportingText = { Text("For example: Legacy Android, Engineering") },
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = ui.date,
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Date") },
                            trailingIcon = {
                                IconButton(onClick = onRequestDatePicker) {
                                    Icon(Icons.Default.DateRange, contentDescription = "Pick date", tint = NeoticaAccent)
                                }
                            },
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clickable(onClick = onRequestDatePicker),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Sticky post", color = NeoticaTextPrimary, style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = ui.sticky, onCheckedChange = viewModel::onStickyChange)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Cover image",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeoticaTextSecondary,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(onClick = onPickCover, enabled = !ui.imageBusy) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (ui.coverMarkdownPath != null) "Replace cover" else "Pick cover")
                            }
                            if (ui.coverMarkdownPath != null) {
                                TextButton(onClick = onRemoveCover) { Text("Remove", color = NeoticaError) }
                            }
                        }
                        val coverModel = coverImageModel(ui)
                        if (ui.coverMarkdownPath != null && coverModel != null) {
                            AsyncImage(
                                model = coverModel,
                                contentDescription = "Cover preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                            Text(
                                text = ui.coverMarkdownPath.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = NeoticaTextSecondary,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Show cover banner", color = NeoticaTextPrimary, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Only included in frontmatter when a cover image is set.",
                                color = NeoticaTextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(
                            checked = ui.showCover,
                            onCheckedChange = viewModel::onShowCoverChange,
                            enabled = ui.coverMarkdownPath != null,
                        )
                    }
                }
            }
        }
    }
}

private fun coverImageModel(ui: ComposerUiState): Any? {
    val localCover = ui.images.firstOrNull { it.kind == DraftImageKind.COVER }
    if (localCover != null) return File(localCover.localPath)
    val path = ui.coverMarkdownPath?.takeIf { it.isNotBlank() } ?: return null
    return when {
        path.startsWith("http://") || path.startsWith("https://") -> path
        path.startsWith("/") -> "https://neotica.id$path"
        else -> path
    }
}

@Composable
private fun AttachedImagesSection(
    images: List<DraftImageEntity>,
    busy: Boolean,
    onRemove: (DraftImageEntity) -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NeoticaSurface),
        border = BorderStroke(1.dp, NeoticaBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Queued images (${images.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = NeoticaTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (busy) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NeoticaAccent)
                }
            }
            images.forEach { image ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = File(image.localPath),
                        contentDescription = image.remoteName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = image.remoteName,
                            color = NeoticaTextPrimary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (image.kind == DraftImageKind.COVER) {
                                ImageBadge("Cover")
                            }
                            ImageBadge(ImageCompressor.formatSize(image.sizeBytes))
                        }
                    }
                    IconButton(onClick = { onRemove(image) }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove image", tint = NeoticaTextSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = NeoticaSurfaceAlt,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = NeoticaTextSecondary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun EditorPane(
    bodyField: TextFieldValue,
    onBodyChange: (TextFieldValue) -> Unit,
    onFormat: (FormatAction) -> Unit,
    onPickImage: () -> Unit,
    imageBusy: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolbarAction("H2") { onFormat(FormatAction.H2) }
            ToolbarAction("H3") { onFormat(FormatAction.H3) }
            ToolbarAction("B", bold = true) { onFormat(FormatAction.BOLD) }
            ToolbarAction("I", italic = true) { onFormat(FormatAction.ITALIC) }
            ToolbarAction("Quote") { onFormat(FormatAction.QUOTE) }
            ToolbarAction("Code") { onFormat(FormatAction.CODE) }
            ToolbarAction("Link") { onFormat(FormatAction.LINK) }
            OutlinedButton(onClick = onPickImage, enabled = !imageBusy) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Insert Image")
            }
        }
        OutlinedTextField(
            value = bodyField,
            onValueChange = onBodyChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 360.dp),
            label = { Text("Markdown body") },
            placeholder = { Text("Write the post body. Do not add a top-level # heading — the layout renders the title.") },
            textStyle = TextStyle(
                color = NeoticaTextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            ),
        )
    }
}

@Composable
private fun ToolbarAction(
    label: String,
    bold: Boolean = false,
    italic: Boolean = false,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        modifier = Modifier.height(38.dp),
    ) {
        Text(
            text = label,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
        )
    }
}

@Composable
private fun PreviewPane(ui: ComposerUiState) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NeoticaSurface),
        border = BorderStroke(1.dp, NeoticaBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (ui.body.trimStart().startsWith("# ")) {
                Text(
                    text = "Heads up: the layout already renders the title as <h1>. Start sections with ## instead of #.",
                    color = NeoticaWarning,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            val coverModel = coverImageModel(ui)
            if (ui.showCover && coverModel != null) {
                AsyncImage(
                    model = coverModel,
                    contentDescription = "Cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
            Text(
                text = ui.title.ifBlank { "Untitled post" },
                style = MaterialTheme.typography.headlineSmall,
                color = NeoticaTextPrimary,
                fontWeight = FontWeight.Bold,
            )
            if (ui.summary.isNotBlank()) {
                Text(
                    text = ui.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeoticaTextSecondary,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ImageBadge(ui.topic.ifBlank { "No topic" })
                ImageBadge(ui.prefix.value)
                if (ui.date.isNotBlank()) ImageBadge(ui.date)
            }
            HorizontalDivider(color = NeoticaBorder)
            if (ui.body.isBlank()) {
                Text(
                    text = "Nothing to preview yet.",
                    color = NeoticaTextSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                MarkdownPreview(markdown = ui.body, localImages = ui.images)
            }
        }
    }
}
