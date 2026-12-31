package com.bili.core.network

import com.bili.core.common.AppLog
import com.bili.core.common.BiliException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject
import okhttp3.Cookie

/**
 * Web 指纹 Cookie 维护：确保请求携带服务端下发的真实 buvid3/buvid4，
 * 避免排行榜等接口匿名裸请求触发 -352 风控。
 * 会话内幂等：已具备指纹 Cookie 时直接返回。
 */
class WebCookieMaintainer(private val http: BiliHttpClient) {
    @Volatile
    private var ensured = false
    private val mutex = Mutex()

    suspend fun ensureFingerprintCookies() {
        if (ensured) return
        mutex.withLock {
            if (ensured) return
            val store = http.cookies
            if (store.get("buvid3") != null && store.get("buvid4") != null) {
                ensured = true
                return
            }
            runCatching {
                val raw =
                    http.get(
                        "https://api.bilibili.com/x/frontend/finger/spi",
                        noCookies = true,
                    )
                val root = BiliJson.parseToJsonElement(raw) as? JsonObject
                    ?: throw BiliException.Parse("spi 响应不是 JSON 对象")
                val data = root.obj("data") ?: throw BiliException.Parse("spi 响应缺少 data")
                val buvid3 = data.str("b_3")
                val buvid4 = data.str("b_4")
                val expiresAt = System.currentTimeMillis() + 365L * 24 * 3600 * 1000
                val out = buildList {
                    if (buvid3.isNotBlank() && store.get("buvid3") == null) add(fingerprintCookie("buvid3", buvid3, expiresAt))
                    if (buvid4.isNotBlank() && store.get("buvid4") == null) add(fingerprintCookie("buvid4", buvid4, expiresAt))
                }
                if (out.isNotEmpty()) store.upsertAll(out)
                AppLog.i("CookieMaintain", "finger/spi ok buvid3=${buvid3.take(8)} buvid4=${buvid4.take(8)}")
            }.onFailure {
                AppLog.w("CookieMaintain", "finger/spi failed", it)
            }
            // spi 失败也必须有 buvid3：playurl 签名 URL 依赖请求 cookie 中的 buvid3，
            // 缺失会导致 CDN 签名 URL 里 buvid 为空而一律 403。
            if (store.get("buvid3") == null) store.getOrCreateBuvid3()
            ensured = store.get("buvid3") != null && store.get("buvid4") != null
        }
    }

    private fun fingerprintCookie(name: String, value: String, expiresAt: Long): Cookie =
        Cookie.Builder()
            .name(name)
            .value(value)
            // OkHttp Cookie.Builder 不接受前导点（unexpected domain），必须无点域名
            .domain("bilibili.com")
            .path("/")
            .expiresAt(expiresAt)
            .build()
}
