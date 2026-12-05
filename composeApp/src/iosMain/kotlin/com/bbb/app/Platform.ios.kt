@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.bbb.app

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSLog
import platform.Foundation.NSMutableURLRequest
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLSession
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.dataUsingEncoding
import platform.Foundation.setHTTPBody
import platform.Foundation.setHTTPMethod
import platform.Foundation.setValue
import platform.Foundation.stringWithContentsOfFile
import platform.Foundation.timeIntervalSinceNow
import platform.Foundation.writeToFile
import platform.darwin.DISPATCH_TIME_FOREVER
import platform.darwin.dispatch_semaphore_create
import platform.darwin.dispatch_semaphore_signal
import platform.darwin.dispatch_semaphore_wait

actual val IO: CoroutineDispatcher = Dispatchers.IO

actual val platformName: String = "iOS"

actual fun appVersion(): String {
    val info = NSBundle.mainBundle.infoDictionary
    val v = info?.get("CFBundleShortVersionString") as? String ?: "1.0"
    val b = info?.get("CFBundleVersion") as? String ?: "?"
    return "$v (build $b)"
}

actual fun logError(message: String, t: Throwable?) {
    NSLog("BBB: %@ %@", message, t?.toString() ?: "")
}

actual object Http {
    actual fun request(
        url: String,
        method: String,
        body: String?,
        contentType: String,
        headers: Map<String, String>,
        timeoutMs: Int,
    ): HttpResult {
        val nsUrl = NSURL.URLWithString(url) ?: throw NetworkException("Bad address")
        val req = NSMutableURLRequest.requestWithURL(nsUrl)
        req.setHTTPMethod(method)
        req.setTimeoutInterval(timeoutMs / 1000.0)
        headers.forEach { (k, v) -> req.setValue(v, forHTTPHeaderField = k) }
        if (body != null) {
            req.setValue(contentType, forHTTPHeaderField = "Content-Type")
            req.setHTTPBody(NSString.create(string = body).dataUsingEncoding(NSUTF8StringEncoding))
        }
        val done = dispatch_semaphore_create(0)
        var result: HttpResult? = null
        var failure: String? = null
        NSURLSession.sharedSession.dataTaskWithRequest(req) { data, response, error ->
            if (error != null) {
                failure = error.localizedDescription
            } else {
                val code = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
                val text = data?.let { NSString.create(data = it, encoding = NSUTF8StringEncoding)?.toString() } ?: ""
                result = HttpResult(code, text)
            }
            dispatch_semaphore_signal(done)
        }.resume()
        dispatch_semaphore_wait(done, DISPATCH_TIME_FOREVER)
        return result ?: throw NetworkException(failure ?: "Network error")
    }
}

internal fun documentsDir(): String =
    NSSearchPathForDirectoriesInDomains(NSDocumentDirectory, NSUserDomainMask, true).first() as String

/** Saved data: one small file per key in the app's Documents/bbb folder. */
actual object KeyValue {
    private val lock = SynchronizedObject()
    private val cache = HashMap<String, String?>()

    private fun dir(): String {
        val d = documentsDir() + "/bbb"
        NSFileManager.defaultManager.createDirectoryAtPath(d, withIntermediateDirectories = true, attributes = null, error = null)
        return d
    }

    private fun path(key: String) = dir() + "/" + key.filter { it.isLetterOrDigit() || it == '_' } + ".json"

    actual fun get(key: String): String? = synchronized(lock) {
        if (cache.containsKey(key)) return@synchronized cache[key]
        val v = NSString.stringWithContentsOfFile(path(key), encoding = NSUTF8StringEncoding, error = null)
        cache[key] = v
        v
    }

    actual fun put(key: String, value: String?) = synchronized(lock) {
        cache[key] = value
        val p = path(key)
        if (value == null) NSFileManager.defaultManager.removeItemAtPath(p, error = null)
        else NSString.create(string = value).writeToFile(p, atomically = true, encoding = NSUTF8StringEncoding, error = null)
        Unit
    }
}

/** The product index is copied into the app bundle by the iOS build (read-only is all we need). */
actual suspend fun productDbPath(): String? = NSBundle.mainBundle.pathForResource("products", ofType = "db")

/**
 * Meal photos live in Documents/meal_photos. The app's folder can move when the app is updated, so
 * stored paths are re-pointed at the current Documents folder.
 */
actual fun photoUri(path: String): String {
    val name = path.substringAfterLast('/')
    val p = if (path.contains("/meal_photos/")) documentsDir() + "/meal_photos/" + name else path
    return if (p.startsWith("file:")) p else "file://$p"
}

actual fun cleanUpPhotos(inUse: Set<String>) {
    val fm = NSFileManager.defaultManager
    val dir = documentsDir() + "/meal_photos"
    val keep = inUse.map { it.substringAfterLast('/') }.toSet()
    val files = fm.contentsOfDirectoryAtPath(dir, error = null) ?: return
    files.forEach { f ->
        val name = f as? String ?: return@forEach
        if (name in keep) return@forEach
        val full = "$dir/$name"
        val modified = fm.attributesOfItemAtPath(full, error = null)?.get(NSFileModificationDate) as? NSDate ?: return@forEach
        if (modified.timeIntervalSinceNow < -86_400.0) fm.removeItemAtPath(full, error = null)
    }
}

@androidx.compose.runtime.Composable
actual fun SystemBackHandler(enabled: Boolean, onBack: () -> Unit) {}
