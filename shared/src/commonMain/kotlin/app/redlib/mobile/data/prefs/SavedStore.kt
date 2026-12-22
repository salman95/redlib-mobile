package app.redlib.mobile.data.prefs

import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.model.PostType
import app.redlib.mobile.platform.TextFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlin.time.Clock

/**
 * A post the user saved. Redlib has no accounts, so saved posts live on the phone, like
 * subscriptions. Only a small snapshot is kept; opening it loads the live post from the instance.
 *
 * The JSON names are the file format of existing installs, so don't change them.
 */
@Serializable
data class SavedPost(
    val id: String,
    val title: String = "",
    val community: String = "",
    val author: String = "",
    val permalink: String,
    val previewImage: String? = null,
    val type: PostType = PostType.SELF,
    val domain: String? = null,
    @SerialName("nsfw") val isNsfw: Boolean = false,
    @SerialName("spoiler") val isSpoiler: Boolean = false,
    val flair: String? = null,
    val score: String = "",
    @SerialName("comments") val commentCount: String = "",
    val savedAt: Long = 0,
) {
    val communityLabel: String get() = if (community.startsWith("u_")) "u/${community.drop(2)}" else "r/$community"

    companion object {
        fun from(post: Post, now: Long = Clock.System.now().toEpochMilliseconds()) = SavedPost(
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

/** Main thread only. */
class SavedStore(private val file: TextFile) {

    private val state = MutableStateFlow(decodeSaved(file.read().orEmpty()))
    private val ids = MutableStateFlow<Set<String>>(state.value.mapTo(HashSet()) { it.id })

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

    private fun set(list: List<SavedPost>) {
        state.value = list
        ids.value = list.mapTo(HashSet()) { it.id }
        file.write(encodeSaved(list))
    }
}

private val SavedJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true // an unknown post type falls back to SELF
    encodeDefaults = true
}

internal fun encodeSaved(list: List<SavedPost>): String = SavedJson.encodeToString(list)

/** Entries that can't be read are skipped, so one bad entry never loses the rest. */
internal fun decodeSaved(json: String): List<SavedPost> {
    if (json.isBlank()) return emptyList()
    val entries = runCatching { SavedJson.parseToJsonElement(json).jsonArray }.getOrNull() ?: return emptyList()
    return entries
        .mapNotNull { runCatching { SavedJson.decodeFromJsonElement<SavedPost>(it) }.getOrNull() }
        .filter { it.id.isNotBlank() && it.permalink.isNotBlank() }
}
