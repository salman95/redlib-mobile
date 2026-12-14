package app.redlib.mobile.ui.components

import android.net.ConnectivityManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import app.redlib.mobile.data.model.FeedItem
import app.redlib.mobile.data.model.PostType
import app.redlib.mobile.data.model.VideoMedia
import app.redlib.mobile.data.prefs.AppSettings
import app.redlib.mobile.data.prefs.AutoplayMode
import coil.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Key of the one feed item allowed to autoplay right now (null = none). */
val LocalAutoplayKey = compositionLocalOf<String?> { null }

/** Whether autoplay is allowed right now, honouring the "Wi‑Fi only" setting. */
@Composable
fun rememberAutoplayAllowed(settings: AppSettings): Boolean {
    val context = LocalContext.current
    return when (settings.autoplay) {
        AutoplayMode.OFF -> false
        AutoplayMode.ALWAYS -> true
        AutoplayMode.WIFI -> remember(settings.autoplay) {
            val cm = context.getSystemService(ConnectivityManager::class.java)
            cm != null && !cm.isActiveNetworkMetered
        }
    }
}

/**
 * Picks the video post closest to the middle of the screen that is at least 60% visible,
 * so only one inline player exists at a time.
 */
@Composable
fun rememberActiveVideoKey(listState: LazyListState, items: List<FeedItem>): State<String?> {
    val videoKeys = remember(items) {
        items.mapNotNullTo(HashSet<Any>()) { item ->
            (item as? FeedItem.PostItem)?.takeIf {
                (it.post.type == PostType.VIDEO || it.post.type == PostType.GIF) && it.post.video != null
            }?.key
        }
    }
    return remember(listState, videoKeys) {
        derivedStateOf {
            val info = listState.layoutInfo
            val start = info.viewportStartOffset
            val end = info.viewportEndOffset
            val center = (start + end) / 2
            info.visibleItemsInfo
                .filter { videoKeys.contains(it.key) }
                .filter { item ->
                    val visible = min(end, item.offset + item.size) - max(start, item.offset)
                    visible >= item.size * 0.6f || visible >= (end - start) * 0.6f
                }
                .minByOrNull { abs(it.offset + it.size / 2 - center) }
                ?.key as? String
        }
    }
}

/**
 * Player shown inside feed cards. With [showControls] it has play/pause, seek and a fullscreen
 * button; without, taps go to [onClick] (open fullscreen).
 */
@Composable
fun InlineFeedVideo(
    video: VideoMedia,
    startMuted: Boolean,
    showControls: Boolean,
    loop: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onFullscreen: ((positionMs: Long) -> Unit)? = null,
) {
    val ratio = if (video.width > 0 && video.height > 0) video.width.toFloat() / video.height else 16f / 9f
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio.coerceIn(0.8f, 2.4f))
            .background(Color.Black),
    ) {
        if (video.posterUrl != null) {
            AsyncImage(video.posterUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        VideoPlayer(
            video = video,
            modifier = Modifier.fillMaxSize(),
            autoplay = true,
            loop = loop,
            startMuted = startMuted,
            showControls = showControls,
            onClick = if (showControls) null else onClick,
            onFullscreen = if (showControls) onFullscreen else null,
        )
    }
}
