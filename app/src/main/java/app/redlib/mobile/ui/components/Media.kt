package app.redlib.mobile.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.redlib.mobile.data.model.GalleryItem
import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.model.VideoMedia
import coil.compose.AsyncImage
import java.util.concurrent.ConcurrentHashMap

/** Remembers image aspect ratios so list items don't jump when scrolled back into view. */
object AspectRatioCache {
    private val map = ConcurrentHashMap<String, Float>()
    operator fun get(url: String): Float? = map[url]
    operator fun set(url: String, ratio: Float) {
        if (map.size > 2000) map.clear()
        map[url] = ratio
    }
}

/**
 * Full-width image that sizes itself to the picture's aspect ratio once loaded.
 * Very tall images are cropped to [minAspectRatio] (width / height).
 */
@Composable
fun AutoSizeImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    minAspectRatio: Float = 0.8f,
    fixedAspectRatio: Float? = null,
    contentScale: ContentScale = ContentScale.Crop,
    blurred: Boolean = false,
    onRatio: ((Float) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    var ratio by remember(url) { mutableStateOf(AspectRatioCache[url]) }
    val shown = (fixedAspectRatio ?: ratio ?: (16f / 10f)).coerceIn(minAspectRatio, 3f)
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(shown)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        AsyncImage(
            model = url,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize().then(if (blurred) Modifier.blur(36.dp) else Modifier),
            contentScale = contentScale,
            onSuccess = { state ->
                val s = state.painter.intrinsicSize
                if (s.width > 0f && s.height > 0f) {
                    val r = s.width / s.height
                    AspectRatioCache[url] = r
                    ratio = r
                    onRatio?.invoke(r)
                }
            },
        )
    }
}

/**
 * Hides NSFW/spoiler media until tapped. Blur needs Android 12+; older devices get an opaque cover.
 */
@Composable
fun SensitiveGate(
    sensitive: Boolean,
    label: String,
    key: String,
    content: @Composable (blurred: Boolean) -> Unit,
) {
    var revealed by rememberSaveable(key) { mutableStateOf(false) }
    val hidden = sensitive && !revealed
    Box {
        content(hidden)
        if (hidden) {
            val cover = if (Build.VERSION.SDK_INT >= 31) Color.Black.copy(alpha = 0.35f) else Color(0xFF202020)
            Box(
                Modifier.matchParentSize().background(cover).clickable { revealed = true },
                contentAlignment = Alignment.Center,
            ) {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(alpha = 0.6f)) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.VisibilityOff, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("  $label · tap to show", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun BoxScope.PlayBadge() {
    Box(
        Modifier.align(Alignment.Center).size(56.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(34.dp))
    }
}

/** Poster frame with a play button; used in feeds and before the inline player starts. */
@Composable
fun VideoPoster(video: VideoMedia, blurred: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ratio = if (video.width > 0 && video.height > 0) video.width.toFloat() / video.height else 16f / 9f
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(ratio.coerceIn(0.8f, 2.4f))
            .background(Color.Black)
            .clickable(onClick = onClick),
    ) {
        if (video.posterUrl != null) {
            AsyncImage(
                video.posterUrl, null,
                Modifier.fillMaxSize().then(if (blurred) Modifier.blur(36.dp) else Modifier),
                contentScale = ContentScale.Crop,
            )
        }
        PlayBadge()
    }
}

@Composable
fun GalleryPager(
    items: List<GalleryItem>,
    blurred: Boolean,
    onOpen: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val pager = rememberPagerState(pageCount = { items.size })
    // One height for every page, taken from the first image, so the pager doesn't jump.
    var galleryRatio by remember(items) { mutableStateOf(AspectRatioCache[items.first().url]) }
    Column(modifier) {
        Box {
            HorizontalPager(state = pager, beyondViewportPageCount = 1) { page ->
                AutoSizeImage(
                    url = items[page].url,
                    contentDescription = items[page].caption,
                    minAspectRatio = 0.75f,
                    fixedAspectRatio = galleryRatio ?: 1f,
                    contentScale = ContentScale.Fit,
                    blurred = blurred,
                    onRatio = { r -> if (page == 0) galleryRatio = r },
                    onClick = { onOpen(page) },
                )
            }
            Surface(
                Modifier.align(Alignment.TopEnd).padding(10.dp),
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.6f),
            ) {
                Text(
                    "${pager.currentPage + 1}/${items.size}",
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        val caption = items.getOrNull(pager.currentPage)?.caption
        if (!caption.isNullOrBlank()) {
            Text(
                caption,
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Card for link posts: thumbnail, domain and URL. */
@Composable
fun LinkCard(post: Post, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(72.dp).background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Link, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                if (post.thumbnailUrl != null) {
                    AsyncImage(post.thumbnailUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    post.domain ?: "link",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    post.linkUrl.orEmpty().removePrefix("https://").removePrefix("http://"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew, null,
                Modifier.padding(end = 14.dp).size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Gallery preview row used in feeds (Redlib only exposes a thumbnail there). */
@Composable
fun GalleryTeaser(post: Post, blurred: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(200.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .clickable(onClick = onClick),
    ) {
        val thumb = post.previewImage
        if (thumb != null) {
            AsyncImage(
                thumb, null,
                Modifier.fillMaxSize().then(if (blurred) Modifier.blur(36.dp) else Modifier),
                contentScale = ContentScale.Crop,
            )
        }
        Surface(
            Modifier.align(Alignment.BottomEnd).padding(10.dp),
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.6f),
        ) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Collections, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text("  Gallery", color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
