package app.redlib.mobile.ui.screens

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.annotation.RequiresApi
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.redlib.mobile.data.model.GalleryItem
import app.redlib.mobile.data.net.await
import app.redlib.mobile.ui.components.VideoPlayer
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.nav.MediaRequest
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

@Composable
fun MediaViewer(request: MediaRequest, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            when (request) {
                is MediaRequest.Images -> ImageGallery(request.items, request.startIndex, onDismiss)
                is MediaRequest.Video -> {
                    ImmersiveSystemBars()
                    // Fullscreen starts with sound on; the speaker button (top-left) mutes it.
                    // Padding keeps the controls clear of the status bar, nav bar or taskbar
                    // whenever they are showing (e.g. after a swipe from the edge).
                    VideoPlayer(
                        request.video,
                        Modifier.fillMaxSize().windowInsetsPadding(
                            WindowInsets.systemBars.union(WindowInsets.tappableElement).union(WindowInsets.displayCutout),
                        ),
                        autoplay = true,
                        loop = request.loop,
                        startMuted = false,
                        startPositionMs = request.startPositionMs,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(
                            WindowInsets.systemBars.union(WindowInsets.tappableElement).union(WindowInsets.displayCutout),
                        ).padding(4.dp),
                    ) {
                        Icon(Icons.Filled.Close, "Close", tint = Color.White)
                    }
                }
            }
        }
    }
}

/**
 * Hides the status and navigation bars (and the taskbar on tablets/foldables) while the
 * fullscreen video is open, like a normal video player. A swipe from the edge shows them briefly.
 */
@Composable
private fun ImmersiveSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

@Composable
private fun ImageGallery(items: List<GalleryItem>, start: Int, onDismiss: () -> Unit) {
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (items.size - 1).coerceAtLeast(0)), pageCount = { items.size })
    var chrome by remember { mutableStateOf(true) }
    val context = LocalContext.current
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
                    current?.let { item -> scope.launch { saveImage(context, container.client.okHttp, item.url) } }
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

private suspend fun saveImage(context: Context, client: OkHttpClient, url: String) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        Toast.makeText(context, "Saving needs Android 10 or newer — use Share instead", Toast.LENGTH_LONG).show()
        return
    }
    val result = runCatching {
        withContext(Dispatchers.IO) { downloadToGallery(context, client, url) }
    }
    Toast.makeText(
        context,
        if (result.isSuccess) "Saved to Pictures/Redlib" else "Save failed: ${result.exceptionOrNull()?.message}",
        Toast.LENGTH_SHORT,
    ).show()
}

/** Runs entirely on the IO dispatcher: request, body read and close are all network I/O. */
@RequiresApi(Build.VERSION_CODES.Q)
private suspend fun downloadToGallery(context: Context, client: OkHttpClient, url: String) {
    run {
        val response = client.newCall(Request.Builder().url(url).build()).await()
        response.use { r ->
            if (!r.isSuccessful) error("HTTP ${r.code}")
            val mime = r.header("Content-Type")?.substringBefore(';') ?: "image/jpeg"
            val ext = when (mime) { "image/png" -> "png"; "image/gif" -> "gif"; "image/webp" -> "webp"; else -> "jpg" }
            val name = url.substringBefore('?').substringAfterLast('/').substringBeforeLast('.').ifBlank { "image" }
            run {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, "$name.$ext")
                    put(MediaStore.Images.Media.MIME_TYPE, mime)
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Redlib")
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: error("Couldn't create file")
                resolver.openOutputStream(uri)?.use { out -> r.body!!.byteStream().copyTo(out) } ?: error("Couldn't write file")
            }
        }
    }
}
