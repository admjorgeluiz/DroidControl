package com.jorgenascimento.droidcontrol

import android.os.Bundle
import android.support.v4.media.MediaBrowserCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.media.MediaBrowserServiceCompat

class MediaPlaybackService : MediaBrowserServiceCompat() {

    private var mediaSession: MediaSessionCompat? = null

    override fun onCreate() {
        super.onCreate()

        mediaSession = MediaSessionCompat(baseContext, "DroidControlMediaSession").apply {
            val stateBuilder = PlaybackStateCompat.Builder()
                .setActions(PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PLAY_PAUSE)
                .setState(PlaybackStateCompat.STATE_PAUSED, 0, 1f)
            setPlaybackState(stateBuilder.build())

            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    super.onPlay()
                    Logger.log(this@MediaPlaybackService, "[Player Fantasma]: Comando 'Play' recebido e IGNORADO.")
                }

                override fun onPause() {
                    super.onPause()
                    Logger.log(this@MediaPlaybackService, "[Player Fantasma]: Comando 'Pause' recebido.")
                }

                override fun onStop() {
                    super.onStop()
                    Logger.log(this@MediaPlaybackService, "[Player Fantasma]: Comando 'Stop' recebido.")
                }
            })

            setSessionToken(sessionToken)
            isActive = true
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaSession?.release()
        Logger.log(this, "[Player Fantasma]: Sessão liberada.")
    }

    // --- FUNÇÕES OBRIGATÓRIAS QUE ESTAVAM FALTANDO ---

    // Esta função é chamada quando um app (como o sistema Android) tenta se conectar ao nosso serviço de mídia.
    // Nós apenas retornamos uma "raiz" vazia para permitir a conexão.
    override fun onGetRoot(clientPackageName: String, clientUid: Int, rootHints: Bundle?): BrowserRoot? {
        return BrowserRoot("droid_control_root", null)
    }

    // Após conectar, o sistema pode pedir a "lista de músicas".
    // Como somos um player fantasma, retornamos uma lista vazia.
    override fun onLoadChildren(parentId: String, result: Result<MutableList<MediaBrowserCompat.MediaItem>>) {
        result.sendResult(null)
    }
}