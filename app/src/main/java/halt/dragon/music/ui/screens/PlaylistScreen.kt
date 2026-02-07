package halt.dragon.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import halt.dragon.music.ui.components.AnimatedBackground
import halt.dragon.music.ui.components.SongListItem
import halt.dragon.music.viewmodel.MusicViewModel
import kotlinx.coroutines.delay

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun PlaylistScreen(
    viewModel: MusicViewModel,
    isWideMode: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playlist by viewModel.playlist.collectAsState()
    val currentIndex by viewModel.currentIndex.collectAsState()
    val dominantColor by viewModel.dominantColor.collectAsState()
    val secondaryColor by viewModel.secondaryColor.collectAsState()
    val albumArtCache by viewModel.albumArtCache.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val isEditMode by viewModel.isEditMode.collectAsState()
    val selectedIndices by viewModel.selectedIndices.collectAsState()

    val filteredList = remember(playlist, searchQuery) {
        viewModel.getFilteredPlaylist()
    }

    val listState = rememberLazyListState()

    // Drag-to-reorder state
    var draggedSongId by remember { mutableStateOf<Long?>(null) }
    var dragDelta by remember { mutableFloatStateOf(0f) }
    var currentDragIdx by remember { mutableIntStateOf(-1) }
    var measuredItemHeight by remember { mutableFloatStateOf(0f) }

    // Auto-scroll when dragging near list edges
    val autoScrollThreshold = with(LocalDensity.current) { 56.dp.toPx() }
    val autoScrollMaxSpeed = with(LocalDensity.current) { 8.dp.toPx() }

    LaunchedEffect(draggedSongId) {
        if (draggedSongId == null) return@LaunchedEffect
        while (draggedSongId != null) {
            val info = listState.layoutInfo
            val viewportStart = info.viewportStartOffset.toFloat()
            val viewportEnd = info.viewportEndOffset.toFloat()
            val viewportH = viewportEnd - viewportStart
            val draggedInfo = info.visibleItemsInfo.find { it.key == draggedSongId }

            if (draggedInfo != null && measuredItemHeight > 0f) {
                // Visual center of the dragged item relative to viewport
                val visualCenter = (draggedInfo.offset - viewportStart) + draggedInfo.size / 2f + dragDelta

                // Only auto-scroll if there's room: don't scroll up at first item, 
                // don't scroll down at last item
                val canScrollUp = currentDragIdx > 0 && listState.firstVisibleItemIndex > 0
                val canScrollDown = currentDragIdx < viewModel.playlist.value.size - 1

                val scrollPx = when {
                    visualCenter < autoScrollThreshold && canScrollUp ->
                        -autoScrollMaxSpeed * ((autoScrollThreshold - visualCenter) / autoScrollThreshold).coerceIn(0f, 1f)
                    visualCenter > viewportH - autoScrollThreshold && canScrollDown ->
                        autoScrollMaxSpeed * ((visualCenter - viewportH + autoScrollThreshold) / autoScrollThreshold).coerceIn(0f, 1f)
                    else -> 0f
                }

                if (scrollPx != 0f) {
                    val scrolled = listState.scrollBy(scrollPx)
                    if (scrolled != 0f) {
                        // When content scrolls, layout positions shift. Compensate
                        // dragDelta so the item stays under the finger.
                        // scrollBy(+N) scrolls content up => items shift up in layout => 
                        //   need more translationY to stay in place => dragDelta += N
                        // scrollBy(-N) scrolls content down => items shift down => 
                        //   dragDelta -= |N| (scrolled is negative, so += scrolled works)
                        dragDelta -= scrolled

                        // Check for swaps caused by auto-scroll
                        val threshold = measuredItemHeight * 0.45f
                        val size = viewModel.playlist.value.size
                        while (dragDelta > threshold && currentDragIdx < size - 1) {
                            viewModel.movePlaylistItem(currentDragIdx, currentDragIdx + 1)
                            currentDragIdx++
                            dragDelta -= measuredItemHeight
                        }
                        while (dragDelta < -threshold && currentDragIdx > 0) {
                            viewModel.movePlaylistItem(currentDragIdx, currentDragIdx - 1)
                            currentDragIdx--
                            dragDelta += measuredItemHeight
                        }
                    }
                }
            }
            delay(16)
        }
    }

    AnimatedBackground(
        dominantColor = dominantColor,
        secondaryColor = secondaryColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isWideMode) Modifier.statusBarsPadding().navigationBarsPadding()
                    else Modifier.statusBarsPadding()
                )
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = if (isEditMode) "Edit Playlist" else "Playlist",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )

                    if (!isEditMode) {
                        val totalDuration = remember(playlist) { playlist.sumOf { it.duration } }
                        Text(
                            text = formatPlaylistDuration(totalDuration) + " remaining",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    } else {
                        Text(
                            text = "${selectedIndices.size} of ${playlist.size} selected",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                }

                if (!isEditMode) {
                    IconButton(onClick = { viewModel.toggleSearch() }) {
                        Icon(
                            imageVector = if (isSearching) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = Color.White
                        )
                    }
                }

                // Edit mode toggle
                if (playlist.isNotEmpty()) {
                    IconButton(onClick = { viewModel.toggleEditMode() }) {
                        Icon(
                            imageVector = if (isEditMode) Icons.Rounded.Close else Icons.Rounded.Edit,
                            contentDescription = if (isEditMode) "Exit edit mode" else "Edit playlist",
                            tint = Color.White
                        )
                    }
                }

                if (!isWideMode && !isEditMode) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }
            }

            // Search bar (hidden in edit mode)
            AnimatedVisibility(
                visible = isSearching && !isEditMode,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = Color.White
                    ),
                    cursorBrush = SolidColor(Color.White),
                    singleLine = true,
                    decorationBox = { innerTextField ->
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search songs...",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.4f)
                            )
                        }
                        innerTextField()
                    }
                )
            }

            // Song list
            Box(modifier = Modifier.weight(1f)) {
                if (isEditMode) {
                    // Edit mode: drag-to-reorder with live swap + auto-scroll
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = draggedSongId == null
                    ) {
                        itemsIndexed(
                            items = playlist,
                            key = { _, song -> song.id }
                        ) { index, song ->
                            val isDraggedItem = song.id == draggedSongId

                            SongListItem(
                                song = song,
                                isCurrentlyPlaying = index == currentIndex,
                                albumArt = albumArtCache[song.id],
                                onClick = {
                                    if (draggedSongId == null) {
                                        viewModel.toggleSongSelection(index)
                                    }
                                },
                                onRequestArt = { viewModel.loadAlbumArtFor(song) },
                                isEditMode = true,
                                isSelected = index in selectedIndices,
                                dragHandleModifier = Modifier.pointerInput(song.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            // Read live index from the current playlist state
                                            val liveIdx = viewModel.playlist.value
                                                .indexOfFirst { it.id == song.id }
                                                .takeIf { it >= 0 } ?: index
                                            draggedSongId = song.id
                                            currentDragIdx = liveIdx
                                            dragDelta = 0f
                                            // Measure real item height once at drag start
                                            val info = listState.layoutInfo.visibleItemsInfo
                                                .find { it.key == song.id }
                                            measuredItemHeight = info?.size?.toFloat()
                                                ?: size.height.toFloat()
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            dragDelta += dragAmount.y

                                            // Swap with while-loop so fast drags traverse multiple items
                                            val threshold = measuredItemHeight * 0.45f
                                            val pSize = viewModel.playlist.value.size
                                            while (dragDelta > threshold && currentDragIdx < pSize - 1) {
                                                viewModel.movePlaylistItem(currentDragIdx, currentDragIdx + 1)
                                                currentDragIdx++
                                                dragDelta -= measuredItemHeight
                                            }
                                            while (dragDelta < -threshold && currentDragIdx > 0) {
                                                viewModel.movePlaylistItem(currentDragIdx, currentDragIdx - 1)
                                                currentDragIdx--
                                                dragDelta += measuredItemHeight
                                            }
                                        },
                                        onDragEnd = {
                                            draggedSongId = null
                                            dragDelta = 0f
                                            currentDragIdx = -1
                                        },
                                        onDragCancel = {
                                            draggedSongId = null
                                            dragDelta = 0f
                                            currentDragIdx = -1
                                        }
                                    )
                                },
                                modifier = Modifier.then(
                                    if (isDraggedItem) {
                                        Modifier
                                            .zIndex(1f)
                                            .graphicsLayer {
                                                translationY = dragDelta
                                                scaleX = 1.02f
                                                scaleY = 1.02f
                                                alpha = 0.95f
                                                shadowElevation = 6f
                                            }
                                    } else {
                                        @Suppress("DEPRECATION")
                                        Modifier.animateItemPlacement(
                                            animationSpec = spring(
                                                stiffness = Spring.StiffnessMedium,
                                                dampingRatio = Spring.DampingRatioNoBouncy
                                            )
                                        )
                                    }
                                )
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                } else {
                    // Normal mode: filtered list
                    LazyColumn(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = filteredList,
                            key = { _, indexedSong -> "${indexedSong.song.id}_${indexedSong.originalIndex}" }
                        ) { _, indexedSong ->
                            SongListItem(
                                song = indexedSong.song,
                                isCurrentlyPlaying = indexedSong.originalIndex == currentIndex,
                                albumArt = albumArtCache[indexedSong.song.id],
                                onClick = { viewModel.playAtIndex(indexedSong.originalIndex) },
                                onRequestArt = { viewModel.loadAlbumArtFor(indexedSong.song) }
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }

            // Bottom action bar in edit mode
            AnimatedVisibility(
                visible = isEditMode,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Select/Deselect all
                    IconButton(
                        onClick = {
                            if (selectedIndices.size == playlist.size) {
                                viewModel.deselectAllSongs()
                            } else {
                                viewModel.selectAllSongs()
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (selectedIndices.size == playlist.size)
                                Icons.Rounded.CheckBox
                            else
                                Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = if (selectedIndices.size == playlist.size) "Deselect all" else "Select all",
                            tint = Color.White
                        )
                    }

                    // Selection count
                    Text(
                        text = when (selectedIndices.size) {
                            0 -> "No songs selected"
                            1 -> "1 song selected"
                            else -> "${selectedIndices.size} songs selected"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.7f)
                    )

                    // Delete selected
                    IconButton(
                        onClick = { viewModel.deleteSelectedSongs() },
                        enabled = selectedIndices.isNotEmpty()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Delete selected",
                            tint = if (selectedIndices.isNotEmpty())
                                Color(0xFFFF6B6B)
                            else
                                Color.White.copy(alpha = 0.3f)
                        )
                    }
                }
            }
        }
    }
}

private fun formatPlaylistDuration(ms: Long): String {
    val totalMinutes = ms / 1000 / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) {
        "$hours hour${if (hours != 1L) "s" else ""} $minutes minute${if (minutes != 1L) "s" else ""}"
    } else {
        "$minutes minute${if (minutes != 1L) "s" else ""}"
    }
}
