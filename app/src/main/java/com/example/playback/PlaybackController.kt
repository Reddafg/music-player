package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.os.Bundle
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.repository.MusicRepository
import com.example.util.LocaleHelper
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val volume: Float = 0.7f,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerEndOfTrack: Boolean = false,
    val playbackError: String? = null
)

class PlaybackController(
    private val context: Context,
    private val repository: MusicRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var queueBuildJob: Job? = null
    private var restoreJob: Job? = null
    private var lastRecordedSongId: Long? = null
    private var lastSnapshotSaveMs: Long = 0L
    private var activeQueueSongsById: Map<Long, Song> = emptyMap()
    private var pendingPlayRequest: PendingPlayRequest? = null

    private var cachedUnknownTitle: String = context.getString(R.string.unknown_title)
    private var cachedUnknownArtist: String = context.getString(R.string.unknown_artist)
    private var cachedUnknownAlbum: String = context.getString(R.string.unknown_album)

    private data class PendingPlayRequest(
        val songs: List<Song>,
        val startIndex: Int,
        val shuffle: Boolean?
    )

    private val _uiState = MutableStateFlow(
        PlaybackUiState(volume = readCurrentSystemVolume())
    )
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    // Dedicated high-frequency position stream so playback ticks NEVER recompose full screens
    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    val spectrumFlow: StateFlow<List<Float>> = SpectrumAudioSink.spectrum

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, MusicPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching {
                    val controller = future.get()
                    mediaController = controller
                    refreshFallbackLabels()
                    setupPlayerListener(controller)
                    scope.launch {
                        val settings = repository.settings.first()
                        controller.shuffleModeEnabled = settings.shuffleEnabled
                        controller.repeatMode = settings.repeatMode.toMedia3RepeatMode()
                        syncFromController(controller)

                        val pending = pendingPlayRequest
                        pendingPlayRequest = null
                        if (pending != null) {
                            playSongs(pending.songs, pending.startIndex, pending.shuffle)
                        } else if (controller.mediaItemCount == 0 && _uiState.value.currentSong == null) {
                            restoreLastSessionInternal(controller)
                        }
                        if (controller.isPlaying) {
                            startPositionPolling()
                        }
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun refreshFallbackLabels() {
        val localized = LocaleHelper.applyLocaleToContext(
            context,
            LocaleHelper.getSavedLanguageSync(context)
        )
        cachedUnknownTitle = localized.getString(R.string.unknown_title)
        cachedUnknownArtist = localized.getString(R.string.unknown_artist)
        cachedUnknownAlbum = localized.getString(R.string.unknown_album)
    }

    fun restoreLastSessionIfIdle() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0 && _uiState.value.currentSong == null && restoreJob?.isActive != true) {
            restoreJob = scope.launch {
                restoreLastSessionInternal(controller)
            }
        }
    }

    private suspend fun restoreLastSessionInternal(controller: MediaController) {
        val snapshot = repository.getPlaybackSnapshot()
        val idsToFetch = buildList {
            addAll(snapshot.queueSongIds)
            snapshot.lastSongId?.let { add(it) }
        }.distinct()
        if (idsToFetch.isEmpty()) return

        val map = repository.getSongsByIds(idsToFetch)
        if (map.isEmpty()) return

        val restoredQueue = snapshot.queueSongIds.mapNotNull { map[it] }
        val targetQueue = when {
            restoredQueue.isNotEmpty() -> restoredQueue
            snapshot.lastSongId != null && map[snapshot.lastSongId] != null -> listOf(map.getValue(snapshot.lastSongId))
            else -> emptyList()
        }
        if (targetQueue.isEmpty()) return

        if (controller.mediaItemCount > 0 || queueBuildJob?.isActive == true) return

        val startIndex = targetQueue.indexOfFirst { it.id == snapshot.lastSongId }.coerceAtLeast(0)
        val mediaItems = withContext(Dispatchers.Default) {
            targetQueue.map { it.toMediaItem() }
        }
        if (controller.mediaItemCount > 0 || queueBuildJob?.isActive == true) return

        activeQueueSongsById = map
        val startPos = snapshot.lastPositionMs.coerceAtLeast(0L)
        controller.setMediaItems(mediaItems, startIndex, startPos)
        controller.prepare()
        controller.pause()
        _positionMs.value = startPos
        syncFromController(controller, explicitQueue = targetQueue)
    }

    private fun setupPlayerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (_uiState.value.sleepTimerEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    controller.pause()
                    cancelSleepTimer()
                }
                _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
                syncFromController(controller)
                val currentId = mediaItem?.mediaId?.toLongOrNull()
                if (currentId != null && currentId != lastRecordedSongId && controller.playWhenReady) {
                    lastRecordedSongId = currentId
                    scope.launch { repository.recordPlayback(currentId) }
                }
                persistSnapshot(controller)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
                _uiState.update { it.copy(isPlaying = isPlaying, volume = readCurrentSystemVolume()) }
                val currentId = controller.currentMediaItem?.mediaId?.toLongOrNull()
                if (isPlaying) {
                    startPositionPolling()
                    if (currentId != null && currentId != lastRecordedSongId) {
                        lastRecordedSongId = currentId
                        scope.launch { repository.recordPlayback(currentId) }
                    }
                } else {
                    positionJob?.cancel()
                    positionJob = null
                    persistSnapshot(controller)
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _uiState.update { it.copy(repeatMode = repeatMode.toAppRepeatMode()) }
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                if (queueBuildJob?.isActive != true) {
                    syncFromController(controller)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val localized = LocaleHelper.applyLocaleToContext(
                    context,
                    LocaleHelper.getSavedLanguageSync(context)
                )
                _uiState.update {
                    it.copy(
                        playbackError = localized.getString(
                            R.string.playback_error_msg,
                            error.errorCodeName
                        )
                    )
                }
                if (controller.hasNextMediaItem()) {
                    controller.seekToNextMediaItem()
                    controller.prepare()
                }
            }
        })
    }

    private fun startPositionPolling() {
        if (positionJob?.isActive == true) return
        positionJob = scope.launch {
            while (true) {
                val controller = mediaController ?: break
                if (!controller.isPlaying) break
                val pos = controller.currentPosition.coerceAtLeast(0L)
                _positionMs.value = pos

                val dur = controller.duration.takeIf { it > 0L }
                if (dur != null && dur != _uiState.value.durationMs) {
                    _uiState.update { it.copy(durationMs = dur) }
                }

                val now = System.currentTimeMillis()
                if (now - lastSnapshotSaveMs > 5000L) {
                    lastSnapshotSaveMs = now
                    persistSnapshot(controller)
                }
                delay(250L)
            }
        }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0, shuffle: Boolean? = null) {
        if (songs.isEmpty()) return
        val controller = mediaController ?: run {
            pendingPlayRequest = PendingPlayRequest(songs, startIndex, shuffle)
            connect()
            return
        }

        val clampedIndex = startIndex.coerceIn(0, songs.lastIndex)
        val clickedSong = songs[clampedIndex]

        _positionMs.value = 0L
        _uiState.update { state ->
            state.copy(
                currentSong = clickedSong,
                queue = songs,
                currentIndex = clampedIndex,
                isPlaying = true,
                durationMs = clickedSong.durationMs,
                shuffleEnabled = shuffle ?: state.shuffleEnabled
            )
        }

        queueBuildJob?.cancel()
        queueBuildJob = scope.launch {
            if (shuffle != null) {
                controller.shuffleModeEnabled = shuffle
                launch { repository.saveShuffleEnabled(shuffle) }
            }
            val (mediaItems, idMap) = withContext(Dispatchers.Default) {
                songs.map { it.toMediaItem() } to songs.associateBy { it.id }
            }
            activeQueueSongsById = idMap
            controller.setMediaItems(mediaItems, clampedIndex, 0L)
            controller.prepare()
            controller.play()
            lastRecordedSongId = clickedSong.id
            launch { repository.recordPlayback(clickedSong.id) }
            syncFromController(controller, explicitQueue = songs)
            startPositionPolling()
            persistSnapshot(controller, explicitQueue = songs)
        }
    }

    fun playNext(song: Song) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
            return
        }
        activeQueueSongsById = activeQueueSongsById + (song.id to song)
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, song.toMediaItem())
        syncFromController(controller)
        persistSnapshot(controller)
    }

    fun addToQueue(song: Song) {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) {
            playSongs(listOf(song), 0)
            return
        }
        activeQueueSongsById = activeQueueSongsById + (song.id to song)
        controller.addMediaItem(song.toMediaItem())
        syncFromController(controller)
        persistSnapshot(controller)
    }

    fun jumpToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekTo(index, 0L)
            controller.prepare()
            controller.play()
            _positionMs.value = 0L
            syncFromController(controller)
        }
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount && controller.mediaItemCount > 1) {
            controller.removeMediaItem(index)
            syncFromController(controller)
            persistSnapshot(controller)
        }
    }

    fun clearQueueExceptCurrent() {
        val controller = mediaController ?: return
        val currentIdx = controller.currentMediaItemIndex
        if (currentIdx < 0 || controller.mediaItemCount <= 1) return
        for (i in controller.mediaItemCount - 1 downTo 0) {
            if (i != currentIdx) {
                controller.removeMediaItem(i)
            }
        }
        syncFromController(controller)
        persistSnapshot(controller)
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount == 0) return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
                _positionMs.value = 0L
            }
            controller.prepare()
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        controller.seekTo(clamped)
        _positionMs.value = clamped
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.prepare()
            controller.play()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
            controller.prepare()
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3000L) {
            controller.seekTo(0L)
            _positionMs.value = 0L
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.prepare()
            controller.play()
        } else {
            controller.seekTo(0L)
            _positionMs.value = 0L
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val newVal = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newVal
        _uiState.update { it.copy(shuffleEnabled = newVal) }
        scope.launch { repository.saveShuffleEnabled(newVal) }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        controller.repeatMode = next.toMedia3RepeatMode()
        _uiState.update { it.copy(repeatMode = next) }
        scope.launch { repository.saveRepeatMode(next) }
    }

    fun syncSystemVolume() {
        val vol = readCurrentSystemVolume()
        if (vol != _uiState.value.volume) {
            _uiState.update { it.copy(volume = vol) }
        }
    }

    fun setVolume(fraction: Float) {
        val clamped = fraction.coerceIn(0f, 1f)
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val target = (clamped * maxVol).toInt().coerceIn(0, maxVol)
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
        _uiState.update { it.copy(volume = clamped) }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalMs = minutes * 60_000L
        _uiState.update { it.copy(sleepTimerRemainingMs = totalMs, sleepTimerEndOfTrack = false) }
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L) {
                delay(1000L)
                remaining -= 1000L
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining.coerceAtLeast(0L)) }
            }
            mediaController?.pause()
            _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false) }
        }
    }

    fun startSleepTimerEndOfTrack() {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = true) }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false) }
    }

    fun clearPlaybackError() {
        _uiState.update { it.copy(playbackError = null) }
    }

    private fun syncFromController(controller: MediaController, explicitQueue: List<Song>? = null) {
        val queue = explicitQueue ?: run {
            val cached = activeQueueSongsById
            (0 until controller.mediaItemCount).mapNotNull { idx ->
                val item = controller.getMediaItemAt(idx)
                val id = item.mediaId.toLongOrNull()
                id?.let { cached[it] } ?: item.toFallbackSong()
            }
        }
        val currentIdx = controller.currentMediaItemIndex
        val currentSong = queue.getOrNull(currentIdx)
            ?: controller.currentMediaItem?.let { item ->
                val id = item.mediaId.toLongOrNull()
                id?.let { activeQueueSongsById[it] } ?: item.toFallbackSong()
            }
        val dur = controller.duration.takeIf { it > 0L } ?: currentSong?.durationMs ?: 0L
        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)

        _uiState.update {
            it.copy(
                currentSong = currentSong,
                queue = queue,
                currentIndex = currentIdx,
                isPlaying = controller.isPlaying,
                durationMs = dur,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode.toAppRepeatMode(),
                volume = readCurrentSystemVolume()
            )
        }
    }

    private fun persistSnapshot(controller: MediaController, explicitQueue: List<Song>? = null) {
        val currentId = controller.currentMediaItem?.mediaId?.toLongOrNull()
            ?: explicitQueue?.getOrNull(controller.currentMediaItemIndex.coerceAtLeast(0))?.id
            ?: return
        val pos = controller.currentPosition.coerceAtLeast(0L)
        val queueSource = explicitQueue ?: _uiState.value.queue
        val queueIdsSnapshot = if (queueSource.isNotEmpty()) {
            queueSource.take(300).map { it.id }
        } else {
            val count = controller.mediaItemCount.coerceAtMost(300)
            (0 until count).mapNotNull {
                controller.getMediaItemAt(it).mediaId.toLongOrNull()
            }
        }
        scope.launch(Dispatchers.Default) {
            repository.savePlaybackSnapshot(currentId, pos, queueIdsSnapshot)
        }
    }

    private fun readCurrentSystemVolume(): Float {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val currVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        return (currVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
    }

    private fun Song.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("album_id", albumId)
            putLong("duration_ms", durationMs)
            putLong("date_added_sec", dateAddedSec)
            putLong("date_modified_sec", dateModifiedSec)
            putInt("track_number", trackNumber)
            putString("folder_path", folderPath)
            putString("folder_name", folderName)
            putString("file_path", filePath)
            putString("mime_type", mimeType)
            putLong("size_bytes", sizeBytes)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toFallbackSong(): Song? {
        val id = mediaId.toLongOrNull() ?: return null
        val uri = localConfiguration?.uri ?: return null
        val meta = mediaMetadata
        val extras = meta.extras
        return Song(
            id = id,
            title = meta.title?.toString() ?: cachedUnknownTitle,
            artist = meta.artist?.toString() ?: cachedUnknownArtist,
            album = meta.albumTitle?.toString() ?: cachedUnknownAlbum,
            albumId = extras?.getLong("album_id") ?: 0L,
            durationMs = extras?.getLong("duration_ms") ?: 0L,
            dateAddedSec = extras?.getLong("date_added_sec") ?: 0L,
            dateModifiedSec = extras?.getLong("date_modified_sec") ?: 0L,
            trackNumber = extras?.getInt("track_number") ?: 0,
            contentUri = uri,
            albumArtUri = meta.artworkUri ?: uri,
            folderPath = extras?.getString("folder_path") ?: "",
            folderName = extras?.getString("folder_name") ?: "Music",
            filePath = extras?.getString("file_path") ?: "",
            mimeType = extras?.getString("mime_type") ?: "audio/*",
            sizeBytes = extras?.getLong("size_bytes") ?: 0L
        )
    }

    private fun RepeatMode.toMedia3RepeatMode(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Int.toAppRepeatMode(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }
}
