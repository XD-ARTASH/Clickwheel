package com.clickwheel.player

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper

/**
 * Keeps track of whichever app is playing music (Spotify, Apple Music, YouTube,
 * a local player...) and remembers its song info and play state.
 */
class MediaHub(context: Context, private val onChange: () -> Unit) {

    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(context, MediaListenerService::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var listening = false

    var controller: MediaController? = null
        private set
    var metadata: MediaMetadata? = null
        private set
    var state: PlaybackState? = null
        private set
    var metadataVersion = 0
        private set

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        pick(list.orEmpty())
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(m: MediaMetadata?) {
            metadata = m
            metadataVersion++
            onChange()
        }

        override fun onPlaybackStateChanged(s: PlaybackState?) {
            state = s
            onChange()
        }

        override fun onSessionDestroyed() {
            refresh()
        }
    }

    fun start() {
        if (listening) return
        try {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component, main)
            listening = true
        } catch (e: SecurityException) {
            return
        }
        refresh()
    }

    fun stop() {
        if (listening) {
            try {
                manager.removeOnActiveSessionsChangedListener(sessionsListener)
            } catch (e: Exception) {
                // Nothing to do.
            }
            listening = false
        }
        setController(null)
    }

    fun refresh() {
        val list: List<MediaController> = try {
            manager.getActiveSessions(component)
        } catch (e: SecurityException) {
            emptyList()
        }
        pick(list)
    }

    private fun pick(list: List<MediaController>) {
        val current = controller
        val chosen = list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list.firstOrNull { current != null && it.sessionToken == current.sessionToken }
            ?: list.firstOrNull()
        setController(chosen)
    }

    private fun setController(next: MediaController?) {
        val current = controller
        if (next != null && current != null && next.sessionToken == current.sessionToken) return
        if (next == null && current == null) return
        current?.unregisterCallback(callback)
        controller = next
        metadata = next?.metadata
        state = next?.playbackState
        metadataVersion++
        next?.registerCallback(callback, main)
        onChange()
    }
}
