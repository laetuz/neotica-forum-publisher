package id.neotica.forumpublisher.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.neotica.forumpublisher.NeoticaForumApp
import id.neotica.forumpublisher.domain.PublishMode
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

@Composable
fun SettingsRoute(onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as NeoticaForumApp
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(app.container))
    val state by viewModel.state.collectAsStateWithLifecycle()

    SettingsScreen(
        state = state,
        onBack = onBack,
        onTokenChange = viewModel::onTokenChange,
        onToggleTokenVisibility = viewModel::toggleTokenVisibility,
        onRepoChange = viewModel::onRepoChange,
        onModeChange = viewModel::onModeChange,
        onAuthorChange = viewModel::onAuthorChange,
        onRoleChange = viewModel::onRoleChange,
        onTestConnection = viewModel::testConnection,
        onSave = viewModel::save,
        onSavedMessageShown = viewModel::consumeSavedMessage,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    state: SettingsUiState,
    onBack: () -> Unit,
    onTokenChange: (String) -> Unit,
    onToggleTokenVisibility: () -> Unit,
    onRepoChange: (String) -> Unit,
    onModeChange: (PublishMode) -> Unit,
    onAuthorChange: (String) -> Unit,
    onRoleChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSave: () -> Unit,
    onSavedMessageShown: () -> Unit,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(state.savedMessage) {
        state.savedMessage?.let {
            snackbarHostState.showSnackbar(it)
            onSavedMessageShown()
        }
    }

    Scaffold(
        containerColor = NeoticaBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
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
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsCard(title = "GitHub access") {
                OutlinedTextField(
                    value = state.tokenInput,
                    onValueChange = onTokenChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Personal access token (fine-grained)") },
                    singleLine = true,
                    visualTransformation = if (state.tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = onToggleTokenVisibility) {
                            Icon(
                                imageVector = if (state.tokenVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (state.tokenVisible) "Hide token" else "Show token",
                                tint = NeoticaTextSecondary,
                            )
                        }
                    },
                )
                Text(
                    text = "Scope the token to laetuz/neotica-kobweb only, with Contents: Read and write and Pull requests: Read and write. It is encrypted with the Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeoticaTextSecondary,
                )
                OutlinedTextField(
                    value = state.repoInput,
                    onValueChange = onRepoChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Repository") },
                    placeholder = { Text("owner/repo") },
                    singleLine = true,
                    isError = state.validationError != null,
                )
                state.validationError?.let { error ->
                    Text(text = error, color = NeoticaError, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(
                        onClick = onTestConnection,
                        enabled = state.connection !is ConnectionTestState.Testing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Test Connection")
                    }
                    OutlinedButton(
                        onClick = onSave,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Save")
                    }
                }
                ConnectionStatus(state.connection)
            }

            SettingsCard(title = "Default publish mode") {
                ModeOption(
                    selected = state.publishMode == PublishMode.DIRECT_MAIN,
                    title = "Direct to main",
                    description = "Commit straight to main. Cloudflare Pages deploys the post immediately (~4 minutes).",
                    onClick = { onModeChange(PublishMode.DIRECT_MAIN) },
                )
                ModeOption(
                    selected = state.publishMode == PublishMode.PR_FROM_PRODUCTION,
                    title = "PR from production",
                    description = "Commit to the production branch and open (or update) a pull request into main for review.",
                    onClick = { onModeChange(PublishMode.PR_FROM_PRODUCTION) },
                )
            }

            SettingsCard(title = "Author defaults") {
                OutlinedTextField(
                    value = state.author,
                    onValueChange = onAuthorChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Author") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = state.role,
                    onValueChange = onRoleChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Role") },
                    singleLine = true,
                )
            }

            Button(
                onClick = onSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("Save settings", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = NeoticaTextPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun ConnectionStatus(connection: ConnectionTestState) {
    when (connection) {
        ConnectionTestState.Idle -> Unit
        ConnectionTestState.Testing -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NeoticaAccent)
            Text("Testing connection…", color = NeoticaTextSecondary, style = MaterialTheme.typography.bodySmall)
        }

        is ConnectionTestState.Success -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Connected to ${connection.repo.fullName}",
                color = NeoticaSuccess,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Default branch: ${connection.repo.defaultBranch}. " +
                    if (connection.repo.canWrite) {
                        "Write access confirmed."
                    } else {
                        "Read access only — the token needs Contents: Read and write to publish."
                    },
                color = if (connection.repo.canWrite) NeoticaTextSecondary else NeoticaWarning,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        is ConnectionTestState.Failure -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
        ) {
            Text(
                text = "Connection failed",
                color = NeoticaError,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(text = connection.message, color = NeoticaError, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ModeOption(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = NeoticaAccent),
        )
        Spacer(Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = NeoticaTextPrimary,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = description,
                color = NeoticaTextSecondary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
