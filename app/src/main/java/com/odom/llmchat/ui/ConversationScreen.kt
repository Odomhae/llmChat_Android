package com.odom.llmchat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.odom.llmchat.ui.theme.AvatarBackground
import com.odom.llmchat.ui.theme.LlmchatTheme
import com.odom.llmchat.util.rememberAudioPermissionState
import com.odom.llmchat.viewmodel.ConversationViewModel
import com.odom.llmchat.viewmodel.ModelState

@Composable
fun ConversationScreen(viewModel: ConversationViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()

    val requestPermissionAndStart = rememberAudioPermissionState(
        onGranted = { viewModel.onMicButtonTapped() },
        onDenied = {}
    )

    LlmchatTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AvatarBackground),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                AvatarCanvas(
                    state = uiState.avatarState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = uiState.statusText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.75f),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.lastUserText.isNotEmpty()) {
                    Text(
                        text = "You: ${uiState.lastUserText}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.45f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                if (uiState.isError) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                MicButton(
                    avatarState = uiState.avatarState,
                    onClick = { requestPermissionAndStart() },
                    enabled = uiState.modelState is ModelState.Ready
                )

                Spacer(modifier = Modifier.height(48.dp))
            }

            // Model setup overlay
            if (uiState.modelState !is ModelState.Ready) {
                ModelSetupOverlay(
                    modelState = uiState.modelState,
                    onRetry = { viewModel.retryModelInit() }
                )
            }
        }
    }
}

@Composable
private fun ModelSetupOverlay(
    modelState: ModelState,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "SmolLM2 1.7B",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )

            when (modelState) {
                is ModelState.Checking, is ModelState.Initializing -> {
                    Text(
                        text = if (modelState is ModelState.Initializing) "Loading model?? else "Checking??,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.75f)
                    )
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is ModelState.Downloading -> {
                    Text(
                        text = "Downloading model??${(modelState.progress * 100).toInt()}%\n(~1 GB, one-time only)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center
                    )
                    LinearProgressIndicator(
                        progress = { modelState.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                is ModelState.Error -> {
                    Text(
                        text = modelState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = onRetry) {
                        Text("Retry")
                    }
                }
                is ModelState.Ready -> {}
            }
        }
    }
}

