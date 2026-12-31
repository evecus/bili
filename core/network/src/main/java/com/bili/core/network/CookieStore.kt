package com.bili.core.network

import android.content.Context
import android.content.SharedPreferences
import com.bili.core.common.AppLog
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.util.concurrent.ConcurrentHashMap

/** 持久化 CookieJar，负责 SESSDATA / buvid3 等登录与风控凭据。 */
class CookieStore(context: Context) : CookieJar {
    @Serializable
    private data class StoredCookie(
        val name: String,
        val value: String,
        val domain: String,
        val path: String,
        val expiresAt: Long,
        val secure: Boolean,
        val httpOnly: Boolean,
    )

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("bili_cookies", Context.MODE_PRIVATE)
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()
    private val codec = Json { ignoreUnknownKeys = true }

    init {
        loadFromDisk()
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        upsertAll(cookies)
        AppLog.d("CookieStore", "saved ${cookies.size} cookies from ${url.host}")
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        return store.values.flatten().filter { it.expiresAt >= now && it.matches(url) }
    }

    fun upsertAll(cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        for (cookie in cookies) {
            val list = (store[cookie.domain] ?: mutableListOf()).toMutableList()
            list.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            list.add(cookie)
            store[cookie.domain] = list
        }
        persist()
    }

    fun upsertFromHeader(setCookie: String, url: HttpUrl) {
        upsertAll(Cookie.parseAll(url, Headers.Builder().add("Set-Cookie", setCookie).build()))
    }

    fun get(name: String): Cookie? =
        store.values.flatten().firstOrNull { it.name == name && it.expiresAt >= System.currentTimeMillis() }

    fun getOrCreateBuvid3(): String {
        get("buvid3")?.value?.let { return it }
        // 与 spi 下发的真实格式对齐：大写 UUID + "infoc" 后缀
        val generated = java.util.UUID.randomUUID().toString().uppercase() + "infoc"
        val cookie =
            Cookie.Builder()
                .name("buvid3")
                .value(generated)
                .domain("bilibili.com")
                .path("/")
                .expiresAt(System.currentTimeMillis() + 365L * 24 * 3600 * 1000)
                .build()
        upsertAll(listOf(cookie))
        return generated
    }

    fun hasSessData(): Boolean = get("SESSDATA") != null

    /** 设备 ID（App 端登录 bili_local_id/device_id），首次生成后持久化。 */
    fun getOrCreateDeviceId(): String {
        prefs.getString("device_id", null)?.let { return it }
        val id = generateDeviceId()
        prefs.edit().putString("device_id", id).apply()
        return id
    }

    /** 16 随机字节 + BCD 时间戳 + CRC16-XModem 校验，与 PiliNara genDeviceId 逻辑一致。 */
    private fun generateDeviceId(): String {
        val now = java.util.Calendar.getInstance()
        fun bcd(v: Int): Int = ((v / 10) shl 4) or (v % 10)
        val body =
            java.security.SecureRandom().let { rng ->
                ByteArray(16).also { rng.nextBytes(it) }.map(Byte::toInt).toMutableList()
            } +
                listOf(
                    bcd(now.get(java.util.Calendar.YEAR) / 100),
                    bcd(now.get(java.util.Calendar.YEAR) % 100),
                    bcd(now.get(java.util.Calendar.MONTH) + 1),
                    bcd(now.get(java.util.Calendar.DAY_OF_MONTH)),
                    bcd(now.get(java.util.Calendar.HOUR_OF_DAY)),
                    bcd(now.get(java.util.Calendar.MINUTE)),
                    bcd(now.get(java.util.Calendar.SECOND)),
                )
        var crc = 0
        for (b in body) {
            crc = crc xor (b shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1 }
        }
        val bytes = body + listOf((crc shr 8) and 0xFF, crc and 0xFF)
        return bytes.joinToString("") { "%02x".format(it and 0xFF) }
    }

    fun cookieHeaderFor(url: String): String? {
        val httpUrl = runCatching { url.toHttpUrl() }.getOrNull() ?: return null
        val cookies = loadForRequest(httpUrl).sortedWith(compareByDescending<Cookie> { it.path.length }.thenBy { it.name })
        return cookies.takeIf { it.isNotEmpty() }?.joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun clearAll() {
        store.clear()
        prefs.edit().clear().apply()
    }

    private fun persist() {
        val snapshot = store.values.flatten().map {
            StoredCookie(it.name, it.value, it.domain, it.path, it.expiresAt, it.secure, it.httpOnly)
        }
        prefs.edit().putString("snapshot", codec.encodeToString(snapshot)).apply()
    }

    private fun loadFromDisk() {
        val raw = prefs.getString("snapshot", null) ?: return
        runCatching {
            val list = codec.decodeFromString<List<StoredCookie>>(raw)
            for (c in list) {
                val builder = Cookie.Builder()
                    .name(c.name)
                    .value(c.value)
                    .domain(c.domain)
                    .path(c.path)
                    .expiresAt(c.expiresAt)
                if (c.secure) builder.secure()
                if (c.httpOnly) builder.httpOnly()
                val cookie = builder.build()
                val list = (store[c.domain] ?: mutableListOf()).apply { add(cookie) }
                store[c.domain] = list
            }
        }.onFailure { AppLog.w("CookieStore", "failed to load snapshot", it) }
    }
}
