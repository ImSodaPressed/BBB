package com.bbb.app

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/** Set once from MainActivity. */
object AndroidApp {
    lateinit var context: Context
    /** True while the app is on screen. */
    @Volatile var visible = false
}

actual val IO: CoroutineDispatcher = Dispatchers.IO

actual val platformName: String = "Android"

actual fun appVersion(): String = BuildConfig.VERSION_NAME

actual fun logError(message: String, t: Throwable?) {
    Log.e("BBB", message, t)
}

actual object Http {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .build()

    actual fun request(
        url: String,
        method: String,
        body: String?,
        contentType: String,
        headers: Map<String, String>,
        timeoutMs: Int,
    ): HttpResult {
        val req = Request.Builder().url(url).apply {
            headers.forEach { (k, v) -> header(k, v) }
            method(method, body?.toRequestBody(contentType.toMediaType()))
        }.build()
        val c = client.newBuilder().readTimeout(timeoutMs.toLong(), TimeUnit.MILLISECONDS).build()
        try {
            c.newCall(req).execute().use { res ->
                return HttpResult(res.code, res.body?.string() ?: "")
            }
        } catch (e: IOException) {
            throw NetworkException(e.message ?: "Network error")
        }
    }
}

actual object KeyValue {
    private val prefs by lazy { AndroidApp.context.getSharedPreferences("bbb", Context.MODE_PRIVATE) }
    actual fun get(key: String): String? = prefs.getString(key, null)
    actual fun put(key: String, value: String?) {
        prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()
    }
}

/**
 * The product index ships as assets/products.db.gz (downloaded by the build). Android's build tools
 * may unpack .gz assets and drop the extension, so handle both. Unpacked once per app update.
 */
actual suspend fun productDbPath(): String? = withContext(Dispatchers.IO) {
    val ctx = AndroidApp.context
    val dest = File(ctx.filesDir, "products.db")
    val prefs = ctx.getSharedPreferences("bbb", Context.MODE_PRIVATE)
    val stamp = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()
    if (!dest.exists() || prefs.getString("productsDbStamp", null) != stamp) {
        val names = ctx.assets.list("")?.toSet() ?: emptySet()
        val input = when {
            "products.db.gz" in names -> GZIPInputStream(ctx.assets.open("products.db.gz"), 1 shl 16)
            "products.db" in names -> ctx.assets.open("products.db").buffered(1 shl 16)
            else -> return@withContext null
        }
        val tmp = File(ctx.filesDir, "products.db.tmp")
        input.use { inp -> tmp.outputStream().use { inp.copyTo(it, 1 shl 16) } }
        dest.delete()
        tmp.renameTo(dest)
        prefs.edit().putString("productsDbStamp", stamp).apply()
    }
    dest.path
}

actual fun cleanUpPhotos(inUse: Set<String>) = MealPhotos.cleanUp(AndroidApp.context, inUse)

actual fun photoUri(path: String): String = if (path.startsWith("file:")) path else "file://$path"
