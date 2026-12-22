package app.redlib.mobile.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import app.redlib.mobile.AppContainer
import app.redlib.mobile.data.model.GalleryItem
import app.redlib.mobile.platform.ImmersiveSystemBars
import app.redlib.mobile.platform.fullscreenDialogProperties
import app.redlib.mobile.platform.hasNativePlayerButtons
import app.redlib.mobile.ui.components.VideoPlayer
import app.redlib.mobile.ui.components.friendlyError
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.nav.MediaRequest
import coil3.compose.SubcomposeAsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun MediaViewer(request: MediaRequest, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = fullscreenDialogProperties(),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            when (request) {
                is MediaRequest.Images -> ImageGallery(request.items, request.startIndex, onDismiss)
                is MediaRequest.Video -> FullscreenVideo(request, onDismiss)
            }
        }
    }
}

@Composable
private fun FullscreenVideo(request: MediaRequest.Video, onDismiss: () -> Unit) {
    ImmersiveSystemBars()
    // Padding keeps the controls clear of the status bar, nav bar or taskbar whenever they are
    // showing (e.g. after a swipe from the edge).
    val safeArea = WindowInsets.systemBars.union(WindowInsets.tappableElement).union(WindowInsets.displayCutout)
    val player: @Composable (Modifier) -> Unit = { modifier ->
        // Fullscreen starts with sound on; the speaker button mutes it.
        VideoPlayer(
            request.video,
            modifier,
            autoplay = true,
            loop = request.loop,
            startMuted = false,
            startPositionMs = request.startPositionMs,
        )
    }
    val close: @Composable (Modifier) -> Unit = { modifier ->
        IconButton(onClick = onDismiss, modifier = modifier) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
    }
    if (hasNativePlayerButtons) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(safeArea)) {
            close(Modifier.align(Alignment.End))
            player(Modifier.fillMaxWidth().weight(1f))
        }
    } else {
        Box(Modifier.fillMaxSize().windowInsetsPadding(safeArea)) {
            player(Modifier.fillMaxSize())
            close(Modifier.align(Alignment.TopEnd).padding(4.dp))
        }
    }
}

@Composable
private fun ImageGallery(items: List<GalleryItem>, start: Int, onDismiss: () -> Unit) {
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (items.size - 1).coerceAtLeast(0)), pageCount = { items.size })
    var chrome by remember { mutableStateOf(true) }
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val scope = rememberCoroutineScope()

    Box(Modifier.fillMaxSize()) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
            ZoomableImage(items[page].url, onTap = { chrome = !chrome })
        }
        AnimatedVisibility(chrome, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.45f)).statusBarsPadding().padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Close", tint = Color.White) }
                Text(
                    if (items.size > 1) "${pager.currentPage + 1} / ${items.size}" else "",
                    Modifier.weight(1f),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                )
                val current = items.getOrNull(pager.currentPage)
                IconButton(onClick = {
                    current?.let { item -> scope.launch { saveImage(container, item.url) } }
                }) { Icon(Icons.Outlined.Download, "Save", tint = Color.White) }
                IconButton(onClick = { current?.let { navigator.share(it.url) } }) { Icon(Icons.Outlined.Share, "Share", tint = Color.White) }
                IconButton(onClick = { current?.let { navigator.openExternal(it.url) } }) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, "Open in browser", tint = Color.White)
                }
            }
        }
        val caption = items.getOrNull(pager.currentPage)?.let { listOfNotNull(it.caption, it.outboundUrl).joinToString("\n") }
        if (chrome && !caption.isNullOrBlank()) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).navigationBarsPadding().padding(16.dp),
            ) {
                Text(caption, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** Pinch to zoom, drag to pan when zoomed, double-tap to toggle 2.5×. Swipes pass to the pager at 1×. */
@Composable
private fun ZoomableImage(url: String, onTap: () -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }

    fun clamp(o: Offset, s: Float): Offset {
        val maxX = (size.width * (s - 1f)) / 2f
        val maxY = (size.height * (s - 1f)) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tap ->
                        if (scale > 1f) {
                            scale = 1f; offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            val center = Offset(size.width / 2f, size.height / 2f)
                            offset = clamp((center - tap) * 1.5f, scale)
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointers = event.changes.count { it.pressed }
                        if (pointers > 1 || scale > 1f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            offset = if (scale == 1f) Offset.Zero else clamp(offset + pan, scale)
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) } },
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = offset.x
                translationY = offset.y
            },
        )
    }
}

private suspend fun saveImage(container: AppContainer, url: String) {
    val message = try {
        val file = container.client.download(url)
        val name = url.substringBefore('?').substringAfterLast('/').substringBeforeLast('.').ifBlank { "image" }
        container.platform.saveImage(file.bytes, file.mimeType, name)
        container.platform.savedImageMessage
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        "Save failed: ${friendlyError(e)}"
    }
    container.platform.showMessage(message)
}
