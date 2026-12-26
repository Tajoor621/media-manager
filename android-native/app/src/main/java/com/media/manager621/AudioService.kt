package com.media.manager621

import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService

class AudioService : MediaSessionService() {
    private lateinit var session:MediaSession
    private lateinit var player:ExoPlayer
    private val handler=Handler(Looper.getMainLooper())
    private val positions by lazy { getSharedPreferences("audio-positions",MODE_PRIVATE) }
    private fun save() {
        val id=player.currentMediaItem?.mediaId ?: return
        positions.edit().putLong(id,if(player.playbackState==Player.STATE_ENDED)0 else player.currentPosition).apply()
    }
    private val timer=object:Runnable {
        override fun run(){ save();handler.postDelayed(this,5000) }
    }
    override fun onCreate() {
        super.onCreate()
        player=ExoPlayer.Builder(this).build()
        session=MediaSession.Builder(this,player).build()
        handler.postDelayed(timer,5000)
    }
    override fun onGetSession(controllerInfo:MediaSession.ControllerInfo)=session
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val action=intent?.action
        if(action==null || !action.startsWith("mm.audio."))return super.onStartCommand(intent,flags,startId)
        when(action.removePrefix("mm.audio.")){
            "play","queue" -> {
                val uri=intent.data ?: return START_NOT_STICKY
                val item=MediaItem.Builder().setUri(uri).setMediaId(uri.toString())
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(intent.getStringExtra("title")).build()).build()
                if(action=="mm.audio.queue"&&player.mediaItemCount>0)player.addMediaItem(item)
                else {
                    save()
                    player.setMediaItem(item,positions.getLong(item.mediaId,0))
                    player.prepare()
                    player.play()
                }
            }
            "next" -> player.seekToNextMediaItem()
            "previous" -> player.seekToPreviousMediaItem()
            "pause" -> { save();if(player.isPlaying)player.pause() else player.play() }
            "repeat" -> player.repeatMode=(player.repeatMode+1)%3
            "shuffle" -> player.shuffleModeEnabled=!player.shuffleModeEnabled
            "stop" -> {save();player.stop();player.clearMediaItems();stopSelf()}
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        handler.removeCallbacks(timer)
        save()
        session.release()
        player.release()
        super.onDestroy()
    }
}
