package com.bili.core.network

/**
 * B 站图片 URL 规范化。
 *
 * 接口返回的封面/头像大量是 `http://i0.hdslb.com/...` 明文地址，
 * Android 7+ 默认禁用明文 HTTP（usesCleartextTraffic=false），Coil 会静默加载失败；
 * 同时 `//` 协议相对地址也需要补全。参照 blbl `ImageUrl.normalize` 的做法，
 * 统一在数据层转换为 https，并对 bfs 图片追加 webp 缩放后缀以节省流量。
 */
object BiliImages {
    private const val RESIZE_COVER = "@480w_270h_1c.webp"
    private const val RESIZE_AVATAR = "@80w_80h_1c.webp"

    /** 协议相对（`//`）与明文 `http://` 一律归一为 `https://`。 */
    fun normalize(raw: String?): String {
        val u = raw?.trim() ?: return ""
        if (u.isEmpty()) return ""
        return when {
            u.startsWith("//") -> "https:$u"
            u.startsWith("http://") -> "https://" + u.removePrefix("http://")
            else -> u
        }
    }

    private fun resized(raw: String?, suffix: String): String {
        val u = normalize(raw)
        if (!u.contains("/bfs/") || !isBiliImageHost(u)) return u
        val base = u.substringBefore('?')
        if (base.contains('@')) return u
        val query = u.substringAfter('?', "")
        val q = if (query.isBlank()) "" else "?$query"
        return base + suffix + q
    }

    private fun isBiliImageHost(u: String): Boolean {
        val host = u.removePrefix("https://").substringBefore('/').substringBefore(':').lowercase()
        return host == "hdslb.com" || host.endsWith(".hdslb.com") ||
            host == "biliimg.com" || host.endsWith(".biliimg.com") ||
            host == "bilivideo.com" || host.endsWith(".bilivideo.com")
    }

    /** 视频封面：16:9 webp 缩略图。 */
    fun cover(raw: String?): String = resized(raw, RESIZE_COVER)

    /** 头像：80x80 webp 缩略图。 */
    fun avatar(raw: String?): String = resized(raw, RESIZE_AVATAR)
}
