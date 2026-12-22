package app.redlib.mobile.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.redlib.mobile.ui.components.CommunityAvatar
import app.redlib.mobile.ui.components.EmptyState
import app.redlib.mobile.ui.components.MainBottomBar
import app.redlib.mobile.ui.components.MainTab
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunitiesScreen() {
    val container = LocalAppContainer.current
    val navigator = LocalNavigator.current
    val settings by container.settings.settings.collectAsStateWithLifecycle()
    val savedPosts by container.saved.saved.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun go() {
        val q = query.trim().removePrefix("/").removePrefix("r/")
        if (q.isEmpty()) return
        if (q.matches(Regex("[A-Za-z0-9_+]{2,}"))) navigator.openSubreddit(q) else navigator.openSearch(q)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Communities") }) },
        bottomBar = { MainBottomBar(MainTab.COMMUNITIES) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 12.dp)) {
            item(key = "goto") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Go to r/… or search communities") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        if (query.isNotBlank()) IconButton(onClick = { go() }) { Icon(Icons.AutoMirrored.Filled.ArrowForward, "Go") }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { go() }),
                )
            }
            item(key = "feeds_header") { SectionHeader("Feeds") }
            item(key = "feed_home") {
                ListItem(
                    headlineContent = { Text("Home") },
                    supportingContent = { Text(if (settings.subscriptions.isEmpty()) "Your subscriptions (none yet)" else "${settings.subscriptions.size} communities") },
                    leadingContent = { Icon(Icons.Outlined.Home, null) },
                    modifier = Modifier.clickableRow { navigator.switchTab(MainTab.HOME.navRoute) },
                )
            }
            item(key = "feed_popular") {
                ListItem(
                    headlineContent = { Text("Popular") },
                    leadingContent = { Icon(Icons.AutoMirrored.Filled.TrendingUp, null) },
                    modifier = Modifier.clickableRow { navigator.openSubreddit("popular") },
                )
            }
            item(key = "feed_all") {
                ListItem(
                    headlineContent = { Text("All") },
                    leadingContent = { Icon(Icons.Outlined.Public, null) },
                    modifier = Modifier.clickableRow { navigator.openSubreddit("all") },
                )
            }
            item(key = "feed_saved") {
                ListItem(
                    headlineContent = { Text("Saved posts") },
                    supportingContent = { Text(if (savedPosts.isEmpty()) "Bookmark posts to keep them here" else "${savedPosts.size} saved") },
                    leadingContent = { Icon(Icons.Outlined.BookmarkBorder, null) },
                    modifier = Modifier.clickableRow { navigator.openSaved() },
                )
            }
            item(key = "subs_header") { SectionHeader("Subscribed (${settings.subscriptions.size})") }
            if (settings.subscriptions.isEmpty()) {
                item(key = "subs_empty") {
                    EmptyState("Join communities from their page or from search results, or import your Redlib subscriptions in Settings.")
                }
            }
            items(settings.subscriptions, key = { "s_$it" }) { name ->
                val isUser = name.startsWith("u_")
                val label = if (isUser) "u/${name.removePrefix("u_")}" else "r/$name"
                ListItem(
                    headlineContent = { Text(label) },
                    leadingContent = { CommunityAvatar(name.removePrefix("u_"), null, 36.dp) },
                    trailingContent = {
                        IconButton(onClick = {
                            container.settings.unsubscribe(name)
                            scope.launch {
                                val r = snackbar.showSnackbar("Left $label", actionLabel = "Undo", duration = SnackbarDuration.Short)
                                if (r == SnackbarResult.ActionPerformed) container.settings.subscribe(name)
                            }
                        }) { Icon(Icons.Filled.Close, "Leave", Modifier.size(20.dp)) }
                    },
                    modifier = Modifier.clickableRow {
                        if (isUser) navigator.openUser(name.removePrefix("u_")) else navigator.openSubreddit(name)
                    },
                )
            }
        }
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.clickable(onClick = onClick)
