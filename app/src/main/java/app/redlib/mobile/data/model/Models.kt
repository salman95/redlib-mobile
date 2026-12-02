package app.redlib.mobile.data.model

import app.redlib.mobile.data.parser.ContentBlock

enum class PostType { SELF, IMAGE, VIDEO, GIF, GALLERY, LINK }

data class Flair(
    val text: String,
    /** CSS colour string as Redlib emits it (e.g. "#ffffff", "black"), may be blank. */
    val textColor: String,
    val backgroundColor: String,
)

data class VideoMedia(
    val mp4Url: String?,
    val hlsUrl: String?,
    val posterUrl: String?,
    val width: Int,
    val height: Int,
)

data class GalleryItem(
    val url: String,
    val caption: String? = null,
    val outboundUrl: String? = null,
)

data class PollOption(val text: String, val votes: String?)

data class Poll(val summary: String, val options: List<PollOption>)

data class Post(
    val id: String,
    val title: String,
    /** Subreddit name without prefix, or "u_name" for posts on a user profile. */
    val community: String,
    val author: String,
    val authorDistinguished: String?,
    val authorFlair: String?,
    val relativeTime: String,
    val createdAt: String,
    val flair: Flair?,
    val isNsfw: Boolean,
    val isSpoiler: Boolean,
    val isStickied: Boolean,
    /** Path on the instance, e.g. /r/android/comments/abc123/some_title/ */
    val permalink: String,
    val score: String,
    val scoreExact: String,
    val commentCount: String,
    val commentCountExact: String,
    val type: PostType,
    val imageUrl: String?,
    val video: VideoMedia?,
    val thumbnailUrl: String?,
    val linkUrl: String?,
    val domain: String?,
    val gallery: List<GalleryItem>,
    val body: List<ContentBlock>,
    val bodyPreview: String,
    val upvoteRatio: String?,
    val poll: Poll?,
) {
    val isProfilePost: Boolean get() = community.startsWith("u_")
    val communityLabel: String get() = if (isProfilePost) "u/${community.drop(2)}" else "r/$community"

    /** Best image to show as a small preview (compact layout, link cards). */
    val previewImage: String?
        get() = when (type) {
            PostType.IMAGE -> imageUrl ?: thumbnailUrl
            PostType.VIDEO, PostType.GIF -> video?.posterUrl ?: thumbnailUrl
            PostType.GALLERY -> gallery.firstOrNull()?.url ?: thumbnailUrl
            else -> thumbnailUrl
        }
}

sealed interface CommentNode {
    val key: String
    val depth: Int
}

data class Comment(
    val id: String,
    val author: String,
    val isDeletedAuthor: Boolean,
    val distinguished: String?,
    val isOp: Boolean,
    val authorFlair: String?,
    val relativeTime: String,
    val createdAt: String,
    val edited: String?,
    val score: String,
    val scoreExact: String,
    val body: List<ContentBlock>,
    val isFiltered: Boolean,
    val collapsedByDefault: Boolean,
    val highlighted: Boolean,
    override val depth: Int,
    val replies: List<CommentNode>,
) : CommentNode {
    override val key: String get() = id

    fun descendantCount(): Int = replies.sumOf { if (it is Comment) 1 + it.descendantCount() else 0 }
}

data class MoreComments(
    /** Thread path for "more replies", or null when this is a top-level cursor link. */
    val threadPath: String?,
    /** Base64 + percent-encoded cursor for loading the next page of top-level comments. */
    val cursor: String?,
    val count: Int,
    override val depth: Int,
    override val key: String,
) : CommentNode

/** A comment as it appears in a user's profile or in search results. */
data class UserComment(
    val id: String,
    val linkTitle: String,
    val permalink: String,
    val community: String,
    val relativeTime: String,
    val score: String,
    val body: List<ContentBlock>,
)

sealed interface FeedItem {
    val key: String

    data class PostItem(val post: Post) : FeedItem {
        override val key: String get() = "p_" + post.id
    }

    data class CommentItem(val comment: UserComment) : FeedItem {
        override val key: String get() = "c_" + comment.id + comment.permalink.hashCode()
    }
}

data class SubredditInfo(
    val name: String,
    val title: String,
    val iconUrl: String?,
    val description: String,
    val members: String,
    val membersExact: String,
    val active: String,
    val activeExact: String,
    val sidebar: List<ContentBlock>,
    val hasWiki: Boolean,
)

data class UserInfo(
    val name: String,
    val title: String,
    val iconUrl: String?,
    val description: String,
    val karma: String,
    val created: String,
)

data class SubredditResult(
    val name: String,
    val path: String,
    val iconUrl: String?,
    val members: String,
    val description: String,
)

data class ListingPage(
    val items: List<FeedItem>,
    val after: String?,
    val before: String?,
    val sort: String?,
    val timeframe: String?,
    val subreddit: SubredditInfo?,
    val user: UserInfo?,
    val subredditResults: List<SubredditResult>,
    /** Informational notice from the page (e.g. "No posts were found."). */
    val notice: String?,
)

data class PostPage(
    val post: Post,
    val comments: List<CommentNode>,
    val commentSort: String,
    val isSingleThread: Boolean,
    val hasParentContext: Boolean,
)

data class InstanceInfo(val packageName: String, val version: String, val gitCommit: String)
