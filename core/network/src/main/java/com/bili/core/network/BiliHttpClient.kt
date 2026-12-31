package com.bili.core.network

import android.content.Context
import com.bili.core.common.AppLog
import com.bili.core.common.BiliException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import okhttp3.Call
import okhttp3.CookieJar
import okhttp3.Dns
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class BiliHttpClient(context: Context, val cookies: CookieStore) {
    val userAgent: String = DEFAULT_USER_AGENT

    /** CDN/媒体流 UA：对齐 PiliNara BrowserUa.pc（桌面 Safari），CDN 对移动 UA 信誉打分更严格。 */
    val cdnUserAgent: String = CDN_USER_AGENT

    private val baseClient: OkHttpClient =
        OkHttpClient.Builder()
            .cookieJar(cookies)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .dns(Ipv4PreferredDns)
            .build()

    private val apiClient: OkHttpClient =
        baseClient.newBuilder()
            .addInterceptor { chain ->
                val original = chain.request()
                val builder = original.newBuilder()
                // 仅在请求未显式携带时才补默认头，避免覆盖 passport 等接口的自定义 UA/Referer。
                if (original.header("User-Agent") == null) builder.header("User-Agent", userAgent)
                if (original.header("Referer") == null) builder.header("Referer", "https://www.bilibili.com/")
                if (original.header("Origin") == null && original.header("X-Bili-No-Origin") != "1") {
                    builder.header("Origin", "https://www.bilibili.com")
                }
                builder.removeHeader("X-Bili-No-Origin")
                chain.proceed(builder.build())
            }
            .build()

    private val apiNoCookieClient: OkHttpClient =
        apiClient.newBuilder().cookieJar(CookieJar.NO_COOKIES).build()

    private val cdnClient: OkHttpClient =
        baseClient.newBuilder()
            .cookieJar(CookieJar.NO_COOKIES)
            .addInterceptor { chain ->
                val req =
                    chain.request().newBuilder()
                        .header("User-Agent", cdnUserAgent)
                        .header("Referer", "https://www.bilibili.com/")
                        .build()
                chain.proceed(req)
            }
            .build()

    @Volatile
    private var wbiKeys: WbiSigner.Keys? = null

    suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        noCookies: Boolean = false,
    ): String = request(url = url, method = "GET", headers = headers, noCookies = noCookies)

    suspend fun postForm(
        url: String,
        form: Map<String, String>,
        headers: Map<String, String> = emptyMap(),
        noCookies: Boolean = false,
    ): String {
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        return request(url = url, method = "POST", headers = headers, body = body, noCookies = noCookies)
    }

    suspend fun getBytes(url: String, headers: Map<String, String> = emptyMap()): ByteArray {
        val req = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }.get().build()
        val res = clientFor(url, noCookies = false).newCall(req).await()
        return res.use { r ->
            val bytes = withContext(Dispatchers.IO) { r.body?.bytes() ?: ByteArray(0) }
            if (!r.isSuccessful && bytes.isEmpty()) throw BiliException.Http(r.code, r.message)
            bytes
        }
    }

    suspend fun request(
        url: String,
        method: String = "GET",
        headers: Map<String, String> = emptyMap(),
        body: RequestBody? = null,
        noCookies: Boolean = false,
    ): String {
        val builder = Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }
        when (method.uppercase()) {
            "GET" -> builder.get()
            "POST" -> builder.post(body ?: FormBody.Builder().build())
            else -> throw IllegalArgumentException("Unsupported HTTP method: $method")
        }
        val req = builder.build()
        val res = clientFor(url, noCookies).newCall(req).await()
        return res.use { r ->
            val text = withContext(Dispatchers.IO) { r.body?.string().orEmpty() }
            if (!r.isSuccessful) {
                AppLog.w("Http", "${r.code} ${req.url.host}${req.url.encodedPath}")
                throw BiliException.Http(r.code, text.ifBlank { r.message })
            }
            text
        }
    }

    suspend fun ensureWbiKeys(forceRefresh: Boolean = false): WbiSigner.Keys {
        val cached = wbiKeys
        val nowSec = System.currentTimeMillis() / 1000
        if (!forceRefresh && cached != null && nowSec - cached.fetchedAtEpochSec < 12 * 3600) return cached
        // 未登录时 nav 返回 code=-101，但 data.wbi_img 依然存在，属正常情况；
        // 因此不走 parseEnvelope 的严格校验，直接宽容提取 wbi_img。
        val root =
            runCatching { BiliJson.parseToJsonElement(get("https://api.bilibili.com/x/web-interface/nav")) }
                .getOrNull() as? JsonObject
                ?: throw BiliException.Parse("nav 响应异常")
        val data = root.obj("data") ?: throw BiliException.Parse("nav 响应缺少 data")
        val wbi = data.obj("wbi_img") ?: throw BiliException.Parse("nav 响应缺少 wbi_img")
        val imgKey = wbi.str("img_url").substringAfterLast('/').substringBefore('.')
        val subKey = wbi.str("sub_url").substringAfterLast('/').substringBefore('.')
        if (imgKey.isBlank() || subKey.isBlank()) throw BiliException.Parse("无法提取 WBI 密钥")
        val keys = WbiSigner.Keys(imgKey, subKey, nowSec)
        wbiKeys = keys
        AppLog.i("Wbi", "keys refreshed img=${imgKey.take(6)} sub=${subKey.take(6)}")
        return keys
    }

    fun withQuery(url: String, params: Map<String, String>): String {
        val builder = url.toHttpUrl().newBuilder()
        params.forEach { (k, v) -> builder.addQueryParameter(k, v) }
        return builder.build().toString()
    }

    suspend fun signedWbi(path: String, params: Map<String, String>): String =
        signedWbiAbsolute("https://api.bilibili.com$path", params)

    suspend fun signedWbiAbsolute(url: String, params: Map<String, String>): String =
        withQuery(url, WbiSigner.signQuery(params, ensureWbiKeys()))

    fun invalidateWbiKeys() {
        wbiKeys = null
    }

    /** 供媒体播放使用的无 Cookie 客户端（带浏览器 UA / Referer）。 */
    fun mediaOkHttpClient(): OkHttpClient = cdnClient

    private fun clientFor(url: String, noCookies: Boolean): OkHttpClient {
        val host = runCatching { url.toHttpUrl().host }.getOrNull().orEmpty()
        return when {
            host.endsWith("hdslb.com") || host.contains("bilivideo") -> cdnClient
            noCookies -> apiNoCookieClient
            else -> apiClient
        }
    }

    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        const val CDN_USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/15.2 Safari/605.1.15"
    }
}

private object Ipv4PreferredDns : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        val all = Dns.SYSTEM.lookup(hostname)
        val ipv4 = all.filterIsInstance<Inet4Address>()
        return ipv4.ifEmpty { all.ifEmpty { throw UnknownHostException(hostname) } }
    }
}

private suspend fun Call.await(): Response =
    suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { runCatching { cancel() } }
        enqueue(
            object : okhttp3.Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (!cont.isCancelled) cont.resumeWithException(BiliException.Network("网络请求失败: ${e.message}", e))
                }

                override fun onResponse(call: Call, response: Response) {
                    cont.resume(response)
                }
            },
        )
    }
