package app.redlib.mobile.ui.components

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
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
import app.redlib.mobile.data.model.VideoMedia
import app.redlib.mobile.data.net.RedlibClient
import app.redlib.mobile.shared.R
import app.redlib.mobile.ui.nav.LocalAppContainer
import okhttp3.OkHttpClient

/** ExoPlayer, streaming through the same login as everything else. */
@OptIn(UnstableApi::class)
@Composable
actual fun VideoPlayer(
    video: VideoMedia,
    modifier: Modifier,
    autoplay: Boolean,
    loop: Boolean,
    startMuted: Boolean,
    showControls: Boolean,
    onClick: (() -> Unit)?,
    startPositionMs: Long,
    onFullscreen: ((positionMs: Long) -> Unit)?,
) {
    val context = LocalContext.current
    val client = LocalAppContainer.current.client
    val okHttp = remember(client) { videoHttpClient(client) }
    var muted by rememberSaveable(video.hlsUrl, video.mp4Url) { mutableStateOf(startMuted) }

    val player = remember(video) {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(OkHttpDataSource.Factory(okHttp)))
            .build()
            .apply {
                setMediaItem(firstItem(video), startPositionMs.coerceAtLeast(0L))
                repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                volume = if (startMuted) 0f else 1f
                playWhenReady = autoplay
                prepare()
            }
    }

    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }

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

    // Pause in the background; inline autoplay resumes when the app comes back.
    val lifecycleOwner = LocalLifecycleOwner.current
    val resumeOnStart by rememberUpdatedState(autoplay && !showControls)
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> if (resumeOnStart) player.play()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fullscreenCallback by rememberUpdatedState(onFullscreen)

    Box(modifier) {
        AndroidView(
            factory = { ctx ->
                // Inflated from XML so the player uses a TextureView, which scrolls and clips cleanly in lists.
                (LayoutInflater.from(ctx).inflate(R.layout.video_player_view, null, false) as PlayerView).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    useController = showControls
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    // Single videos: rewind/fast-forward are useful, previous/next are not.
                    setShowPreviousButton(false)
                    setShowNextButton(false)
                    if (onFullscreen != null) {
                        val view = this
                        setFullscreenButtonClickListener { _ ->
                            val position = player.currentPosition
                            player.pause()
                            view.setFullscreenButtonState(false) // inline player stays "not fullscreen"
                            fullscreenCallback?.invoke(position)
                        }
                    }
                    this.player = player
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
                view.useController = showControls
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (onClick != null) {
            Box(Modifier.fillMaxSize().clickable(onClick = onClick))
        }
        MuteButton(
            muted = muted,
            onToggle = { muted = !muted },
            modifier = Modifier.align(if (showControls) Alignment.TopStart else Alignment.BottomEnd).padding(8.dp),
        )
    }
}

private fun firstItem(video: VideoMedia): MediaItem {
    val hls = video.hlsUrl
    return if (hls != null) {
        MediaItem.Builder().setUri(hls).setMimeType(MimeTypes.APPLICATION_M3U8).build()
    } else {
        MediaItem.fromUri(video.mp4Url.orEmpty())
    }
}

private val sharedVideoHttp = OkHttpClient()

/** Adds the instance login (if any) to playlist and segment requests, and only to those on the instance. */
private fun videoHttpClient(client: RedlibClient): OkHttpClient = sharedVideoHttp.newBuilder()
    .addInterceptor { chain ->
        val request = chain.request()
        val authorization = client.authorizationFor(request.url.toString())
        chain.proceed(if (authorization == null) request else request.newBuilder().header("Authorization", authorization).build())
    }
    .build()
