package com.booknest.android.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.booknest.android.data.local.PreferencesRepository
import com.booknest.android.data.model.AudioBookInfo
import com.booknest.android.data.model.AudioTrack
import com.booknest.android.data.model.Book
import com.booknest.android.data.repository.BookContentRepository
import com.booknest.android.data.repository.OfflineDownloadManager
import dagger.hilt.android.qualifiers.ApplicationContext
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
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class AudioPlayerState(
    val book: Book? = null,
    val itemIdentifier: String? = null,
    val runtimeLabel: String? = null,
    val tracks: List<AudioTrack> = emptyList(),
    val currentTrackIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingSec: Long? = null,
    val error: String? = null,
    val isSheetExpanded: Boolean = false
) {
    val currentTrack: AudioTrack? get() = tracks.getOrNull(currentTrackIndex)
    val isActive: Boolean get() = book != null && (tracks.isNotEmpty() || isBuffering)
}

@Singleton
class AudiobookController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contentRepository: BookContentRepository,
    private val offlineDownloadManager: OfflineDownloadManager,
    private val prefs: PreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    private val _state = MutableStateFlow(AudioPlayerState())
    val state: StateFlow<AudioPlayerState> = _state.asStateFlow()

    val availableSpeeds = listOf(0.8f, 1.0f, 1.25f, 1.5f)

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) persistCurrentProgress()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update {
                it.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    durationMs = (mediaController?.duration ?: 0L).coerceAtLeast(0L)
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val idx = mediaController?.currentMediaItemIndex ?: 0
            _state.update {
                it.copy(
                    currentTrackIndex = idx,
                    positionMs = 0L,
                    durationMs = (mediaController?.duration ?: 0L).coerceAtLeast(0L)
                )
            }
            persistCurrentProgress()
        }
    }

    private suspend fun ensureController(): MediaController {
        mediaController?.let { return it }
        val token = SessionToken(context, ComponentName(context, AudiobookPlaybackService::class.java))
        val controller = MediaController.Builder(context, token).buildAsync().await()
        controller.addListener(playerListener)
        mediaController = controller
        startProgressTicker()
        return controller
    }

    fun playBook(book: Book, openSheet: Boolean = true) {
        scope.launch {
            // If already loaded, just resume or expand sheet
            val current = _state.value
            if (current.book?.id == book.id && current.tracks.isNotEmpty()) {
                _state.update { it.copy(isSheetExpanded = openSheet, error = null) }
                if (!current.isPlaying) {
                    mediaController?.play()
                }
                return@launch
            }

            _state.update {
                it.copy(
                    book = book,
                    tracks = emptyList(),
                    isBuffering = true,
                    error = null,
                    isSheetExpanded = openSheet
                )
            }

            runCatching {
                val info: AudioBookInfo = offlineDownloadManager.loadOfflineAudiobook(book.id)
                    ?: contentRepository.resolveAndLoadAudiobook(book)
                val speed = prefs.audioPlaybackSpeed.first()
                val saved = prefs.savedAudioResume.first()
                val resumeTrack = if (saved?.bookId == book.id) {
                    saved.trackIndex.coerceIn(0, info.tracks.lastIndex)
                } else 0
                val resumePos = if (saved?.bookId == book.id) saved.positionMs.coerceAtLeast(0L) else 0L

                val controller = ensureController()
                val artworkUri = book.bestCoverUrl("L")?.let { Uri.parse(it) }
                val items = info.tracks.map { track ->
                    val meta = MediaMetadata.Builder()
                        .setTitle("${book.title} · ${track.title}")
                        .setArtist(book.author)
                        .setAlbumTitle("LibriVox")
                        .apply { if (artworkUri != null) setArtworkUri(artworkUri) }
                        .build()
                    MediaItem.Builder()
                        .setUri(track.url)
                        .setMediaMetadata(meta)
                        .build()
                }

                controller.setMediaItems(items, resumeTrack, resumePos)
                controller.playbackParameters = PlaybackParameters(speed)
                controller.prepare()
                controller.play()

                _state.update {
                    it.copy(
                        book = book,
                        itemIdentifier = info.itemIdentifier,
                        runtimeLabel = info.runtimeLabel,
                        tracks = info.tracks,
                        currentTrackIndex = resumeTrack,
                        positionMs = resumePos,
                        durationMs = (info.tracks.getOrNull(resumeTrack)?.durationSec ?: 0) * 1000L,
                        playbackSpeed = speed,
                        isBuffering = false,
                        error = null
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isBuffering = false,
                        error = err.message ?: "Could not load LibriVox recording."
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val c = mediaController ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun seekTo(positionMs: Long) {
        val c = mediaController ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        c.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun skipBy(deltaMs: Long) {
        val c = mediaController ?: return
        val target = (c.currentPosition + deltaMs).coerceAtLeast(0L)
        val maxDur = c.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        c.seekTo(target.coerceAtMost(maxDur))
        _state.update { it.copy(positionMs = c.currentPosition) }
    }

    fun selectTrack(index: Int) {
        val c = mediaController ?: return
        if (index !in _state.value.tracks.indices) return
        c.seekTo(index, 0L)
        c.play()
        _state.update { it.copy(currentTrackIndex = index, positionMs = 0L) }
    }

    fun nextTrack() = selectTrack(_state.value.currentTrackIndex + 1)

    fun previousTrack() {
        val c = mediaController ?: return
        if (c.currentPosition > 4000L) {
            c.seekTo(0L)
        } else {
            selectTrack((_state.value.currentTrackIndex - 1).coerceAtLeast(0))
        }
    }

    fun cycleSpeed() {
        val current = _state.value.playbackSpeed
        val idx = availableSpeeds.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        val next = availableSpeeds[(idx + 1) % availableSpeeds.size]
        setSpeed(next)
    }

    fun setSpeed(speed: Float) {
        mediaController?.playbackParameters = PlaybackParameters(speed)
        _state.update { it.copy(playbackSpeed = speed) }
        scope.launch { prefs.setAudioSpeed(speed) }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _state.update { it.copy(sleepTimerMinutes = null, sleepTimerRemainingSec = null) }
            return
        }
        val totalSec = minutes * 60L
        _state.update { it.copy(sleepTimerMinutes = minutes, sleepTimerRemainingSec = totalSec) }
        sleepTimerJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining--
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            mediaController?.pause()
            _state.update { it.copy(sleepTimerMinutes = null, sleepTimerRemainingSec = null) }
        }
    }

    fun setSheetExpanded(expanded: Boolean) {
        _state.update { it.copy(isSheetExpanded = expanded) }
    }

    fun stopAndDismiss() {
        persistCurrentProgress()
        sleepTimerJob?.cancel()
        mediaController?.stop()
        mediaController?.clearMediaItems()
        _state.value = AudioPlayerState(playbackSpeed = _state.value.playbackSpeed)
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        var ticks = 0
        progressJob = scope.launch {
            while (isActive) {
                val c = mediaController
                if (c != null && _state.value.isActive) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    val dur = c.duration.takeIf { it > 0L }
                        ?: ((_state.value.currentTrack?.durationSec ?: 0) * 1000L)
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    if (c.isPlaying && ++ticks % 5 == 0) {
                        persistCurrentProgress()
                    }
                }
                delay(1000L)
            }
        }
    }

    private fun persistCurrentProgress() {
        val st = _state.value
        val bookId = st.book?.id ?: return
        val itemId = st.itemIdentifier ?: return
        scope.launch {
            prefs.saveAudioProgress(
                bookId = bookId,
                itemIdentifier = itemId,
                trackIndex = st.currentTrackIndex,
                positionMs = st.positionMs
            )
        }
    }
}
