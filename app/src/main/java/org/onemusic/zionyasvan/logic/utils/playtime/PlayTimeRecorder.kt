package org.onemusic.zionyasvan.logic.utils.playtime

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import java.util.concurrent.Executors

/**
 * 听歌时长记录器。
 * 只在真正处于「播放中」时计时；暂停、切歌、播放结束、服务销毁时结算入库。
 */
object PlayTimeRecorder {

    private var player: Player? = null
    private var db: PlayTimeDb? = null
    private var lastStart = 0L
    private var counting = false

    private data class Track(val title: String?, val artist: String?, val album: String?)

    private var cur: Track? = null
    private val io = Executors.newSingleThreadExecutor()

    /** 在播放服务里调用一次即可。 */
    fun attach(context: Context, p: Player) {
        if (player === p) return
        db = PlayTimeDb.get(context.applicationContext)
        player = p
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) begin() else settle()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                settle()
                if (p.isPlaying) begin()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) settle()
            }
        })
    }

    /** 服务销毁时兜底结算。 */
    fun release() {
        settle()
        player = null
    }

    private fun currentTrack(): Track {
        val md = player?.currentMediaItem?.mediaMetadata
        return Track(
            md?.title?.toString(),
            md?.artist?.toString(),
            md?.albumTitle?.toString()
        )
    }

    private fun begin() {
        cur = currentTrack()
        lastStart = SystemClock.elapsedRealtime()
        counting = true
    }

    private fun settle() {
        if (!counting) return
        counting = false
        val delta = SystemClock.elapsedRealtime() - lastStart
        val t = cur
        if (delta > 0 && t != null) {
            val store = db
            io.execute { store?.add(t.title, t.artist, t.album, delta) }
        }
        cur = null
    }
}
