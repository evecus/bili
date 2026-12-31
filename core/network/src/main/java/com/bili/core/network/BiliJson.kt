package com.bili.core.network

import com.bili.core.common.BiliException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

val BiliJson: Json =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

/** 解析 B站统一响应信封 {code, message, data}，非 0 显式抛错。 */
fun parseEnvelope(raw: String): JsonObject {
    val root =
        runCatching { BiliJson.parseToJsonElement(raw) }.getOrElse {
            throw BiliException.Parse("无法解析响应 JSON: ${it.message}", it)
        }
    val obj = root as? JsonObject ?: throw BiliException.Parse("响应不是 JSON 对象")
    val code = obj.int("code", 0)
    if (code != 0) {
        val message = obj.str("message").ifBlank { obj.str("msg") }
        throw BiliException.Api(code, message.ifBlank { "未知错误" })
    }
    return (obj["data"] as? JsonObject) ?: JsonObject(emptyMap())
}

fun JsonObject.str(key: String, default: String = ""): String {
    val el = this[key] ?: return default
    if (el is JsonNull) return default
    return runCatching { el.jsonPrimitive.content }.getOrDefault(default)
}

fun JsonObject.long(key: String, default: Long = 0L): Long {
    val el = this[key] ?: return default
    if (el is JsonNull) return default
    return (el as? JsonPrimitive)?.longOrNull
        ?: (el as? JsonPrimitive)?.doubleOrNull?.toLong()
        ?: (el as? JsonPrimitive)?.contentOrNull?.toLongOrNull()
        ?: default
}

fun JsonObject.int(key: String, default: Int = 0): Int = long(key, default.toLong()).toInt()

fun JsonObject.double(key: String, default: Double = 0.0): Double {
    val el = this[key] ?: return default
    return (el as? JsonPrimitive)?.doubleOrNull
        ?: (el as? JsonPrimitive)?.contentOrNull?.toDoubleOrNull()
        ?: default
}

fun JsonObject.bool(key: String, default: Boolean = false): Boolean {
    val el = this[key] ?: return default
    return (el as? JsonPrimitive)?.contentOrNull?.toBooleanStrictOrNull() ?: default
}

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.arr(key: String): JsonArray = this[key] as? JsonArray ?: JsonArray(emptyList())
