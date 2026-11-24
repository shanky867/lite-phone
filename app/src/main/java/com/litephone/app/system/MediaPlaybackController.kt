package com.litephone.app.system

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import com.litephone.app.domain.model.MediaPlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Queries active Android media sessions (Spotify, YouTube Music, Podcast apps, etc.)
 * via [MediaSessionManager] using Lite Phone's Notification Listener permission.
 */
class MediaPlaybackController(context: Context) {

    private val appContext: Context = context.applicationContext
    private val listenerComponent = ComponentName(appContext, LiteNotificationListenerService::class.java)

    private val _mediaState = MutableStateFlow<MediaPlaybackState?>(null)
    val mediaState: StateFlow<MediaPlaybackState?> = _mediaState.asStateFlow()

    fun refresh() {
        val manager = appContext.getSystemService(MediaSessionManager::class.java)
        val controllers = runCatching {
            manager?.getActiveSessions(listenerComponent)
        }.getOrNull().orEmpty()

        val active = controllers.firstOrNull { ctrl ->
            val state = ctrl.playbackState?.state
            state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_PAUSED
        } ?: controllers.firstOrNull()

        if (active == null) {
            _mediaState.value = null
            return
        }

        val meta = active.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim().orEmpty()
        if (title.isEmpty()) {
            _mediaState.value = null
            return
        }
        val playing = active.playbackState?.state == PlaybackState.STATE_PLAYING
        _mediaState.value = MediaPlaybackState(
            title = title,
            artist = artist,
            packageName = active.packageName,
            isPlaying = playing,
        )
    }

    fun togglePlayPause() {
        val controller = primaryController() ?: return
        val state = controller.playbackState?.state
        runCatching {
            if (state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        }
        refresh()
    }

    fun skipNext() {
        val controller = primaryController() ?: return
        runCatching { controller.transportControls.skipToNext() }
    }

    fun skipPrevious() {
        val controller = primaryController() ?: return
        runCatching { controller.transportControls.skipToPrevious() }
    }

    private fun primaryController(): MediaController? {
        val manager = appContext.getSystemService(MediaSessionManager::class.java) ?: return null
        val controllers = runCatching { manager.getActiveSessions(listenerComponent) }.getOrNull() ?: return null
        return controllers.firstOrNull {
            val s = it.playbackState?.state
            s == PlaybackState.STATE_PLAYING || s == PlaybackState.STATE_PAUSED
        } ?: controllers.firstOrNull()
    }
}
