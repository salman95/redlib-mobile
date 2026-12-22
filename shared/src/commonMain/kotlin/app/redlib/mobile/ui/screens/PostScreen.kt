package app.redlib.mobile.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.redlib.mobile.data.model.Comment
import app.redlib.mobile.data.model.MoreComments
import app.redlib.mobile.data.model.Poll
import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.model.PostType
import app.redlib.mobile.data.prefs.AppSettings
import app.redlib.mobile.ui.components.AutoSizeImage
import app.redlib.mobile.ui.components.CommentRow
import app.redlib.mobile.ui.components.CommentSorts
import app.redlib.mobile.ui.components.EmptyState
import app.redlib.mobile.ui.components.ErrorState
import app.redlib.mobile.ui.components.FooterError
import app.redlib.mobile.ui.components.GalleryPager
import app.redlib.mobile.ui.components.LinkCard
import app.redlib.mobile.ui.components.LoadingState
import app.redlib.mobile.ui.components.MoreCommentsRow
import app.redlib.mobile.ui.components.PostMetaRow
import app.redlib.mobile.ui.components.PostTags
import app.redlib.mobile.ui.components.RichContent
import app.redlib.mobile.ui.components.SaveButton
import app.redlib.mobile.ui.components.SensitiveGate
import app.redlib.mobile.ui.components.SortMenuButton
import app.redlib.mobile.ui.components.Stat
import app.redlib.mobile.ui.components.VideoPlayer
import app.redlib.mobile.ui.components.VideoPoster
import app.redlib.mobile.ui.components.isHiddenMedia
import app.redlib.mobile.ui.components.rememberAutoplayAllowed
import app.redlib.mobile.ui.components.sortLabel
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.nav.MediaRequest
import app.redlib.mobile.ui.viewmodel.PostViewModel
import app.redlib.mobile.ui.viewmodel.flattenComments
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostScreen(path: String) {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm: PostViewModel = viewModel(key = "post:$path") {
        PostViewModel(container.repository, path, container.settings.current.commentSort, container.postCache.get(path))
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val post = state.post
    val visible = remember(state.comments, state.collapsed) { flattenComments(state.comments, state.collapsed) }
    var menu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = {
                    Column {
                        Text(post?.communityLabel ?: "Post", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (post != null) {
                            Text(
                                "${post.commentCount.ifBlank { "0" }} comments · ${sortLabel(state.sort)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    if (post != null) SaveButton(post, iconSize = 24.dp)
                    SortMenuButton(CommentSorts, state.sort, onSelect = { s, _ -> vm.setSort(s) }, timeframeSorts = emptySet())
                    if (post != null) {
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Share Reddit link") }, onClick = { menu = false; navigator.share(navigator.redditUrl(post.permalink), post.title) })
                                DropdownMenuItem(text = { Text("Share Redlib link") }, onClick = { menu = false; navigator.share(navigator.instanceUrl(post.permalink), post.title) })
                                DropdownMenuItem(text = { Text("Open in browser") }, onClick = { menu = false; navigator.openExternal(navigator.instanceUrl(path)) })
                                if (!post.isProfilePost) {
                                    DropdownMenuItem(text = { Text("Go to ${post.communityLabel}") }, onClick = { menu = false; navigator.openSubreddit(post.community) })
                                }
                                DropdownMenuItem(text = { Text("View u/${post.author}") }, onClick = { menu = false; navigator.openUser(post.author) })
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 24.dp),
            ) {
                if (post != null) {
                    item(key = "_post") { PostDetail(post, settings) }
                }
                if (state.isSingleThread && post != null) {
                    item(key = "_thread_banner") {
                        Surface(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Row(Modifier.padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Single comment thread", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                                if (state.hasParentContext) {
                                    TextButton(onClick = { navigator.openPost(path.substringBefore('?') + "?context=9999") }) { Text("Parents") }
                                }
                                TextButton(onClick = { navigator.openPost(post.permalink, post) }) { Text("All comments") }
                            }
                        }
                    }
                }
                // Only below a post: otherwise the list would stay anchored to the divider, and a post
                // that loads later would appear scrolled past its title.
                if (post != null) {
                    item(key = "_divider") { HorizontalDivider(Modifier.padding(top = 4.dp)) }
                }
                when {
                    state.isLoading && state.comments.isEmpty() -> item(key = "_loading") {
                        if (post == null) LoadingState() else LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
                    }
                    state.error != null -> item(key = "_error") { ErrorState(state.error, onRetry = { vm.load() }, action = {
                        GateAction(
                            state.error,
                            onShowNsfw = { container.settings.update { it.copy(showNsfw = true) }; vm.load() },
                            onAcceptWall = { action ->
                                scope.launch {
                                    runCatching { container.repository.acceptWall(action ?: path) }
                                    vm.load()
                                }
                            },
                        )
                    }) }
                    state.comments.isEmpty() -> item(key = "_no_comments") { EmptyState("No comments yet") }
                }
                items(visible, key = { it.key }, contentType = { it::class }) { node ->
                    if (node.depth == 0 && node !== visible.firstOrNull()) {
                        HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    when (node) {
                        is Comment -> CommentRow(node, node.id in state.collapsed, onToggle = { vm.toggleCollapsed(node.id) })
                        is MoreComments -> MoreCommentsRow(node, loading = state.loadingMoreKey == node.key, onLoadCursor = { vm.loadMore(node) })
                    }
                }
                if (state.moreError != null) {
                    item(key = "_more_error") { FooterError(state.moreError) { (state.comments.lastOrNull() as? MoreComments)?.let(vm::loadMore) } }
                }
            }
        }
    }
}

@Composable
private fun PostDetail(post: Post, settings: AppSettings) {
    val navigator = LocalNavigator.current
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Column(Modifier.padding(start = 16.dp, end = 4.dp)) {
            PostMetaRow(post, showCommunity = true)
            post.authorFlair?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            post.title,
            Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        PostTags(post, Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))

        DetailMedia(post, settings)

        if (post.body.isNotEmpty()) {
            RichContent(post.body, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        post.poll?.let { PollView(it, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }

        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Stat(Icons.Outlined.ArrowUpward, post.score)
            Spacer(Modifier.width(16.dp))
            post.upvoteRatio?.let {
                Stat(Icons.Outlined.ThumbUp, "$it%")
                Spacer(Modifier.width(16.dp))
            }
            Stat(Icons.AutoMirrored.Outlined.Comment, post.commentCount.ifBlank { "0" })
            Spacer(Modifier.weight(1f))
            SaveButton(post, iconSize = 24.dp)
            IconButton(onClick = { navigator.share(navigator.redditUrl(post.permalink), post.title) }) {
                Icon(Icons.Outlined.Share, "Share", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DetailMedia(post: Post, settings: AppSettings) {
    val navigator = LocalNavigator.current
    val hidden = post.isHiddenMedia(settings)
    val label = if (post.isNsfw) "NSFW" else "Spoiler"
    when (post.type) {
        PostType.IMAGE -> post.imageUrl?.let { url ->
            SensitiveGate(hidden, label, "d_img_${post.id}") { blurred ->
                AutoSizeImage(
                    url = url,
                    contentDescription = post.title,
                    minAspectRatio = 0.5f,
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    blurred = blurred,
                    onClick = { navigator.openImage(url) },
                )
            }
        }
        PostType.VIDEO, PostType.GIF -> post.video?.let { video ->
            val autoplay = rememberAutoplayAllowed(settings)
            var playing by rememberSaveable(post.id) { mutableStateOf(autoplay) }
            val ratio = if (video.width > 0 && video.height > 0) video.width.toFloat() / video.height else 16f / 9f
            SensitiveGate(hidden, label, "d_vid_${post.id}") { blurred ->
                if (playing && !blurred) {
                    Box(Modifier.fillMaxWidth().aspectRatio(ratio.coerceIn(0.56f, 2.4f)).background(Color.Black)) {
                        VideoPlayer(
                            video,
                            Modifier.fillMaxSize(),
                            autoplay = true,
                            loop = post.type == PostType.GIF,
                            startMuted = settings.startMuted,
                            onFullscreen = { pos ->
                                navigator.openMedia(MediaRequest.Video(video, post.type == PostType.GIF, pos))
                            },
                        )
                    }
                } else {
                    VideoPoster(video, blurred, onClick = { playing = true })
                }
            }
        }
        PostType.GALLERY -> SensitiveGate(hidden, label, "d_gal_${post.id}") { blurred ->
            if (post.gallery.isNotEmpty()) {
                GalleryPager(post.gallery, blurred, onOpen = { i -> navigator.openMedia(MediaRequest.Images(post.gallery, i)) })
            } else if (post.thumbnailUrl != null) {
                AutoSizeImage(post.thumbnailUrl, post.title, blurred = blurred)
            }
        }
        PostType.LINK -> LinkCard(
            post,
            onClick = { post.linkUrl?.let(navigator::openLink) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        PostType.SELF -> Unit
    }
}

@Composable
private fun PollView(poll: Poll, modifier: Modifier = Modifier) {
    val max = poll.options.maxOfOrNull { it.votes?.replace(",", "")?.toIntOrNull() ?: 0 } ?: 0
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(poll.summary, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            poll.options.forEach { opt ->
                val votes = opt.votes?.replace(",", "")?.toIntOrNull()
                Column {
                    Row {
                        Text(opt.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (votes != null && votes == max && max > 0) FontWeight.Bold else FontWeight.Normal)
                        opt.votes?.let { Text(it, style = MaterialTheme.typography.labelLarge) }
                    }
                    if (votes != null && max > 0) {
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier.fillMaxWidth(votes.toFloat() / max).height(6.dp).clip(RoundedCornerShape(3.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
        }
    }
}
