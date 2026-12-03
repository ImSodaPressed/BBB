package com.bbb.app

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/** Java's Math.round, for code shared with the Android-only original. */
object Math {
    fun round(d: Double): Long = kotlin.math.floor(d + 0.5).toLong()
    fun round(f: Float): Int = round(f.toDouble()).toInt()
}

/** "%.Nf" without String.format (not available on iPhone). */
fun fmtDec(d: Double, places: Int): String {
    if (d.isNaN()) return "NaN"
    val factor = 10.0.pow(places)
    val scaled = (abs(d) * factor).roundToLong()
    val whole = scaled / factor.toLong()
    val frac = scaled % factor.toLong()
    val sign = if (d < 0 && scaled != 0L) "-" else ""
    return if (places == 0) "$sign$whole" else "$sign$whole." + frac.toString().padStart(places, '0')
}

/** A thread-safe map for caches shared between background lookups. */
class ConcurrentHashMap<K, V> {
    private val lock = SynchronizedObject()
    private val map = HashMap<K, V>()
    operator fun get(key: K): V? = synchronized(lock) { map[key] }
    operator fun set(key: K, value: V) { synchronized(lock) { map[key] = value } }
    fun put(key: K, value: V): V? = synchronized(lock) { map.put(key, value) }
    fun putIfAbsent(key: K, value: V): V? = synchronized(lock) { map[key] ?: run { map[key] = value; null } }
    fun remove(key: K): V? = synchronized(lock) { map.remove(key) }
    fun clear() = synchronized(lock) { map.clear() }
    val size: Int get() = synchronized(lock) { map.size }
}

// ---------------------------------------------------------------- dates

fun today(): LocalDate = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
fun nowHour(): Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour

fun LocalDate.plusDays(n: Int): LocalDate = if (n >= 0) plus(DatePeriod(days = n)) else minus(DatePeriod(days = -n))
fun LocalDate.minusDays(n: Int): LocalDate = plusDays(-n)

private fun dow3(d: DayOfWeek) = d.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
private fun mon3(m: Month) = m.name.take(3).lowercase().replaceFirstChar { it.uppercase() }

/** "Thu, Dec 3" */
fun LocalDate.pretty(): String = "${dow3(dayOfWeek)}, ${mon3(month)} $dayOfMonth"
/** "Dec 3" */
fun LocalDate.short(): String = "${mon3(month)} $dayOfMonth"
/** "Thu" */
fun LocalDate.dow(): String = dow3(dayOfWeek)

fun parseDate(s: String): LocalDate? = runCatching { LocalDate.parse(s) }.getOrNull()

/** Percent-encodes a query parameter (like URLEncoder with UTF-8). */
fun urlEncode(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        when {
            c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code ||
                c == '-'.code || c == '_'.code || c == '.'.code || c == '*'.code -> append(c.toChar())
            c == ' '.code -> append('+')
            else -> { append('%'); append("0123456789ABCDEF"[c shr 4]); append("0123456789ABCDEF"[c and 15]) }
        }
    }
}

/** A text file bundled under composeResources (e.g. "files/vocab.tsv"), or null. */
suspend fun readResourceText(path: String): String? = runCatching {
    com.bbb.app.generated.Res.readBytes(path).decodeToString()
}.onFailure { logError("Couldn't read $path", it) }.getOrNull()
