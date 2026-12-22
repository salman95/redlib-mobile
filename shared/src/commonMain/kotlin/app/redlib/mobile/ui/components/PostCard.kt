package app.redlib.mobile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redlib.mobile.ui.nav.LocalAppContainer
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.redlib.mobile.data.model.FeedItem
import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.model.PostType
import app.redlib.mobile.data.model.UserComment
import app.redlib.mobile.data.prefs.AppSettings
import app.redlib.mobile.data.prefs.PostLayout
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.nav.MediaRequest
import app.redlib.mobile.ui.theme.AdminColor
import app.redlib.mobile.ui.theme.ModColor
import app.redlib.mobile.ui.theme.NsfwColor
import app.redlib.mobile.ui.theme.SpoilerColor
import coil3.compose.AsyncImage

@Composable
fun FeedItemView(item: FeedItem, settings: AppSettings, showCommunity: Boolean = true) {
    when (item) {
        is FeedItem.PostItem ->
            if (settings.layout == PostLayout.COMPACT) CompactPostRow(item.post, settings, showCommunity)
            else PostCard(item.post, settings, showCommunity)
        is FeedItem.CommentItem -> UserCommentCard(item.comment)
    }
}

fun Post.isHiddenMedia(settings: AppSettings): Boolean =
    (isNsfw && settings.blurNsfw) || (isSpoiler && settings.blurSpoilers)

private fun Post.sensitiveLabel(): String = if (isNsfw) "NSFW" else "Spoiler"

@Composable
fun PostCard(post: Post, settings: AppSettings, showCommunity: Boolean) {
    val navigator = LocalNavigator.current
    val openPost = { navigator.openPost(post.permalink, post) }
    Card(
        onClick = openPost,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(start = 14.dp, end = 4.dp, top = 6.dp)) {
            PostMetaRow(post, showCommunity, trailing = { PostOverflowMenu(post) })
            Text(
                post.title,
                Modifier.padding(end = 10.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            PostTags(post, Modifier.padding(top = 6.dp, end = 10.dp))
        }
        Spacer(Modifier.height(10.dp))
        PostMediaPreview(post, settings, openPost)
        PostFooter(post)
    }
}

@Composable
fun PostMediaPreview(post: Post, settings: AppSettings, openPost: () -> Unit) {
    val navigator = LocalNavigator.current
    val hidden = post.isHiddenMedia(settings)
    when (post.type) {
        PostType.IMAGE -> post.imageUrl?.let { url ->
            SensitiveGate(hidden, post.sensitiveLabel(), "img_${post.id}") { blurred ->
                AutoSizeImage(
                    url = url,
                    contentDescription = post.title,
                    minAspectRatio = 0.75f,
                    blurred = blurred,
                    onClick = { navigator.openMedia(MediaRequest.Images(listOf(app.redlib.mobile.data.model.GalleryItem(url)))) },
                )
            }
        }
        PostType.VIDEO, PostType.GIF -> post.video?.let { video ->
            val isActive = LocalAutoplayKey.current == "p_${post.id}"
            val isGif = post.type == PostType.GIF
            // Set when the user taps play themselves (autoplay off, or not the centred video).
            var userStarted by rememberSaveable(post.id) { mutableStateOf(false) }
            val openFullscreen: (Long) -> Unit = { pos -> navigator.openMedia(MediaRequest.Video(video, isGif, pos)) }
            val controls = settings.inlineVideoControls
            SensitiveGate(hidden, post.sensitiveLabel(), "vid_${post.id}") { blurred ->
                when {
                    blurred -> VideoPoster(video, blurred = true, onClick = {})
                    controls && (isActive || userStarted) -> InlineFeedVideo(
                        video,
                        // Autoplay starts muted (per setting); a deliberate tap starts with sound.
                        startMuted = if (userStarted && !isActive) false else settings.startMuted,
                        showControls = true,
                        loop = isGif,
                        onFullscreen = openFullscreen,
                    )
                    !controls && isActive -> InlineFeedVideo(
                        video,
                        startMuted = settings.startMuted,
                        showControls = false,
                        loop = true,
                        onClick = { openFullscreen(0L) },
                    )
                    else -> VideoPoster(video, blurred = false, onClick = {
                        if (controls) userStarted = true else openFullscreen(0L)
                    })
                }
            }
        }
        PostType.GALLERY -> SensitiveGate(hidden, post.sensitiveLabel(), "gal_${post.id}") { blurred ->
            GalleryTeaser(post, blurred, onClick = openPost)
        }
        PostType.LINK -> LinkCard(
            post,
            onClick = { post.linkUrl?.let(navigator::openLink) ?: openPost() },
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        PostType.SELF -> if (post.bodyPreview.isNotBlank()) {
            Text(
                post.bodyPreview,
                Modifier.padding(horizontal = 14.dp).then(if (hidden) Modifier.blur(8.dp) else Modifier),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (post.poll != null) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Poll, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text("  Poll · ${post.poll.summary}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PostMetaRow(post: Post, showCommunity: Boolean, trailing: @Composable () -> Unit = {}) {
    val navigator = LocalNavigator.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            if (post.isStickied) {
                Icon(Icons.Filled.PushPin, "Pinned", Modifier.size(14.dp), tint = ModColor)
                Spacer(Modifier.width(4.dp))
            }
            if (showCommunity) {
                Text(
                    post.communityLabel,
                    Modifier.clip(RoundedCornerShape(4.dp)).clickable {
                        if (post.isProfilePost) navigator.openUser(post.community.drop(2)) else navigator.openSubreddit(post.community)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(" · ", style = MaterialTheme.typography.labelMedium, color = muted)
            }
            Text(
                "u/${post.author}",
                Modifier.weight(1f, fill = false).clip(RoundedCornerShape(4.dp)).clickable { navigator.openUser(post.author) },
                style = MaterialTheme.typography.labelMedium,
                color = when (post.authorDistinguished) {
                    "moderator" -> ModColor
                    "admin" -> AdminColor
                    else -> muted
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(" · ${post.relativeTime}", style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1)
        }
        trailing()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PostTags(post: Post, modifier: Modifier = Modifier) {
    if (post.flair == null && !post.isNsfw && !post.isSpoiler) return
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (post.isNsfw) Tag("NSFW", NsfwColor)
        if (post.isSpoiler) Tag("SPOILER", SpoilerColor)
        post.flair?.let { FlairChip(it) }
    }
}

@Composable
fun PostFooter(post: Post) {
    val navigator = LocalNavigator.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Stat(Icons.Outlined.ArrowUpward, post.score)
        Spacer(Modifier.width(16.dp))
        Stat(Icons.AutoMirrored.Outlined.Comment, post.commentCount.ifBlank { "0" })
        Spacer(Modifier.weight(1f))
        SaveButton(post)
        IconButton(onClick = { navigator.share(navigator.redditUrl(post.permalink), post.title) }) {
            Icon(Icons.Outlined.Share, "Share", tint = muted, modifier = Modifier.size(20.dp))
        }
    }
}

/** Bookmark toggle; saved posts are kept on this phone (see SavedStore). */
@Composable
fun SaveButton(post: Post, modifier: Modifier = Modifier, iconSize: androidx.compose.ui.unit.Dp = 20.dp) {
    val container = LocalAppContainer.current
    val savedIds by container.saved.savedIds.collectAsStateWithLifecycle()
    val isSaved = post.id in savedIds
    IconButton(onClick = { container.saved.toggle(post) }, modifier = modifier) {
        Icon(
            if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
            if (isSaved) "Unsave" else "Save",
            tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun Stat(icon: ImageVector, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PostOverflowMenu(post: Post) {
    val navigator = LocalNavigator.current
    val container = LocalAppContainer.current
    val savedIds by container.saved.savedIds.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.MoreVert, "More", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(if (post.id in savedIds) "Unsave" else "Save") },
                onClick = { open = false; container.saved.toggle(post) },
            )
            if (!post.isProfilePost) {
                DropdownMenuItem(text = { Text("Go to ${post.communityLabel}") }, onClick = { open = false; navigator.openSubreddit(post.community) })
            }
            DropdownMenuItem(text = { Text("View u/${post.author}") }, onClick = { open = false; navigator.openUser(post.author) })
            DropdownMenuItem(text = { Text("Share Reddit link") }, onClick = { open = false; navigator.share(navigator.redditUrl(post.permalink), post.title) })
            DropdownMenuItem(text = { Text("Share Redlib link") }, onClick = { open = false; navigator.share(navigator.instanceUrl(post.permalink), post.title) })
            DropdownMenuItem(text = { Text("Open in browser") }, onClick = { open = false; navigator.openExternal(navigator.instanceUrl(post.permalink)) })
        }
    }
}

/** Dense layout: text on the left, square thumbnail on the right. */
@Composable
fun CompactPostRow(post: Post, settings: AppSettings, showCommunity: Boolean) {
    val navigator = LocalNavigator.current
    val hidden = post.isHiddenMedia(settings)
    Column(Modifier.fillMaxWidth().clickable { navigator.openPost(post.permalink, post) }) {
        Row(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 6.dp, end = 12.dp)) {
            Column(Modifier.weight(1f)) {
                PostMetaRow(post, showCommunity, trailing = { PostOverflowMenu(post) })
                Spacer(Modifier.height(4.dp))
                Text(post.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 4, overflow = TextOverflow.Ellipsis)
                PostTags(post, Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Stat(Icons.Outlined.ArrowUpward, post.score)
                    Spacer(Modifier.width(14.dp))
                    Stat(Icons.AutoMirrored.Outlined.Comment, post.commentCount.ifBlank { "0" })
                    post.domain?.let {
                        Text("  ·  $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            CompactThumb(post, hidden)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

@Composable
private fun CompactThumb(post: Post, hidden: Boolean) {
    val navigator = LocalNavigator.current
    val icon = when (post.type) {
        PostType.VIDEO, PostType.GIF -> Icons.Filled.PlayArrow
        PostType.GALLERY -> Icons.Outlined.Collections
        PostType.LINK -> Icons.Outlined.Link
        PostType.SELF -> Icons.AutoMirrored.Outlined.Notes
        PostType.IMAGE -> null
    }
    val onClick: () -> Unit = {
        when (post.type) {
            PostType.IMAGE -> post.imageUrl?.let { navigator.openImage(it) }
            PostType.VIDEO, PostType.GIF -> post.video?.let { navigator.openMedia(MediaRequest.Video(it, post.type == PostType.GIF)) }
            PostType.LINK -> post.linkUrl?.let { navigator.openLink(it) }
            else -> navigator.openPost(post.permalink, post)
        }
    }
    Box(
        Modifier.size(76.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val img = post.previewImage
        if (img != null) {
            AsyncImage(img, null, Modifier.fillMaxSize().then(if (hidden) Modifier.blur(16.dp) else Modifier), contentScale = ContentScale.Crop)
        }
        if (icon != null) {
            val tint = if (img != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            Box(
                Modifier.size(30.dp).clip(RoundedCornerShape(50)).background(if (img != null) Color.Black.copy(alpha = 0.45f) else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
        }
    }
}

/** A comment shown in a user profile or in search results. */
@Composable
fun UserCommentCard(comment: UserComment) {
    val navigator = LocalNavigator.current
    Card(
        onClick = { navigator.openPost(comment.permalink) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (comment.linkTitle.isNotBlank()) {
                Text(comment.linkTitle, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(
                listOfNotNull(
                    comment.community.takeIf { it.isNotBlank() }?.let { "r/$it" },
                    comment.relativeTime.takeIf { it.isNotBlank() },
                    comment.score.takeIf { it.isNotBlank() }?.let { "↑ $it" },
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RichContent(comment.body)
        }
    }
}
