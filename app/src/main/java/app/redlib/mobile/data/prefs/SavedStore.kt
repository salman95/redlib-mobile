package app.redlib.mobile.data.prefs

import android.content.Context
import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.model.PostType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

/**
 * A post the user saved. Redlib has no accounts, so saved posts live on the phone, like
 * subscriptions. Only a small snapshot is kept; opening it loads the live post from the instance.
 */
data class SavedPost(
    val id: String,
    val title: String,
    val community: String,
    val author: String,
    val permalink: String,
    val previewImage: String?,
    val type: PostType,
    val domain: String?,
    val isNsfw: Boolean,
    val isSpoiler: Boolean,
    val flair: String?,
    val score: String,
    val commentCount: String,
    val savedAt: Long,
) {
    val communityLabel: String get() = if (community.startsWith("u_")) "u/${community.drop(2)}" else "r/$community"

    companion object {
        fun from(post: Post, now: Long = System.currentTimeMillis()) = SavedPost(
            id = post.id,
            title = post.title,
            community = post.community,
            author = post.author,
            permalink = post.permalink,
            previewImage = post.previewImage,
            type = post.type,
            domain = post.domain,
            isNsfw = post.isNsfw,
            isSpoiler = post.isSpoiler,
            flair = post.flair?.text,
            score = post.score,
            commentCount = post.commentCount,
            savedAt = now,
        )
    }
}

class SavedStore(context: Context) {

    private val file = File(context.filesDir, "saved_posts.json")
    private val writer = Executors.newSingleThreadExecutor()
    private val state = MutableStateFlow(load())
    private val ids = MutableStateFlow(state.value.mapTo(HashSet()) { it.id })

    /** Newest first. */
    val saved: StateFlow<List<SavedPost>> = state.asStateFlow()
    val savedIds: StateFlow<Set<String>> = ids.asStateFlow()

    fun isSaved(id: String): Boolean = id in ids.value

    fun toggle(post: Post) {
        if (isSaved(post.id)) remove(post.id) else save(SavedPost.from(post))
    }

    fun save(item: SavedPost) = set(listOf(item) + state.value.filterNot { it.id == item.id })

    fun remove(id: String) = set(state.value.filterNot { it.id == id })

    /** Puts a removed item back where it was (for "Undo"). */
    fun restore(item: SavedPost) = set((state.value.filterNot { it.id == item.id } + item).sortedByDescending { it.savedAt })

    @Synchronized
    private fun set(list: List<SavedPost>) {
        state.value = list
        ids.value = list.mapTo(HashSet()) { it.id }
        val json = encode(list)
        writer.execute { runCatching { file.writeText(json) } }
    }

    private fun load(): List<SavedPost> = runCatching {
        if (!file.exists()) return emptyList()
        val array = JSONArray(file.readText())
        (0 until array.length()).mapNotNull { i -> decode(array.optJSONObject(i)) }
    }.getOrDefault(emptyList())

    private fun encode(list: List<SavedPost>): String {
        val array = JSONArray()
        list.forEach { p ->
            array.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title)
                    .put("community", p.community)
                    .put("author", p.author)
                    .put("permalink", p.permalink)
                    .put("previewImage", p.previewImage ?: JSONObject.NULL)
                    .put("type", p.type.name)
                    .put("domain", p.domain ?: JSONObject.NULL)
                    .put("nsfw", p.isNsfw)
                    .put("spoiler", p.isSpoiler)
                    .put("flair", p.flair ?: JSONObject.NULL)
                    .put("score", p.score)
                    .put("comments", p.commentCount)
                    .put("savedAt", p.savedAt),
            )
        }
        return array.toString()
    }

    private fun decode(o: JSONObject?): SavedPost? {
        if (o == null) return null
        val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
        val permalink = o.optString("permalink").takeIf { it.isNotBlank() } ?: return null
        fun optStringOrNull(key: String) = if (o.isNull(key)) null else o.optString(key).takeIf { it.isNotBlank() }
        return SavedPost(
            id = id,
            title = o.optString("title"),
            community = o.optString("community"),
            author = o.optString("author"),
            permalink = permalink,
            previewImage = optStringOrNull("previewImage"),
            type = PostType.entries.firstOrNull { it.name == o.optString("type") } ?: PostType.SELF,
            domain = optStringOrNull("domain"),
            isNsfw = o.optBoolean("nsfw"),
            isSpoiler = o.optBoolean("spoiler"),
            flair = optStringOrNull("flair"),
            score = o.optString("score"),
            commentCount = o.optString("comments"),
            savedAt = o.optLong("savedAt"),
        )
    }
}
