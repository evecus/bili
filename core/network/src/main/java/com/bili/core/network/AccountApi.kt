package com.bili.core.network

import com.bili.core.common.BiliException
import com.bili.core.model.AccountInfo
import com.bili.core.model.FavFolder
import com.bili.core.model.PageResult
import com.bili.core.model.QrCodeInfo
import com.bili.core.model.QrLoginState
import com.bili.core.model.VideoCard
import kotlinx.serialization.json.JsonObject
import okhttp3.Cookie

class AccountApi(private val http: BiliHttpClient) {
    suspend fun accountInfo(): AccountInfo =
        parseEnvelope(http.get("${BiliApi.API_BASE}/x/web-interface/nav")).toAccountInfo()

    /** 消息未读总数（未登录返回 0）。 */
    suspend fun msgUnread(): Int {
        if (http.cookies.get("SESSDATA")?.value.isNullOrBlank()) return 0
        val root =
            runCatching { BiliJson.parseToJsonElement(http.get("${BiliApi.API_BASE}/x/msgfeed/unread")) }
                .getOrNull() as? JsonObject ?: return 0
        if (root.int("code") != 0) return 0
        return root.obj("data")?.int("total") ?: 0
    }

    suspend fun qrGenerate(): QrCodeInfo {
        val params = AppSigner.signQuery(mapOf("local_id" to "0"))
        val raw =
            http.postForm(
                "https://passport.bilibili.com/x/passport-tv-login/qrcode/auth_code",
                form = params,
                headers = passportHeaders(),
                noCookies = true,
            )
        val data = parseEnvelope(raw)
        val url = data.str("url")
        val authCode = data.str("auth_code")
        if (url.isBlank() || authCode.isBlank()) throw BiliException.Parse("扫码登录响应缺少 url/auth_code")
        return QrCodeInfo(url, authCode)
    }

    suspend fun qrPoll(authCode: String): QrLoginState {
        val params = AppSigner.signQuery(mapOf("auth_code" to authCode, "local_id" to "0"))
        val raw =
            http.postForm(
                "https://passport.bilibili.com/x/passport-tv-login/qrcode/poll",
                form = params,
                headers = passportHeaders(),
                noCookies = true,
            )
        val root = kotlin.runCatching { BiliJson.parseToJsonElement(raw) }.getOrNull() as? JsonObject
            ?: throw BiliException.Parse("扫码轮询响应异常")
        return when (root.int("code")) {
            0 -> {
                val data = root.obj("data") ?: throw BiliException.Parse("扫码登录缺少 data")
                val cookies = data.obj("cookie_info")?.arr("cookies").orEmpty().mapNotNull { it as? JsonObject }
                val parsed =
                    cookies.mapNotNull { c ->
                        val name = c.str("name")
                        val value = c.str("value")
                        if (name.isBlank()) null else name to value
                    }
                if (parsed.isNotEmpty()) {
                    val expires = System.currentTimeMillis() + 365L * 24 * 3600 * 1000
                    http.cookies.upsertAll(
                        parsed.map { (name, value) ->
                            Cookie.Builder()
                                .name(name)
                                .value(value)
                                .domain("bilibili.com")
                                .path("/")
                                .expiresAt(expires)
                                .build()
                        },
                    )
                }
                http.invalidateWbiKeys()
                QrLoginState.CONFIRMED
            }
            86039 -> QrLoginState.WAITING
            86090 -> QrLoginState.SCANNED
            86038 -> QrLoginState.EXPIRED
            else -> QrLoginState.ERROR
        }
    }

    /**
     * App 端口发送短信验证码（对齐 PiliNara `x/passport-login/sms/send`）。
     * AppSign 签名；未触发风控时无需 gee_* 参数。
     * 成功返回登录所需的 captcha_key，任何错误 fail-fast 抛 [BiliException]。
     */
    suspend fun smsSend(countryCode: Int, tel: String): String {
        val buvid = http.cookies.getOrCreateBuvid3()
        val timestamp = System.currentTimeMillis()
        val signed =
            AppSigner.signQuery(
                mapOf(
                    "build" to "2001100",
                    "buvid" to buvid,
                    "c_locale" to "zh_CN",
                    "channel" to "master",
                    "cid" to countryCode.toString(),
                    "local_id" to buvid,
                    "login_session_id" to md5Hex(buvid + timestamp.toString()),
                    "mobi_app" to "android_hd",
                    "platform" to "android",
                    "s_locale" to "zh_CN",
                    "statistics" to STATISTICS,
                    "tel" to tel,
                ),
            )
        val data =
            parseEnvelope(
                http.postForm(
                    "https://passport.bilibili.com/x/passport-login/sms/send",
                    form = signed,
                    headers = appPassportHeaders(buvid),
                ),
            )
        val captchaKey = data.str("captcha_key")
        if (captchaKey.isBlank()) throw BiliException.Parse("发送响应缺少 captcha_key")
        return captchaKey
    }

    /** App 端口短信验证码登录（对齐 PiliNara `x/passport-login/login/sms`）。 */
    suspend fun smsLogin(countryCode: Int, tel: String, code: String, captchaKey: String) {
        val buvid = http.cookies.getOrCreateBuvid3()
        val deviceId = http.cookies.getOrCreateDeviceId()
        val key = parseEnvelope(http.get("https://passport.bilibili.com/x/passport-login/web/key")).str("key")
        if (key.isBlank()) throw BiliException.Parse("web/key 响应缺少公钥")
        val deviceName = android.os.Build.MANUFACTURER.trim().ifBlank { "android" }.lowercase()
        val signed =
            AppSigner.signQuery(
                mapOf(
                    "bili_local_id" to deviceId,
                    "build" to "2001100",
                    "buvid" to buvid,
                    "c_locale" to "zh_CN",
                    "captcha_key" to captchaKey,
                    "channel" to "master",
                    "cid" to countryCode.toString(),
                    "code" to code,
                    "device" to "phone",
                    "device_id" to deviceId,
                    "device_name" to deviceName,
                    "device_platform" to "Android${android.os.Build.VERSION.SDK_INT}$deviceName",
                    "disable_rcmd" to "0",
                    "dt" to urlEncode(rsaEncryptBase64(randomAlphaNum(16), key)),
                    "from_pv" to "main.my-information.my-login.0.click",
                    "from_url" to urlEncode("bilibili://user_center/mine"),
                    "local_id" to buvid,
                    "mobi_app" to "android_hd",
                    "platform" to "android",
                    "s_locale" to "zh_CN",
                    "statistics" to STATISTICS,
                    "tel" to tel,
                ),
            )
        val data =
            parseEnvelope(
                http.postForm(
                    "https://passport.bilibili.com/x/passport-login/login/sms",
                    form = signed,
                    headers = appPassportHeaders(buvid),
                ),
            )
        val cookies = data.obj("cookie_info")?.arr("cookies").orEmpty().mapNotNull { it as? JsonObject }
        val parsed =
            cookies.mapNotNull { c -> c.str("name").takeIf(String::isNotBlank)?.let { it to c.str("value") } }
        if (parsed.isEmpty()) throw BiliException.Parse("登录响应缺少 Cookie")
        val expires = System.currentTimeMillis() + 365L * 24 * 3600 * 1000
        http.cookies.upsertAll(
            parsed.map { (name, value) ->
                okhttp3.Cookie.Builder()
                    .name(name)
                    .value(value)
                    .domain("bilibili.com")
                    .path("/")
                    .expiresAt(expires)
                    .build()
            },
        )
        http.invalidateWbiKeys()
    }

    suspend fun history(pn: Int = 1, ps: Int = 20): PageResult<VideoCard> {
        val data =
            parseEnvelope(
                http.get(
                    http.withQuery(
                        "${BiliApi.API_BASE}/x/v2/history",
                        mapOf("pn" to pn.toString(), "ps" to ps.toString()),
                    ),
                ),
            )
        val items = data.arr("list").mapNotNull { (it as? JsonObject)?.toVideoCard() }
        return PageResult(items, items.isNotEmpty(), pn + 1)
    }

    suspend fun toview(): List<VideoCard> =
        parseEnvelope(http.get("${BiliApi.API_BASE}/x/v2/history/toview")).arr("list").toVideoCards()

    suspend fun favFolders(mid: Long): List<FavFolder> =
        parseEnvelope(
            http.get(http.withQuery("${BiliApi.API_BASE}/x/v3/fav/folder/created/list-all", mapOf("up_mid" to mid.toString()))),
        ).arr("list").mapNotNull { (it as? JsonObject)?.toFavFolder() }

    suspend fun favResources(folderId: Long, pn: Int = 1): PageResult<VideoCard> {
        val data =
            parseEnvelope(
                http.get(
                    http.withQuery(
                        "${BiliApi.API_BASE}/x/v3/fav/resource/list",
                        mapOf("media_id" to folderId.toString(), "pn" to pn.toString(), "ps" to "20", "platform" to "web"),
                    ),
                ),
            )
        val items = data.arr("medias").toVideoCards()
        val hasMore = data.obj("info")?.bool("has_more", false) ?: false
        return PageResult(items, hasMore, pn + 1)
    }

    suspend fun addToView(bvid: String) =
        parseEnvelope(http.postForm("${BiliApi.API_BASE}/x/v2/history/toview/add", mapOf("bvid" to bvid)))

    suspend fun removeFromView(bvid: String) =
        parseEnvelope(http.postForm("${BiliApi.API_BASE}/x/v2/history/toview/del", mapOf("bvid" to bvid)))

    suspend fun like(aid: Long, liked: Boolean) =
        parseEnvelope(
            http.postForm(
                "${BiliApi.API_BASE}/x/web-interface/archive/like",
                mapOf("aid" to aid.toString(), "like" to if (liked) "1" else "0"),
            ),
        )

    suspend fun addCoin(aid: Long) =
        parseEnvelope(
            http.postForm(
                "${BiliApi.API_BASE}/x/web-interface/coin/add",
                mapOf("aid" to aid.toString(), "multiply" to "1", "select_like" to "0"),
            ),
        )

    suspend fun favorite(aid: Long, folderId: Long, add: Boolean) =
        parseEnvelope(
            http.postForm(
                "${BiliApi.API_BASE}/x/v3/fav/resource/deal",
                mapOf(
                    "rid" to aid.toString(),
                    "type" to "2",
                    "add_ids" to if (add) folderId.toString() else "",
                    "del_ids" to if (add) "" else folderId.toString(),
                ),
            ),
        )

    suspend fun reportPlayProgress(bvid: String, cid: Long, progress: Long) =
        parseEnvelope(
            http.postForm(
                "${BiliApi.API_BASE}/x/v2/history/report",
                mapOf("bvid" to bvid, "cid" to cid.toString(), "progress" to progress.toString()),
            ),
        )

    /**
     * 扫其他客户端二维码、用本 App 登录态替其确认授权登录。
     * 支持两类二维码（内容均为 URL，从 query 区分流程）：
     * - web 端（网页登录页 / 官方 App 内 H5）：`...login/scan?...qrcode_key=...`
     *   流程对齐官方 scan-web H5：GET qrcode/check 标记已扫 → POST qrcode/confirm 确认。
     * - TV 端（云视听小电视及各 TV 客户端）：`...passport-tv-login/h5/qrcode/auth?auth_code=...`
     *   流程：POST passport-tv-login/h5/qrcode/confirm。
     * @return 授权结果描述
     */
    suspend fun confirmQrLogin(raw: String): String {
        val csrf = http.cookies.get("bili_jct")?.value.orEmpty()
        if (csrf.isBlank()) throw BiliException.Api(-101, "本 App 需先登录，才能授权其他设备")
        val params = parseQueryParams(raw.trim())
        val qrcodeKey = params["qrcode_key"]
        val authCode = params["auth_code"]
        return when {
            qrcodeKey != null -> {
                // web 端二维码：对齐官方 scan-web H5（check 标记已扫 → confirm 授权）
                val scanReferer = "https://account.bilibili.com/h5/account-h5/auth/scan-web"
                runCatching {
                    http.get(
                        http.withQuery(
                            "https://passport.bilibili.com/x/passport-login/web/qrcode/check",
                            mapOf("qrcode_key" to qrcodeKey, "csrf" to csrf),
                        ),
                        headers = mapOf("Referer" to scanReferer),
                    )
                }
                parseEnvelope(
                    http.postForm(
                        "https://passport.bilibili.com/x/passport-login/web/qrcode/confirm",
                        form = mapOf("qrcode_key" to qrcodeKey, "csrf" to csrf),
                        headers =
                            mapOf(
                                "Referer" to scanReferer,
                                "Origin" to "https://account.bilibili.com",
                            ),
                    ),
                )
                "已授权网页端登录"
            }
            authCode != null -> {
                // TV 端二维码：passport-tv-login/h5/qrcode/confirm（已实测：无登录态返回 -101，参数在登录校验之后）
                val authUrl = "https://passport.bilibili.com/x/passport-tv-login/h5/qrcode/auth?auth_code=$authCode"
                parseEnvelope(
                    http.postForm(
                        "https://passport.bilibili.com/x/passport-tv-login/h5/qrcode/confirm",
                        form = mapOf("auth_code" to authCode, "gid" to "0", "csrf" to csrf),
                        headers =
                            mapOf(
                                "Referer" to authUrl,
                                "Origin" to "https://passport.bilibili.com",
                            ),
                    ),
                )
                "已授权 TV 端登录"
            }
            else -> throw BiliException.Parse("二维码内容不是 B 站登录码")
        }
    }

    /** 解析 URL（或 URL 中的 query）参数。 */
    private fun parseQueryParams(raw: String): Map<String, String> {
        val query =
            runCatching { java.net.URI(raw).rawQuery }.getOrNull()
                ?: raw.substringAfter('?', "")
        return query
            .split('&')
            .mapNotNull { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val k = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
            .toMap()
    }

    private fun passportHeaders(): Map<String, String> =
        mapOf(
            "Referer" to "https://passport.bilibili.com/",
            "Origin" to "https://passport.bilibili.com",
            "app-key" to "android_hd",
            "env" to "prod",
            "buvid" to http.cookies.getOrCreateBuvid3(),
            "User-Agent" to BiliApi.APP_USER_AGENT,
            "X-Blbl-Skip-Origin" to "1",
        )

    /** App 端口（android_hd）passport 请求头，对齐 PiliNara `LoginHttp.headers`。 */
    private fun appPassportHeaders(buvid: String): Map<String, String> =
        mapOf(
            "User-Agent" to APP_PASSPORT_USER_AGENT,
            "Referer" to "https://passport.bilibili.com/",
            "app-key" to "android_hd",
            "env" to "prod",
            "buvid" to buvid,
            "x-bili-trace-id" to TRACE_ID,
            "bili-http-engine" to "cronet",
        )

    private fun urlEncode(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")

    private fun randomAlphaNum(length: Int): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val rng = java.security.SecureRandom()
        return buildString { repeat(length) { append(chars[rng.nextInt(chars.length)]) } }
    }

    /** RSA PKCS1v1.5 加密并 Base64（web/key 公钥），用于 dt 字段。 */
    private fun rsaEncryptBase64(plain: String, pem: String): String {
        val base64Body =
            pem.lines()
                .filterNot { it.startsWith("-----") }
                .joinToString("")
        val decoded = android.util.Base64.decode(base64Body, android.util.Base64.DEFAULT)
        val keyFactory = java.security.KeyFactory.getInstance("RSA")
        val publicKey = keyFactory.generatePublic(java.security.spec.X509EncodedKeySpec(decoded))
        val cipher = javax.crypto.Cipher.getInstance("RSA/ECB/PKCS1Padding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, publicKey)
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return android.util.Base64.encodeToString(encrypted, android.util.Base64.DEFAULT).trim()
    }

    private fun md5Hex(s: String): String =
        java.security.MessageDigest.getInstance("MD5")
            .digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private companion object {
        const val STATISTICS = "{\"appId\":5,\"platform\":3,\"version\":\"2.0.1\",\"abtest\":\"\"}"
        const val TRACE_ID = "11111111111111111111111111111111:1111111111111111:0:0"
        const val APP_PASSPORT_USER_AGENT =
            "Mozilla/5.0 BiliDroid/2.0.1 (bbcallen@gmail.com) os/android model/android_hd mobi_app/android_hd build/2001100 channel/master innerVer/2001100 osVer/15 network/2"
    }
}
