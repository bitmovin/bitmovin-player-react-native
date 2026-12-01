package com.bitmovin.player.reactnative

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.bitmovin.player.api.Player
import com.bitmovin.player.reactnative.services.MediaSessionPlaybackService
import expo.modules.kotlin.AppContext

class MediaSessionPlaybackManager(val appContext: AppContext) {
    private var serviceBinder: MediaSessionPlaybackService.ServiceBinder? = null
    private var playerId: NativeId? = null
    private var connection: MediaSessionPlaybackServiceConnection? = null
    val player: Player?
        get() = serviceBinder?.player

    inner class MediaSessionPlaybackServiceConnection : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            if (connection !== this) {
                return
            }
            val binder = service as MediaSessionPlaybackService.ServiceBinder
            serviceBinder = binder
            binder.player = getPlayerOrNull()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            if (connection !== this) {
                return
            }
            serviceBinder = null
        }
    }

    fun setupMediaSessionPlayback(playerId: NativeId) {
        val context = appContext.reactContext
            ?: throw IllegalStateException("React context is not available")
        val previousConnection = connection
        this.playerId = playerId

        val intent = Intent(context, MediaSessionPlaybackService::class.java)
        intent.action = Intent.ACTION_MEDIA_BUTTON
        val connection = MediaSessionPlaybackServiceConnection()
        this.connection = connection
        context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        previousConnection?.let { context.unbindService(it) }
    }

    fun destroy(nativeId: NativeId) {
        if (nativeId != playerId) {
            return
        }
        serviceBinder?.player = null
        serviceBinder = null
        playerId = null
        connection?.let { appContext.reactContext?.unbindService(it) }
        connection = null
    }

    private fun getPlayerOrNull(): Player? = playerId?.let {
        appContext.registry.getModule<PlayerModule>()?.getPlayerOrNull(it)
    }
}
