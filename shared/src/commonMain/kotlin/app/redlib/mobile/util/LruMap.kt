package app.redlib.mobile.util

/** Small least-recently-used cache. Main thread only. */
class LruMap<K, V>(private val maxSize: Int) {
    private val map = LinkedHashMap<K, V>()

    operator fun get(key: K): V? {
        val value = map.remove(key) ?: return null
        map[key] = value // re-insert as the newest entry
        return value
    }

    fun put(key: K, value: V) {
        map.remove(key)
        map[key] = value
        while (map.size > maxSize) map.remove(map.keys.first())
    }
}
