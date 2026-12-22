package app.redlib.mobile.ui.components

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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitViewController
import app.redlib.mobile.data.model.VideoMedia
import app.redlib.mobile.data.net.RedlibClient
import app.redlib.mobile.ui.nav.LocalAppContainer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.delay
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.AVFAudio.AVAudioSessionCategoryPlayback
import platform.AVFoundation.AVPlayer
import platform.AVFoundation.AVPlayerItem
import platform.AVFoundation.AVPlayerItemDidPlayToEndTimeNotification
import platform.AVFoundation.AVPlayerItemStatusFailed
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.currentItem
import platform.AVFoundation.muted
import platform.AVFoundation.pause
import platform.AVFoundation.play
import platform.AVFoundation.replaceCurrentItemWithPlayerItem
import platform.AVFoundation.seekToTime
import platform.AVKit.AVPlayerViewController
import platform.CoreMedia.CMTimeMakeWithSeconds
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import platform.UIKit.UIColor
import platform.darwin.NSObjectProtocol

/**
 * The system video player. With [showControls] it brings its own seek bar, mute and fullscreen
 * buttons, so [onFullscreen] isn't needed; without, only our mute button is shown.
 */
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
    val client = LocalAppContainer.current.client
    var muted by rememberSaveable(video.hlsUrl, video.mp4Url) { mutableStateOf(startMuted) }
    val playback = remember(video) { Playback(video, client, loop, muted, startPositionMs) }

    DisposableEffect(playback) {
        playback.start(autoplay, resumeInForeground = autoplay && !showControls)
        onDispose { playback.release() }
    }
    LaunchedEffect(playback) {
        while (true) {
            playback.check()
            delay(300)
        }
    }

    Box(modifier) {
        UIKitViewController(
            factory = {
                AVPlayerViewController().apply {
                    player = playback.player
                    showsPlaybackControls = showControls
                    allowsPictureInPicturePlayback = false
                    view.backgroundColor = UIColor.clearColor
                }
            },
            modifier = Modifier.fillMaxSize(),
            update = {
                it.player = playback.player
                it.showsPlaybackControls = showControls
            },
            onRelease = { it.player = null },
            properties = UIKitInteropProperties(isInteractive = showControls, isNativeAccessibilityEnabled = showControls),
        )
        if (onClick != null) Box(Modifier.fillMaxSize().clickable(onClick = onClick))
        if (!showControls) {
            MuteButton(
                muted = muted,
                onToggle = {
                    muted = !muted
                    playback.player.muted = muted
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp),
            )
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private class Playback(
    private val video: VideoMedia,
    private val client: RedlibClient,
    private val loop: Boolean,
    startMuted: Boolean,
    private val startPositionMs: Long,
) {
    val player = AVPlayer().apply { muted = startMuted }
    private val observers = mutableListOf<NSObjectProtocol>()
    private var fellBack = video.hlsUrl == null
    private var shouldPlay = false

    fun start(autoplay: Boolean, resumeInForeground: Boolean) {
        shouldPlay = autoplay
        updateAudioSession(player.muted)
        load(video.hlsUrl ?: video.mp4Url, startPositionMs)
        if (loop) {
            observe(AVPlayerItemDidPlayToEndTimeNotification) { finished ->
                if (finished == player.currentItem) {
                    player.seekToTime(seconds(0.0))
                    player.play()
                }
            }
        }
        observe(UIApplicationDidEnterBackgroundNotification) { player.pause() }
        if (resumeInForeground) observe(UIApplicationWillEnterForegroundNotification) { player.play() }
    }

    /** Falls back from HLS to the plain MP4, and follows the player's own mute button. */
    fun check() {
        val mp4 = video.mp4Url
        if (!fellBack && mp4 != null && player.currentItem?.status == AVPlayerItemStatusFailed) {
            fellBack = true
            load(mp4, startPositionMs)
        }
        updateAudioSession(player.muted)
    }

    fun release() {
        observers.forEach { NSNotificationCenter.defaultCenter.removeObserver(it) }
        observers.clear()
        player.pause()
        player.replaceCurrentItemWithPlayerItem(null)
    }

    private fun load(address: String?, positionMs: Long) {
        val url = address?.let { NSURL.URLWithString(it) } ?: return
        // The login only goes along when the video is on the instance.
        val options = client.authorizationFor(address)?.let { mapOf<Any?, Any>("AVURLAssetHTTPHeaderFieldsKey" to mapOf("Authorization" to it)) }
        player.replaceCurrentItemWithPlayerItem(AVPlayerItem(asset = AVURLAsset.URLAssetWithURL(url, options)))
        if (positionMs > 0) player.seekToTime(seconds(positionMs / 1000.0))
        if (shouldPlay) player.play()
    }

    private fun observe(name: String?, action: (subject: Any?) -> Unit) {
        observers += NSNotificationCenter.defaultCenter.addObserverForName(name, `object` = null, queue = NSOperationQueue.mainQueue) {
            action(it?.`object`)
        }
    }

    private fun seconds(value: Double) = CMTimeMakeWithSeconds(value, preferredTimescale = 600)

    private companion object {
        private var audible: Boolean? = null

        /** Muted videos leave other apps' music alone; audible ones play even with the silent switch on. */
        fun updateAudioSession(muted: Boolean) {
            if (audible == !muted) return
            audible = !muted
            val category = if (muted) AVAudioSessionCategoryAmbient else AVAudioSessionCategoryPlayback
            AVAudioSession.sharedInstance().setCategory(category, error = null)
        }
    }
}
