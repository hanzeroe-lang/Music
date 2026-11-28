package com.music.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.music.innertube.YouTube
import com.music.innertube.NewPipeExtractor
import com.music.innertube.models.YouTubeClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayerController(context: Context) {
    val player = ExoPlayer.Builder(context).build()
    var queue by mutableStateOf<List<SavedSong>>(emptyList())
    var current by mutableStateOf<SavedSong?>(null)
    var isPlaying by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var duration by mutableLongStateOf(0L)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun play(song: SavedSong, all: List<SavedSong> = queue) {
        queue = all.ifEmpty { listOf(song) }
        current = song
        error = null
        scope.launch {
            loading = true
            val url = withContext(Dispatchers.IO) { resolve(song.id) }
            loading = false
            if (url == null) {
                error = "Couldn't get a stream for this song"
                return@launch
            }
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = true
        }
    }

    fun toggle() {
        if (current == null) return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seek(ms: Long) {
        player.seekTo(ms.coerceIn(0, duration.coerceAtLeast(0)))
        position = ms
    }

    fun next() = skip(1)
    fun previous() = skip(-1)

    private fun skip(delta: Int) {
        val i = queue.indexOfFirst { it.id == current?.id }
        val target = queue.getOrNull((i + delta + queue.size) % queue.size) ?: return
        play(target, queue)
    }

    fun tick() {
        position = player.currentPosition.coerceAtLeast(0)
        duration = player.duration.takeIf { it > 0 } ?: 0L
        isPlaying = player.isPlaying
    }

    fun release() {
        player.release()
    }

    private suspend fun resolve(videoId: String): String? = withContext(Dispatchers.IO) {
        runCatching { YouTube.getNewPipeStreamUrls(videoId).firstOrNull()?.second }.getOrNull()
            ?: runCatching {
                val response = YouTube.player(
                    videoId = videoId,
                    playlistId = null,
                    client = YouTubeClient.ANDROID_VR_1_65_10,
                ).getOrThrow()
                val format = response.streamingData?.adaptiveFormats
                    ?.filter { it.isAudio }
                    ?.maxByOrNull { it.bitrate }
                format?.url ?: format?.let { NewPipeExtractor.getStreamUrl(it, videoId) }
            }.getOrNull()
    }
}
