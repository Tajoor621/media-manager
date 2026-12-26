package com.media.manager621
import android.net.Uri
import android.view.View
import androidx.media3.common.MediaItem
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.io.File

internal fun captions(file:File)=listOf("srt","vtt").map {file.resolveSibling(file.nameWithoutExtension+"."+it)}
    .filter {it.isFile && !java.nio.file.Files.isSymbolicLink(it.toPath())}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal fun MainActivity.video(uri:Uri){
    readForScreen({
        if(uri.scheme=="file")captions(File(requireNotNull(uri.path))) else emptyList()
    }){ tracks ->
        val prefs=getSharedPreferences("video",0)
        val media=MediaItem.Builder().setUri(uri).setSubtitleConfigurations(tracks.mapIndexed { i,f ->
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(f)).setLabel(f.name)
                .setMimeType(if(f.extension=="vtt") "text/vtt" else "application/x-subrip")
                .setSelectionFlags(if(i==0)C.SELECTION_FLAG_DEFAULT else 0).build()
        }).build()
        val engine=ExoPlayer.Builder(this).build()
        val screen=PlayerView(this)
        screen.player=engine
        screen.setShowSubtitleButton(true)
        screen.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){}
            override fun onViewDetachedFromWindow(v:View){
                prefs.edit().putLong(uri.toString(),if(engine.playbackState==androidx.media3.common.Player.STATE_ENDED)0 else engine.currentPosition).apply()
                screen.player=null
                engine.release()
            }
        })
        content.addView(screen,android.widget.LinearLayout.LayoutParams(-1,resources.displayMetrics.heightPixels/2))
        engine.setMediaItem(media,prefs.getLong(uri.toString(),0))
        engine.prepare()
        engine.play()
    }
}
