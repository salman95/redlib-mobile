package app.redlib.mobile.platform

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.browser.customtabs.CustomTabsIntent
import app.redlib.mobile.data.net.RedlibException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.lang.ref.WeakReference

class AndroidActions(private val app: Context, override val versionName: String) : PlatformActions {

    /** Set by the visible activity, so browser tabs open on top of it and Back returns to the app. */
    var activity: WeakReference<Activity> = WeakReference(null)

    override val userAgent = "RedlibAndroid/$versionName"
    override val imageCacheDir: String = File(app.cacheDir, "images3").path
    override val savedImageMessage = "Saved to Pictures/Redlib"

    override fun openUrl(url: String, inApp: Boolean) {
        val uri = Uri.parse(url)
        val context = activity.get() ?: app
        try {
            if (inApp && (uri.scheme == "http" || uri.scheme == "https")) {
                val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
                if (context !is Activity) tab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                tab.launchUrl(context, uri)
            } else {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } catch (e: ActivityNotFoundException) {
            showMessage("No app can open this link")
        }
    }

    override fun shareText(text: String, title: String?) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (title != null) putExtra(Intent.EXTRA_SUBJECT, title)
        }
        (activity.get() ?: app).startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    override fun showMessage(text: String) {
        Handler(Looper.getMainLooper()).post { Toast.makeText(app, text, Toast.LENGTH_SHORT).show() }
    }

    override fun isUnmeteredConnection(): Boolean {
        val manager = app.getSystemService(ConnectivityManager::class.java)
        return manager != null && !manager.isActiveNetworkMetered
    }

    override suspend fun saveImage(bytes: ByteArray, mimeType: String, name: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw RedlibException("this needs Android 10 or newer. Use Share instead.")
        withContext(Dispatchers.IO) { insertIntoGallery(bytes, mimeType, name) }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun insertIntoGallery(bytes: ByteArray, mimeType: String, name: String) {
        val extension = when (mimeType) { "image/png" -> "png"; "image/gif" -> "gif"; "image/webp" -> "webp"; else -> "jpg" }
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.$extension")
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Redlib")
        }
        val resolver = app.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw RedlibException("couldn't create the file")
        resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: throw RedlibException("couldn't write the file")
    }
}
