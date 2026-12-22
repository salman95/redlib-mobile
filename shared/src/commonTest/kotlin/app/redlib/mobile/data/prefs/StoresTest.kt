package app.redlib.mobile.data.prefs

import app.redlib.mobile.data.model.PostType
import app.redlib.mobile.platform.KeyValueStore
import app.redlib.mobile.platform.TextFile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoresTest {

    private class MemoryStore : KeyValueStore {
        val values = mutableMapOf<String, Any>()
        override fun getString(key: String) = values[key] as String?
        override fun getBoolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
        override fun putAll(values: Map<String, Any>) { this.values += values }
    }

    private class MemoryFile(var text: String?) : TextFile {
        override fun read() = text
        override fun write(text: String) { this.text = text }
    }

    @Test
    fun settingsSurviveARestart() {
        val prefs = MemoryStore()
        val store = SettingsStore(prefs)
        assertEquals(AppSettings(), store.current)
        store.update { it.copy(instanceUrl = "http://h:1", themeMode = ThemeMode.DARK, startMuted = false, autoplay = AutoplayMode.ALWAYS) }
        store.subscribe("rust")
        store.subscribe("Android")
        store.toggleFilter("pics")
        assertEquals(store.current, SettingsStore(prefs).current)
        assertEquals(listOf("Android", "rust"), store.current.subscriptions)
        assertEquals("Android+rust", prefs.values["subscriptions"])
    }

    /** Exactly what version 1.0.8 for Android wrote with org.json. */
    @Test
    fun readsSavedPostsFromEarlierVersions() {
        val old = """[{"id":"1abc","title":"A \"title\"","community":"pics","author":"bob","permalink":"\/r\/pics\/comments\/1abc\/a\/",""" +
            """"previewImage":null,"type":"IMAGE","domain":null,"nsfw":true,"spoiler":false,"flair":"OC","score":"1.2k","comments":"34","savedAt":1766200000000},""" +
            """{"title":"no id, skipped"},{"id":"2","permalink":"/x","type":"HOLOGRAM"}]"""
        val saved = decodeSaved(old)
        assertEquals(listOf("1abc", "2"), saved.map { it.id })
        val first = saved[0]
        assertEquals("A \"title\"", first.title)
        assertEquals("/r/pics/comments/1abc/a/", first.permalink)
        assertEquals(PostType.IMAGE, first.type)
        assertTrue(first.isNsfw)
        assertEquals("OC", first.flair)
        assertEquals("34", first.commentCount)
        assertEquals(1766200000000, first.savedAt)
        assertEquals(PostType.SELF, saved[1].type)
        assertEquals(saved, decodeSaved(encodeSaved(saved)))
    }

    @Test
    fun saveRemoveUndo() {
        val file = MemoryFile("not json")
        val store = SavedStore(file)
        assertTrue(store.saved.value.isEmpty())
        store.save(SavedPost(id = "a", permalink = "/a", savedAt = 1))
        store.save(SavedPost(id = "b", permalink = "/b", savedAt = 2))
        assertEquals(listOf("b", "a"), store.saved.value.map { it.id })
        val removed = store.saved.value[0]
        store.remove("b")
        assertFalse(store.isSaved("b"))
        store.restore(removed)
        assertEquals(listOf("b", "a"), SavedStore(file).saved.value.map { it.id })
    }

    @Test
    fun subscriptionImport() {
        val link = "http://192.168.1.20:8080/settings/restore/?theme=dark&layout=card&subscriptions=memes%2Bu_spez&filters="
        assertEquals(listOf("memes", "u_spez"), SettingsStore.parseSubscriptionImport(link))
        assertEquals(listOf("linux", "android", "selfhosted", "rust"), SettingsStore.parseSubscriptionImport("linux+android, selfhosted\nr/rust"))
    }
}
