package halt.dragon.music.viewmodel

import android.app.Application
import android.content.ComponentName
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.Color
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import halt.dragon.music.data.AlbumArtCache
import halt.dragon.music.data.FolderRepository
import halt.dragon.music.data.Song
import halt.dragon.music.player.MusicService
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    val folderRepository = FolderRepository(application)
    private val artCache = AlbumArtCache(application)
    private val audioManager = application.getSystemService(AudioManager::class.java)

    private val _playlist = MutableStateFlow<List<Song>>(emptyList())
    val playlist: StateFlow<List<Song>> = _playlist.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _dominantColor = MutableStateFlow(Color(0xFF2D2D2D))
    val dominantColor: StateFlow<Color> = _dominantColor.asStateFlow()

    private val _secondaryColor = MutableStateFlow(Color(0xFF1A1A1A))
    val secondaryColor: StateFlow<Color> = _secondaryColor.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _showPlaylist = MutableStateFlow(false)
    val showPlaylist: StateFlow<Boolean> = _showPlaylist.asStateFlow()

    private val _showAbout = MutableStateFlow(false)
    val showAbout: StateFlow<Boolean> = _showAbout.asStateFlow()

    private val _albumArtBitmap = MutableStateFlow<Bitmap?>(null)
    val albumArtBitmap: StateFlow<Bitmap?> = _albumArtBitmap.asStateFlow()

    private val _volume = MutableStateFlow(0f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _maxVolume = MutableStateFlow(15)
    val maxVolume: StateFlow<Int> = _maxVolume.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private var preMuteVolume: Float = 0.5f

    // Observe system volume changes (hardware buttons)
    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            syncVolumeFromDevice()
        }
    }

    // Album art thumbnail cache for playlist items (in-memory)
    private val _albumArtCache = MutableStateFlow<Map<Long, Bitmap?>>(emptyMap())
    val albumArtCache: StateFlow<Map<Long, Bitmap?>> = _albumArtCache.asStateFlow()

    // Track in-flight art loads to avoid duplicate coroutines
    private val artLoadingIds = mutableSetOf<Long>()
    private val maxCachedArts = 150 // LRU-style eviction limit

    // Loading state
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _loadingProgress = MutableStateFlow("")
    val loadingProgress: StateFlow<String> = _loadingProgress.asStateFlow()

    // Search
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    // Folder selection state
    private val _savedFolders = MutableStateFlow<List<FolderRepository.SavedFolder>>(emptyList())
    val savedFolders: StateFlow<List<FolderRepository.SavedFolder>> = _savedFolders.asStateFlow()

    private val _autoLoadUri = MutableStateFlow<Uri?>(null)
    val autoLoadUri: StateFlow<Uri?> = _autoLoadUri.asStateFlow()

    private val _showFolderSelection = MutableStateFlow(false)
    val showFolderSelection: StateFlow<Boolean> = _showFolderSelection.asStateFlow()

    // Edit mode
    private val _isEditMode = MutableStateFlow(false)
    val isEditMode: StateFlow<Boolean> = _isEditMode.asStateFlow()

    private val _selectedIndices = MutableStateFlow<Set<Int>>(emptySet())
    val selectedIndices: StateFlow<Set<Int>> = _selectedIndices.asStateFlow()

    // Current folder URI for playlist order persistence
    private val _currentFolderUri = MutableStateFlow<Uri?>(null)

    init {
        connectToService()
        loadSavedFolders()
        initVolume()
    }

    private fun initVolume() {
        _maxVolume.value = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        syncVolumeFromDevice()
        // Register observer for volume changes via hardware buttons
        getApplication<Application>().contentResolver.registerContentObserver(
            android.provider.Settings.System.CONTENT_URI,
            true,
            volumeObserver
        )
    }

    private fun syncVolumeFromDevice() {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        _volume.value = if (max > 0) current.toFloat() / max else 0f
    }

    private fun loadSavedFolders() {
        _savedFolders.value = folderRepository.getSavedFolders()
        _autoLoadUri.value = folderRepository.getAutoLoadUri()

        // Auto-load if configured
        val autoUri = _autoLoadUri.value
        if (autoUri != null) {
            addFolder(autoUri)
        } else if (_savedFolders.value.isNotEmpty()) {
            _showFolderSelection.value = true
        }
    }

    private fun connectToService() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, MusicService::class.java))
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener({
            try {
                mediaController = controllerFuture?.get()
                mediaController?.addListener(playerListener)
                startPositionUpdates()
            } catch (_: Exception) {}
        }, MoreExecutors.directExecutor())
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            updateCurrentSong()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _duration.value = mediaController?.duration ?: 0L
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = repeatMode
        }
    }

    private fun startPositionUpdates() {
        viewModelScope.launch {
            while (true) {
                mediaController?.let { controller ->
                    if (controller.isConnected && (controller.isPlaying || controller.playbackState == Player.STATE_READY)) {
                        _currentPosition.value = controller.currentPosition.coerceAtLeast(0)
                        if (controller.duration > 0) {
                            _duration.value = controller.duration
                        }
                    }
                }
                delay(if (mediaController?.isPlaying == true) 200 else 1000)
            }
        }
    }

    private fun updateCurrentSong() {
        val controller = mediaController ?: return
        val index = controller.currentMediaItemIndex
        _currentIndex.value = index
        if (index >= 0 && index < _playlist.value.size) {
            val song = _playlist.value[index]
            _currentSong.value = song
            _duration.value = controller.duration.coerceAtLeast(0)
            extractColors(song)
        }
    }

    private fun extractColors(song: Song) {
        viewModelScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) { loadAlbumArt(song) }
                _albumArtBitmap.value = bitmap

                if (bitmap != null) {
                    val palette = withContext(Dispatchers.IO) {
                        Palette.from(bitmap).generate()
                    }
                    val dominant = palette.getDominantSwatch()
                    val darkMuted = palette.getDarkMutedSwatch()
                    val darkVibrant = palette.getDarkVibrantSwatch()
                    val muted = palette.getMutedSwatch()

                    val primarySwatch = darkVibrant ?: darkMuted ?: muted ?: dominant
                    val secondarySwatch = darkMuted ?: dominant ?: muted

                    _dominantColor.value = if (primarySwatch != null) {
                        Color(primarySwatch.rgb)
                    } else Color(0xFF2D2D2D)

                    _secondaryColor.value = if (secondarySwatch != null) {
                        Color(secondarySwatch.rgb).darken(0.4f)
                    } else Color(0xFF1A1A1A)
                } else {
                    _dominantColor.value = Color(0xFF2D2D2D)
                    _secondaryColor.value = Color(0xFF1A1A1A)
                }
            } catch (_: Exception) {
                _dominantColor.value = Color(0xFF2D2D2D)
                _secondaryColor.value = Color(0xFF1A1A1A)
            }
        }
    }

    private fun loadAlbumArt(song: Song): Bitmap? {
        // Check disk cache first (downscaled)
        val cacheKey = "full_${song.uri}"
        artCache.get(cacheKey)?.let { return it }

        val retriever = MediaMetadataRetriever()
        return try {
            val context = getApplication<Application>()
            retriever.setDataSource(context, song.uri)
            val art = retriever.embeddedPicture
            if (art != null) {
                // Downscale to reasonable display size before caching
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(art, 0, art.size, options)
                options.inSampleSize = calculateInSampleSize(options, 600, 600)
                options.inJustDecodeBounds = false
                val bitmap = BitmapFactory.decodeByteArray(art, 0, art.size, options)
                bitmap?.let { artCache.put(cacheKey, it) }
                bitmap
            } else null
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    fun loadAlbumArtFor(song: Song) {
        if (_albumArtCache.value.containsKey(song.id)) return
        synchronized(artLoadingIds) {
            if (!artLoadingIds.add(song.id)) return // already loading
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bitmap = loadAlbumArtThumbnail(song)
                val updated = _albumArtCache.value.toMutableMap()
                updated[song.id] = bitmap
                // Evict oldest entries if cache too large
                if (updated.size > maxCachedArts) {
                    val keysToRemove = updated.keys.take(updated.size - maxCachedArts)
                    keysToRemove.forEach { updated.remove(it) }
                }
                _albumArtCache.value = updated
            } finally {
                synchronized(artLoadingIds) {
                    artLoadingIds.remove(song.id)
                }
            }
        }
    }

    private fun loadAlbumArtThumbnail(song: Song): Bitmap? {
        val cacheKey = "thumb_${song.uri}"
        // Check disk cache first
        artCache.get(cacheKey)?.let { return it }

        val retriever = MediaMetadataRetriever()
        return try {
            val context = getApplication<Application>()
            retriever.setDataSource(context, song.uri)
            val art = retriever.embeddedPicture
            if (art != null) {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(art, 0, art.size, options)
                options.inSampleSize = calculateInSampleSize(options, 100, 100)
                options.inJustDecodeBounds = false
                val bitmap = BitmapFactory.decodeByteArray(art, 0, art.size, options)
                bitmap?.let { artCache.put(cacheKey, it) }
                bitmap
            } else null
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height, width) = options.outHeight to options.outWidth
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    /**
     * Resolve a proper display name from a URI, stripping SAF path junk like "6DFD-D5F7:Music/..."
     */
    private fun resolveDisplayName(uri: Uri): String? {
        val context = getApplication<Application>()
        try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) {
                        return name.substringBeforeLast('.')
                    }
                }
            }
        } catch (_: Exception) {}

        // Fallback: try to get the last path segment and clean it
        val lastSegment = uri.lastPathSegment ?: return null
        // SAF URIs look like "primary:Music/folder/song.flac" or "6DFD-D5F7:Music/song.flac"
        val fileName = lastSegment.substringAfterLast('/')
        return fileName.substringBeforeLast('.')
    }

    fun addSongs(uris: List<Uri>) {
        viewModelScope.launch {
            _isLoading.value = true
            _loadingProgress.value = "Loading songs..."

            val context = getApplication<Application>()
            val total = uris.size
            val semaphore = Semaphore(4) // Limit parallel metadata extraction
            var loaded = 0

            val newSongs = withContext(Dispatchers.IO) {
                uris.mapIndexed { index, uri ->
                    async {
                        semaphore.acquire()
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, uri)
                            val metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                            val title = if (!metaTitle.isNullOrBlank()) {
                                metaTitle
                            } else {
                                resolveDisplayName(uri) ?: "Unknown"
                            }
                            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                                ?: "Unknown Artist"
                            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                                ?: "Unknown Album"
                            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                ?.toLongOrNull() ?: 0L

                            loaded++
                            _loadingProgress.value = "Loading songs ($loaded/$total)..."

                            Song(
                                id = uri.hashCode().toLong(),
                                uri = uri,
                                title = title,
                                artist = artist,
                                album = album,
                                duration = duration
                            )
                        } catch (_: Exception) {
                            loaded++
                            null
                        } finally {
                            try { retriever.release() } catch (_: Exception) {}
                            semaphore.release()
                        }
                    }
                }.awaitAll().filterNotNull()
            }

            if (newSongs.isNotEmpty()) {
                val wasEmpty = _playlist.value.isEmpty()
                val updatedList = _playlist.value + newSongs
                _playlist.value = updatedList

                mediaController?.let { controller ->
                    for (song in newSongs) {
                        val mediaItem = MediaItem.Builder()
                            .setUri(song.uri)
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(song.title)
                                    .setArtist(song.artist)
                                    .setAlbumTitle(song.album)
                                    .build()
                            )
                            .build()
                        controller.addMediaItem(mediaItem)
                    }

                    if (wasEmpty) {
                        controller.prepare()
                        updateCurrentSong()
                    }
                }
            }

            _isLoading.value = false
            _loadingProgress.value = ""
        }
    }

    fun addFolder(folderUri: Uri) {
        viewModelScope.launch {
            _isLoading.value = true
            _showFolderSelection.value = false
            _currentFolderUri.value = folderUri
            _loadingProgress.value = "Scanning folders..."

            val context = getApplication<Application>()
            var audioFiles: List<Uri> = withContext(Dispatchers.IO) {
                val result = mutableListOf<Uri>()
                val documentTree = DocumentFile.fromTreeUri(context, folderUri)
                if (documentTree != null) {
                    collectAudioFiles(documentTree, result)
                }
                result.toList()
            }

            // Apply saved playlist order if available
            val savedOrder = folderRepository.getPlaylistOrder(folderUri)
            if (savedOrder != null) {
                val uriToIndex = savedOrder.withIndex().associate { (i, uri) -> uri to i }
                val (ordered, unordered) = audioFiles.partition { it in uriToIndex }
                audioFiles = ordered.sortedBy { uriToIndex[it] ?: Int.MAX_VALUE } + unordered
            }

            // Save this folder
            val folderName = withContext(Dispatchers.IO) {
                val doc = DocumentFile.fromTreeUri(context, folderUri)
                doc?.name ?: folderUri.lastPathSegment?.substringAfterLast(':') ?: "Music"
            }
            folderRepository.saveFolder(
                FolderRepository.SavedFolder(
                    uri = folderUri,
                    displayName = folderName,
                    songCount = audioFiles.size
                )
            )
            _savedFolders.value = folderRepository.getSavedFolders()

            if (audioFiles.isNotEmpty()) {
                _loadingProgress.value = "Loading ${audioFiles.size} songs..."
                addSongs(audioFiles)
            } else {
                _isLoading.value = false
                _loadingProgress.value = ""
            }
        }
    }

    private fun collectAudioFiles(dir: DocumentFile, result: MutableList<Uri>) {
        for (file in dir.listFiles()) {
            if (file.isDirectory) {
                collectAudioFiles(file, result)
            } else if (file.type?.startsWith("audio/") == true) {
                result.add(file.uri)
            }
        }
    }

    fun playPause() {
        mediaController?.let { controller ->
            if (controller.isPlaying) {
                controller.pause()
            } else {
                controller.play()
            }
        }
    }

    fun next() {
        mediaController?.seekToNext()
    }

    fun previous() {
        mediaController?.seekToPrevious()
    }

    fun seekTo(position: Long) {
        mediaController?.seekTo(position)
    }

    fun setVolume(volume: Float) {
        _volume.value = volume.coerceIn(0f, 1f)
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val newVol = (volume * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, newVol, 0)
        // If user drags volume while muted, unmute
        if (_isMuted.value && volume > 0f) {
            _isMuted.value = false
        }
    }

    fun toggleMute() {
        if (_isMuted.value) {
            // Unmute: restore previous volume
            _isMuted.value = false
            setVolume(preMuteVolume)
        } else {
            // Mute: save current volume then set to 0
            preMuteVolume = _volume.value.coerceAtLeast(0.07f) // ensure we restore something audible
            _isMuted.value = true
            setVolume(0f)
        }
    }

    fun toggleShuffle() {
        mediaController?.let { controller ->
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        }
    }

    fun showAbout() {
        _showAbout.value = true
    }

    fun hideAbout() {
        _showAbout.value = false
    }

    fun toggleRepeat() {
        mediaController?.let { controller ->
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun playAtIndex(index: Int) {
        mediaController?.let { controller ->
            controller.seekTo(index, 0)
            controller.play()
        }
    }

    fun togglePlaylist() {
        _showPlaylist.value = !_showPlaylist.value
    }

    fun clearPlaylist() {
        mediaController?.let { controller ->
            controller.stop()
            controller.clearMediaItems()
        }
        _playlist.value = emptyList()
        _currentSong.value = null
        _currentIndex.value = -1
        _albumArtBitmap.value = null
        _albumArtCache.value = emptyMap()
        _dominantColor.value = Color(0xFF2D2D2D)
        _secondaryColor.value = Color(0xFF1A1A1A)
        _showPlaylist.value = false
        _isSearching.value = false
        _searchQuery.value = ""
        _isEditMode.value = false
        _selectedIndices.value = emptySet()
        _currentFolderUri.value = null

        // Show folder selection if we have saved folders
        val folders = folderRepository.getSavedFolders()
        if (folders.isNotEmpty()) {
            _savedFolders.value = folders
            _showFolderSelection.value = true
        }
    }

    // --- Edit mode ---

    fun toggleEditMode() {
        val wasEditing = _isEditMode.value
        _isEditMode.value = !wasEditing
        if (wasEditing) {
            // Exiting edit mode - clear selection and save order
            _selectedIndices.value = emptySet()
            saveCurrentPlaylistOrder()
        }
        // When entering edit mode, close search
        if (_isEditMode.value) {
            _isSearching.value = false
            _searchQuery.value = ""
        }
    }

    fun exitEditMode() {
        _isEditMode.value = false
        _selectedIndices.value = emptySet()
        saveCurrentPlaylistOrder()
    }

    fun toggleSongSelection(index: Int) {
        val current = _selectedIndices.value.toMutableSet()
        if (index in current) current.remove(index) else current.add(index)
        _selectedIndices.value = current
    }

    fun selectAllSongs() {
        _selectedIndices.value = _playlist.value.indices.toSet()
    }

    fun deselectAllSongs() {
        _selectedIndices.value = emptySet()
    }

    fun deleteSelectedSongs() {
        val selected = _selectedIndices.value
        if (selected.isEmpty()) return
        val controller = mediaController ?: return

        // Remove in reverse order to preserve indices
        val sortedDesc = selected.sortedDescending()
        for (index in sortedDesc) {
            if (index < controller.mediaItemCount) {
                controller.removeMediaItem(index)
            }
        }

        _playlist.value = _playlist.value.filterIndexed { i, _ -> i !in selected }
        _selectedIndices.value = emptySet()

        // Update current song reference
        if (_playlist.value.isEmpty()) {
            _currentSong.value = null
            _currentIndex.value = -1
            _albumArtBitmap.value = null
        } else {
            updateCurrentSong()
        }

        saveCurrentPlaylistOrder()
    }

    fun movePlaylistItem(from: Int, to: Int) {
        if (from == to) return
        val list = _playlist.value.toMutableList()
        if (from < 0 || from >= list.size || to < 0 || to >= list.size) return

        val item = list.removeAt(from)
        list.add(to, item)
        _playlist.value = list

        mediaController?.moveMediaItem(from, to)

        // Update selected indices after move
        val newSelected = _selectedIndices.value.map { idx ->
            when {
                idx == from -> to
                from < to && idx in (from + 1)..to -> idx - 1
                from > to && idx in to until from -> idx + 1
                else -> idx
            }
        }.toSet()
        _selectedIndices.value = newSelected

        updateCurrentSong()
    }

    private fun saveCurrentPlaylistOrder() {
        val folderUri = _currentFolderUri.value ?: return
        val songUris = _playlist.value.map { it.uri }
        folderRepository.savePlaylistOrder(folderUri, songUris)
    }

    // --- Search ---

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleSearch() {
        _isSearching.value = !_isSearching.value
        if (!_isSearching.value) {
            _searchQuery.value = ""
        }
    }

    fun getFilteredPlaylist(): List<IndexedSong> {
        val q = _searchQuery.value.lowercase().trim()
        if (q.isEmpty()) {
            return _playlist.value.mapIndexed { index, song -> IndexedSong(index, song) }
        }
        return _playlist.value.mapIndexedNotNull { index, song ->
            if (song.title.lowercase().contains(q) ||
                song.artist.lowercase().contains(q) ||
                song.album.lowercase().contains(q)
            ) {
                IndexedSong(index, song)
            } else null
        }
    }

    // --- Folder selection ---

    fun selectSavedFolder(folder: FolderRepository.SavedFolder) {
        clearPlaylist()
        addFolder(folder.uri)
    }

    fun removeSavedFolder(folder: FolderRepository.SavedFolder) {
        folderRepository.removeFolder(folder.uri)
        _savedFolders.value = folderRepository.getSavedFolders()
    }

    fun toggleAutoLoad(folder: FolderRepository.SavedFolder) {
        val currentAutoUri = _autoLoadUri.value
        if (currentAutoUri == folder.uri) {
            folderRepository.setAutoLoadUri(null)
            _autoLoadUri.value = null
        } else {
            folderRepository.setAutoLoadUri(folder.uri)
            _autoLoadUri.value = folder.uri
        }
    }

    fun showFolderSelection() {
        _showFolderSelection.value = true
    }

    fun dismissFolderSelection() {
        _showFolderSelection.value = false
    }

    override fun onCleared() {
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        try {
            getApplication<Application>().contentResolver.unregisterContentObserver(volumeObserver)
        } catch (_: Exception) {}
        super.onCleared()
    }
}

private fun Color.darken(factor: Float): Color {
    return Color(
        red = red * (1 - factor),
        green = green * (1 - factor),
        blue = blue * (1 - factor),
        alpha = alpha
    )
}

data class IndexedSong(val originalIndex: Int, val song: Song)
