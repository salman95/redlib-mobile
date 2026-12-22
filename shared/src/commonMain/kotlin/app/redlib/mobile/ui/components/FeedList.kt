package app.redlib.mobile.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.redlib.mobile.data.prefs.AppSettings
import app.redlib.mobile.ui.viewmodel.FeedUiState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

/**
 * Pull-to-refresh list of posts/comments with infinite scrolling.
 * [padding] is the Scaffold's inner padding.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedList(
    state: FeedUiState,
    settings: AppSettings,
    padding: PaddingValues,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    showCommunity: Boolean = true,
    emptyText: String = "Nothing here yet",
    errorAction: (@Composable () -> Unit)? = null,
    header: LazyListScope.() -> Unit = {},
) {
    val loadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            (info.totalItemsCount > 0 && last >= info.totalItemsCount - 6) to info.totalItemsCount
        }
            .distinctUntilChanged()
            .filter { it.first }
            .collect { loadMore() }
    }

    val autoplayAllowed = rememberAutoplayAllowed(settings)
    val activeVideo by rememberActiveVideoKey(listState, state.items)

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
    ) {
        CompositionLocalProvider(LocalAutoplayKey provides if (autoplayAllowed) activeVideo else null) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 4.dp, bottom = padding.calculateBottomPadding() + 12.dp),
        ) {
            header()
            when {
                state.isLoading && state.items.isEmpty() -> item(key = "loading") { LoadingState() }
                state.error != null && state.items.isEmpty() -> item(key = "error") {
                    ErrorState(state.error, onRetry = onRefresh, action = errorAction)
                }
                state.items.isEmpty() -> item(key = "empty") { EmptyState(state.notice ?: emptyText) }
            }
            items(state.items, key = { it.key }, contentType = { it::class }) { item ->
                FeedItemView(item, settings, showCommunity)
            }
            if (state.items.isNotEmpty()) {
                when {
                    state.isLoadingMore -> item(key = "more") { FooterLoading() }
                    state.pageError != null -> item(key = "more_error") { FooterError(state.pageError, onLoadMore) }
                    state.endReached -> item(key = "end") { EmptyState("You've reached the end") }
                }
            }
        }
        }
    }
}
