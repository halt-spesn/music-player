package halt.dragon.music.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import halt.dragon.music.ui.theme.AmberPrimary
import halt.dragon.music.viewmodel.MusicViewModel

@Composable
fun MainScreen(
    viewModel: MusicViewModel,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playlist by viewModel.playlist.collectAsState()
    val showPlaylist by viewModel.showPlaylist.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val loadingProgress by viewModel.loadingProgress.collectAsState()
    val showFolderSelection by viewModel.showFolderSelection.collectAsState()
    val savedFolders by viewModel.savedFolders.collectAsState()
    val autoLoadUri by viewModel.autoLoadUri.collectAsState()
    val showAbout by viewModel.showAbout.collectAsState()
    val configuration = LocalConfiguration.current
    val isWideScreen = configuration.screenWidthDp >= 600

    Box(modifier = modifier) {
        when {
            // Show folder selection if user has saved folders and nothing loaded yet
            showFolderSelection && playlist.isEmpty() && !isLoading -> {
                FolderSelectionScreen(
                    savedFolders = savedFolders,
                    autoLoadUri = autoLoadUri,
                    onSelectFolder = { viewModel.selectSavedFolder(it) },
                    onAddNewFolder = {
                        viewModel.dismissFolderSelection()
                        onPickFolder()
                    },
                    onRemoveFolder = { viewModel.removeSavedFolder(it) },
                    onToggleAutoLoad = { viewModel.toggleAutoLoad(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            playlist.isEmpty() && !isLoading -> {
                EmptyScreen(
                    onPickFiles = onPickFiles,
                    onPickFolder = onPickFolder,
                    modifier = Modifier.fillMaxSize()
                )
            }

            isWideScreen -> {
                Row(modifier = Modifier.fillMaxSize()) {
                    PlaylistScreen(
                        viewModel = viewModel,
                        isWideMode = true,
                        onBack = {},
                        modifier = Modifier.weight(0.4f)
                    )
                    NowPlayingScreen(
                        viewModel = viewModel,
                        onPickFiles = onPickFiles,
                        onPickFolder = onPickFolder,
                        modifier = Modifier.weight(0.6f)
                    )
                }
            }

            else -> {
                AnimatedContent(
                    targetState = showPlaylist,
                    transitionSpec = {
                        if (targetState) {
                            slideInHorizontally { -it } togetherWith slideOutHorizontally { it }
                        } else {
                            slideInHorizontally { it } togetherWith slideOutHorizontally { -it }
                        }
                    },
                    label = "screen_transition"
                ) { showingPlaylist ->
                    if (showingPlaylist) {
                        PlaylistScreen(
                            viewModel = viewModel,
                            isWideMode = false,
                            onBack = { viewModel.togglePlaylist() },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        NowPlayingScreen(
                            viewModel = viewModel,
                            onPickFiles = onPickFiles,
                            onPickFolder = onPickFolder,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Loading overlay
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF2D2D2D))
                        .padding(horizontal = 40.dp, vertical = 32.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(48.dp),
                        color = AmberPrimary,
                        strokeWidth = 4.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = loadingProgress,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color.White
                    )
                }
            }
        }

        // About overlay
        if (showAbout) {
            AboutScreen(
                onClose = { viewModel.hideAbout() },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
