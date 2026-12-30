package com.company.hr_mobile_app.data.network

import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

fun Any?.toKotlinValue(): Any? = when (this) {
    null, JSONObject.NULL -> null
    is JSONObject -> toMap()
    is JSONArray -> toList()
    else -> this
}

fun JSONObject.toMap(): Map<String, Any?> {
    val result = LinkedHashMap<String, Any?>(length())
    val keys = keys()
    while (keys.hasNext()) {
        val k = keys.next()
        result[k] = get(k).toKotlinValue()
    }
    return result
}

fun JSONArray.toList(): List<Any?> {
    val result = ArrayList<Any?>(length())
    for (i in 0 until length()) {
        result.add(get(i).toKotlinValue())
    }
    return result
}

fun parseJsonDynamic(raw: String): Any? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return emptyMap<String, Any?>()
    return JSONTokener(trimmed).nextValue().toKotlinValue()
}

fun Map<String, Any?>.toJsonObject(): JSONObject {
    val obj = JSONObject()
    for ((k, v) in this) {
        obj.put(k, v.toJsonValue())
    }
    return obj
}

fun Any?.toJsonValue(): Any? = when (this) {
    null -> JSONObject.NULL
    is Map<*, *> -> {
        val obj = JSONObject()
        for ((k, v) in this) {
            if (k != null) obj.put(k.toString(), v.toJsonValue())
        }
        obj
    }
    is Iterable<*> -> {
        val arr = JSONArray()
        for (item in this) {
            arr.put(item.toJsonValue())
        }
        arr
    }
    else -> this
}

@Suppress("UNCHECKED_CAST")
fun Any?.asMapOrNull(): Map<String, Any?>? = this as? Map<String, Any?>

@Suppress("UNCHECKED_CAST")
fun extractMapList(
    res: Any?,
    keys: List<String> = listOf("data", "records", "employees", "rows", "holidays"),
): List<Map<String, Any?>> {
    if (res is List<*>) {
        return res.filterIsInstance<Map<String, Any?>>()
    }
    if (res is Map<*, *>) {
        for (k in keys) {
            val child = res[k]
            if (child is List<*>) {
                return child.filterIsInstance<Map<String, Any?>>()
            }
        }
    }
    return emptyList()
}

fun Any?.asStringOrEmpty(): String {
    if (this == null) return ""
    val s = this.toString().trim()
    return if (s.equals("null", ignoreCase = true)) "" else s
}

fun firstNonEmpty(values: List<Any?>, fallback: String = ""): String {
    for (v in values) {
        val s = v.asStringOrEmpty()
        if (s.isNotEmpty()) return s
    }
    return fallback
}
