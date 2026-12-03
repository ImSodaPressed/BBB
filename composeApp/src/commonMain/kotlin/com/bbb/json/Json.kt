package com.bbb.json

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * A small stand-in for Android's org.json, so the food-database code runs the same on iPhone.
 * Same method names and the same "opt" defaults (NaN for missing numbers, "" for missing strings).
 */
class JSONException(message: String) : Exception(message)

private fun wrap(e: JsonElement): Any? = when (e) {
    is JsonNull -> JSONObject.NULL
    is JsonObject -> JSONObject(e)
    is JsonArray -> JSONArray(e)
    is JsonPrimitive -> if (e.isString) e.content else e.booleanOrNull ?: e.longOrNull ?: e.doubleOrNull ?: e.content
}

private fun toElement(v: Any?): JsonElement = when (v) {
    null, JSONObject.NULL -> JsonNull
    is JSONObject -> JsonObject(v.map.mapValues { toElement(it.value) })
    is JSONArray -> JsonArray(v.list.map { toElement(it) })
    is String -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is Int -> JsonPrimitive(v)
    is Long -> JsonPrimitive(v)
    is Double -> if (v.isNaN() || v.isInfinite()) JsonNull else JsonPrimitive(v)
    is Float -> JsonPrimitive(v)
    is Number -> JsonPrimitive(v.toDouble())
    is Collection<*> -> JsonArray(v.map { toElement(it) })
    else -> JsonPrimitive(v.toString())
}

private fun asDouble(v: Any?): Double = when (v) {
    is Number -> v.toDouble()
    is String -> v.trim().toDoubleOrNull() ?: Double.NaN
    else -> Double.NaN
}

class JSONObject internal constructor(internal val map: LinkedHashMap<String, Any?>) {
    constructor() : this(LinkedHashMap())
    constructor(text: String) : this(parseObject(text))
    internal constructor(o: JsonObject) : this(LinkedHashMap<String, Any?>().also { m -> o.forEach { (k, v) -> m[k] = wrap(v) } })

    object NULL { override fun toString() = "null" }

    companion object {
        private fun parseObject(text: String): LinkedHashMap<String, Any?> {
            val e = try { Json.parseToJsonElement(text) } catch (x: Exception) { throw JSONException(x.message ?: "Bad JSON") }
            val o = e as? JsonObject ?: throw JSONException("Not a JSON object")
            return LinkedHashMap<String, Any?>().also { m -> o.forEach { (k, v) -> m[k] = wrap(v) } }
        }
    }

    fun has(key: String) = map.containsKey(key)
    fun isNull(key: String) = map[key].let { it == null || it == NULL }
    fun keys(): Iterator<String> = map.keys.toList().iterator()
    fun length() = map.size
    fun opt(key: String): Any? = map[key]

    fun put(key: String, value: Any?): JSONObject { map[key] = value; return this }

    fun optString(key: String, fallback: String = ""): String {
        val v = map[key]
        return if (v == null || v == NULL) fallback else v.toString()
    }
    fun optDouble(key: String, fallback: Double = Double.NaN): Double = asDouble(map[key]).let { if (it.isNaN()) fallback else it }
    fun optInt(key: String, fallback: Int = 0): Int = asDouble(map[key]).let { if (it.isNaN()) fallback else it.toInt() }
    fun optLong(key: String, fallback: Long = 0L): Long = when (val v = map[key]) {
        is Long -> v
        is Int -> v.toLong()
        else -> asDouble(v).let { if (it.isNaN()) fallback else it.toLong() }
    }
    fun optBoolean(key: String, fallback: Boolean = false): Boolean = when (val v = map[key]) {
        is Boolean -> v
        is String -> v.equals("true", true)
        else -> fallback
    }
    fun optJSONObject(key: String): JSONObject? = map[key] as? JSONObject
    fun optJSONArray(key: String): JSONArray? = map[key] as? JSONArray

    fun getJSONObject(key: String): JSONObject = optJSONObject(key) ?: throw JSONException("No object at $key")
    fun getJSONArray(key: String): JSONArray = optJSONArray(key) ?: throw JSONException("No array at $key")
    fun getString(key: String): String = map[key]?.takeIf { it != NULL }?.toString() ?: throw JSONException("No value at $key")
    fun getDouble(key: String): Double = asDouble(map[key]).also { if (it.isNaN()) throw JSONException("No number at $key") }
    fun getLong(key: String): Long = getDouble(key).toLong()
    fun getInt(key: String): Int = getDouble(key).toInt()
    fun getBoolean(key: String): Boolean = optBoolean(key)

    override fun toString(): String = toElement(this).toString()
}

class JSONArray internal constructor(internal val list: MutableList<Any?>) {
    constructor() : this(mutableListOf())
    constructor(text: String) : this(parseArray(text))
    constructor(items: Collection<*>) : this(items.toMutableList())
    internal constructor(a: JsonArray) : this(a.map { wrap(it) }.toMutableList())

    companion object {
        private fun parseArray(text: String): MutableList<Any?> {
            val e = try { Json.parseToJsonElement(text) } catch (x: Exception) { throw JSONException(x.message ?: "Bad JSON") }
            val a = e as? JsonArray ?: throw JSONException("Not a JSON array")
            return a.map { wrap(it) }.toMutableList()
        }
    }

    fun length() = list.size
    fun opt(i: Int): Any? = list.getOrNull(i)
    fun put(value: Any?): JSONArray { list.add(value); return this }

    fun optJSONObject(i: Int): JSONObject? = list.getOrNull(i) as? JSONObject
    fun optJSONArray(i: Int): JSONArray? = list.getOrNull(i) as? JSONArray
    fun optString(i: Int, fallback: String = ""): String = list.getOrNull(i)?.takeIf { it != JSONObject.NULL }?.toString() ?: fallback
    fun optDouble(i: Int, fallback: Double = Double.NaN): Double = asDouble(list.getOrNull(i)).let { if (it.isNaN()) fallback else it }
    fun optInt(i: Int, fallback: Int = 0): Int = asDouble(list.getOrNull(i)).let { if (it.isNaN()) fallback else it.toInt() }
    fun optLong(i: Int, fallback: Long = 0L): Long = asDouble(list.getOrNull(i)).let { if (it.isNaN()) fallback else it.toLong() }

    fun getJSONObject(i: Int): JSONObject = optJSONObject(i) ?: throw JSONException("No object at $i")
    fun getJSONArray(i: Int): JSONArray = optJSONArray(i) ?: throw JSONException("No array at $i")
    fun getString(i: Int): String = list.getOrNull(i)?.toString() ?: throw JSONException("No value at $i")
    fun getDouble(i: Int): Double = asDouble(list.getOrNull(i)).also { if (it.isNaN()) throw JSONException("No number at $i") }
    fun getLong(i: Int): Long = getDouble(i).toLong()
    fun getInt(i: Int): Int = getDouble(i).toInt()

    override fun toString(): String = toElement(this).toString()
}
