package app.redlib.mobile.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSSearchPathDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.writeToFile

class UserDefaultsStore : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun getString(key: String): String? = defaults.stringForKey(key)

    override fun getBoolean(key: String, default: Boolean): Boolean =
        if (defaults.objectForKey(key) == null) default else defaults.boolForKey(key)

    override fun putAll(values: Map<String, Any>) = values.forEach { (key, value) ->
        when (value) {
            is Boolean -> defaults.setBool(value, key)
            else -> defaults.setObject(value.toString(), key)
        }
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosTextFile(name: String) : TextFile {
    private val path = userDirectory(NSApplicationSupportDirectory) + "/" + name
    private val writer = CoroutineScope(Dispatchers.Default.limitedParallelism(1))

    override fun read(): String? = NSString.stringWithContentsOfFile(path, NSUTF8StringEncoding, null)

    override fun write(text: String) {
        writer.launch {
            NSString.create(string = text).writeToFile(path, atomically = true, encoding = NSUTF8StringEncoding, error = null)
        }
    }
}

/** A directory of the app's sandbox, created if it doesn't exist yet. */
@OptIn(ExperimentalForeignApi::class)
internal fun userDirectory(directory: NSSearchPathDirectory): String {
    val path = NSSearchPathForDirectoriesInDomains(directory, NSUserDomainMask, true).first() as String
    NSFileManager.defaultManager.createDirectoryAtPath(path, withIntermediateDirectories = true, attributes = null, error = null)
    return path
}
