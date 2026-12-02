package app.redlib.mobile.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.redlib.mobile.data.model.Comment
import app.redlib.mobile.data.model.CommentNode
import app.redlib.mobile.data.model.MoreComments
import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.repo.RedlibRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PostUiState(
    val post: Post? = null,
    val comments: List<CommentNode> = emptyList(),
    val sort: String = "confidence",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: Throwable? = null,
    val collapsed: Set<String> = emptySet(),
    val loadingMoreKey: String? = null,
    val moreError: Throwable? = null,
    val isSingleThread: Boolean = false,
    val hasParentContext: Boolean = false,
)

class PostViewModel(
    private val repo: RedlibRepository,
    private val path: String,
    initialSort: String,
    cachedPost: Post?,
) : ViewModel() {

    private val _state = MutableStateFlow(PostUiState(post = cachedPost, sort = initialSort))
    val state: StateFlow<PostUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        load()
    }

    fun refresh() = load(refreshing = true)

    fun load(refreshing: Boolean = false) {
        job?.cancel()
        _state.update { it.copy(isLoading = !refreshing, isRefreshing = refreshing, error = null) }
        job = viewModelScope.launch {
            try {
                val page = repo.post(path, _state.value.sort)
                _state.update {
                    it.copy(
                        post = page.post,
                        comments = page.comments,
                        sort = page.commentSort.ifBlank { it.sort },
                        isLoading = false,
                        isRefreshing = false,
                        collapsed = collectCollapsed(page.comments),
                        isSingleThread = page.isSingleThread,
                        hasParentContext = page.hasParentContext,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(isLoading = false, isRefreshing = false, error = e) }
            }
        }
    }

    fun setSort(sort: String) {
        if (sort == _state.value.sort) return
        _state.update { it.copy(sort = sort, comments = emptyList()) }
        load()
    }

    fun toggleCollapsed(id: String) {
        _state.update { s -> s.copy(collapsed = if (id in s.collapsed) s.collapsed - id else s.collapsed + id) }
    }

    /** Loads the next page of top-level comments and splices it in place of the cursor link. */
    fun loadMore(more: MoreComments) {
        val cursor = more.cursor ?: return
        val permalink = _state.value.post?.permalink?.takeIf { it.isNotBlank() } ?: path
        if (_state.value.loadingMoreKey != null) return
        _state.update { it.copy(loadingMoreKey = more.key, moreError = null) }
        viewModelScope.launch {
            try {
                val next = repo.moreComments(permalink, _state.value.sort, cursor)
                _state.update { s ->
                    val known = s.comments.mapTo(HashSet()) { it.key }
                    val fresh = next.filter { it.key !in known }
                    val idx = s.comments.indexOfFirst { it.key == more.key }
                    val merged = if (idx >= 0) {
                        s.comments.subList(0, idx) + fresh + s.comments.subList(idx + 1, s.comments.size)
                    } else {
                        s.comments + fresh
                    }
                    s.copy(comments = merged, loadingMoreKey = null, collapsed = s.collapsed + collectCollapsed(fresh))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _state.update { it.copy(loadingMoreKey = null, moreError = e) }
            }
        }
    }

    private fun collectCollapsed(nodes: List<CommentNode>): Set<String> {
        val out = HashSet<String>()
        fun walk(list: List<CommentNode>) {
            for (n in list) if (n is Comment) {
                if (n.collapsedByDefault && !n.highlighted) out += n.id
                walk(n.replies)
            }
        }
        walk(nodes)
        return out
    }
}

/** A comment tree flattened for a LazyColumn, honouring collapsed threads. */
fun flattenComments(nodes: List<CommentNode>, collapsed: Set<String>): List<CommentNode> {
    val out = ArrayList<CommentNode>()
    val seen = HashSet<String>()
    fun walk(list: List<CommentNode>) {
        for (n in list) {
            if (!seen.add(n.key)) continue // LazyColumn keys must be unique
            out += n
            if (n is Comment && n.id !in collapsed) walk(n.replies)
        }
    }
    walk(nodes)
    return out
}
