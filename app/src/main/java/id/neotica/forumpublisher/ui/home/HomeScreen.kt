package id.neotica.forumpublisher.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.neotica.forumpublisher.NeoticaForumApp
import id.neotica.forumpublisher.data.local.DraftEntity
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.PublishedPost
import id.neotica.forumpublisher.domain.TopicRules
import id.neotica.forumpublisher.ui.theme.NeoticaAccent
import id.neotica.forumpublisher.ui.theme.NeoticaBackground
import id.neotica.forumpublisher.ui.theme.NeoticaBorder
import id.neotica.forumpublisher.ui.theme.NeoticaError
import id.neotica.forumpublisher.ui.theme.NeoticaSurface
import id.neotica.forumpublisher.ui.theme.NeoticaSurfaceAlt
import id.neotica.forumpublisher.ui.theme.NeoticaTextPrimary
import id.neotica.forumpublisher.ui.theme.NeoticaTextSecondary
import id.neotica.forumpublisher.ui.theme.NeoticaWarning

@Composable
fun HomeRoute(
    onNewDraft: (Long) -> Unit,
    onOpenDraft: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as NeoticaForumApp
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory(app.container))
    val drafts by viewModel.drafts.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedTopic by viewModel.selectedTopic.collectAsStateWithLifecycle()
    val publishedState by viewModel.publishedState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    HomeScreen(
        drafts = drafts,
        selectedTab = selectedTab,
        selectedTopic = selectedTopic,
        publishedState = publishedState,
        isRefreshing = isRefreshing,
        message = message,
        onTabSelected = viewModel::selectTab,
        onTopicSelected = viewModel::selectTopic,
        onCreateDraft = { viewModel.createDraft(onNewDraft) },
        onOpenDraft = onOpenDraft,
        onDeleteDraft = viewModel::deleteDraft,
        onRefreshPublished = viewModel::refreshPublished,
        onEditPublished = { post -> viewModel.openPublishedForEdit(post, onOpenDraft) },
        onOpenLive = { slug -> runCatching { uriHandler.openUri(ForumPaths.liveUrl(slug)) } },
        onDismissMessage = viewModel::clearMessage,
        onOpenSettings = onOpenSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(
    drafts: List<DraftEntity>,
    selectedTab: HomeTab,
    selectedTopic: String?,
    publishedState: PublishedUiState,
    isRefreshing: Boolean,
    message: String?,
    onTabSelected: (HomeTab) -> Unit,
    onTopicSelected: (String?) -> Unit,
    onCreateDraft: () -> Unit,
    onOpenDraft: (Long) -> Unit,
    onDeleteDraft: (DraftEntity) -> Unit,
    onRefreshPublished: () -> Unit,
    onEditPublished: (PublishedPost) -> Unit,
    onOpenLive: (String) -> Unit,
    onDismissMessage: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var draftPendingDelete by remember { mutableStateOf<DraftEntity?>(null) }
    val publishedPosts = (publishedState as? PublishedUiState.Success)?.posts.orEmpty()
    val availableTopics = remember(drafts, publishedPosts) {
        TopicRules.availableTopics(drafts.map { it.topic } + publishedPosts.map { it.frontmatter.topic })
    }

    Scaffold(
        containerColor = NeoticaBackground,
        topBar = {
            TopAppBar(
                title = { Text("Neotica Forum", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NeoticaBackground,
                    titleContentColor = NeoticaTextPrimary,
                    actionIconContentColor = NeoticaTextSecondary,
                ),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateDraft,
                containerColor = NeoticaAccent,
                contentColor = Color.White,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New Post") },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            TabRow(
                selectedTabIndex = selectedTab.ordinal,
                containerColor = NeoticaBackground,
                contentColor = NeoticaAccent,
            ) {
                HomeTab.entries.forEach { tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { onTabSelected(tab) },
                        text = {
                            Text(
                                text = if (tab == HomeTab.DRAFTS) "Drafts (${drafts.size})" else "Published",
                                fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        selectedContentColor = NeoticaTextPrimary,
                        unselectedContentColor = NeoticaTextSecondary,
                    )
                }
            }
            TopicFilterRow(
                selectedTopic = selectedTopic,
                topics = availableTopics,
                onTopicSelected = onTopicSelected,
            )
            when (selectedTab) {
                HomeTab.DRAFTS -> DraftsTab(
                    drafts = drafts.filter { TopicRules.matches(it.topic, selectedTopic) },
                    onOpenDraft = onOpenDraft,
                    onDeleteRequest = { draftPendingDelete = it },
                )
                HomeTab.PUBLISHED -> PublishedTab(
                    state = publishedState,
                    isRefreshing = isRefreshing,
                    selectedTopic = selectedTopic,
                    onRefresh = onRefreshPublished,
                    onEdit = onEditPublished,
                    onOpenLive = onOpenLive,
                    onOpenSettings = onOpenSettings,
                )
            }
        }
    }

    draftPendingDelete?.let { draft ->
        AlertDialog(
            onDismissRequest = { draftPendingDelete = null },
            containerColor = NeoticaSurface,
            title = { Text("Delete draft?", color = NeoticaTextPrimary) },
            text = {
                Text(
                    "This removes the local draft and its queued images. Files already published on GitHub are not touched.",
                    color = NeoticaTextSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteDraft(draft)
                    draftPendingDelete = null
                }) {
                    Text("Delete", color = NeoticaError)
                }
            },
            dismissButton = {
                TextButton(onClick = { draftPendingDelete = null }) {
                    Text("Cancel", color = NeoticaTextSecondary)
                }
            },
        )
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = onDismissMessage,
            containerColor = NeoticaSurface,
            title = { Text("Notice", color = NeoticaTextPrimary) },
            text = { Text(text, color = NeoticaTextSecondary) },
            confirmButton = {
                TextButton(onClick = onDismissMessage) { Text("OK") }
            },
        )
    }
}

@Composable
private fun TopicFilterRow(
    selectedTopic: String?,
    topics: List<String>,
    onTopicSelected: (String?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "all") {
            TopicChip(label = "All", selected = selectedTopic == null, onClick = { onTopicSelected(null) })
        }
        items(topics, key = { it.lowercase() }) { topic ->
            TopicChip(
                label = topic,
                selected = selectedTopic != null && selectedTopic.equals(topic, ignoreCase = true),
                onClick = { onTopicSelected(topic) },
            )
        }
    }
}

@Composable
private fun TopicChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = NeoticaSurface,
            labelColor = NeoticaTextSecondary,
            selectedContainerColor = NeoticaAccent,
            selectedLabelColor = Color.White,
        ),
    )
}

@Composable
private fun DraftsTab(
    drafts: List<DraftEntity>,
    onOpenDraft: (Long) -> Unit,
    onDeleteRequest: (DraftEntity) -> Unit,
) {
    if (drafts.isEmpty()) {
        EmptyState(
            title = "No drafts yet",
            subtitle = "Tap New Post to write a post. Drafts are saved on this device and work offline.",
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(drafts, key = { it.id }) { draft ->
            DraftCard(
                draft = draft,
                onClick = { onOpenDraft(draft.id) },
                onDelete = { onDeleteRequest(draft) },
            )
        }
    }
}

@Composable
private fun DraftCard(
    draft: DraftEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NeoticaSurface),
        border = BorderStroke(1.dp, NeoticaBorder),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = draft.title.ifBlank { "Untitled draft" },
                        style = MaterialTheme.typography.titleMedium,
                        color = NeoticaTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (draft.summary.isNotBlank()) {
                        Text(
                            text = draft.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeoticaTextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Delete draft", tint = NeoticaTextSecondary)
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetaChip(draft.topic)
                MetaChip(draft.prefix)
                if (draft.date.isNotBlank()) MetaChip(draft.date)
            }
            when {
                draft.publishedUrl != null -> Text(
                    text = "Submitted — tap to open or edit",
                    style = MaterialTheme.typography.labelSmall,
                    color = id.neotica.forumpublisher.ui.theme.NeoticaSuccess,
                    modifier = Modifier.padding(top = 10.dp),
                )
                draft.isEditingPublished -> Text(
                    text = "Editing published post",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeoticaWarning,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = NeoticaSurfaceAlt,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = NeoticaTextSecondary,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PublishedTab(
    state: PublishedUiState,
    isRefreshing: Boolean,
    selectedTopic: String?,
    onRefresh: () -> Unit,
    onEdit: (PublishedPost) -> Unit,
    onOpenLive: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    when (state) {
        PublishedUiState.Idle, PublishedUiState.Loading -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = NeoticaAccent)
        }

        is PublishedUiState.Error -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Could not load published posts",
                style = MaterialTheme.typography.titleMedium,
                color = NeoticaTextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = state.message,
                style = MaterialTheme.typography.bodyMedium,
                color = NeoticaTextSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onRefresh) { Text("Retry") }
                OutlinedButton(onClick = onOpenSettings) { Text("Open Settings") }
            }
        }

        is PublishedUiState.Success -> {
            val posts = state.posts.filter { TopicRules.matches(it.frontmatter.topic, selectedTopic) }
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (posts.isEmpty()) {
                    EmptyState(
                        title = "No published posts",
                        subtitle = if (selectedTopic == null) {
                            "Pull down to refresh. Published markdown files in GitHub will appear here."
                        } else {
                            "No published posts under \"$selectedTopic\"."
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(posts, key = { it.fileName }) { post ->
                            PublishedCard(
                                post = post,
                                onEdit = { onEdit(post) },
                                onOpenLive = { onOpenLive(post.slug) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PublishedCard(
    post: PublishedPost,
    onEdit: () -> Unit,
    onOpenLive: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = NeoticaSurface),
        border = BorderStroke(1.dp, NeoticaBorder),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = post.frontmatter.title.ifBlank { post.slug },
                style = MaterialTheme.typography.titleMedium,
                color = NeoticaTextPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (post.frontmatter.summary.isNotBlank()) {
                Text(
                    text = post.frontmatter.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = NeoticaTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetaChip(post.frontmatter.topic)
                MetaChip(post.frontmatter.prefix)
                if (post.frontmatter.date.isNotBlank()) MetaChip(post.frontmatter.date)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = post.fileName,
                style = MaterialTheme.typography.labelSmall,
                color = NeoticaTextSecondary,
            )
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Edit")
                }
                TextButton(onClick = onOpenLive) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open live")
                }
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            tint = NeoticaSurfaceAlt,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = NeoticaTextPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = NeoticaTextSecondary,
        )
    }
}
