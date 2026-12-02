package app.redlib.mobile.ui.components

import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import app.redlib.mobile.RedlibApp
import app.redlib.mobile.data.model.VideoMedia

/**
 * Plays a Reddit video through the Redlib proxy. The HLS playlist is preferred because the
 * plain DASH MP4 that v.redd.it serves has no audio track; MP4 is used as a fallback.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    video: VideoMedia,
    modifier: Modifier = Modifier,
    autoplay: Boolean = true,
    loop: Boolean = false,
) {
    val context = LocalContext.current
    val okHttp = remember { (context.applicationContext as RedlibApp).container.client.okHttp }

    val player = remember(video) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(okHttp)))
            .build()
            .apply {
                setMediaItem(firstItem(video))
                repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                playWhenReady = autoplay
                prepare()
            }
    }

    DisposableEffect(player) {
        var fellBack = false
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val mp4 = video.mp4Url
                if (!fellBack && video.hlsUrl != null && mp4 != null) {
                    fellBack = true
                    player.setMediaItem(MediaItem.fromUri(mp4))
                    player.prepare()
                    player.play()
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                useController = true
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                this.player = player
            }
        },
        update = { view -> if (view.player !== player) view.player = player },
        modifier = modifier,
    )
}

private fun firstItem(video: VideoMedia): MediaItem {
    val hls = video.hlsUrl
    return if (hls != null) {
        MediaItem.Builder().setUri(hls).setMimeType(MimeTypes.APPLICATION_M3U8).build()
    } else {
        MediaItem.fromUri(video.mp4Url.orEmpty())
    }
}
