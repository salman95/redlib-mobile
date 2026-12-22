package app.redlib.mobile.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.redlib.mobile.data.model.UserInfo
import app.redlib.mobile.ui.components.CommunityAvatar
import app.redlib.mobile.ui.components.FeedList
import app.redlib.mobile.ui.components.SortMenuButton
import app.redlib.mobile.ui.components.UserSorts
import app.redlib.mobile.ui.components.sortLabel
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.viewmodel.FeedViewModel

private val Listings = listOf("overview" to "Overview", "submitted" to "Posts", "comments" to "Comments")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScreen(name: String) {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(0) }
    val listing = Listings[tab].first
    val vm: FeedViewModel = viewModel(key = "user:$name:$listing") {
        FeedViewModel({ s, t, a -> container.repository.user(name, listing, s, t, a) }, "new", "all")
    }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(settings.contentKey) { vm.onContentKey(settings.contentKey) }

    // Profile header survives tab switches even though each tab has its own view model.
    var user by remember { mutableStateOf<UserInfo?>(null) }
    LaunchedEffect(state.user) { state.user?.let { user = it } }

    var menu by remember { mutableStateOf(false) }
    val scroll = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val followKey = "u_$name"

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = navigator::back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = {
                    Column {
                        Text("u/$name")
                        Text(sortLabel(state.sort), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    SortMenuButton(UserSorts, state.sort, onSelect = vm::setSort)
                    androidx.compose.foundation.layout.Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (settings.isSubscribed(followKey)) "Unfollow" else "Follow (adds posts to Home)") },
                                onClick = { menu = false; container.settings.toggleSubscription(followKey) },
                            )
                            DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; navigator.share(navigator.redditUrl("/user/$name")) })
                            DropdownMenuItem(text = { Text("Open in browser") }, onClick = { menu = false; navigator.openExternal(navigator.instanceUrl("/user/$name")) })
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
            header = {
                user?.let { u -> item(key = "user_header") { UserHeader(u) } }
                item(key = "tabs") {
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Listings.forEachIndexed { i, (_, label) ->
                            Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) })
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun UserHeader(user: UserInfo) {
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CommunityAvatar(user.name, user.iconUrl, 64.dp)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(user.title.ifBlank { user.name }, style = MaterialTheme.typography.titleLarge)
                Text("u/${user.name}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${user.karma} karma · since ${user.created}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (user.description.isNotBlank()) {
            Text(user.description, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
