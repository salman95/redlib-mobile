package app.redlib.mobile.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.redlib.mobile.data.model.SubredditResult
import app.redlib.mobile.ui.components.CommunityAvatar
import app.redlib.mobile.ui.components.EmptyState
import app.redlib.mobile.ui.components.ErrorState
import app.redlib.mobile.ui.components.FeedList
import app.redlib.mobile.ui.components.LoadingState
import app.redlib.mobile.ui.components.MainBottomBar
import app.redlib.mobile.ui.components.MainTab
import app.redlib.mobile.ui.components.SearchSorts
import app.redlib.mobile.ui.components.Timeframes
import app.redlib.mobile.ui.components.sortLabel
import app.redlib.mobile.ui.components.timeframeLabel
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.viewmodel.FeedViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(initialQuery: String, initialSub: String?, isTab: Boolean) {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf(initialQuery) }
    var submitted by rememberSaveable { mutableStateOf(initialQuery) }
    var sub by rememberSaveable { mutableStateOf(initialSub?.takeIf { it.isNotBlank() }) }
    var communities by rememberSaveable { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { if (initialQuery.isBlank()) runCatching { focus.requestFocus() } }

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!isTab) {
                            IconButton(onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                        } else {
                            Spacer(Modifier.width(8.dp))
                        }
                        TextField(
                            value = text,
                            onValueChange = { text = it },
                            modifier = Modifier.weight(1f).padding(end = 8.dp).focusRequester(focus),
                            placeholder = { Text(if (sub != null) "Search r/$sub" else "Search posts and communities") },
                            leadingIcon = { Icon(Icons.Outlined.Search, null) },
                            trailingIcon = {
                                if (text.isNotEmpty()) IconButton(onClick = { text = "" }) { Icon(Icons.Filled.Close, "Clear") }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            colors = TextFieldDefaults.colors(
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                submitted = text.trim()
                                keyboard?.hide()
                            }),
                        )
                    }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        sub?.let { s ->
                            InputChip(
                                selected = true,
                                onClick = { sub = null },
                                label = { Text("r/$s") },
                                trailingIcon = { Icon(Icons.Filled.Close, "Remove", Modifier.size(16.dp)) },
                            )
                        }
                        FilterChip(selected = !communities, onClick = { communities = false }, label = { Text("Posts") })
                        if (sub == null) {
                            FilterChip(selected = communities, onClick = { communities = true }, label = { Text("Communities") })
                        }
                    }
                }
            }
        },
        bottomBar = { if (isTab) MainBottomBar(MainTab.SEARCH) },
    ) { padding ->
        when {
            submitted.isBlank() -> Box(Modifier.fillMaxSize().padding(padding)) {
                EmptyState("Search runs through your Redlib instance.\nTry a topic, or flair:\"Question\" inside a community.")
            }
            communities && sub == null -> CommunityResults(submitted, padding)
            else -> PostResults(submitted, sub, padding)
        }
    }
}

@Composable
private fun PostResults(query: String, sub: String?, padding: PaddingValues) {
    val container = LocalAppContainer.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm: FeedViewModel = viewModel(key = "search:$query:${sub.orEmpty()}") {
        FeedViewModel({ s, t, a -> container.repository.search(query, sub, s, t, a) }, "relevance", "all")
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val navigator = LocalNavigator.current
    LaunchedEffect(settings.contentKey) { vm.onContentKey(settings.contentKey) }
    Column(Modifier.fillMaxSize()) {
        FeedList(
            state = state,
            settings = settings,
            padding = padding,
            onRefresh = vm::refresh,
            onLoadMore = vm::loadMore,
            emptyText = "No results",
            header = {
                item(key = "filters") {
                    SearchSortRow(state.sort, state.timeframe ?: "all", onChange = vm::setSort)
                }
                if (state.subredditResults.isNotEmpty() && sub == null) {
                    item(key = "subs_header") {
                        Text(
                            "Communities",
                            Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    items(state.subredditResults, key = { "sr_" + it.name }) { sr ->
                        CommunityResultRow(sr, settings.isSubscribed(sr.name), onToggle = { container.settings.toggleSubscription(sr.name) }) {
                            navigator.openSubreddit(sr.name)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SearchSortRow(sort: String, timeframe: String, onChange: (String, String?) -> Unit) {
    var sortMenu by remember { mutableStateOf(false) }
    var timeMenu by remember { mutableStateOf(false) }
    Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            FilterChip(
                selected = false,
                onClick = { sortMenu = true },
                label = { Text(sortLabel(sort)) },
                trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
            )
            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                SearchSorts.forEach { s ->
                    DropdownMenuItem(text = { Text(sortLabel(s)) }, onClick = { sortMenu = false; onChange(s, timeframe) })
                }
            }
        }
        if (sort != "new") {
            Box {
                FilterChip(
                    selected = false,
                    onClick = { timeMenu = true },
                    label = { Text(timeframeLabel(timeframe)) },
                    trailingIcon = { Icon(Icons.Filled.ArrowDropDown, null) },
                )
                DropdownMenu(expanded = timeMenu, onDismissRequest = { timeMenu = false }) {
                    Timeframes.forEach { t ->
                        DropdownMenuItem(text = { Text(timeframeLabel(t)) }, onClick = { timeMenu = false; onChange(sort, t) })
                    }
                }
            }
        }
    }
}

@Composable
private fun CommunityResults(query: String, padding: PaddingValues) {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val vm: FeedViewModel = viewModel(key = "srsearch:$query") {
        FeedViewModel({ s, t, a -> container.repository.search(query, null, s, t, a, communitiesOnly = true) }, "relevance", null)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    LazyColumn(
        Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 12.dp),
    ) {
        when {
            state.isLoading -> item { LoadingState() }
            state.error != null -> item { ErrorState(state.error, onRetry = vm::refresh) }
            state.subredditResults.isEmpty() -> item { EmptyState("No communities found") }
        }
        items(state.subredditResults, key = { it.name }) { sr ->
            CommunityResultRow(sr, settings.isSubscribed(sr.name), onToggle = { container.settings.toggleSubscription(sr.name) }) {
                navigator.openSubreddit(sr.name)
            }
        }
    }
}

@Composable
fun CommunityResultRow(sr: SubredditResult, subscribed: Boolean, onToggle: () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CommunityAvatar(sr.name, sr.iconUrl, 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("r/${sr.name}", style = MaterialTheme.typography.titleSmall)
            Text(
                listOf(sr.members.takeIf { it.isNotBlank() }?.let { "$it members" }, sr.description.takeIf { it.isNotBlank() })
                    .filterNotNull().joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        SubscribeButton(subscribed, onToggle)
    }
}
