package app.redlib.mobile.platform

/** Simple persistent settings. SharedPreferences on Android, NSUserDefaults on iOS. */
interface KeyValueStore {
    fun getString(key: String): String?
    fun getBoolean(key: String, default: Boolean): Boolean

    /** Writes all [values] (String or Boolean) at once. */
    fun putAll(values: Map<String, Any>)
}

/** One small text file in the app's private storage. */
interface TextFile {
    fun read(): String?

    /** Writes in the background; writes are applied in order. */
    fun write(text: String)
}
