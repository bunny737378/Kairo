package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.CatalogRepository
import com.example.domain.model.ApiResult
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TmdbConnectionScreen(
    catalogRepo: CatalogRepository,
    onBack: () -> Unit
) {
    val isConnected by catalogRepo.hasTokenFlow.collectAsStateWithLifecycle(initialValue = false)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var tokenInput by remember { mutableStateOf("") }
    var revealToken by remember { mutableStateOf(false) }
    var isTesting by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var isErrorFeedback by remember { mutableStateOf(false) }
    var showRemoveConfirm by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("TMDB connection") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tmdb_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Navigate back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Connection status badge
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tmdb_status_card")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (isConnected) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column {
                        Text(
                            text = if (isConnected) "Connected" else "Not connected",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isConnected) {
                                "Your token is encrypted on this device with Android Keystore."
                            } else {
                                "Add a TMDB API Read Access Token to unlock live discovery and search."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Explicit required explanation
            Text(
                text = "Kairo doesn\u2019t need a Kairo login. TMDB requires an API Read Access Token to load its catalog. Your token stays on this device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedButton(
                onClick = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.themoviedb.org/settings/api"))
                    runCatching { context.startActivity(intent) }
                },
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("tmdb_open_portal_button")
            ) {
                Text("Open TMDB API settings")
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            }

            // Token input field with paste, show/hide, clear
            OutlinedTextField(
                value = tokenInput,
                onValueChange = {
                    tokenInput = it
                    feedbackMessage = null
                },
                label = { Text("API Read Access Token") },
                placeholder = { Text("Paste your TMDB v4 Read Access Token") },
                singleLine = true,
                enabled = !isTesting,
                visualTransformation = if (revealToken) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false
                ),
                trailingIcon = {
                    Row {
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text.orEmpty()
                                if (pasted.isNotBlank()) {
                                    tokenInput = pasted
                                    feedbackMessage = null
                                }
                            },
                            enabled = !isTesting,
                            modifier = Modifier.testTag("tmdb_paste_button")
                        ) {
                            Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste token")
                        }
                        IconButton(
                            onClick = { revealToken = !revealToken },
                            modifier = Modifier.testTag("tmdb_toggle_visibility")
                        ) {
                            Icon(
                                imageVector = if (revealToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (revealToken) "Hide token" else "Show token"
                            )
                        }
                        if (tokenInput.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    tokenInput = ""
                                    feedbackMessage = null
                                },
                                enabled = !isTesting,
                                modifier = Modifier.testTag("tmdb_clear_input")
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear token input")
                            }
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tmdb_token_field")
            )

            feedbackMessage?.let { message ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isErrorFeedback) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .testTag("tmdb_feedback_banner")
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            Button(
                onClick = {
                    if (isTesting) return@Button
                    isTesting = true
                    feedbackMessage = null
                    scope.launch {
                        when (val res = catalogRepo.testAndSaveToken(tokenInput)) {
                            is ApiResult.Success -> {
                                isErrorFeedback = false
                                feedbackMessage = "Connected! Your TMDB token was verified and saved securely."
                                tokenInput = ""
                                revealToken = false
                            }
                            is ApiResult.Error -> {
                                isErrorFeedback = true
                                feedbackMessage = res.error.userMessage
                            }
                        }
                        isTesting = false
                    }
                },
                enabled = !isTesting && tokenInput.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("tmdb_test_and_save_button")
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Testing connection\u2026")
                } else {
                    Text("Test & save", style = MaterialTheme.typography.labelLarge)
                }
            }

            if (isConnected) {
                OutlinedButton(
                    onClick = { showRemoveConfirm = true },
                    enabled = !isTesting,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("tmdb_remove_token_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Remove token")
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Security note: Your token is encrypted using Android Keystore, excluded from Android backups and JSON exports, " +
                    "and sent exclusively over HTTPS to api.themoviedb.org (never to image hosts or third parties). " +
                    "As with any client-side secret, a fully compromised or rooted device can still access local app memory.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text("Remove TMDB token?") },
            text = {
                Text(
                    "Live catalog discovery and search will pause until you add a token again. " +
                        "Your personal watchlist, watch history, lists, ratings, and episode progress will remain safely on this device."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveConfirm = false
                        scope.launch {
                            catalogRepo.removeToken()
                            isErrorFeedback = false
                            feedbackMessage = "Token removed. Your personal library was preserved."
                        }
                    },
                    modifier = Modifier.testTag("tmdb_confirm_remove_button")
                ) {
                    Text("Remove token")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
