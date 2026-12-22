package app.redlib.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.redlib.mobile.data.model.SubredditInfo
import app.redlib.mobile.data.parser.RedlibPageException
import app.redlib.mobile.ui.components.CommunityAvatar
import app.redlib.mobile.ui.components.FeedList
import app.redlib.mobile.ui.components.MainBottomBar
import app.redlib.mobile.ui.components.MainTab
import app.redlib.mobile.ui.components.PostSorts
import app.redlib.mobile.ui.components.RichContent
import app.redlib.mobile.ui.components.SortMenuButton
import app.redlib.mobile.ui.components.sortLabel
import app.redlib.mobile.ui.components.timeframeLabel
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.viewmodel.FeedUiState
import app.redlib.mobile.ui.viewmodel.FeedViewModel
import kotlinx.coroutines.launch

private fun FeedUiState.sortSubtitle(): String =
    sortLabel(sort) + (timeframe?.takeIf { sort == "top" || sort == "controversial" }?.let { " · " + timeframeLabel(it) } ?: "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen() {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    var feed by rememberSaveable { mutableStateOf("home") }
    val target = when (feed) {
        "home" -> settings.subscriptions.joinToString("+").ifBlank { "popular" }
        else -> feed
    }
    val vm: FeedViewModel = viewModel(key = "home:$target") {
        FeedViewModel({ s, t, a -> container.repository.subreddit(target, s, t, a) }, settings.defaultSort, "day")
    }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(settings.contentKey) { vm.onContentKey(settings.contentKey) }

    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var feedMenu by remember { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Box {
                        TextButton(onClick = { feedMenu = true }) {
                            Column {
                                Text(
                                    when (feed) { "popular" -> "Popular"; "all" -> "All"; else -> "Home" },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(state.sortSubtitle(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Filled.ArrowDropDown, null, tint = MaterialTheme.colorScheme.onSurface)
                        }
                        DropdownMenu(expanded = feedMenu, onDismissRequest = { feedMenu = false }) {
                            listOf("home" to "Home", "popular" to "Popular", "all" to "All").forEach { (key, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    trailingIcon = { if (feed == key) Icon(Icons.Filled.Check, null) },
                                    onClick = { feedMenu = false; feed = key },
                                )
                            }
                        }
                    }
                },
                actions = {
                    SortMenuButton(PostSorts, state.sort, onSelect = vm::setSort)
                },
                scrollBehavior = scroll,
            )
        },
        bottomBar = { MainBottomBar(MainTab.HOME) },
    ) { padding ->
        FeedList(
            state = state,
            settings = settings,
            padding = padding,
            onRefresh = vm::refresh,
            onLoadMore = vm::loadMore,
            emptyText = if (feed == "home" && settings.subscriptions.isEmpty()) "No posts" else "Nothing here yet",
            header = {
                if (feed == "home" && settings.subscriptions.isEmpty()) {
                    item(key = "hint") {
                        Text(
                            "You're seeing r/popular. Subscribe to communities to build your home feed.",
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubredditScreen(name: String) {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm: FeedViewModel = viewModel(key = "sub:$name") {
        FeedViewModel({ s, t, a -> container.repository.subreddit(name, s, t, a) }, settings.defaultSort, "day")
    }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(settings.contentKey) { vm.onContentKey(settings.contentKey) }

    val info = state.subreddit
    val canonical = info?.name?.takeIf { it.isNotBlank() } ?: name
    val isMulti = name.contains('+') || name.equals("popular", true) || name.equals("all", true)
    var showAbout by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val scope = rememberCoroutineScope()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = {
                    Column {
                        Text(if (name.contains('+')) "Multireddit" else "r/$canonical", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(state.sortSubtitle(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    if (!isMulti) {
                        IconButton(onClick = { navigator.openSearch(subreddit = canonical) }) { Icon(Icons.Outlined.Search, "Search in r/$canonical") }
                    }
                    SortMenuButton(PostSorts, state.sort, onSelect = vm::setSort)
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (info != null) {
                                DropdownMenuItem(text = { Text("About community") }, leadingIcon = { Icon(Icons.Outlined.Info, null) }, onClick = { menu = false; showAbout = true })
                            }
                            if (!isMulti) {
                                DropdownMenuItem(
                                    text = { Text(if (settings.isFiltered(canonical)) "Unfilter r/$canonical" else "Filter r/$canonical from feeds") },
                                    onClick = { menu = false; container.settings.toggleFilter(canonical) },
                                )
                            }
                            DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; navigator.share(navigator.redditUrl("/r/$name")) })
                            DropdownMenuItem(text = { Text("Open in browser") }, onClick = { menu = false; navigator.openExternal(navigator.instanceUrl("/r/$name")) })
                        }
                    }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        FeedList(
            state = state,
            settings = settings,
            padding = padding,
            onRefresh = vm::refresh,
            onLoadMore = vm::loadMore,
            showCommunity = isMulti,
            errorAction = {
                GateAction(
                    error = state.error,
                    onShowNsfw = { container.settings.update { it.copy(showNsfw = true) } },
                    onAcceptWall = { action ->
                        scope.launch {
                            runCatching { container.repository.acceptWall(action ?: "/r/$name") }
                            vm.refresh()
                        }
                    },
                )
            },
            header = {
                if (info != null && !isMulti) {
                    item(key = "header") {
                        SubredditHeader(
                            info = info,
                            subscribed = settings.isSubscribed(canonical),
                            onToggleSubscribe = { container.settings.toggleSubscription(canonical) },
                            onAbout = { showAbout = true },
                        )
                    }
                } else if (info == null && !isMulti && state.items.isNotEmpty()) {
                    item(key = "header_min") {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                            SubscribeButton(settings.isSubscribed(canonical)) { container.settings.toggleSubscription(canonical) }
                        }
                    }
                }
            },
        )
    }

    if (showAbout && info != null) {
        ModalBottomSheet(onDismissRequest = { showAbout = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(info.title.ifBlank { "r/${info.name}" }, style = MaterialTheme.typography.titleLarge)
                if (info.description.isNotBlank()) Text(info.description, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${info.membersExact.ifBlank { info.members }} members · ${info.activeExact.ifBlank { info.active }} weekly active",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (info.hasWiki) {
                    OutlinedButton(onClick = { navigator.openExternal(navigator.instanceUrl("/r/${info.name}/wiki/index")) }) { Text("Open wiki") }
                }
                RichContent(info.sidebar)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Extra button under an error for NSFW gates and quarantine walls. */
@Composable
fun GateAction(error: Throwable?, onShowNsfw: () -> Unit, onAcceptWall: (actionPath: String?) -> Unit) {
    val gate = error as? RedlibPageException ?: return
    when (gate.kind) {
        RedlibPageException.Kind.NSFW_GATED -> Button(onClick = onShowNsfw) { Text("Show NSFW content") }
        RedlibPageException.Kind.QUARANTINED -> Button(onClick = { onAcceptWall(gate.actionPath) }) { Text("Continue anyway") }
        else -> Unit
    }
}

@Composable
fun SubscribeButton(subscribed: Boolean, onClick: () -> Unit) {
    if (subscribed) {
        OutlinedButton(onClick = onClick) { Text("Joined") }
    } else {
        FilledTonalButton(onClick = onClick) { Text("Join") }
    }
}

@Composable
private fun SubredditHeader(info: SubredditInfo, subscribed: Boolean, onToggleSubscribe: () -> Unit, onAbout: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CommunityAvatar(info.name, info.iconUrl, 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    info.title.ifBlank { "r/${info.name}" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "r/${info.name} · ${info.members} members · ${info.active} active",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            SubscribeButton(subscribed, onToggleSubscribe)
        }
        if (info.description.isNotBlank()) {
            Text(
                info.description,
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(onClick = onAbout, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
            Text("About & rules", fontWeight = FontWeight.SemiBold)
        }
    }
}
