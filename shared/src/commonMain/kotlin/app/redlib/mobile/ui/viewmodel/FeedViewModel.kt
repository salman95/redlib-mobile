package app.redlib.mobile.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redlib.mobile.data.model.FeedItem
import app.redlib.mobile.data.model.ListingPage
import app.redlib.mobile.data.model.SubredditInfo
import app.redlib.mobile.data.model.SubredditResult
import app.redlib.mobile.data.model.UserInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedUiState(
    val items: List<FeedItem> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: Throwable? = null,
    val pageError: Throwable? = null,
    val endReached: Boolean = false,
    val sort: String = "hot",
    val timeframe: String? = null,
    val subreddit: SubredditInfo? = null,
    val user: UserInfo? = null,
    val subredditResults: List<SubredditResult> = emptyList(),
    val notice: String? = null,
)

typealias PageLoader = suspend (sort: String, timeframe: String?, after: String?) -> ListingPage

/** Infinite-scrolling listing used by home, subreddit, user and search screens. */
class FeedViewModel(
    private val loader: PageLoader,
    initialSort: String,
    initialTimeframe: String? = null,
) : ViewModel() {

    private val _state = MutableStateFlow(FeedUiState(sort = initialSort, timeframe = initialTimeframe))
    val state: StateFlow<FeedUiState> = _state.asStateFlow()

    private var after: String? = null
    private var job: Job? = null
    private var contentKey: String? = null

    init {
        refresh()
    }

    fun refresh() {
        job?.cancel()
        after = null
        _state.update {
            it.copy(
                isLoading = it.items.isEmpty(),
                isRefreshing = it.items.isNotEmpty(),
                isLoadingMore = false,
                error = null,
                pageError = null,
                endReached = false,
            )
        }
        job = viewModelScope.launch {
            val s = _state.value
            try {
                val page = loader(s.sort, s.timeframe, null)
                after = page.after
                _state.update {
                    it.copy(
                        items = page.items.distinctBy { item -> item.key },
                        isLoading = false,
                        isRefreshing = false,
                        endReached = page.after == null,
                        sort = page.sort ?: it.sort,
                        subreddit = page.subreddit ?: it.subreddit,
                        user = page.user ?: it.user,
                        subredditResults = page.subredditResults,
                        notice = page.notice,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(isLoading = false, isRefreshing = false, error = e) }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        val cursor = after
        if (s.isLoading || s.isRefreshing || s.isLoadingMore || s.endReached || s.error != null || cursor == null) return
        if (job?.isActive == true) return
        _state.update { it.copy(isLoadingMore = true, pageError = null) }
        job = viewModelScope.launch {
            try {
                val page = loader(s.sort, s.timeframe, cursor)
                after = page.after
                _state.update {
                    val known = it.items.mapTo(HashSet()) { item -> item.key }
                    val fresh = page.items.filter { item -> item.key !in known }
                    it.copy(
                        items = it.items + fresh,
                        isLoadingMore = false,
                        // The same cursor again means the server has nothing new.
                        endReached = page.after == null || page.after == cursor || page.items.isEmpty(),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(isLoadingMore = false, pageError = e) }
            }
        }
    }

    fun setSort(sort: String, timeframe: String?) {
        if (sort == _state.value.sort && timeframe == _state.value.timeframe) return
        _state.update { it.copy(sort = sort, timeframe = timeframe, items = emptyList()) }
        refresh()
    }

    /** Reload when something that changes the server's output (NSFW, filters, instance) changed. */
    fun onContentKey(key: String) {
        val previous = contentKey
        contentKey = key
        if (previous != null && previous != key) {
            _state.update { it.copy(items = emptyList()) }
            refresh()
        }
    }
}
